package com.oman.prayertimes.data.hijri

import java.time.LocalDate
import java.time.chrono.HijrahChronology
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit

data class HijriOccasion(
    val titleAr: String,
    val month: Int,
    val day: Int,
    val descriptionAr: String
)

data class UpcomingHijriOccasion(
    val occasion: HijriOccasion,
    val hijriYear: Int,
    val gregorianDate: LocalDate,
    val daysRemaining: Long
)

object HijriOccasionsRepository {
    val occasions: List<HijriOccasion> = listOf(
        HijriOccasion("رأس السنة الهجرية", 1, 1, "بداية العام الهجري الجديد"),
        HijriOccasion("يوم عاشوراء", 1, 10, "عاشر شهر محرم الحرام"),
        HijriOccasion("المولد النبوي الشريف", 3, 12, "ذكرى مولد النبي محمد ﷺ"),
        HijriOccasion("الإسراء والمعراج", 7, 27, "ذكرى الإسراء والمعراج في السابع والعشرين من رجب"),
        HijriOccasion("بداية شهر رمضان المبارك", 9, 1, "أول أيام شهر الصيام والقرآن"),
        HijriOccasion("ليلة القدر (الموافق ٢٧ رمضان)", 9, 27, "من الليالي الوترية المباركة في العشر الأواخر"),
        HijriOccasion("عيد الفطر المبارك", 10, 1, "أول أيام عيد الفطر السعيد"),
        HijriOccasion("يوم عرفة", 12, 9, "تاسع أيام ذي الحجة"),
        HijriOccasion("عيد الأضحى المبارك", 12, 10, "عاشر أيام ذي الحجة")
    )

    fun formatCurrentHijriDate(date: LocalDate = LocalDate.now()): String {
        val hijrah = HijrahChronology.INSTANCE.date(date)
        val day = hijrah.get(ChronoField.DAY_OF_MONTH)
        val month = hijrah.get(ChronoField.MONTH_OF_YEAR)
        val year = hijrah.get(ChronoField.YEAR)
        return "$day ${hijriMonthNameAr(month)} $year هـ"
    }

    fun hijriMonthNameAr(month: Int): String = when (month) {
        1 -> "محرم"
        2 -> "صفر"
        3 -> "ربيع الأول"
        4 -> "ربيع الآخر"
        5 -> "جمادى الأولى"
        6 -> "جمادى الآخرة"
        7 -> "رجب"
        8 -> "شعبان"
        9 -> "رمضان"
        10 -> "شوال"
        11 -> "ذو القعدة"
        12 -> "ذو الحجة"
        else -> ""
    }

    fun getOccasionsOnDate(date: LocalDate): List<HijriOccasion> {
        val hijrah = HijrahChronology.INSTANCE.date(date)
        val hMonth = hijrah.get(ChronoField.MONTH_OF_YEAR)
        val hDay = hijrah.get(ChronoField.DAY_OF_MONTH)
        return occasions.filter { it.month == hMonth && it.day == hDay }
    }

    fun getNextOccasion(fromDate: LocalDate = LocalDate.now()): UpcomingHijriOccasion? {
        val currentHijri = HijrahChronology.INSTANCE.date(fromDate)
        val currentYear = currentHijri.get(ChronoField.YEAR)

        val candidates = listOf(currentYear, currentYear + 1).flatMap { year ->
            occasions.mapNotNull { occasion ->
                runCatching {
                    val targetHijri: HijrahDate = HijrahChronology.INSTANCE.date(year, occasion.month, occasion.day)
                    val targetGregorian = LocalDate.from(targetHijri)
                    val diffDays = ChronoUnit.DAYS.between(fromDate, targetGregorian)
                    if (diffDays >= 0) {
                        UpcomingHijriOccasion(
                            occasion = occasion,
                            hijriYear = year,
                            gregorianDate = targetGregorian,
                            daysRemaining = diffDays
                        )
                    } else null
                }.getOrNull()
            }
        }

        return candidates.minByOrNull { it.daysRemaining }
    }
}
