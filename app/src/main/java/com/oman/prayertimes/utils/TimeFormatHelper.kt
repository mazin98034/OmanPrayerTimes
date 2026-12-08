package com.oman.prayertimes.utils

import java.util.Locale

object TimeFormatHelper {

    fun to12HourArabic(time24: String): String {
        return formatPrayerTime(rawTime = time24, prayerName = "")
    }

    fun to12HourArabic(time24: String, prayerName: String): String {
        return formatPrayerTime(rawTime = time24, prayerName = prayerName)
    }

    fun formatPrayerTime(rawTime: String, prayerName: String = ""): String {
        val clean = rawTime.trim()
        if (!clean.contains(":")) return clean

        val parts = clean.split(":")
        val rawHour = parts[0].filter { it.isDigit() }.toIntOrNull() ?: return clean
        val minute = parts[1].takeWhile { it.isDigit() }.toIntOrNull() ?: return clean

        val lowerClean = clean.lowercase(Locale.ROOT)
        val hasPmMarker = lowerClean.contains("pm") || clean.contains("م")
        val hasAmMarker = lowerClean.contains("am") || clean.contains("ص")

        val normalizedPrayer = prayerName.trim()
        val isFajr = normalizedPrayer == "الفجر" || lowerClean.contains("fajr")
        val isDhuhr = normalizedPrayer == "الظهر" || lowerClean.contains("dhuhr")
        val isAfternoonOrNight = normalizedPrayer in listOf("الظهر", "العصر", "المغرب", "العشاء") ||
            lowerClean.contains("asr") || lowerClean.contains("maghrib") || lowerClean.contains("isha")

        var hour24 = when {
            isFajr -> if (rawHour == 12 && hasAmMarker) 0 else rawHour.coerceIn(0, 11)
            isDhuhr -> when {
                rawHour == 0 -> 12
                rawHour == 12 -> 12
                rawHour in 1..10 -> rawHour + 12
                else -> rawHour
            }
            hasPmMarker && rawHour in 1..11 -> rawHour + 12
            hasPmMarker && rawHour == 12 -> 12
            hasAmMarker && rawHour == 12 -> 0
            isAfternoonOrNight && rawHour in 1..11 -> rawHour + 12
            else -> rawHour
        }

        hour24 = hour24.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)

        val period = if (hour24 < 12) "ص" else "م"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }

        return String.format(Locale.US, "%02d:%02d %s", hour12, safeMinute, period)
    }
}
