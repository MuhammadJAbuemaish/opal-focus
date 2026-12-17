package com.opalfocus.app.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.opalfocus.app.domain.model.AppGroup
import com.opalfocus.app.domain.model.AppLimitRule
import com.opalfocus.app.domain.model.BlockMode
import com.opalfocus.app.domain.model.DailyStats
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.FocusSession
import com.opalfocus.app.domain.model.SavedSessionRule
import com.opalfocus.app.domain.model.ScheduleRule

class OpalDatabaseHelper(private val appContext: Context) :
    SQLiteOpenHelper(appContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE focus_sessions (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                block_mode TEXT NOT NULL,
                target_packages TEXT NOT NULL,
                difficulty TEXT NOT NULL,
                start_time INTEGER NOT NULL,
                end_time INTEGER NOT NULL,
                is_active INTEGER NOT NULL,
                snooze_count INTEGER NOT NULL,
                break_end INTEGER NOT NULL,
                target_domains TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE schedule_rules (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                block_mode TEXT NOT NULL,
                target_packages TEXT NOT NULL,
                difficulty TEXT NOT NULL,
                start_minute INTEGER NOT NULL,
                end_minute INTEGER NOT NULL,
                days_of_week TEXT NOT NULL,
                is_enabled INTEGER NOT NULL,
                snoozed_until INTEGER NOT NULL,
                target_domains TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE app_limits (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                target_packages TEXT NOT NULL,
                daily_time_limit INTEGER NOT NULL,
                daily_open_limit INTEGER NOT NULL,
                difficulty TEXT NOT NULL,
                is_enabled INTEGER NOT NULL,
                per_open_limit INTEGER NOT NULL DEFAULT 5,
                days_of_week TEXT NOT NULL DEFAULT '1,2,3,4,5,6,7',
                snoozed_until INTEGER NOT NULL DEFAULT 0,
                target_domains TEXT NOT NULL DEFAULT '',
                open_baseline_millis INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE saved_session_rules (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                block_mode TEXT NOT NULL,
                target_packages TEXT NOT NULL,
                target_domains TEXT NOT NULL DEFAULT '',
                duration_minutes INTEGER NOT NULL,
                difficulty TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE app_groups (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                icon_key TEXT NOT NULL,
                packages TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE daily_stats (
                date_key TEXT PRIMARY KEY,
                focus_minutes INTEGER NOT NULL,
                blocked_attempts INTEGER NOT NULL,
                saved_minutes INTEGER NOT NULL,
                gems_earned INTEGER NOT NULL,
                focus_score INTEGER NOT NULL
            )
            """.trimIndent()
        )

        seedDefaults(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching { db.execSQL("ALTER TABLE app_limits ADD COLUMN per_open_limit INTEGER NOT NULL DEFAULT 5") }
            runCatching { db.execSQL("ALTER TABLE app_limits ADD COLUMN days_of_week TEXT NOT NULL DEFAULT '1,2,3,4,5,6,7'") }
            runCatching { db.execSQL("ALTER TABLE app_limits ADD COLUMN snoozed_until INTEGER NOT NULL DEFAULT 0") }
        }
        if (oldVersion < 3) {
            runCatching { db.execSQL("ALTER TABLE focus_sessions ADD COLUMN target_domains TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE schedule_rules ADD COLUMN target_domains TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE app_limits ADD COLUMN target_domains TEXT NOT NULL DEFAULT ''") }
        }
        if (oldVersion < 4) {
            runCatching { db.execSQL("ALTER TABLE app_limits ADD COLUMN open_baseline_millis INTEGER NOT NULL DEFAULT 0") }
            runCatching {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_session_rules (
                        id TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        block_mode TEXT NOT NULL,
                        target_packages TEXT NOT NULL,
                        target_domains TEXT NOT NULL DEFAULT '',
                        duration_minutes INTEGER NOT NULL,
                        difficulty TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }

    private fun filterInstalled(packages: Set<String>): Set<String> {
        val pm = appContext.packageManager
        return packages.filter { pkg ->
            runCatching { pm.getLaunchIntentForPackage(pkg) != null }.getOrDefault(false)
        }.toSet()
    }

    private fun seedDefaults(db: SQLiteDatabase) {
        val socialPkgs = filterInstalled(
            setOf(
                "com.instagram.android",
                "com.zhiliaoapp.musically",
                "com.ss.android.ugc.trill",
                "com.facebook.katana",
                "com.twitter.android",
                "com.snapchat.android",
                "com.reddit.frontpage"
            )
        )
        val videoPkgs = filterInstalled(
            setOf(
                "com.google.android.youtube",
                "com.netflix.mediaclient",
                "tv.twitch.android.app"
            )
        )
        val messagingPkgs = filterInstalled(
            setOf(
                "com.whatsapp",
                "org.telegram.messenger",
                "com.discord"
            )
        )
        val defaultGroups = listOf(
            AppGroup(id = "group_social", name = "Social Media", iconKey = "social", packages = socialPkgs),
            AppGroup(id = "group_video", name = "Video & Streaming", iconKey = "video", packages = videoPkgs),
            AppGroup(id = "group_messaging", name = "Messaging", iconKey = "chat", packages = messagingPkgs)
        )

        defaultGroups.forEach { group ->
            db.insert("app_groups", null, ContentValues().apply {
                put("id", group.id)
                put("name", group.name)
                put("icon_key", group.iconKey)
                put("packages", group.packages.joinToString(","))
            })
        }

        val combinedDefault = socialPkgs + videoPkgs

        // Pre-configured Opal-style default schedules: Work Time (Weekdays) & Weekend Zen (Weekends)
        val defaultSchedules = listOf(
            ScheduleRule(
                id = "sched_work",
                name = "Work Time",
                blockMode = BlockMode.BLOCK_LIST,
                targetPackages = combinedDefault,
                difficulty = DifficultyLevel.DEEP_FOCUS,
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 17 * 60,
                daysOfWeek = setOf(1, 2, 3, 4, 5),
                isEnabled = false
            ),
            ScheduleRule(
                id = "sched_weekend",
                name = "Weekend Zen",
                blockMode = BlockMode.BLOCK_LIST,
                targetPackages = combinedDefault,
                difficulty = DifficultyLevel.NORMAL,
                startMinuteOfDay = 10 * 60,
                endMinuteOfDay = 18 * 60,
                daysOfWeek = setOf(6, 7),
                isEnabled = false
            )
        )

        defaultSchedules.forEach { sched ->
            upsertSchedule(db, sched)
        }
    }

    fun getActiveSession(): FocusSession? {
        readableDatabase.rawQuery(
            "SELECT * FROM focus_sessions WHERE is_active = 1 ORDER BY start_time DESC LIMIT 1",
            null
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            val domainsIdx = cursor.getColumnIndex("target_domains")
            return FocusSession(
                id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                blockMode = BlockMode.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("block_mode"))),
                targetPackages = decodeSet(cursor.getString(cursor.getColumnIndexOrThrow("target_packages"))),
                difficulty = DifficultyLevel.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("difficulty"))),
                startTimeMillis = cursor.getLong(cursor.getColumnIndexOrThrow("start_time")),
                endTimeMillis = cursor.getLong(cursor.getColumnIndexOrThrow("end_time")),
                isActive = cursor.getInt(cursor.getColumnIndexOrThrow("is_active")) == 1,
                snoozeCount = cursor.getInt(cursor.getColumnIndexOrThrow("snooze_count")),
                breakEndMillis = cursor.getLong(cursor.getColumnIndexOrThrow("break_end")),
                targetDomains = if (domainsIdx >= 0) decodeSet(cursor.getString(domainsIdx)) else emptySet()
            )
        }
    }

    fun upsertSession(session: FocusSession) {
        writableDatabase.beginTransaction()
        try {
            if (session.isActive) {
                writableDatabase.execSQL("UPDATE focus_sessions SET is_active = 0 WHERE is_active = 1 AND id != ?", arrayOf(session.id))
            }
            val cv = ContentValues().apply {
                put("id", session.id)
                put("name", session.name)
                put("block_mode", session.blockMode.name)
                put("target_packages", session.targetPackages.joinToString(","))
                put("difficulty", session.difficulty.name)
                put("start_time", session.startTimeMillis)
                put("end_time", session.endTimeMillis)
                put("is_active", if (session.isActive) 1 else 0)
                put("snooze_count", session.snoozeCount)
                put("break_end", session.breakEndMillis)
                put("target_domains", session.targetDomains.joinToString(","))
            }
            writableDatabase.insertWithOnConflict("focus_sessions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun getAllSchedules(): List<ScheduleRule> {
        val list = mutableListOf<ScheduleRule>()
        readableDatabase.rawQuery("SELECT * FROM schedule_rules ORDER BY start_minute ASC", null).use { cursor ->
            val domainsIdx = cursor.getColumnIndex("target_domains")
            while (cursor.moveToNext()) {
                list.add(
                    ScheduleRule(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        blockMode = BlockMode.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("block_mode"))),
                        targetPackages = decodeSet(cursor.getString(cursor.getColumnIndexOrThrow("target_packages"))),
                        difficulty = DifficultyLevel.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("difficulty"))),
                        startMinuteOfDay = cursor.getInt(cursor.getColumnIndexOrThrow("start_minute")),
                        endMinuteOfDay = cursor.getInt(cursor.getColumnIndexOrThrow("end_minute")),
                        daysOfWeek = decodeIntSet(cursor.getString(cursor.getColumnIndexOrThrow("days_of_week"))),
                        isEnabled = cursor.getInt(cursor.getColumnIndexOrThrow("is_enabled")) == 1,
                        snoozedUntilMillis = cursor.getLong(cursor.getColumnIndexOrThrow("snoozed_until")),
                        targetDomains = if (domainsIdx >= 0) decodeSet(cursor.getString(domainsIdx)) else emptySet()
                    )
                )
            }
        }
        return list
    }

    fun upsertSchedule(rule: ScheduleRule) = upsertSchedule(writableDatabase, rule)

    private fun upsertSchedule(db: SQLiteDatabase, rule: ScheduleRule) {
        val cv = ContentValues().apply {
            put("id", rule.id)
            put("name", rule.name)
            put("block_mode", rule.blockMode.name)
            put("target_packages", rule.targetPackages.joinToString(","))
            put("difficulty", rule.difficulty.name)
            put("start_minute", rule.startMinuteOfDay)
            put("end_minute", rule.endMinuteOfDay)
            put("days_of_week", rule.daysOfWeek.sorted().joinToString(","))
            put("is_enabled", if (rule.isEnabled) 1 else 0)
            put("snoozed_until", rule.snoozedUntilMillis)
            put("target_domains", rule.targetDomains.joinToString(","))
        }
        db.insertWithOnConflict("schedule_rules", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteSchedule(id: String) {
        writableDatabase.delete("schedule_rules", "id = ?", arrayOf(id))
    }

    fun getAllAppLimits(): List<AppLimitRule> {
        val list = mutableListOf<AppLimitRule>()
        readableDatabase.rawQuery("SELECT * FROM app_limits", null).use { cursor ->
            while (cursor.moveToNext()) {
                val perOpenIdx = cursor.getColumnIndex("per_open_limit")
                val daysIdx = cursor.getColumnIndex("days_of_week")
                val snoozeIdx = cursor.getColumnIndex("snoozed_until")
                val domainsIdx = cursor.getColumnIndex("target_domains")
                val baselineIdx = cursor.getColumnIndex("open_baseline_millis")
                val daysParsed = if (daysIdx >= 0) decodeIntSet(cursor.getString(daysIdx)) else emptySet()
                list.add(
                    AppLimitRule(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        targetPackages = decodeSet(cursor.getString(cursor.getColumnIndexOrThrow("target_packages"))),
                        dailyTimeLimitMinutes = cursor.getInt(cursor.getColumnIndexOrThrow("daily_time_limit")),
                        dailyOpenLimit = cursor.getInt(cursor.getColumnIndexOrThrow("daily_open_limit")),
                        difficulty = DifficultyLevel.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("difficulty"))),
                        isEnabled = cursor.getInt(cursor.getColumnIndexOrThrow("is_enabled")) == 1,
                        perOpenLimitMinutes = if (perOpenIdx >= 0) cursor.getInt(perOpenIdx) else 5,
                        daysOfWeek = daysParsed.ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) },
                        snoozedUntilMillis = if (snoozeIdx >= 0) cursor.getLong(snoozeIdx) else 0L,
                        targetDomains = if (domainsIdx >= 0) decodeSet(cursor.getString(domainsIdx)) else emptySet(),
                        openBaselineMillis = if (baselineIdx >= 0) cursor.getLong(baselineIdx) else 0L
                    )
                )
            }
        }
        return list
    }

    fun upsertAppLimit(limit: AppLimitRule) {
        val cv = ContentValues().apply {
            put("id", limit.id)
            put("name", limit.name)
            put("target_packages", limit.targetPackages.joinToString(","))
            put("daily_time_limit", limit.dailyTimeLimitMinutes)
            put("daily_open_limit", limit.dailyOpenLimit)
            put("difficulty", limit.difficulty.name)
            put("is_enabled", if (limit.isEnabled) 1 else 0)
            put("per_open_limit", limit.perOpenLimitMinutes)
            put("days_of_week", limit.daysOfWeek.sorted().joinToString(","))
            put("snoozed_until", limit.snoozedUntilMillis)
            put("target_domains", limit.targetDomains.joinToString(","))
            put("open_baseline_millis", limit.openBaselineMillis)
        }
        writableDatabase.insertWithOnConflict("app_limits", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteAppLimit(id: String) {
        writableDatabase.delete("app_limits", "id = ?", arrayOf(id))
    }

    fun getAllSavedSessionRules(): List<SavedSessionRule> {
        val list = mutableListOf<SavedSessionRule>()
        runCatching {
            readableDatabase.rawQuery("SELECT * FROM saved_session_rules", null).use { cursor ->
                while (cursor.moveToNext()) {
                    list.add(
                        SavedSessionRule(
                            id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                            name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                            blockMode = BlockMode.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("block_mode"))),
                            targetPackages = decodeSet(cursor.getString(cursor.getColumnIndexOrThrow("target_packages"))),
                            targetDomains = decodeSet(cursor.getString(cursor.getColumnIndexOrThrow("target_domains"))),
                            durationMinutes = cursor.getInt(cursor.getColumnIndexOrThrow("duration_minutes")),
                            difficulty = DifficultyLevel.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("difficulty")))
                        )
                    )
                }
            }
        }
        return list
    }

    fun upsertSavedSessionRule(rule: SavedSessionRule) {
        val cv = ContentValues().apply {
            put("id", rule.id)
            put("name", rule.name)
            put("block_mode", rule.blockMode.name)
            put("target_packages", rule.targetPackages.joinToString(","))
            put("target_domains", rule.targetDomains.joinToString(","))
            put("duration_minutes", rule.durationMinutes)
            put("difficulty", rule.difficulty.name)
        }
        writableDatabase.insertWithOnConflict("saved_session_rules", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteSavedSessionRule(id: String) {
        writableDatabase.delete("saved_session_rules", "id = ?", arrayOf(id))
    }

    fun getAllAppGroups(): List<AppGroup> {
        val list = mutableListOf<AppGroup>()
        readableDatabase.rawQuery("SELECT * FROM app_groups", null).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    AppGroup(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        iconKey = cursor.getString(cursor.getColumnIndexOrThrow("icon_key")),
                        packages = decodeSet(cursor.getString(cursor.getColumnIndexOrThrow("packages")))
                    )
                )
            }
        }
        return list
    }

    fun upsertAppGroup(group: AppGroup) {
        val cv = ContentValues().apply {
            put("id", group.id)
            put("name", group.name)
            put("icon_key", group.iconKey)
            put("packages", group.packages.joinToString(","))
        }
        writableDatabase.insertWithOnConflict("app_groups", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getDailyStats(dateKey: String): DailyStats {
        readableDatabase.rawQuery(
            "SELECT * FROM daily_stats WHERE date_key = ?",
            arrayOf(dateKey)
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                return DailyStats(dateKey, 0, 0, 0, 0, 75)
            }
            return DailyStats(
                dateKey = cursor.getString(cursor.getColumnIndexOrThrow("date_key")),
                focusMinutes = cursor.getInt(cursor.getColumnIndexOrThrow("focus_minutes")),
                blockedAttempts = cursor.getInt(cursor.getColumnIndexOrThrow("blocked_attempts")),
                savedMinutes = cursor.getInt(cursor.getColumnIndexOrThrow("saved_minutes")),
                gemsEarned = cursor.getInt(cursor.getColumnIndexOrThrow("gems_earned")),
                focusScore = cursor.getInt(cursor.getColumnIndexOrThrow("focus_score"))
            )
        }
    }

    fun getRecentStats(limit: Int = 7): List<DailyStats> {
        val list = mutableListOf<DailyStats>()
        readableDatabase.rawQuery(
            "SELECT * FROM daily_stats ORDER BY date_key DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    DailyStats(
                        dateKey = cursor.getString(cursor.getColumnIndexOrThrow("date_key")),
                        focusMinutes = cursor.getInt(cursor.getColumnIndexOrThrow("focus_minutes")),
                        blockedAttempts = cursor.getInt(cursor.getColumnIndexOrThrow("blocked_attempts")),
                        savedMinutes = cursor.getInt(cursor.getColumnIndexOrThrow("saved_minutes")),
                        gemsEarned = cursor.getInt(cursor.getColumnIndexOrThrow("gems_earned")),
                        focusScore = cursor.getInt(cursor.getColumnIndexOrThrow("focus_score"))
                    )
                )
            }
        }
        return list.reversed()
    }

    fun upsertDailyStats(stats: DailyStats) {
        val cv = ContentValues().apply {
            put("date_key", stats.dateKey)
            put("focus_minutes", stats.focusMinutes)
            put("blocked_attempts", stats.blockedAttempts)
            put("saved_minutes", stats.savedMinutes)
            put("gems_earned", stats.gemsEarned)
            put("focus_score", stats.focusScore)
        }
        writableDatabase.insertWithOnConflict("daily_stats", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /**
     * Keeps SQLite storage tiny over months/years by pruning completed inactive session logs older than 90 days
     * while preserving daily stats history (< 20 KB per year).
     */
    fun pruneStaleSessions(nowMillis: Long = System.currentTimeMillis(), maxAgeDays: Int = 90) {
        val cutoffMillis = nowMillis - (maxAgeDays * 86_400_000L)
        runCatching {
            writableDatabase.delete(
                "focus_sessions",
                "is_active = 0 AND end_time < ?",
                arrayOf(cutoffMillis.toString())
            )
        }
    }

    private fun decodeSet(raw: String): Set<String> =
        if (raw.isBlank()) emptySet() else raw.split(",").filter { it.isNotBlank() }.toSet()

    private fun decodeIntSet(raw: String): Set<Int> =
        if (raw.isBlank()) emptySet() else raw.split(",").mapNotNull { it.toIntOrNull() }.toSet()

    companion object {
        private const val DB_NAME = "opal_focus.db"
        private const val DB_VERSION = 4
    }
}
