package com.oman.prayertimes.utils

import java.util.Locale

object TimeFormatHelper {
    fun to12HourArabic(time24: String): String {
        val clean = time24.trim()
        if (!clean.contains(":")) return clean
        val parts = clean.split(":")
        val hour24 = parts[0].toIntOrNull() ?: return clean
        val minute = parts[1].take(2).toIntOrNull() ?: return clean

        val period = if (hour24 < 12) "صباحاً" else "مساءً"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%02d:%02d %s", hour12, minute, period)
    }
}
