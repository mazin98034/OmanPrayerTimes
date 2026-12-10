package com.oman.prayertimes.data.remote

import com.oman.prayertimes.data.hijri.HijriOccasionsRepository
import com.oman.prayertimes.data.model.DailyPrayerTimes
import com.oman.prayertimes.data.model.OmanWilayat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.*

class MaraPrayerScraper {

    private val baseUrl = "https://www.mara.gov.om/arabic/calendar_page1.asp"

    suspend fun fetchPrayerTimes(wilayat: OmanWilayat): Result<DailyPrayerTimes> =
        withContext(Dispatchers.IO) {
            val cal = Calendar.getInstance()
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val todayGregorian = SimpleDateFormat("dd MMMM yyyy", Locale("ar")).format(Date())
            val userAgent = "Mozilla/5.0 (Android; Mobile; rv:120.0) Gecko/120.0 Firefox/120.0"

            try {
                // 1. جلب الصفحة أولاً لاستخراج قيمة CityID المطابقة للولاية
                val initialDoc = retryOnce {
                    Jsoup.connect(baseUrl)
                        .userAgent(userAgent)
                        .timeout(12000)
                        .get()
                }

                val cityIdValue = resolveCityId(initialDoc, wilayat.nameAr)

                // 2. إرسال طلب POST بالحقول الفعلية في الصفحة
                val postData = mutableMapOf(
                    "year" to year.toString(),
                    "month" to month.toString(),
                    "day" to day.toString(),
                    "B1" to "عرض"
                )
                if (cityIdValue != null) {
                    postData["CityID"] = cityIdValue
                }

                val doc = retryOnce {
                    Jsoup.connect(baseUrl)
                        .userAgent(userAgent)
                        .data(postData)
                        .timeout(12000)
                        .post()
                }

                val rows = doc.select("table tr")
                var parsedTimes: List<String>? = null
                var hijriFromPage: String? = null

                val bodyText = doc.text()
                // الأشهر قد تكون كلمتين (جمادى الآخرة، ربيع الأول، ذو الحجة...)
                val hijriMatch = Regex(
                    """(\d{1,2})\s+((?:[\u0600-\u06FF]+\s+){1,2}?)(\d{4})\s*(?:هجرى|هجري|هجرية|هـ)"""
                ).find(bodyText)
                if (hijriMatch != null) {
                    val d = hijriMatch.groupValues[1].toIntOrNull()
                    val mName = hijriMatch.groupValues[2].trim()
                    val y = hijriMatch.groupValues[3]
                    val mNum = HijriOccasionsRepository.monthNumberFromArabic(mName)
                    if (d != null && mNum != null) {
                        HijriOccasionsRepository.calibrateFromSite(d, mNum)
                        hijriFromPage = "$d ${HijriOccasionsRepository.hijriMonthNameAr(mNum)} $y هـ"
                    }
                }

                for (row in rows) {
                    val cells = row.select("td, th").map { it.text().trim() }
                    val timeCells = cells.filter { it.matches(Regex("""\d{1,2}:\d{2}""")) }
                    if (timeCells.size >= 6) {
                        parsedTimes = timeCells.take(6)
                        break
                    }
                }

                val scraped = parsedTimes?.takeIf { it.size == 6 }?.let { normalizeSequence(it) }
                if (scraped != null && isValidDay(scraped)) {
                    val fajr24 = fmtMinutes(scraped[0])
                    val sunrise24 = fmtMinutes(scraped[1])
                    val dhuhr24 = fmtMinutes(scraped[2])
                    val asr24 = fmtMinutes(scraped[3])
                    val maghrib24 = fmtMinutes(scraped[4])
                    val isha24 = fmtMinutes(scraped[5])

                    Result.success(
                        DailyPrayerTimes(
                            wilayatId = wilayat.id,
                            dateGregorian = todayGregorian,
                            dateHijri = hijriFromPage ?: getHijriDateFormatted(),
                            fajr = fajr24,
                            sunrise = sunrise24,
                            dhuhr = dhuhr24,
                            asr = asr24,
                            maghrib = maghrib24,
                            isha = isha24,
                            sourceStatus = "مباشر من وزارة الأوقاف (${wilayat.nameAr})"
                        )
                    )
                } else {
                    Result.success(
                        calculateOmanAstronomicalTimes(
                            wilayat,
                            todayGregorian,
                            "حساب يومي معاير (تعذر التحقق من مواقيت الموقع)"
                        )
                    )
                }
            } catch (e: Exception) {
                Result.success(
                    calculateOmanAstronomicalTimes(
                        wilayat,
                        todayGregorian,
                        "حساب يومي معاير (${e.javaClass.simpleName})"
                    )
                )
            }
        }

    private fun <T> retryOnce(block: () -> T): T =
        try { block() } catch (e: Exception) { Thread.sleep(1500); block() }

    // يحوّل الأوقات الستة إلى دقائق مع ضمان أن كل وقت يأتي بعد الذي قبله (يعالج نظام 12/24 ساعة)
    private fun normalizeSequence(raw: List<String>): List<Int>? {
        val out = ArrayList<Int>()
        for ((i, s) in raw.withIndex()) {
            val p = s.trim().split(":")
            if (p.size != 2) return null
            val h = p[0].toIntOrNull() ?: return null
            val m = p[1].toIntOrNull() ?: return null
            var t = (if (i == 0 && h == 12) 0 else h) * 60 + m
            if (i > 0 && t <= out[i - 1]) t += 720
            out.add(t)
        }
        return out
    }

