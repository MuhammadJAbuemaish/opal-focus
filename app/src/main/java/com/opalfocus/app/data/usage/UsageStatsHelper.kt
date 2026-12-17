package com.opalfocus.app.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.PowerManager
import android.os.Process
import com.opalfocus.app.domain.model.AppUsageSummary
import com.opalfocus.app.domain.model.InstalledAppInfo
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

/**
 * Accurate, battery-safe UsageStats wrapper using chronological UsageEvents.
 *
 * Key accuracy fixes for Xiaomi/MIUI & Digital Wellbeing parity:
 * - Closes active foreground timers immediately on SCREEN_NON_INTERACTIVE, KEYGUARD_SHOWN, and DEVICE_SHUTDOWN
 *   (prevents MIUI System Launcher from accumulating hours while the screen is locked).
 * - Switches single active foreground app deterministically on RESUMED transitions.
 * - Excludes Home Launchers, SystemUI, and Opal Focus itself from "Biggest Distractions" & screen-time totals.
 */
class UsageStatsHelper(private val context: Context) {

    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val powerManager =
        context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val packageManager = context.packageManager

    private data class CachedDayStats(
        val fetchedAtMillis: Long,
        val usageMinutesByPkg: Map<String, Int>,
        val openCountsByPkg: Map<String, Int>
    )

    data class ParsedUsageEvent(
        val packageName: String,
        val eventType: Int,
        val timestampMillis: Long
    )

    data class ComputedUsageResult(
        val usageMinutesByPkg: Map<String, Int>,
        val openCountsByPkg: Map<String, Int>
    )

    @Volatile
    private var cachedToday: CachedDayStats? = null

    @Volatile
    private var cachedExcludedUiPkgs: Set<String> = emptySet()

    private val labelCache = ConcurrentHashMap<String, String>()

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getTodayUsageMinutes(packageName: String): Int {
        return getOrRefreshTodayStats().usageMinutesByPkg[packageName] ?: 0
    }

    fun getTodayOpenCount(packageName: String): Int {
        return getOrRefreshTodayStats().openCountsByPkg[packageName] ?: 0
    }

