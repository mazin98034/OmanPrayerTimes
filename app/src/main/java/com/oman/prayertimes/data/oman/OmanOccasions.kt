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
        OmanOccasion("يوم تولي مقاليد الحكم", 1, 11, "ذكرى تولي حضرة صاحب الجلالة السلطان هيثم بن طارق المعظم مقاليد الحكم"),
        OmanOccasion("يوم المعلم", 2, 24, "الاحتفاء بالمعلم ودوره التربوي والتعليمي في سلطنة عمان"),
        OmanOccasion("اليوم العماني للمرأة", 10, 17, "تقدير وإبراز إسهامات المرأة العمانية في مسيرة التنمية"),
        OmanOccasion("اليوم الوطني العماني", 11, 20, "الاحتفال باليوم الوطني لسلطنة عمان"),
        OmanOccasion("يوم القوات المسلحة العمانية", 12, 11, "الاحتفاء بقوات السلطان المسلحة ودورها الوطني")
    )

    fun getOccasionsOnDate(date: LocalDate): List<OmanOccasion> {
        return occasions.filter { it.month == date.monthValue && it.day == date.dayOfMonth }
    }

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
