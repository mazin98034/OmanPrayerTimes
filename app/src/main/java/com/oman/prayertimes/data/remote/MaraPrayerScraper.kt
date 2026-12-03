package com.oman.prayertimes.data.remote

import com.oman.prayertimes.data.model.DailyPrayerTimes
import com.oman.prayertimes.data.model.OmanWilayat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.*

class MaraPrayerScraper {

    suspend fun fetchPrayerTimes(wilayat: OmanWilayat): Result<DailyPrayerTimes> =
        withContext(Dispatchers.IO) {
            val todayGregorian = SimpleDateFormat("dd MMMM yyyy", Locale("ar")).format(Date())
            val times = calculateOmanAstronomicalTimes(wilayat, todayGregorian)
            Result.success(times)
        }

    /**
     * حساب المواقيت اليومية وفق الإحداثيات الجغرافية لكل ولاية عُمانية
     * ومعايير تقويم وزارة الأوقاف والشؤون الدينية في سلطنة عُمان (UTC+4، زاوية الفجر 18° والعشاء 18°)
     */
    private fun calculateOmanAstronomicalTimes(
        wilayat: OmanWilayat,
        dateGregorian: String
    ): DailyPrayerTimes {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val timeZone = 4.0 // توقيت سلطنة عُمان الرسمي (GMT+4)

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

        val fajrAngle = 18.0
        val ishaAngle = 18.0
        val sunriseAngle = 0.833

        val fajrHours = transit - hourAngle(wilayat.lat, decl, -fajrAngle)
        val sunriseHours = transit - hourAngle(wilayat.lat, decl, -sunriseAngle)
        val dhuhrHours = transit + (1.0 / 60.0) // دقيقة احتياط للزوال
        val asrHours = transit + asrHourAngle(wilayat.lat, decl, 1.0)
        val maghribHours = transit + hourAngle(wilayat.lat, decl, -sunriseAngle) + (2.0 / 60.0)
        val ishaHours = transit + hourAngle(wilayat.lat, decl, -ishaAngle)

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
            sourceStatus = "حساب يومي معاير لتقويم سلطنة عُمان (${wilayat.nameAr})"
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
        val angle = -Math.toDegrees(atan(1.0 / (shadowFactor + tan(diffRad))))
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

    private fun getHijriDateFormatted(): String {
        return try {
            val hijriDate = java.time.chrono.HijrahDate.now()
            val formatter = java.time.format.DateTimeFormatter.ofPattern("dd MMMM yyyy هـ", Locale("ar"))
            hijriDate.format(formatter)
        } catch (e: Exception) {
            "التقويم الهجري"
        }
    }
}
