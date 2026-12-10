package com.oman.prayertimes.data.hijri

import android.content.Context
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

    private const val PREFS_NAME = "hijri_prefs"
    private const val KEY_DAY_OFFSET = "hijri_day_offset"

    @Volatile
    private var appContext: Context? = null

    // فرق الأيام بين تقويم أم القرى (المدمج في أندرويد) وإعلان وزارة الأوقاف.
    // يُضبط تلقائيًا من صفحة الوزارة كلما نجح الجلب، ويُحفظ في الجهاز.
    @Volatile
    private var offset: Int = 0

    /** استدعِها عند بدء التطبيق وعند بدء المزامنة الخلفية. */
    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        offset = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_DAY_OFFSET, 0).coerceIn(-2, 2)
    }

    fun getDayOffset(): Int = offset

    fun setDayOffset(value: Int) {
        offset = value.coerceIn(-2, 2)
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putInt(KEY_DAY_OFFSET, offset)?.apply()
    }

    /** تحويل التاريخ الميلادي إلى هجري مع تطبيق تصحيح الوزارة. */
    fun toHijri(date: LocalDate): HijrahDate =
        HijrahChronology.INSTANCE.date(date.plusDays(offset.toLong()))

    /**
     * يعاير الفرق من تاريخ الوزارة المقروء من موقعها (يوم + رقم شهر) لليوم الحالي.
     * يُهمَل إن لم يطابق أيًّا من الفروق المعقولة (-2..+2) حمايةً من قراءة خاطئة.
     */
    fun calibrateFromSite(day: Int, month: Int, today: LocalDate = LocalDate.now()) {
        for (c in intArrayOf(0, -1, 1, -2, 2)) {
            val h = HijrahChronology.INSTANCE.date(today.plusDays(c.toLong()))
            if (h.get(ChronoField.DAY_OF_MONTH) == day && h.get(ChronoField.MONTH_OF_YEAR) == month) {
                setDayOffset(c)
                return
            }
        }
        // يوم 30 عند الوزارة غير موجود في أم القرى إذا كان الشهر عندها 29 يومًا،
        // فنطابق بدلًا منه أول يوم من الشهر التالي (غدًا بحساب الوزارة).
        if (day == 30) {
            val nextMonth = if (month == 12) 1 else month + 1
            for (c in intArrayOf(-1, 0, -2, 1, 2)) {
                val h = HijrahChronology.INSTANCE.date(today.plusDays(c.toLong() + 1))
                if (h.get(ChronoField.DAY_OF_MONTH) == 1 && h.get(ChronoField.MONTH_OF_YEAR) == nextMonth) {
                    setDayOffset(c)
                    return
                }
            }
        }
    }

    /** يحوّل اسم الشهر الهجري العربي (بأي صياغة شائعة) إلى رقمه، أو null. */
    fun monthNumberFromArabic(raw: String): Int? {
        val n = raw
            .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
            .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
            .replace("ى", "ي").replace("ة", "ه")
            .replace(Regex("\\s+"), " ").trim()
        return when {
            n.startsWith("محرم") -> 1
            n.startsWith("صفر") -> 2
            n.startsWith("ربيع") && (n.contains("الاول") || n.endsWith("اول")) -> 3
            n.startsWith("ربيع") -> 4
            n.startsWith("جمادي") && (n.contains("الاولي") || n.contains("الاول")) -> 5
            n.startsWith("جمادي") -> 6
            n.startsWith("رجب") -> 7
            n.startsWith("شعبان") -> 8
            n.startsWith("رمضان") -> 9
            n.startsWith("شوال") -> 10
            n.startsWith("ذو القعد") -> 11
            n.startsWith("ذو الحج") -> 12
            else -> null
        }
    }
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
        val hijrah = toHijri(date)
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
        val hijrah = toHijri(date)
        val hMonth = hijrah.get(ChronoField.MONTH_OF_YEAR)
        val hDay = hijrah.get(ChronoField.DAY_OF_MONTH)
        return occasions.filter { it.month == hMonth && it.day == hDay }
    }

    fun getNextOccasion(fromDate: LocalDate = LocalDate.now()): UpcomingHijriOccasion? {
        val currentHijri = toHijri(fromDate)
        val currentYear = currentHijri.get(ChronoField.YEAR)

        val candidates = listOf(currentYear, currentYear + 1).flatMap { year ->
            occasions.mapNotNull { occasion ->
                runCatching {
                    val targetHijri: HijrahDate = HijrahChronology.INSTANCE.date(year, occasion.month, occasion.day)
                    val targetGregorian = LocalDate.from(targetHijri).minusDays(offset.toLong())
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
