package com.goalarchive.app.domain

import com.goalarchive.app.R
import java.time.LocalDate

object BrandIdentity {
    const val APP_NAME = "GOAL ARCHIVE"
    const val APP_SUBTITLE = "Personal Discipline & Life Management"
    const val CREATED_FOR = "Created for Personal Use"
    const val FOUNDER_NAME = "पं. अंकित शर्मा"
}

enum class DevotionalDeity(
    val key: String,
    val titleHi: String,
    val greetingHi: String,
    val drawableRes: Int
) {
    GANESHA("GANESHA", "श्री गणेश जी", "श्री गणेशाय नमः • शुभ संकल्प सिद्धि", R.drawable.deity_ganesha),
    SHIVA("SHIVA", "भगवान शिव", "ॐ नमः शिवाय • शांत चित्त व एकाग्रता", R.drawable.deity_shiva),
    HANUMAN("HANUMAN", "श्री हनुमान जी", "जय श्री हनुमान • बल, बुद्धि व निष्ठा", R.drawable.deity_hanuman),
    RAM_DARBAR("RAM_DARBAR", "श्रीराम दरबार", "जय श्री राम • मर्यादा व धर्म पथ", R.drawable.deity_ram_darbar),
    KRISHNA("KRISHNA", "श्रीकृष्ण जी", "जय श्री कृष्ण • कर्मयोग व संतुलन", R.drawable.deity_krishna);

    companion object {
        fun resolve(preferenceKey: String, date: LocalDate = LocalDate.now()): DevotionalDeity {
            if (preferenceKey == "AUTO") {
                val list = entries
                return list[(date.dayOfYear) % list.size]
            }
            return entries.firstOrNull { it.key == preferenceKey } ?: GANESHA
        }
    }
}
