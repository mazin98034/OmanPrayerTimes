package com.oman.prayertimes.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oman.prayertimes.data.hijri.HijriOccasionsRepository
import com.oman.prayertimes.data.oman.OmanOccasionsRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.chrono.HijrahChronology
import java.time.format.TextStyle
import java.time.temporal.ChronoField
import java.util.Locale

@Composable
fun OccasionsCalendarTab(
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    var currentMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var selectedListTab by remember { mutableIntStateOf(0) } // 0 = هجرية، 1 = مناسبات عُمان

    val arabicLocale = remember { Locale("ar") }
    val monthTitle = remember(currentMonth) {
        val gMonthName = currentMonth.month.getDisplayName(TextStyle.FULL, arabicLocale)
        val firstDayHijrah = HijrahChronology.INSTANCE.date(currentMonth.atDay(1))
        val lastDayHijrah = HijrahChronology.INSTANCE.date(currentMonth.atEndOfMonth())
        val hStartMonth = HijriOccasionsRepository.hijriMonthNameAr(firstDayHijrah.get(ChronoField.MONTH_OF_YEAR))
        val hEndMonth = HijriOccasionsRepository.hijriMonthNameAr(lastDayHijrah.get(ChronoField.MONTH_OF_YEAR))
        val hYear = lastDayHijrah.get(ChronoField.YEAR)
        val hijriRange = if (hStartMonth == hEndMonth) "$hStartMonth $hYear هـ" else "$hStartMonth - $hEndMonth $hYear هـ"
        "$gMonthName ${currentMonth.year} • $hijriRange"
    }

    val daysOfWeek = remember {
        listOf(
            DayOfWeek.SUNDAY,
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY
        )
    }

    val calendarCells: List<LocalDate?> = remember(currentMonth) {
        val firstOfMonth = currentMonth.atDay(1)
        val leadingBlanks = (firstOfMonth.dayOfWeek.value % 7) // الأحد = 0
        val daysInMonth = currentMonth.lengthOfMonth()
        val cells = MutableList<LocalDate?>(leadingBlanks) { null }
        for (day in 1..daysInMonth) {
            cells.add(currentMonth.atDay(day))
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        cells
    }

    val selectedHijriText = remember(selectedDate) {
        HijriOccasionsRepository.formatCurrentHijriDate(selectedDate)
    }
    val selectedHijriOccasions = remember(selectedDate) {
        HijriOccasionsRepository.getOccasionsOnDate(selectedDate)
    }
    val selectedOmanOccasions = remember(selectedDate) {
        OmanOccasionsRepository.getOccasionsOnDate(selectedDate)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = "الشهر السابق"
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = monthTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }

                        IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "الشهر التالي"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                currentMonth = YearMonth.from(today)
                                selectedDate = today
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Today,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("اليوم", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        daysOfWeek.forEach { dow ->
                            Text(
                                text = dow.getDisplayName(TextStyle.SHORT, arabicLocale),
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val rows = calendarCells.chunked(7)
                    rows.forEach { week ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            week.forEach { date ->
                                if (date == null) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.95f)
                                    )
                                } else {
                                    val hijrahDate = HijrahChronology.INSTANCE.date(date)
                                    val hijriDay = hijrahDate.get(ChronoField.DAY_OF_MONTH)
                                    val hasOccasion = HijriOccasionsRepository.getOccasionsOnDate(date).isNotEmpty() ||
                                        OmanOccasionsRepository.getOccasionsOnDate(date).isNotEmpty()
                                    val isSelected = date == selectedDate
                                    val isToday = date == today

                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.95f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { selectedDate = date },
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                            else -> MaterialTheme.colorScheme.surface
                                        },
                                        border = if (isToday && !isSelected) {
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                        } else null
                                    ) {
                                        val contentColor = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                        val subColor = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = date.dayOfMonth.toString(),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = contentColor
                                            )
                                            Text(
                                                text = "$hijriDay هـ",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = subColor
                                            )
                                            if (hasOccasion) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                            else MaterialTheme.colorScheme.tertiary
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Event,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "التاريخ المحدد: $selectedDate",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "الموافق هجرياً: $selectedHijriText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (selectedHijriOccasions.isEmpty() && selectedOmanOccasions.isEmpty()) {
                        Text(
                            text = "لا توجد مناسبة هجرية أو عمانية مسجلة في هذا اليوم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        selectedHijriOccasions.forEach { occ ->
                            Text(
                                text = "• ${occ.titleAr}: ${occ.descriptionAr}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        selectedOmanOccasions.forEach { occ ->
                            Text(
                                text = "• ${occ.titleAr}: ${occ.descriptionAr}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedListTab == 0,
                            onClick = { selectedListTab = 0 },
                            label = { Text("المناسبات الهجرية") }
                        )
                        FilterChip(
                            selected = selectedListTab == 1,
                            onClick = { selectedListTab = 1 },
                            label = { Text("مناسبات عُمان") }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))

                    if (selectedListTab == 0) {
                        HijriOccasionsRepository.occasions.forEach { item ->
                            val monthName = HijriOccasionsRepository.hijriMonthNameAr(item.month)
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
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
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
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
}
