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
        // محافظة مسقط (6 ولايات)
        OmanWilayat("muscat", "مسقط", "محافظة مسقط", 23.5880, 58.3829, 0),
        OmanWilayat("muttrah", "مطرح", "محافظة مسقط", 23.6167, 58.5667, -1),
        OmanWilayat("bausher", "بوشر", "محافظة مسقط", 23.5469, 58.4347, 0),
        OmanWilayat("seeb", "السيب", "محافظة مسقط", 23.6703, 58.1891, 1),
        OmanWilayat("amrat", "العامرات", "محافظة مسقط", 23.4700, 58.4900, 0),
        OmanWilayat("qurayat", "قريات", "محافظة مسقط", 23.2597, 58.8897, -2),

        // محافظة ظفار (10 ولايات)
        OmanWilayat("salalah", "صلالة", "محافظة ظفار", 17.0151, 54.0924, 21),
        OmanWilayat("taqah", "طاقة", "محافظة ظفار", 17.0342, 54.4036, 19),
        OmanWilayat("mirbat", "مرباط", "محافظة ظفار", 16.9881, 54.6961, 18),
        OmanWilayat("rakhyut", "رخيوت", "محافظة ظفار", 16.7436, 53.4306, 24),
        OmanWilayat("thumrait", "ثمريت", "محافظة ظفار", 17.6667, 53.6667, 22),
        OmanWilayat("dhalkut", "ضلكوت", "محافظة ظفار", 16.7056, 53.2500, 25),
        OmanWilayat("al_mazyunah", "المزيونة", "محافظة ظفار", 17.8333, 52.7167, 26),
        OmanWilayat("muqshin", "مقشن", "محافظة ظفار", 19.4833, 54.8333, 16),
        OmanWilayat("shaleem_and_hallaniyat", "شليم وجزر الحلانييات", "محافظة ظفار", 17.9833, 55.6000, 14),
        OmanWilayat("sadah", "سدح", "محافظة ظفار", 17.0542, 55.0644, 16),

        // محافظة مسندم (4 ولايات)
        OmanWilayat("khasab", "خصب", "محافظة مسندم", 26.1799, 56.2477, 8),
        OmanWilayat("dibba", "دبا", "محافظة مسندم", 25.6197, 56.2519, 8),
        OmanWilayat("bukha", "بخا", "محافظة مسندم", 26.1500, 56.1500, 9),
        OmanWilayat("madha", "مدحاء", "محافظة مسندم", 25.2833, 56.3333, 8),

        // محافظة البريمي (3 ولايات)
        OmanWilayat("buraimi", "البريمي", "محافظة البريمي", 24.2509, 55.7931, 10),
        OmanWilayat("mahdah", "محضة", "محافظة البريمي", 24.4167, 55.9833, 9),
        OmanWilayat("al_sunaynah", "السنينة", "محافظة البريمي", 23.6333, 55.4333, 12),

        // محافظة الداخلية (9 ولايات)
        OmanWilayat("nizwa", "نزوى", "محافظة الداخلية", 22.9333, 57.5333, 4),
        OmanWilayat("bahla", "بهلاء", "محافظة الداخلية", 22.9633, 57.3047, 5),
        OmanWilayat("manah", "منح", "محافظة الداخلية", 22.8017, 57.6056, 4),
        OmanWilayat("al_hamra", "الحمراء", "محافظة الداخلية", 23.0833, 57.2667, 5),
        OmanWilayat("adam", "أدم", "محافظة الداخلية", 22.3767, 57.5272, 4),
        OmanWilayat("izki", "إزكي", "محافظة الداخلية", 22.9333, 57.7667, 3),
        OmanWilayat("samail", "سمائل", "محافظة الداخلية", 23.3119, 58.0086, 2),
        OmanWilayat("bidbid", "بدبد", "محافظة الداخلية", 23.4078, 58.1242, 2),
        OmanWilayat("al_jabal_al_akhdar", "الجبل الأخضر", "محافظة الداخلية", 23.0667, 57.6667, 4),

        // محافظة شمال الباطنة (6 ولايات)
        OmanWilayat("sohar", "صحار", "محافظة شمال الباطنة", 24.3461, 56.7075, 7),
        OmanWilayat("shinas", "شناص", "محافظة شمال الباطنة", 24.7444, 56.4658, 8),
        OmanWilayat("liwa", "لوى", "محافظة شمال الباطنة", 24.5389, 56.5653, 7),
        OmanWilayat("saham", "صحم", "محافظة شمال الباطنة", 24.1722, 56.8889, 6),
        OmanWilayat("al_khaburah", "الخابورة", "محافظة شمال الباطنة", 23.9722, 57.0944, 5),
        OmanWilayat("suwayq", "السويق", "محافظة شمال الباطنة", 23.8497, 57.4425, 4),

        // محافظة جنوب الباطنة (6 ولايات)
        OmanWilayat("rustaq", "الرستاق", "محافظة جنوب الباطنة", 23.3908, 57.4244, 4),
        OmanWilayat("awabi", "العوابي", "محافظة جنوب الباطنة", 23.3000, 57.5333, 4),
        OmanWilayat("nakhal", "نخل", "محافظة جنوب الباطنة", 23.3917, 57.8250, 3),
        OmanWilayat("wadi_al_maawil", "وادي المعاول", "محافظة جنوب الباطنة", 23.4400, 57.8400, 3),
        OmanWilayat("barka", "بركاء", "محافظة جنوب الباطنة", 23.6787, 57.8861, 2),
        OmanWilayat("al_musannah", "المصنعة", "محافظة جنوب الباطنة", 23.7700, 57.5600, 4),

        // محافظة جنوب الشرقية (5 ولايات)
        OmanWilayat("sur", "صور", "محافظة جنوب الشرقية", 22.5667, 59.5289, -5),
        OmanWilayat("al_kamil_wa_al_wafi", "الكامل والوافي", "محافظة جنوب الشرقية", 22.2167, 59.6167, -5),
        OmanWilayat("jalan_bani_bu_ali", "جعلان بني بو علي", "محافظة جنوب الشرقية", 22.0167, 59.3333, -4),
        OmanWilayat("jalan_bani_bu_hassan", "جعلان بني بو حسن", "محافظة جنوب الشرقية", 22.0944, 59.2778, -4),
        OmanWilayat("masirah", "مصيرة", "محافظة جنوب الشرقية", 20.6758, 58.8869, -2),

        // محافظة شمال الشرقية (7 ولايات)
        OmanWilayat("ibra", "إبراء", "محافظة شمال الشرقية", 22.6906, 58.5333, -1),
        OmanWilayat("al_mudaybi", "المضيبي", "محافظة شمال الشرقية", 22.5833, 58.1333, 1),
        OmanWilayat("bidiyah", "بدية", "محافظة شمال الشرقية", 22.4514, 58.8039, -2),
        OmanWilayat("dima_wa_attayyin", "دماء والطائيين", "محافظة شمال الشرقية", 22.9167, 58.8167, -2),
        OmanWilayat("al_qabil", "القابل", "محافظة شمال الشرقية", 22.5667, 58.7000, -1),
        OmanWilayat("wadi_bani_khalid", "وادي بني خالد", "محافظة شمال الشرقية", 22.6333, 59.0833, -3),
        OmanWilayat("sinaw", "سناو", "محافظة شمال الشرقية", 22.5000, 58.0333, 1),

        // محافظة الظاهرة (3 ولايات)
        OmanWilayat("ibri", "عبري", "محافظة الظاهرة", 23.2257, 56.5157, 8),
        OmanWilayat("yanqul", "ينقل", "محافظة الظاهرة", 23.5889, 56.5333, 8),
        OmanWilayat("dhank", "ضنك", "محافظة الظاهرة", 23.5417, 56.2500, 9),

        // محافظة الوسطى (4 ولايات)
        OmanWilayat("haima", "هيماء", "محافظة الوسطى", 19.9636, 56.2756, 9),
        OmanWilayat("mahout", "محوت", "محافظة الوسطى", 20.5667, 58.6000, -1),
        OmanWilayat("duqm", "الدقم", "محافظة الوسطى", 19.6667, 57.7000, 3),
        OmanWilayat("al_jazer", "الجازر", "محافظة الوسطى", 18.5000, 56.5000, 8)
    )
}
