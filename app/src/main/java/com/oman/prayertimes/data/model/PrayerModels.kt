package com.oman.prayertimes.data.model

data class OmanWilayat(
    val id: String,
    val nameAr: String,
    val governorateAr: String,
    val lat: Double,
    val lon: Double,
    val offsetMinutes: Int
)

data class DailyPrayerTimes(
    val wilayatId: String,
    val dateGregorian: String,
    val dateHijri: String,
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghrib: String,
    val isha: String,
    val lastUpdated: Long = System.currentTimeMillis(),
    val sourceStatus: String = "غير معروف"
)

object OmanWilayatsRepository {
    val wilayats = listOf(
        OmanWilayat("muscat", "مسقط", "محافظة مسقط", 23.5880, 58.3829, 0),
        OmanWilayat("buraimi", "البريمي", "محافظة البريمي", 24.2509, 55.7931, 10),
        OmanWilayat("sohar", "صحار", "شمال الباطنة", 24.3461, 56.7075, 7),
        OmanWilayat("nizwa", "نزوى", "الداخلية", 22.9333, 57.5333, 4),
        OmanWilayat("salalah", "صلالة", "محافظة ظفار", 17.0151, 54.0924, 21),
        OmanWilayat("marmul", "مرمول", "محافظة ظفار", 18.1469, 55.2514, 15),
        OmanWilayat("sur", "صور", "جنوب الشرقية", 22.5667, 59.5289, -5),
        OmanWilayat("ibri", "عبري", "الظاهرة", 23.2257, 56.5157, 8),
        OmanWilayat("khasab", "خصب", "مسندم", 26.1799, 56.2477, 8)
    )
}
