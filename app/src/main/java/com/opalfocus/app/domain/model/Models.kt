package com.opalfocus.app.domain.model

/**
 * Strictness level matching Opal's difficulty modes.
 * All levels including DEEP_FOCUS (Hard Mode) are unlocked for free.
 */
enum class DifficultyLevel {
    /** Can snooze or end early after a brief mindful reflection pause. */
    NORMAL,
    /** Requires a 30-second cooldown + typing a confirmation phrase to cancel. */
    TIMEOUT,
    /** Hard Mode: Zero early exit, anti-uninstall & settings guard strictly enforced. */
    DEEP_FOCUS
}

enum class BlockMode {
    /** Block all selected apps; everything else is allowed. */
    BLOCK_LIST,
    /** Allow ONLY the selected essential apps; block every other user app. */
    ALLOW_ONLY
}

data class FocusSession(
    val id: String,
    val name: String,
    val blockMode: BlockMode,
    val targetPackages: Set<String>,
    val difficulty: DifficultyLevel,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val isActive: Boolean = true,
    val snoozeCount: Int = 0,
    val breakEndMillis: Long = 0L,
    val targetDomains: Set<String> = emptySet()
)

data class ScheduleRule(
    val id: String,
    val name: String,
    val blockMode: BlockMode,
    val targetPackages: Set<String>,
    val difficulty: DifficultyLevel,
    /** Minutes from midnight (0..1439) */
    val startMinuteOfDay: Int,
    /** Minutes from midnight (0..1439). If < startMinuteOfDay, wraps overnight. */
    val endMinuteOfDay: Int,
    /** ISO day-of-week: 1 = Monday .. 7 = Sunday */
    val daysOfWeek: Set<Int>,
    val isEnabled: Boolean = true,
    val snoozedUntilMillis: Long = 0L,
    val targetDomains: Set<String> = emptySet()
)

data class AppLimitRule(
    val id: String,
    val name: String,
    val targetPackages: Set<String>,
    /** 0 means unlimited time; >0 enforces max minutes per day across targetPackages or per app */
    val dailyTimeLimitMinutes: Int,
    /** 0 means unlimited opens; >0 enforces max app launches per day */
    val dailyOpenLimit: Int,
    val difficulty: DifficultyLevel,
    val isEnabled: Boolean = true,
    /** Opal Open Limit: "For up to X min per open" (0 = no per-open cap) */
    val perOpenLimitMinutes: Int = 5,
    /** ISO day-of-week: 1 = Monday .. 7 = Sunday */
    val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val snoozedUntilMillis: Long = 0L,
    val targetDomains: Set<String> = emptySet(),
    /** Epoch ms from which today's Open Limit launches count (prevents pre-rule morning opens from locking Open Limit immediately). */
    val openBaselineMillis: Long = 0L
)

/**
 * Reusable saved Session rule created from Rules / My Apps so Session rules stay persisted,
 * inspectable, and re-launchable even after an active session finishes.
 */
data class SavedSessionRule(
    val id: String,
    val name: String,
    val blockMode: BlockMode,
    val targetPackages: Set<String>,
    val targetDomains: Set<String> = emptySet(),
    val durationMinutes: Int,
    val difficulty: DifficultyLevel
)

data class AppGroup(
    val id: String,
    val name: String,
    val iconKey: String,
    val packages: Set<String>
)

data class DailyStats(
    val dateKey: String, // yyyy-MM-dd
    val focusMinutes: Int,
    val blockedAttempts: Int,
    val savedMinutes: Int,
    val gemsEarned: Int,
    val focusScore: Int
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val todayUsageMinutes: Int = 0
)

data class AppUsageSummary(
    val packageName: String,
    val appName: String,
    val totalMinutes: Int,
    val openCount: Int
)

enum class AppLanguage(val code: String, val displayName: String) {
    AR("ar", "العربية"),
    EN("en", "English")
}

data class ProtectionConfig(
    /** Disabled by default when idle so user is never trapped out of Settings outside active rules */
    val antiUninstallAlwaysOn: Boolean = false,
    val blockSettingsDuringActiveRules: Boolean = true,
    val blockDateTimeTamper: Boolean = true,
    val pinCode: String? = null,
    val showTimerNotification: Boolean = true,
    /** Temporary 5-minute safe maintenance window allowing settings access when no strict lock is active */
    val maintenanceUnlockUntilMillis: Long = 0L,
    /** Opal "Autofocus" floating live timer pill over distracting apps */
    val autofocusOverlayEnabled: Boolean = true,
    /** Opal "Never allowed" hidden section (biometric-protected) */
    val blockAdultWebsites: Boolean = false,
    val neverAllowedPackages: Set<String> = emptySet(),
    val blockedDomains: Set<String> = emptySet(),
    val alwaysAllowedDomains: Set<String> = emptySet(),
    val blockUnsupportedBrowsers: Boolean = false,
    val accessibilityConsentAccepted: Boolean = false
)

enum class GemTier(
    val titleEn: String,
    val titleAr: String,
    val minGems: Int
) {
    QUARTZ("Quartz", "كوارتز", 0),
    JADE("Emerald Jade", "زمرد", 100),
    SAPPHIRE("Sapphire", "ياقوت أزرق", 350),
    AMETHYST("Amethyst", "جمشت", 800),
    OBSIDIAN_DIAMOND("Obsidian Diamond", "ألماس أوبسيديان", 1500);

    companion object {
        fun fromGems(gems: Int): GemTier =
            entries.lastOrNull { gems >= it.minGems } ?: QUARTZ
    }
}

sealed interface BlockDecision {
    data object Allowed : BlockDecision
    data class Blocked(
        val reasonTitle: String,
        val reasonSubtitle: String,
        val ruleName: String,
        val difficulty: DifficultyLevel,
        val unlockAtMillis: Long,
        val targetPackage: String,
        val isSettingsGuard: Boolean = false,
        val customTargetLabel: String? = null
    ) : BlockDecision
}
