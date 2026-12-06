package com.oman.prayertimes.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oman.prayertimes.data.hijri.HijriOccasionsRepository
import com.oman.prayertimes.data.oman.OmanOccasionsRepository
import java.time.LocalDate

@Composable
fun HijriOccasionCard(
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now()
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = هجرية، 1 = مناسبات عُمان

    val hijriTodayText = remember(today) { HijriOccasionsRepository.formatCurrentHijriDate(today) }
    val nextHijri = remember(today) { HijriOccasionsRepository.getNextOccasion(today) }
    val nextOman = remember(today) { OmanOccasionsRepository.getNextOccasion(today) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "التاريخ الهجري ومناسبات عُمان",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "اليوم: $hijriTodayText",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = "عرض كل المناسبات"
                    )
                }
            }

            if (nextHijri != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val hijriTiming = when (nextHijri.daysRemaining) {
                    0L -> "اليوم"
                    1L -> "غداً"
                    else -> "بعد ${nextHijri.daysRemaining} يوم"
                }
                Text(
                    text = "المناسبة الهجرية القادمة: ${nextHijri.occasion.titleAr} ($hijriTiming — ${nextHijri.gregorianDate})",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }

            if (nextOman != null) {
                Spacer(modifier = Modifier.height(4.dp))
                val omanTiming = when (nextOman.daysRemaining) {
                    0L -> "اليوم"
                    1L -> "غداً"
                    else -> "بعد ${nextOman.daysRemaining} يوم"
                }
                Text(
                    text = "مناسبة عُمان القادمة: ${nextOman.occasion.titleAr} ($omanTiming — ${nextOman.gregorianDate})",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("السنة الهجرية") }
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("مناسبات عُمان") }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (selectedTab == 0) {
                    HijriOccasionsRepository.occasions.forEach { item ->
                        val monthName = HijriOccasionsRepository.hijriMonthNameAr(item.month)
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "${item.titleAr} — ${item.day} $monthName",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = item.descriptionAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    OmanOccasionsRepository.occasions.forEach { item ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "${item.titleAr} — ${item.day}/${item.month}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = item.descriptionAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
