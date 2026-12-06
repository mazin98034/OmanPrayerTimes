package com.oman.prayertimes.data.oman

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class OmanOccasion(
    val titleAr: String,
    val month: Int,
    val day: Int,
    val descriptionAr: String
)

data class UpcomingOmanOccasion(
    val occasion: OmanOccasion,
    val gregorianDate: LocalDate,
    val daysRemaining: Long
)

object OmanOccasionsRepository {
    val occasions: List<OmanOccasion> = listOf(
        OmanOccasion("يوم البيئة العماني", 1, 8, "الاحتفاء بالبيئة العمانية وتعزيز الوعي البيئي والاستدامة"),
        OmanOccasion("يوم تولي مقاليد الحكم", 1, 11, "ذكرى تولي حضرة صاحب الجلالة السلطان هيثم بن طارق المعظم مقاليد الحكم"),
        OmanOccasion("اليوم العماني للمرأة", 10, 17, "تقدير وإبراز إسهامات المرأة العمانية في مسيرة التنمية"),
        OmanOccasion("يوم الشباب العماني", 10, 26, "الاحتفاء بطاقات الشباب العماني ودورهم في بناء المستقبل"),
        OmanOccasion("يوم الشجرة", 10, 31, "تعزيز التشجير والغطاء النباتي والحفاظ على البيئة"),
        OmanOccasion("اليوم الوطني العماني", 11, 20, "الاحتفال باليوم الوطني لسلطنة عمان"),
        OmanOccasion("يوم القوات المسلحة العمانية", 12, 11, "الاحتفاء بقوات السلطان المسلحة ودورها الوطني")
    )

    fun getNextOccasion(fromDate: LocalDate = LocalDate.now()): UpcomingOmanOccasion? {
        val candidates = listOf(fromDate.year, fromDate.year + 1).flatMap { year ->
            occasions.mapNotNull { occasion ->
                runCatching {
                    val targetDate = LocalDate.of(year, occasion.month, occasion.day)
                    val diffDays = ChronoUnit.DAYS.between(fromDate, targetDate)
                    if (diffDays >= 0) {
                        UpcomingOmanOccasion(
                            occasion = occasion,
                            gregorianDate = targetDate,
                            daysRemaining = diffDays
                        )
                    } else null
                }.getOrNull()
            }
        }

        return candidates.minByOrNull { it.daysRemaining }
    }
}
