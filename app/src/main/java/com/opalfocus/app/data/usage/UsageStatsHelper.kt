package com.opalfocus.app.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import com.opalfocus.app.domain.model.AppUsageSummary
import com.opalfocus.app.domain.model.InstalledAppInfo
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

/**
 * On-demand wrapper around Android's UsageStatsManager.
 * Uses a short-lived memory cache so AccessibilityService checks don't re-query Android UsageStats repeatedly.
 */
class UsageStatsHelper(private val context: Context) {

    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val packageManager = context.packageManager

    private data class CachedDayStats(
        val fetchedAtMillis: Long,
        val usageMinutesByPkg: Map<String, Int>,
        val openCountsByPkg: Map<String, Int>
    )

    @Volatile
    private var cachedToday: CachedDayStats? = null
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

    fun getTodayTotalScreenTimeMinutes(): Int {
        return getOrRefreshTodayStats().usageMinutesByPkg.values.sum()
    }

    fun getTodayTopApps(limit: Int = 12): List<AppUsageSummary> {
        val stats = getOrRefreshTodayStats()
        return stats.usageMinutesByPkg.entries
            .filter { it.value > 0 && it.key != context.packageName }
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

    fun invalidateCache() {
        cachedToday = null
    }

    fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN, null).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        val seen = HashSet<String>()
        val result = mutableListOf<InstalledAppInfo>()
        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = info.loadLabel(packageManager)?.toString()?.ifBlank { pkg } ?: pkg
            val isSystem = (info.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            labelCache[pkg] = label
            result.add(InstalledAppInfo(packageName = pkg, label = label, isSystem = isSystem))
        }
        return result.sortedBy { it.label.lowercase() }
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

        val foregroundStart = HashMap<String, Long>()
        val totalMillis = HashMap<String, Long>()
        val openCounts = HashMap<String, Int>()
        var lastForegroundPkg: String? = null

        val events = usageStatsManager.queryEvents(startOfDay, now)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    foregroundStart[pkg] = event.timeStamp
                    if (lastForegroundPkg != pkg) {
                        openCounts[pkg] = (openCounts[pkg] ?: 0) + 1
                        lastForegroundPkg = pkg
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = foregroundStart.remove(pkg)
                    if (start != null && event.timeStamp >= start) {
                        totalMillis[pkg] = (totalMillis[pkg] ?: 0L) + (event.timeStamp - start)
                    }
                }
            }
        }

        // Add still-open foreground session up to now
        for ((pkg, start) in foregroundStart) {
            if (now >= start) {
                totalMillis[pkg] = (totalMillis[pkg] ?: 0L) + (now - start)
            }
        }

        val minutesMap = totalMillis.mapValues { (_, ms) -> (ms / 60_000L).toInt() }
        return CachedDayStats(now, minutesMap, openCounts).also { cachedToday = it }
    }

    companion object {
        private const val CACHE_TTL_MS = 12_000L
    }
}