    // فحص منطقي: الترتيب صحيح والفواصل بين الصلوات معقولة، وإلا لا نعتمد البيانات
    private fun isValidDay(t: List<Int>): Boolean {
        if (t.size != 6) return false
        for (i in 1 until 6) if (t[i] <= t[i - 1]) return false
        return t[0] in 150..420 && t[2] in 660..840 &&
            (t[3] - t[2]) in 120..300 && (t[4] - t[3]) in 60..240 && (t[5] - t[4]) in 40..150
    }

    private fun fmtMinutes(t: Int): String = String.format(Locale.US, "%02d:%02d", t / 60, t % 60)

    private fun resolveCityId(doc: org.jsoup.nodes.Document, wilayatName: String): String? {
        val cleanTarget = normalizeArabic(wilayatName)
        val options = doc.select("select[name=CityID] option")
        for (opt in options) {
            val label = normalizeArabic(opt.text())
            if (label.contains(cleanTarget) || cleanTarget.contains(label)) {
                val valAttr = opt.attr("value").trim()
                if (valAttr.isNotEmpty()) return valAttr
            }
        }
        return null
    }

    private fun normalizeArabic(text: String): String {
        return text
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ى", "ي")
            .replace("ة", "ه")
            .replace("ال", "")
            .trim()
    }

    private fun normalizeTo24h(rawTime: String, isAfternoon: Boolean): String {
        val parts = rawTime.trim().split(":")
        if (parts.size != 2) return rawTime
        var hour = parts[0].toIntOrNull() ?: return rawTime
        val minute = parts[1].toIntOrNull() ?: return rawTime

        if (isAfternoon && hour in 1..11) {
            hour += 12
        } else if (!isAfternoon && hour == 12) {
            hour = 0
        }
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    private fun calculateOmanAstronomicalTimes(
        wilayat: OmanWilayat,
        dateGregorian: String,
        status: String
    ): DailyPrayerTimes {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val timeZone = 4.0

        val jd = julianDate(year, month, day) - wilayat.lon / (15.0 * 24.0)
        val d = jd - 2451545.0

        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(Math.toRadians(g)) + 0.020 * sin(Math.toRadians(2 * g)))
        val e = 23.439 - 0.00000036 * d

        val ra = Math.toDegrees(atan2(cos(Math.toRadians(e)) * sin(Math.toRadians(l)), cos(Math.toRadians(l)))) / 15.0
        val decl = Math.toDegrees(asin(sin(Math.toRadians(e)) * sin(Math.toRadians(l))))
        val eqt = q / 15.0 - fixHour(ra)

        val transit = 12.0 + timeZone - (wilayat.lon / 15.0) - eqt

        val fajrHours = transit - hourAngle(wilayat.lat, decl, -18.0)
        val sunriseHours = transit - hourAngle(wilayat.lat, decl, -0.833)
        val dhuhrHours = transit + (1.0 / 60.0)
        val asrHours = transit + asrHourAngle(wilayat.lat, decl, 1.0)
        val maghribHours = transit + hourAngle(wilayat.lat, decl, -0.833) + (2.0 / 60.0)
        val ishaHours = transit + hourAngle(wilayat.lat, decl, -18.0)

        return DailyPrayerTimes(
            wilayatId = wilayat.id,
            dateGregorian = dateGregorian,
            dateHijri = getHijriDateFormatted(),
            fajr = formatHours(fajrHours),
            sunrise = formatHours(sunriseHours),
            dhuhr = formatHours(dhuhrHours),
            asr = formatHours(asrHours),
            maghrib = formatHours(maghribHours),
            isha = formatHours(ishaHours),
            sourceStatus = status
        )
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun hourAngle(lat: Double, decl: Double, angle: Double): Double {
        val latRad = Math.toRadians(lat)
        val declRad = Math.toRadians(decl)
        val angleRad = Math.toRadians(angle)
        val cosH = (sin(angleRad) - sin(latRad) * sin(declRad)) / (cos(latRad) * cos(declRad))
        return Math.toDegrees(acos(cosH.coerceIn(-1.0, 1.0))) / 15.0
    }

    private fun asrHourAngle(lat: Double, decl: Double, shadowFactor: Double): Double {
        val diffRad = Math.toRadians(abs(lat - decl))
        val angle = Math.toDegrees(atan(1.0 / (shadowFactor + tan(diffRad))))
        return hourAngle(lat, decl, angle)
    }

    private fun fixAngle(a: Double): Double = a - 360.0 * floor(a / 360.0)
    private fun fixHour(a: Double): Double = a - 24.0 * floor(a / 24.0)

    private fun formatHours(hours: Double): String {
        val h = fixHour(hours + 0.5 / 60.0)
        val hrs = floor(h).toInt()
        val mins = floor((h - hrs) * 60.0).toInt()
        return String.format(Locale.US, "%02d:%02d", hrs, mins)
    }

    // عند تعذر قراءة تاريخ الوزارة نستخدم أم القرى مع آخر تصحيح معاير من الموقع
    private fun getHijriDateFormatted(): String = try {
        HijriOccasionsRepository.formatCurrentHijriDate()
    } catch (e: Exception) {
        "التقويم الهجري"
    }
}
