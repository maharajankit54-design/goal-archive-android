package com.goalarchive.app

import android.app.Application
import com.goalarchive.app.data.db.AppDatabase
import com.goalarchive.app.data.db.DatabaseSeeder
import com.goalarchive.app.data.repository.DisciplineRepository
import com.goalarchive.app.services.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GoalArchiveApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase
        get() = AppDatabase.getInstance(this)

    val repository: DisciplineRepository by lazy { DisciplineRepository(this) }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            DatabaseSeeder.seedIfEmpty(database)
            val settings = database.settingsDao().getSettingsOnce()
            if (settings != null) {
                ReminderScheduler.scheduleAll(this@GoalArchiveApp, settings)
                com.goalarchive.app.services.IdleAccountabilityWorker.schedule(this@GoalArchiveApp, settings)
            }
        }
    }
}
