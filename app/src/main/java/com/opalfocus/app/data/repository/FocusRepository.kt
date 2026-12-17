package com.opalfocus.app.data.repository

import android.content.Context
import com.opalfocus.app.data.db.OpalDatabaseHelper
import com.opalfocus.app.data.usage.UsageStatsHelper
import com.opalfocus.app.domain.engine.RuleEvaluator
import com.opalfocus.app.domain.model.AppGroup
import com.opalfocus.app.domain.model.AppLanguage
import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DailyStats
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.FocusSession
import com.opalfocus.app.domain.model.ProtectionConfig
import com.opalfocus.app.domain.model.SavedSessionRule
import com.opalfocus.app.domain.model.ScheduleRule
import com.opalfocus.app.service.FocusTimerService
import com.opalfocus.app.service.ScheduleAlarmReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class FocusRepository(
    private val context: Context,
    private val db: OpalDatabaseHelper,
    val usageHelper: UsageStatsHelper
) {
    private val prefs = context.getSharedPreferences("opal_focus_prefs", Context.MODE_PRIVATE)
    private val domainBreakUntilMap = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private val _activeSession = MutableStateFlow<FocusSession?>(null)
    val activeSession: StateFlow<FocusSession?> = _activeSession.asStateFlow()

    private val _schedules = MutableStateFlow<List<ScheduleRule>>(emptyList())
    val schedules: StateFlow<List<ScheduleRule>> = _schedules.asStateFlow()

    private val _appLimits = MutableStateFlow<List<AppLimitRule>>(emptyList())
    val appLimits: StateFlow<List<AppLimitRule>> = _appLimits.asStateFlow()

    private val _savedSessionRules = MutableStateFlow<List<SavedSessionRule>>(emptyList())
    val savedSessionRules: StateFlow<List<SavedSessionRule>> = _savedSessionRules.asStateFlow()

    private val _appGroups = MutableStateFlow<List<AppGroup>>(emptyList())
    val appGroups: StateFlow<List<AppGroup>> = _appGroups.asStateFlow()

    private val _todayStats = MutableStateFlow(DailyStats(todayKey(), 0, 0, 0, 0, 75))
    val todayStats: StateFlow<DailyStats> = _todayStats.asStateFlow()

    private val _weeklyStats = MutableStateFlow<List<DailyStats>>(emptyList())
    val weeklyStats: StateFlow<List<DailyStats>> = _weeklyStats.asStateFlow()

    private val _protectionConfig = MutableStateFlow(loadProtectionConfig())
    val protectionConfig: StateFlow<ProtectionConfig> = _protectionConfig.asStateFlow()

    private val _totalGems = MutableStateFlow(prefs.getInt(KEY_TOTAL_GEMS, 0))
    val totalGems: StateFlow<Int> = _totalGems.asStateFlow()

    private val _totalFocusMinutes = MutableStateFlow(prefs.getInt(KEY_TOTAL_FOCUS_MIN, 0))
    val totalFocusMinutes: StateFlow<Int> = _totalFocusMinutes.asStateFlow()

    private val _currentStreak = MutableStateFlow(prefs.getInt(KEY_STREAK, 0))
    val currentStreak: StateFlow<Int> = _currentStreak.asStateFlow()

    private val _appLanguage = MutableStateFlow(loadLanguage())
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _onboardingCompleted = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_DONE, false))
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _userName = MutableStateFlow(prefs.getString(KEY_USER_NAME, "").orEmpty())
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _revealedMilestones = MutableStateFlow(
        prefs.getStringSet(KEY_REVEALED_MILESTONES, emptySet()).orEmpty().toSet()
    )
    val revealedMilestones: StateFlow<Set<String>> = _revealedMilestones.asStateFlow()

    private val _activeThemeStoneId = MutableStateFlow(prefs.getString(KEY_ACTIVE_THEME_STONE, null))
    val activeThemeStoneId: StateFlow<String?> = _activeThemeStoneId.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        val loadedSession = db.getActiveSession()
        val now = System.currentTimeMillis()
        if (loadedSession != null && loadedSession.isActive && now >= loadedSession.endTimeMillis) {
            completeSessionInternal(loadedSession)
        } else {
            _activeSession.value = loadedSession
        }
        _schedules.value = db.getAllSchedules()
        _appLimits.value = db.getAllAppLimits()
        _savedSessionRules.value = db.getAllSavedSessionRules()
        _appGroups.value = db.getAllAppGroups()
        db.pruneStaleSessions(now)
        refreshStats()
        ScheduleAlarmReceiver.scheduleNextAlarm(context, _schedules.value, _activeSession.value)
    }

    fun startFocusSession(
        name: String,
        durationMinutes: Int,
        blockMode: BlockMode,
        targetPackages: Set<String>,
        difficulty: DifficultyLevel,
        targetDomains: Set<String> = emptySet()
    ) {
        val safeDuration = durationMinutes.coerceIn(1, RuleEvaluator.MAX_SESSION_MINUTES)
        val now = System.currentTimeMillis()
        val session = FocusSession(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "Focus Session" },
            blockMode = blockMode,
            targetPackages = targetPackages,
            difficulty = difficulty,
            startTimeMillis = now,
            endTimeMillis = now + safeDuration * 60_000L,
            isActive = true,
            targetDomains = targetDomains
        )
        db.upsertSession(session)
        _activeSession.value = session
        updateStreakForToday(todayKey())
        ScheduleAlarmReceiver.scheduleNextAlarm(context, _schedules.value, session)
        if (_protectionConfig.value.showTimerNotification) {
            FocusTimerService.start(context, session)
        }
    }

    @Synchronized
    fun endActiveSessionEarly() {
        val current = _activeSession.value ?: return
        if (!current.isActive) return
        val elapsedMinutes = ((System.currentTimeMillis() - current.startTimeMillis) / 60_000L)
            .toInt().coerceAtLeast(0)
        val finished = current.copy(isActive = false, endTimeMillis = System.currentTimeMillis())
        db.upsertSession(finished)
        _activeSession.value = null
        if (elapsedMinutes > 0) {
            awardFocusMinutes(elapsedMinutes)
        }
        FocusTimerService.stop(context)
        ScheduleAlarmReceiver.scheduleNextAlarm(context, _schedules.value, null)
    }

    fun takeBreak(minutes: Int = 5): Boolean =
        takeBreakUntil(System.currentTimeMillis() + minutes * 60_000L)

    @Synchronized
    private fun takeBreakUntil(breakUntilMillis: Long): Boolean {
        val current = _activeSession.value ?: return false
        if (current.difficulty == DifficultyLevel.DEEP_FOCUS) return false
        val updated = current.copy(
            snoozeCount = current.snoozeCount + 1,
            breakEndMillis = breakUntilMillis
        )
        _activeSession.value = updated
        db.upsertSession(updated)
        return true
    }

    @Synchronized
    fun checkAndExpireSessionIfNeeded() {
        val current = _activeSession.value ?: return
        if (current.isActive && System.currentTimeMillis() >= current.endTimeMillis) {
            completeSessionInternal(current)
        }
    }

    private fun completeSessionInternal(session: FocusSession) {
        val durationMinutes = ((session.endTimeMillis - session.startTimeMillis) / 60_000L)
            .toInt().coerceAtLeast(1)
        db.upsertSession(session.copy(isActive = false))
        _activeSession.value = null
        awardFocusMinutes(durationMinutes)
        FocusTimerService.stop(context)
        if (_protectionConfig.value.showTimerNotification) {
            FocusTimerService.notifyCompleted(context, session.name, _appLanguage.value == AppLanguage.AR)
        }
    }

    fun saveSchedule(rule: ScheduleRule) {
        db.upsertSchedule(rule)
        _schedules.value = db.getAllSchedules()
        ScheduleAlarmReceiver.scheduleNextAlarm(context, _schedules.value, _activeSession.value)
    }

    fun toggleSchedule(id: String, enabled: Boolean) {
        val existing = _schedules.value.firstOrNull { it.id == id } ?: return
        saveSchedule(existing.copy(isEnabled = enabled))
    }

    fun deleteSchedule(id: String) {
        db.deleteSchedule(id)
        _schedules.value = db.getAllSchedules()
        ScheduleAlarmReceiver.scheduleNextAlarm(context, _schedules.value, _activeSession.value)
    }

    fun snoozeSchedule(ruleName: String, minutes: Int = 5) {
        val existing = _schedules.value.firstOrNull { it.name == ruleName } ?: return
        if (existing.difficulty == DifficultyLevel.DEEP_FOCUS) return
        saveSchedule(existing.copy(snoozedUntilMillis = System.currentTimeMillis() + minutes * 60_000L))
    }

    fun snoozeAppLimit(ruleName: String, minutes: Int = 5) {
        val existing = _appLimits.value.firstOrNull { it.name == ruleName } ?: return
        if (existing.difficulty == DifficultyLevel.DEEP_FOCUS) return
        saveAppLimit(existing.copy(snoozedUntilMillis = System.currentTimeMillis() + minutes * 60_000L))
    }

    fun grantBreakForRule(ruleName: String, minutes: Int = 5) {
        grantBreakForTarget(ruleName = ruleName, targetPackage = "", domain = null, minutes = minutes)
    }

    /**
     * Grants a deterministic break across ALL non-strict rules (Session, Schedules, Daily Limits)
     * blocking [targetPackage] / [domain] or matching [ruleName], updating in-memory StateFlows
     * BEFORE DB writes so overlay dismissal sees the unlocked state immediately.
     */
    @Synchronized
    fun grantBreakForTarget(
        ruleName: String,
        targetPackage: String,
        domain: String? = null,
        minutes: Int = 5
    ): Long {
        val now = System.currentTimeMillis()
        val plan = RuleEvaluator.planBreakForBlockedTarget(
            ruleName = ruleName,
            targetPackage = targetPackage,
            targetDomain = domain,
            nowMillis = now,
            durationMillis = minutes * 60_000L,
            activeSession = _activeSession.value,
            schedules = _schedules.value,
            appLimits = _appLimits.value
        )
        if (plan.snoozeSession) {
            takeBreakUntil(plan.breakUntilMillis)
        }
        if (plan.scheduleIdsToSnooze.isNotEmpty()) {
            val updatedSchedules = _schedules.value.map { s ->
                if (s.id in plan.scheduleIdsToSnooze) s.copy(snoozedUntilMillis = plan.breakUntilMillis) else s
            }
            _schedules.value = updatedSchedules
            updatedSchedules.filter { it.id in plan.scheduleIdsToSnooze }.forEach { db.upsertSchedule(it) }
            ScheduleAlarmReceiver.scheduleNextAlarm(context, updatedSchedules, _activeSession.value)
        }
        if (plan.appLimitIdsToSnooze.isNotEmpty()) {
            val updatedLimits = _appLimits.value.map { l ->
                if (l.id in plan.appLimitIdsToSnooze) l.copy(snoozedUntilMillis = plan.breakUntilMillis) else l
            }
            _appLimits.value = updatedLimits
            updatedLimits.filter { it.id in plan.appLimitIdsToSnooze }.forEach { db.upsertAppLimit(it) }
        }
        if (!domain.isNullOrBlank()) {
            val normalized = com.opalfocus.app.domain.engine.DomainMatcher.normalizeHost(domain) ?: domain.lowercase()
            domainBreakUntilMap[normalized] = plan.breakUntilMillis
        }
        return plan.breakUntilMillis
    }

    fun activeBlockedDomains(rawDomains: Set<String>, nowMillis: Long): Set<String> {
        if (rawDomains.isEmpty()) return emptySet()
        return rawDomains.filter { dom ->
            val key = com.opalfocus.app.domain.engine.DomainMatcher.normalizeHost(dom) ?: dom.lowercase()
            val until = domainBreakUntilMap[key] ?: 0L
            nowMillis >= until
        }.toSet()
    }

    fun saveAppLimit(limit: AppLimitRule) {
        db.upsertAppLimit(limit)
        _appLimits.value = db.getAllAppLimits()
    }

    fun saveSessionRule(rule: SavedSessionRule, startImmediately: Boolean = false) {
        db.upsertSavedSessionRule(rule)
        _savedSessionRules.value = db.getAllSavedSessionRules()
        if (startImmediately) {
            startFocusSession(
                name = rule.name,
                durationMinutes = rule.durationMinutes,
                blockMode = rule.blockMode,
                targetPackages = rule.targetPackages,
                difficulty = rule.difficulty,
                targetDomains = rule.targetDomains
            )
        }
    }

    fun deleteSessionRule(id: String) {
        db.deleteSavedSessionRule(id)
        _savedSessionRules.value = db.getAllSavedSessionRules()
    }

    fun toggleAppLimit(id: String, enabled: Boolean) {
        val existing = _appLimits.value.firstOrNull { it.id == id } ?: return
        saveAppLimit(existing.copy(isEnabled = enabled))
    }

    fun deleteAppLimit(id: String) {
        db.deleteAppLimit(id)
        _appLimits.value = db.getAllAppLimits()
    }

    fun saveAppGroup(group: AppGroup, markCustomized: Boolean = true) {
        if (markCustomized && group.id == "group_social") {
            prefs.edit().putBoolean(KEY_DISTRACTING_CUSTOMIZED, true).apply()
        }
        db.upsertAppGroup(group)
        _appGroups.value = db.getAllAppGroups()
    }

    /**
     * Automatically populates "Distracting" (group_social) from real Screen Time + installed
     * Social/Video/Game apps whenever empty or not yet manually customized (or on manual auto-fill).
     */
    fun autoPopulateDistractingFromUsage(force: Boolean = false): Set<String> {
        val currentGroups = _appGroups.value.ifEmpty { db.getAllAppGroups() }
        val existing = currentGroups.firstOrNull { it.id == "group_social" }
        val userCustomized = prefs.getBoolean(KEY_DISTRACTING_CUSTOMIZED, false)
        if (!force && userCustomized && !existing?.packages.isNullOrEmpty()) {
            return existing?.packages.orEmpty()
        }
        val alwaysAllowed = currentGroups.firstOrNull { it.id == "group_always_allowed" }?.packages.orEmpty()
        val excluded = RuleEvaluator.CORE_SAFETY_EXEMPT + alwaysAllowed + setOf(context.packageName)
        val suggested = usageHelper.getSuggestedDistractingPackages(
            maxItems = 12,
            excludedPackages = excluded
        )
        if (suggested.isEmpty()) return existing?.packages.orEmpty()

        val merged = if (force) (existing?.packages.orEmpty() + suggested) else suggested
        val targetGroup = existing?.copy(packages = merged) ?: AppGroup(
            id = "group_social",
            name = "Distracting",
            iconKey = "social",
            packages = merged
        )
        db.upsertAppGroup(targetGroup)
        _appGroups.value = db.getAllAppGroups()
        return merged
    }

    fun updateProtectionConfig(config: ProtectionConfig) {
        _protectionConfig.value = config
        prefs.edit()
            .putBoolean(KEY_ANTI_UNINSTALL, config.antiUninstallAlwaysOn)
            .putBoolean(KEY_SETTINGS_GUARD, config.blockSettingsDuringActiveRules)
            .putBoolean(KEY_DATETIME_GUARD, config.blockDateTimeTamper)
            .putString(KEY_PIN, config.pinCode)
            .putBoolean(KEY_TIMER_NOTIF, config.showTimerNotification)
            .putLong(KEY_MAINTENANCE_UNTIL, config.maintenanceUnlockUntilMillis)
            .putBoolean(KEY_AUTOFOCUS_OVERLAY, config.autofocusOverlayEnabled)
            .putBoolean(KEY_BLOCK_ADULT_WEB, config.blockAdultWebsites)
            .putString(KEY_NEVER_ALLOWED_PKGS, config.neverAllowedPackages.joinToString(","))
            .putString(KEY_BLOCKED_DOMAINS, config.blockedDomains.joinToString(","))
            .putString(KEY_ALWAYS_ALLOWED_DOMAINS, config.alwaysAllowedDomains.joinToString(","))
            .putBoolean(KEY_BLOCK_UNSUPPORTED_BROWSERS, config.blockUnsupportedBrowsers)
            .putBoolean(KEY_ACCESSIBILITY_CONSENT, config.accessibilityConsentAccepted)
            .apply()

        val active = _activeSession.value
        val now = System.currentTimeMillis()
        if (active != null && active.isActive && now < active.endTimeMillis) {
            runCatching {
                if (config.showTimerNotification) {
                    FocusTimerService.start(context, active)
                } else {
                    FocusTimerService.stop(context)
                }
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        _appLanguage.value = language
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
    }

    fun revealMilestone(id: String) {
        val next = _revealedMilestones.value + id
        _revealedMilestones.value = next
        prefs.edit().putStringSet(KEY_REVEALED_MILESTONES, next).apply()
    }

    fun applyMilestoneTheme(stoneId: String?) {
        val normalized = stoneId?.takeIf { it.isNotBlank() }
        _activeThemeStoneId.value = normalized
        if (normalized == null) {
            prefs.edit().remove(KEY_ACTIVE_THEME_STONE).apply()
        } else {
            prefs.edit().putString(KEY_ACTIVE_THEME_STONE, normalized).apply()
        }
    }

    fun restoreMilestones(earnedIds: Set<String>) {
        val next = _revealedMilestones.value + earnedIds
        _revealedMilestones.value = next
        prefs.edit().putStringSet(KEY_REVEALED_MILESTONES, next).apply()
    }

    fun updateUserName(name: String) {
        val clean = name.trim().take(40)
        _userName.value = clean
        prefs.edit().putString(KEY_USER_NAME, clean).apply()
    }

    fun completeOnboarding(initialBlockedPackages: Set<String>?, userName: String? = null) {
        if (!userName.isNullOrBlank()) {
            updateUserName(userName)
        }
        if (!initialBlockedPackages.isNullOrEmpty()) {
            val existing = _appGroups.value.firstOrNull { it.id == "group_social" }
            if (existing != null) {
                saveAppGroup(existing.copy(packages = initialBlockedPackages))
            }
        }
        _onboardingCompleted.value = true
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
    }

    fun reopenOnboarding() {
        _onboardingCompleted.value = false
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, false).apply()
    }

    private fun loadLanguage(): AppLanguage {
        val saved = prefs.getString(KEY_LANGUAGE, null)
        return when (saved) {
            AppLanguage.AR.code -> AppLanguage.AR
            AppLanguage.EN.code -> AppLanguage.EN
            else -> if (Locale.getDefault().language == "ar") AppLanguage.AR else AppLanguage.EN
        }
    }

    fun grantMaintenanceWindow(minutes: Int = 5) {
        val current = _protectionConfig.value
        val until = System.currentTimeMillis() + minutes * 60_000L
        updateProtectionConfig(current.copy(maintenanceUnlockUntilMillis = until))
    }

    fun recordBlockedAttempt(estimatedSavedMinutes: Int = 4) {
        val key = todayKey()
        val current = db.getDailyStats(key)
        val screenTime = usageHelper.getTodayTotalScreenTimeMinutes()
        val newBlocked = current.blockedAttempts + 1
        val newSaved = current.savedMinutes + estimatedSavedMinutes
        val newGems = current.gemsEarned + 2
        val score = RuleEvaluator.calculateFocusScore(screenTime, current.focusMinutes, newBlocked)
        val updated = current.copy(
            blockedAttempts = newBlocked,
            savedMinutes = newSaved,
            gemsEarned = newGems,
            focusScore = score
        )
        db.upsertDailyStats(updated)
        addTotalGems(2)
        refreshStats()
    }

    @Synchronized
    fun awardFocusMinutes(minutes: Int) {
        val key = todayKey()
        val current = db.getDailyStats(key)
        val screenTime = usageHelper.getTodayTotalScreenTimeMinutes()
        val gems = (minutes / 5).coerceAtLeast(2)
        val newFocus = current.focusMinutes + minutes
        val score = RuleEvaluator.calculateFocusScore(screenTime, newFocus, current.blockedAttempts)
        val updated = current.copy(
            focusMinutes = newFocus,
            gemsEarned = current.gemsEarned + gems,
            focusScore = score
        )
        db.upsertDailyStats(updated)
        addTotalGems(gems)
        val nextFocusTotal = _totalFocusMinutes.value + minutes
        _totalFocusMinutes.value = nextFocusTotal
        prefs.edit().putInt(KEY_TOTAL_FOCUS_MIN, nextFocusTotal).apply()
        updateStreakForToday(key)
        refreshStats()
    }

    fun refreshStats() {
        val key = todayKey()
        val current = db.getDailyStats(key)
        val screenTime = usageHelper.getTodayTotalScreenTimeMinutes()
        val updatedScore = RuleEvaluator.calculateFocusScore(
            screenTime,
            current.focusMinutes,
            current.blockedAttempts
        )
        val withScore = if (updatedScore != current.focusScore) {
            current.copy(focusScore = updatedScore).also { db.upsertDailyStats(it) }
        } else {
            current
        }
        _todayStats.value = withScore
        _weeklyStats.value = db.getRecentStats(7)
        autoPopulateDistractingFromUsage(force = false)
    }

    private fun addTotalGems(delta: Int) {
        val next = _totalGems.value + delta
        _totalGems.value = next
        prefs.edit().putInt(KEY_TOTAL_GEMS, next).apply()
    }

    private fun updateStreakForToday(today: String) {
        val lastDate = prefs.getString(KEY_LAST_STREAK_DATE, null)
        if (lastDate == today) return
        val yesterday = yesterdayKey()
        val nextStreak = if (lastDate == yesterday) _currentStreak.value + 1 else 1
        _currentStreak.value = nextStreak
        prefs.edit()
            .putInt(KEY_STREAK, nextStreak)
            .putString(KEY_LAST_STREAK_DATE, today)
            .apply()
    }

    private fun yesterdayKey(): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun loadProtectionConfig(): ProtectionConfig = ProtectionConfig(
        antiUninstallAlwaysOn = prefs.getBoolean(KEY_ANTI_UNINSTALL, false),
        blockSettingsDuringActiveRules = prefs.getBoolean(KEY_SETTINGS_GUARD, true),
        blockDateTimeTamper = prefs.getBoolean(KEY_DATETIME_GUARD, true),
        pinCode = prefs.getString(KEY_PIN, null),
        showTimerNotification = prefs.getBoolean(KEY_TIMER_NOTIF, true),
        maintenanceUnlockUntilMillis = prefs.getLong(KEY_MAINTENANCE_UNTIL, 0L),
        autofocusOverlayEnabled = prefs.getBoolean(KEY_AUTOFOCUS_OVERLAY, true),
        blockAdultWebsites = prefs.getBoolean(KEY_BLOCK_ADULT_WEB, false),
        neverAllowedPackages = emptySet(),
        blockedDomains = prefs.getString(KEY_BLOCKED_DOMAINS, "")
            .orEmpty().split(",").filter { it.isNotBlank() }.toSet(),
        alwaysAllowedDomains = prefs.getString(KEY_ALWAYS_ALLOWED_DOMAINS, "")
            .orEmpty().split(",").filter { it.isNotBlank() }.toSet(),
        blockUnsupportedBrowsers = prefs.getBoolean(KEY_BLOCK_UNSUPPORTED_BROWSERS, false),
        accessibilityConsentAccepted = prefs.getBoolean(KEY_ACCESSIBILITY_CONSENT, false)
    )

    companion object {
        private const val KEY_ANTI_UNINSTALL = "anti_uninstall_always_on"
        private const val KEY_SETTINGS_GUARD = "settings_guard"
        private const val KEY_DATETIME_GUARD = "datetime_guard"
        private const val KEY_PIN = "pin_code"
        private const val KEY_TIMER_NOTIF = "timer_notification"
        private const val KEY_MAINTENANCE_UNTIL = "maintenance_until"
        private const val KEY_AUTOFOCUS_OVERLAY = "autofocus_overlay_enabled"
        private const val KEY_BLOCK_ADULT_WEB = "block_adult_web"
        private const val KEY_NEVER_ALLOWED_PKGS = "never_allowed_pkgs"
        private const val KEY_BLOCKED_DOMAINS = "blocked_domains"
        private const val KEY_ALWAYS_ALLOWED_DOMAINS = "always_allowed_domains"
        private const val KEY_BLOCK_UNSUPPORTED_BROWSERS = "block_unsupported_browsers"
        private const val KEY_ACCESSIBILITY_CONSENT = "accessibility_consent_accepted"
        private const val KEY_REVEALED_MILESTONES = "revealed_milestone_ids"
        private const val KEY_ACTIVE_THEME_STONE = "active_theme_stone_id"
        private const val KEY_TOTAL_GEMS = "total_gems"
        private const val KEY_TOTAL_FOCUS_MIN = "total_focus_minutes"
        private const val KEY_STREAK = "streak_days"
        private const val KEY_LAST_STREAK_DATE = "last_streak_date"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_USER_NAME = "user_display_name"
        private const val KEY_DISTRACTING_CUSTOMIZED = "distracting_user_customized"

        fun todayKey(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
