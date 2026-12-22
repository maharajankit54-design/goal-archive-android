package com.goalarchive.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        GoalEntity::class,
        GoalMilestoneEntity::class,
        DailyRuleEntity::class,
        DailyRuleLogEntity::class,
        RuleCheckItemEntity::class,
        RuleCheckLogEntity::class,
        ScriptureEntity::class,
        ScriptureLogEntity::class,
        RitualEntity::class,
        RitualLogEntity::class,
        TaskEntity::class,
        TaskLogEntity::class,
        TimeCategoryEntity::class,
        TimeEntryEntity::class,
        ActiveTimerEntity::class,
        DailyReviewEntity::class,
        AppSettingsEntity::class,
        AuditLogEntity::class,
        RoutineItemEntity::class,
        RoutineDailyLogEntity::class,
        ActiveRoutineTimerEntity::class,
        IdleCheckInLogEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun goalDao(): GoalDao
    abstract fun dailyRuleDao(): DailyRuleDao
    abstract fun scriptureDao(): ScriptureDao
    abstract fun ritualDao(): RitualDao
    abstract fun taskDao(): TaskDao
    abstract fun timeDao(): TimeDao
    abstract fun reviewAndSettingsDao(): ReviewAndSettingsDao
    abstract fun routineDao(): RoutineDao
    fun settingsDao(): ReviewAndSettingsDao = reviewAndSettingsDao()

    companion object {
        const val DB_NAME = "goal_archive.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_rules ADD COLUMN timeSlot TEXT NOT NULL DEFAULT 'MORNING'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS rule_check_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        ruleId INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(ruleId) REFERENCES daily_rules(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_rule_check_items_ruleId ON rule_check_items(ruleId)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS rule_check_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        itemId INTEGER NOT NULL,
                        ruleId INTEGER NOT NULL,
                        date TEXT NOT NULL,
                        isChecked INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(itemId) REFERENCES rule_check_items(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_rule_check_logs_itemId_date ON rule_check_logs(itemId, date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_rule_check_logs_ruleId_date ON rule_check_logs(ruleId, date)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN dailyCommittedTargetMinutes INTEGER NOT NULL DEFAULT 600")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN dailySleepTargetMinutes INTEGER NOT NULL DEFAULT 480")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN idleCheckInIntervalMinutes INTEGER NOT NULL DEFAULT 60")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN unansweredIdlePingCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN upcomingRoutineAlertEnabled INTEGER NOT NULL DEFAULT 1")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS routine_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        mode TEXT NOT NULL,
                        colorHex INTEGER NOT NULL,
                        targetMinutes INTEGER NOT NULL,
                        preferredStartMinute INTEGER,
                        activeDaysMask INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        isPaused INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS routine_daily_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        routineItemId INTEGER NOT NULL,
                        date TEXT NOT NULL,
                        targetMinutesSnapshot INTEGER NOT NULL,
                        actualSeconds INTEGER NOT NULL,
                        bonusSeconds INTEGER NOT NULL,
                        carryOverCompletedSeconds INTEGER NOT NULL,
                        isQuickTickDone INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        missedReason TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(routineItemId) REFERENCES routine_items(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_routine_daily_logs_routineItemId_date ON routine_daily_logs(routineItemId, date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_routine_daily_logs_date ON routine_daily_logs(date)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS active_routine_timer (
                        id INTEGER NOT NULL PRIMARY KEY,
                        routineItemId INTEGER NOT NULL,
                        routineTitle TEXT NOT NULL,
                        targetDate TEXT NOT NULL,
                        targetSeconds INTEGER NOT NULL,
                        isCarryOverMode INTEGER NOT NULL,
                        startedAtEpochMillis INTEGER NOT NULL,
                        accumulatedSeconds INTEGER NOT NULL,
                        isPaused INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS idle_checkin_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        date TEXT NOT NULL,
                        timestampMillis INTEGER NOT NULL,
                        durationMinutes INTEGER NOT NULL,
                        activityTag TEXT NOT NULL,
                        note TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_idle_checkin_logs_date ON idle_checkin_logs(date)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun checkpointOnly() {
            synchronized(this) {
                INSTANCE?.let { db ->
                    runCatching {
                        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
                    }
                }
            }
        }

        fun checkpointAndClose() {
            synchronized(this) {
                INSTANCE?.let { db ->
                    runCatching {
                        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
                    }
                    db.close()
                }
                INSTANCE = null
            }
        }
    }
}
