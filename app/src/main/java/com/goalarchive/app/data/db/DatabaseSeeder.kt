package com.goalarchive.app.data.db

object DatabaseSeeder {
    suspend fun seedIfEmpty(db: AppDatabase) {
        val settingsDao = db.settingsDao()
        if (settingsDao.getSettingsOnce() == null) {
            settingsDao.saveSettings(AppSettingsEntity())
        }

        val timeDao = db.timeDao()
        if (timeDao.getCategoriesOnce().isEmpty()) {
            val defaults = listOf(
                TimeCategoryEntity(name = "नींद", colorHex = 0xFF5C6BC0, sortOrder = 1, isSleepCategory = true),
                TimeCategoryEntity(name = "जागने/व्यक्तिगत समय", colorHex = 0xFF78909C, sortOrder = 2),
                TimeCategoryEntity(name = "स्वाध्याय / पढ़ाई", colorHex = 0xFF2E7D32, sortOrder = 3),
                TimeCategoryEntity(name = "ज्योतिष अध्ययन", colorHex = 0xFF8E24AA, sortOrder = 4),
                TimeCategoryEntity(name = "YouTube काम", colorHex = 0xFFD32F2F, sortOrder = 5),
                TimeCategoryEntity(name = "Instagram / Reels", colorHex = 0xFFE65100, sortOrder = 6),
                TimeCategoryEntity(name = "घर का काम", colorHex = 0xFF00897B, sortOrder = 7),
                TimeCategoryEntity(name = "पूजा / पाठ / जाप", colorHex = 0xFFD4AF37, sortOrder = 8),
                TimeCategoryEntity(name = "आराम", colorHex = 0xFF0288D1, sortOrder = 9),
                TimeCategoryEntity(name = "यात्रा", colorHex = 0xFF6D4C41, sortOrder = 10),
                TimeCategoryEntity(name = "Time Pass / अनावश्यक समय", colorHex = 0xFFC62828, sortOrder = 11),
                TimeCategoryEntity(name = "अन्य", colorHex = 0xFF546E7A, sortOrder = 12)
            )
            defaults.forEach { timeDao.insertCategory(it) }
        }
    }
}
