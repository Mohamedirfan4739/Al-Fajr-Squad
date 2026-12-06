package com.fajrchampions.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.domain.model.AttendanceRecord
import com.fajrchampions.domain.model.AttendanceStatus
import com.fajrchampions.domain.model.CoinTransaction
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.StatusAbsentFg
import com.fajrchampions.ui.theme.StatusAbsentFgDark
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun AttendanceCalendarScreen(
    records: List<AttendanceRecord>,
    transactions: List<CoinTransaction>,
    languageTag: String,
    timezone: String,
    onMonthChanged: (String) -> Unit,
    onBack: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val today = remember(timezone) { runCatching { LocalDate.now(ZoneId.of(timezone)) }.getOrDefault(LocalDate.now()) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today.toString()) }
    LaunchedEffect(month) { onMonthChanged(month.toString()) }
    val locale = if (languageTag == "ta") Locale("ta") else Locale.ENGLISH
    val byDate = records.associateBy { it.sessionDate }
    val selectedRecord = byDate[selectedDate]
    val transaction = selectedRecord?.let { attendance ->
        transactions.filter { it.attendanceId == attendance.id && !it.isVoided }
            .maxByOrNull { it.createdAt.orEmpty() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { FajrTopBar(title = stringResource(R.string.attendance_calendar_title), onBack = onBack) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { month = month.minusMonths(1); selectedDate = month.atDay(1).toString() }) {
                            Icon(
                                Icons.Default.ChevronLeft,
                                contentDescription = stringResource(R.string.calendar_previous_month),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = month.month.getDisplayName(TextStyle.FULL, locale) + " " + month.year,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { month = month.plusMonths(1); selectedDate = month.atDay(1).toString() }) {
                            Icon(
                                Icons.Default.ChevronRight,
                                contentDescription = stringResource(R.string.calendar_next_month),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        (0..6).forEach { index ->
                            val day = DayOfWeek.of(if (index == 0) 7 else index)
                            Text(
                                text = day.getDisplayName(TextStyle.SHORT, locale),
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    val firstOffset = month.atDay(1).dayOfWeek.value % 7
                    val dayCells: List<LocalDate?> =
                        List(firstOffset) { null } + (1..month.lengthOfMonth()).map(month::atDay)
                    dayCells.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            week.forEach { date ->
                                if (date == null) {
                                    Text("", modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                                } else {
                                    val status = byDate[date.toString()]?.attendanceStatus
                                    val markerColor = when (status) {
                                        AttendanceStatus.PRESENT -> EmeraldGreen
                                        AttendanceStatus.ABSENT -> if (isDark) StatusAbsentFgDark else StatusAbsentFg
                                        AttendanceStatus.APPROVED_LEAVE -> Color(0xFFFFC107)
                                        null -> null
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f).padding(vertical = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        TextButton(onClick = { selectedDate = date.toString() }) {
                                            Text(
                                                text = date.dayOfMonth.toString(),
                                                color = if (selectedDate == date.toString()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = if (selectedDate == date.toString()) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                        if (markerColor != null) {
                                            Box(
                                                Modifier.padding(bottom = 5.dp).size(9.dp)
                                                    .background(markerColor, CircleShape)
                                            )
                                        } else {
                                            Spacer(Modifier.padding(bottom = 11.dp))
                                        }
                                    }
                                }
                            }
                            repeat(7 - week.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.calendar_selected_date, selectedDate),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(
                            when (selectedRecord?.attendanceStatus) {
                                AttendanceStatus.PRESENT -> R.string.status_present
                                AttendanceStatus.ABSENT -> R.string.status_absent
                                AttendanceStatus.APPROVED_LEAVE -> R.string.status_approved_leave
                                null -> R.string.status_not_marked
                            }
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (transaction != null) {
                        Text(
                            stringResource(
                                R.string.calendar_coins,
                                if (transaction.amount > 0) "+${transaction.amount}" else transaction.amount.toString()
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Text(
                stringResource(R.string.calendar_legend),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