    /**
     * Counts distinct opens for [packageName] strictly since [sinceMillis] (or today's 00:00 if earlier),
     * filtering out IME keyboard/transient dialogs so typing or system popups never inflate open counts.
     */
    fun getOpenCountSince(packageName: String, sinceMillis: Long, currentTransitionAtMillis: Long = 0L): Int {
        if (!hasUsageStatsPermission()) return if (currentTransitionAtMillis > 0L) 1 else 0
        val now = System.currentTimeMillis()
        val startOfDay = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val effectiveStart = maxOf(startOfDay, sinceMillis)
        val parsed = ArrayList<ParsedUsageEvent>(64)
        val events = usageStatsManager.queryEvents(effectiveStart, now)
        val event = UsageEvents.Event()
        var latestTargetResumedAt = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: ""
            if (pkg == packageName && event.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                event.timeStamp > latestTargetResumedAt
            ) {
                latestTargetResumedAt = event.timeStamp
            }
            parsed.add(
                ParsedUsageEvent(
                    packageName = pkg,
                    eventType = event.eventType,
                    timestampMillis = event.timeStamp
                )
            )
        }
        val baseCount = computeDailyStatsFromEvents(
            events = parsed,
            nowMillis = now,
            isScreenInteractive = powerManager.isInteractive,
            dayStartMillis = effectiveStart
        ).openCountsByPkg[packageName] ?: 0
        val needsLiveBump = currentTransitionAtMillis > 0L &&
            (latestTargetResumedAt == 0L || latestTargetResumedAt < currentTransitionAtMillis - 1500L)
        return if (needsLiveBump) baseCount + 1 else baseCount
    }

    fun getTodayTotalScreenTimeMinutes(): Int {
        val excluded = getExcludedScreenTimePackages()
        val launchable = getLaunchablePackageSet()
        return getOrRefreshTodayStats().usageMinutesByPkg
            .filterKeys { pkg -> pkg !in excluded && (launchable.isEmpty() || pkg in launchable) }
            .values
            .sum()
    }

    fun getTodayTopApps(limit: Int = 12): List<AppUsageSummary> {
        val stats = getOrRefreshTodayStats()
        val excluded = getExcludedScreenTimePackages()
        val launchable = getLaunchablePackageSet()
        return stats.usageMinutesByPkg.entries
            .filter { (pkg, mins) -> mins > 0 && pkg !in excluded && (launchable.isEmpty() || pkg in launchable) }
            .sortedByDescending { it.value }
            .take(limit)
            .map { (pkg, mins) ->
                AppUsageSummary(
                    packageName = pkg,
                    appName = getAppLabel(pkg),
                    totalMinutes = mins,
                    openCount = stats.openCountsByPkg[pkg] ?: 0
                )
            }
    }

    /**
     * Automatically builds a realistic "Distracting" set from real Screen Time usage (when Usage
     * Access is granted) plus installed Social / Video / Game category apps (Android API 26+).
     */
    fun getSuggestedDistractingPackages(
        maxItems: Int = 12,
        excludedPackages: Set<String> = emptySet()
    ): Set<String> {
        val excluded = HashSet<String>(getExcludedScreenTimePackages()).apply {
            addAll(excludedPackages)
            addAll(com.opalfocus.app.service.WebBlocker.BROWSER_PACKAGES)
        }
        val picks = LinkedHashSet<String>()

        // 1. Real Screen Time top culprits today (highest impact)
        if (hasUsageStatsPermission()) {
            getTodayTopApps(limit = maxItems).forEach { app ->
                if (app.packageName !in excluded && picks.size < maxItems) {
                    picks.add(app.packageName)
                }
            }
        }

        // 2. Installed Social / Video / Game apps via Android ApplicationInfo.category & common apps
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val launchableInfos = runCatching {
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }.getOrDefault(emptyList())

        for (ri in launchableInfos) {
            val ai = ri.activityInfo?.applicationInfo ?: continue
            val pkg = ai.packageName ?: continue
            if (pkg in excluded) continue
            val isDistractingCategory = ai.category == ApplicationInfo.CATEGORY_SOCIAL ||
                ai.category == ApplicationInfo.CATEGORY_VIDEO ||
                ai.category == ApplicationInfo.CATEGORY_GAME
            if (isDistractingCategory || pkg in KNOWN_DISTRACTING_PACKAGES) {
                picks.add(pkg)
                if (picks.size >= maxItems) break
            }
        }
        return picks
    }

    fun invalidateCache() {
        cachedToday = null
    }

    fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        val usageMap = runCatching { getOrRefreshTodayStats().usageMinutesByPkg }.getOrDefault(emptyMap())
        val seen = HashSet<String>()
        val result = mutableListOf<InstalledAppInfo>()
        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = info.loadLabel(packageManager)?.toString()?.ifBlank { pkg } ?: pkg
            val isSystem = (info.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val mins = usageMap[pkg] ?: 0
            labelCache[pkg] = label
            result.add(InstalledAppInfo(packageName = pkg, label = label, isSystem = isSystem, todayUsageMinutes = mins))
        }
        // Fallback scan ensures OEM app stores (Play Store, Galaxy Store, GetApps) & split-launcher apps are always blockable
        runCatching {
            val installedApps = packageManager.getInstalledApplications(PackageManager.MATCH_ALL)
            for (appInfo in installedApps) {
                val pkg = appInfo.packageName ?: continue
                if (pkg == context.packageName || pkg in seen) continue
                val hasLaunch = packageManager.getLaunchIntentForPackage(pkg) != null ||
                    pkg == "com.android.vending" ||
                    pkg == "com.sec.android.app.samsungapps" ||
                    pkg == "com.xiaomi.market" ||
                    pkg == "com.xiaomi.mipicks"
                if (!hasLaunch) continue
                seen.add(pkg)
                val label = packageManager.getApplicationLabel(appInfo)?.toString()?.ifBlank { pkg } ?: pkg
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val mins = usageMap[pkg] ?: 0
                labelCache[pkg] = label
                result.add(InstalledAppInfo(packageName = pkg, label = label, isSystem = isSystem, todayUsageMinutes = mins))
            }
        }
        return result.sortedWith(
            compareByDescending<InstalledAppInfo> { it.todayUsageMinutes }
                .thenBy { it.label.lowercase() }
        )
    }

    fun getAppLabel(packageName: String): String {
        labelCache[packageName]?.let { return it }
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString().also {
                labelCache[packageName] = it
            }
        } catch (_: Exception) {
            packageName
        }
    }

    @Volatile
    private var cachedLaunchablePkgs: Set<String> = emptySet()

    private fun getLaunchablePackageSet(): Set<String> {
        val cached = cachedLaunchablePkgs
        if (cached.isNotEmpty()) return cached
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val set = runCatching {
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
        }.getOrDefault(emptySet())
        if (set.isNotEmpty()) cachedLaunchablePkgs = set
        return set
    }

    private fun getExcludedScreenTimePackages(): Set<String> {
        val existing = cachedExcludedUiPkgs
        if (existing.isNotEmpty()) return existing

        val excluded = HashSet<String>(SYSTEM_NOISE_PACKAGES)
        excluded.add(context.packageName)

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNullTo(excluded) { it.activityInfo?.packageName }

        cachedExcludedUiPkgs = excluded
        return excluded
    }

    private fun getOrRefreshTodayStats(): CachedDayStats {
        val now = System.currentTimeMillis()
        val current = cachedToday
        if (current != null && now - current.fetchedAtMillis < CACHE_TTL_MS) {
            return current
        }

        if (!hasUsageStatsPermission()) {
            return CachedDayStats(now, emptyMap(), emptyMap())
        }

        val startOfDay = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Look back 3h before midnight to capture sessions already foreground at 00:00:00 accurately
        val lookbackStart = (startOfDay - 3L * 3_600_000L).coerceAtLeast(0L)
        val parsed = ArrayList<ParsedUsageEvent>(256)
        val events = usageStatsManager.queryEvents(lookbackStart, now)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            parsed.add(
                ParsedUsageEvent(
                    packageName = event.packageName ?: "",
                    eventType = event.eventType,
                    timestampMillis = event.timeStamp
                )
            )
        }

        val computed = computeDailyStatsFromEvents(
            events = parsed,
            nowMillis = now,
            isScreenInteractive = powerManager.isInteractive,
            dayStartMillis = startOfDay
        )
        return CachedDayStats(now, computed.usageMinutesByPkg, computed.openCountsByPkg)
            .also { cachedToday = it }
    }

    companion object {
        private const val CACHE_TTL_MS = 12_000L

        private val KNOWN_DISTRACTING_PACKAGES = setOf(
            "com.google.android.youtube",
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.facebook.katana",
            "com.facebook.orca",
            "com.twitter.android",
            "com.snapchat.android",
            "com.reddit.frontpage",
            "com.netflix.mediaclient",
            "tv.twitch.android.app",
            "com.discord",
            "com.pinterest",
            "com.instagram.barcelona",
            "org.telegram.messenger",
            "com.whatsapp"
        )

        private val SYSTEM_NOISE_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.miui.home",
            "com.mi.android.globallauncher",
            "com.google.android.apps.nexuslauncher",
            "com.sec.android.app.launcher",
            "com.oppo.launcher",
            "com.android.launcher",
            "com.android.launcher3",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.google.android.gms",
            "com.android.intentresolver",
            "com.xiaomi.joyose",
            "com.miui.securitycenter",
            "com.miui.securityadd",
            "com.miui.powerkeeper"
        )

        fun isTransientSystemOrImePackage(packageName: String): Boolean {
            if (packageName.isBlank()) return true
            val lower = packageName.lowercase()
            return lower == "android" ||
                lower == "com.android.systemui" ||
                "inputmethod" in lower ||
                "gboard" in lower ||
                "swiftkey" in lower ||
                "keyboard" in lower ||
                "permissioncontroller" in lower ||
                "intentresolver" in lower ||
                "autofill" in lower
        }

        /**
         * Pure chronological event-stream accumulator (100% unit-testable without Android framework).
         */
        fun computeDailyStatsFromEvents(
            events: List<ParsedUsageEvent>,
            nowMillis: Long,
            isScreenInteractive: Boolean,
            dayStartMillis: Long = 0L
        ): ComputedUsageResult {
            val totalMillis = HashMap<String, Long>()
            val openCounts = HashMap<String, Int>()

            var activePkg: String? = null
            var activeStartMillis = 0L
            var lastCountedPkg: String? = null

            fun closeActiveAt(endMillis: Long) {
                val pkg = activePkg ?: return
                val clampedStart = maxOf(activeStartMillis, dayStartMillis)
                val clampedEnd = minOf(endMillis, nowMillis)
                if (clampedEnd > clampedStart) {
                    // Guard against bogus negative/huge single gaps > 6h without screen event
                    val delta = (clampedEnd - clampedStart).coerceAtMost(6 * 3_600_000L)
                    totalMillis[pkg] = (totalMillis[pkg] ?: 0L) + delta
                }
                activePkg = null
                activeStartMillis = 0L
            }

            for (ev in events) {
                val ts = ev.timestampMillis
                when (ev.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        val pkg = ev.packageName
                        if (pkg.isBlank() || isTransientSystemOrImePackage(pkg)) continue
                        if (activePkg != null && activePkg != pkg) {
                            closeActiveAt(ts)
                        }
                        if (activePkg == null) {
                            activePkg = pkg
                            activeStartMillis = ts
                        }
                        if (ts >= dayStartMillis && lastCountedPkg != pkg) {
                            openCounts[pkg] = (openCounts[pkg] ?: 0) + 1
                            lastCountedPkg = pkg
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        if (ev.packageName == activePkg) {
                            closeActiveAt(ts)
                        }
                    }
                    // System sleep/lock/shutdown events end active foreground attribution immediately
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.KEYGUARD_SHOWN,
                    UsageEvents.Event.DEVICE_SHUTDOWN -> {
                        closeActiveAt(ts)
                        lastCountedPkg = null
                    }
                }
            }

            if (isScreenInteractive && activePkg != null && nowMillis > activeStartMillis) {
                closeActiveAt(nowMillis)
            }

            val minutesMap = totalMillis.mapValues { (_, ms) -> (ms / 60_000L).toInt() }
            return ComputedUsageResult(minutesMap, openCounts)
        }
    }
}
