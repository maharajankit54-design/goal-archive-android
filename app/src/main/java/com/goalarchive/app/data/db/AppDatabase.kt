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
        AuditLogEntity::class
    ],
    version = 2,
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

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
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
