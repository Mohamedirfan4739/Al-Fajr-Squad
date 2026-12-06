package com.fajrchampions.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.domain.model.AppSettings
import com.fajrchampions.domain.model.AttendanceRecord
import com.fajrchampions.domain.model.AttendanceStatus
import com.fajrchampions.domain.model.PrayerSession
import com.fajrchampions.domain.model.SessionStatus
import com.fajrchampions.domain.model.Student
import com.fajrchampions.domain.rules.FajrRulesEngine
import com.fajrchampions.ui.components.AttendanceStatusPill
import com.fajrchampions.ui.components.FajrBannerBadge
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.components.StatusMessageBanner
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.StatusAbsentBg
import com.fajrchampions.ui.theme.StatusAbsentBgDark
import com.fajrchampions.ui.theme.StatusAbsentFg
import com.fajrchampions.ui.theme.StatusAbsentFgDark
import com.fajrchampions.ui.theme.StatusLeaveBg
import com.fajrchampions.ui.theme.StatusLeaveBgDark
import com.fajrchampions.ui.theme.StatusLeaveFg
import com.fajrchampions.ui.theme.StatusLeaveFgDark
import com.fajrchampions.ui.theme.StatusPresentBg
import com.fajrchampions.ui.theme.StatusPresentBgDark
import com.fajrchampions.ui.theme.StatusPresentFg
import com.fajrchampions.ui.theme.StatusPresentFgDark
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyAttendanceScreen(
    students: List<Student>,
    selectedDate: String,
    selectedSession: PrayerSession?,
    selectedSessionAttendance: List<AttendanceRecord>,
    appSettings: AppSettings,
    isLoading: Boolean,
    errorMessage: String?,
    infoMessage: String?,
    onBack: () -> Unit,
    onSelectDate: (String) -> Unit,
    onOpenSessionForDate: (String) -> Unit,
    onSaveAttendance: (String, Map<String, AttendanceStatus>) -> Unit,
    onCloseSession: (String) -> Unit,
    onClearMessages: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val activeStudents = students.filter { it.isActive }
    val savedByStudentId = selectedSessionAttendance.associateBy { it.studentId }
    val pendingSelections = remember(selectedDate, selectedSession?.id) {
        mutableStateMapOf<String, AttendanceStatus>()
    }
    var showCloseConfirm by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(selectedSessionAttendance) {
        savedByStudentId.keys.forEach { savedStudentId ->
            pendingSelections.remove(savedStudentId)
        }
    }

    val unmarkedCount = activeStudents.count { savedByStudentId[it.id] == null }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FajrTopBar(
                title = stringResource(R.string.daily_attendance_title),
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FajrBannerBadge(
                text = stringResource(
                    R.string.manual_only_notice,
                    appSettings.presentCoins,
                    appSettings.absentCoins,
                    appSettings.approvedLeaveCoins
                )
            )

            StatusMessageBanner(
                errorMessage = errorMessage,
                infoMessage = infoMessage,
                onDismiss = onClearMessages
            )

            // Attendance Date Selector Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.attendance_date_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = selectedDate,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldGreen)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = EmeraldGreen
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.change_date),
                            color = EmeraldGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (selectedSession == null) {
                Button(
                    onClick = { onOpenSessionForDate(selectedDate) },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.open_session_for_date, selectedDate),
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${stringResource(R.string.attendance_date_label)}: ${selectedSession.sessionDate}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    R.string.attendance_completion,
                                    savedByStudentId.size,
                                    activeStudents.size
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (selectedSession.sessionStatus == SessionStatus.OPEN) {
                                stringResource(R.string.session_open)
                            } else {
                                stringResource(R.string.session_closed)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedSession.sessionStatus == SessionStatus.OPEN) {
                                EmeraldGreen
                            } else {
                                if (isDark) StatusAbsentFgDark else StatusAbsentFg
                            }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(activeStudents, key = { it.id }) { student ->
                        val saved = savedByStudentId[student.id]
                        val selected = pendingSelections[student.id]

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = student.fullName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${student.studentCode} • ${student.coinBalance} ${stringResource(R.string.coins_unit)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (saved != null) {
                                        AttendanceStatusPill(status = saved.attendanceStatus)
                                    }
                                }

                                if (saved != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.already_marked_hint),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val formattedSubmittedAt = FajrRulesEngine.formatSubmissionTimestamp(
                                        isoTimestamp = saved.markedAt,
                                        timezone = appSettings.timezone
                                    )
                                    if (formattedSubmittedAt.isNotBlank()) {
                                        Text(
                                            text = stringResource(
                                                R.string.submitted_at_label,
                                                formattedSubmittedAt
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = selected == AttendanceStatus.PRESENT,
                                            onClick = { pendingSelections[student.id] = AttendanceStatus.PRESENT },
                                            label = {
                                                Text(
                                                    "${stringResource(R.string.status_present)} (${
                                                        FajrRulesEngine.formatCoinDelta(appSettings.presentCoins)
                                                    })"
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = if (isDark) StatusPresentBgDark else StatusPresentBg,
                                                selectedLabelColor = if (isDark) StatusPresentFgDark else StatusPresentFg
                                            )
                                        )
                                        FilterChip(
                                            selected = selected == AttendanceStatus.ABSENT,
                                            onClick = { pendingSelections[student.id] = AttendanceStatus.ABSENT },
                                            label = {
                                                Text(
                                                    "${stringResource(R.string.status_absent)} (${
                                                        FajrRulesEngine.formatCoinDelta(appSettings.absentCoins)
                                                    })"
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = if (isDark) StatusAbsentBgDark else StatusAbsentBg,
                                                selectedLabelColor = if (isDark) StatusAbsentFgDark else StatusAbsentFg
                                            )
                                        )
                                        FilterChip(
                                            selected = selected == AttendanceStatus.APPROVED_LEAVE,
                                            onClick = {
                                                pendingSelections[student.id] = AttendanceStatus.APPROVED_LEAVE
                                            },
                                            label = {
                                                Text(
                                                    "${stringResource(R.string.status_approved_leave)} (${
                                                        FajrRulesEngine.formatCoinDelta(appSettings.approvedLeaveCoins)
                                                    })"
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = if (isDark) StatusLeaveBgDark else StatusLeaveBg,
                                                selectedLabelColor = if (isDark) StatusLeaveFgDark else StatusLeaveFg
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = { onSaveAttendance(selectedSession.id, pendingSelections.toMap()) },
                    enabled = !isLoading && pendingSelections.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.save_attendance), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDatePicker) {
        val initialDateMillis = remember(selectedDate) {
            runCatching {
                LocalDate.parse(selectedDate).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrNull()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialDateMillis)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedMillis = datePickerState.selectedDateMillis
                        if (pickedMillis != null) {
                            val pickedDate = Instant.ofEpochMilli(pickedMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toString()
                            onSelectDate(pickedDate)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showCloseConfirm && selectedSession != null) {
        AlertDialog(
            onDismissRequest = { showCloseConfirm = false },
            title = { Text(stringResource(R.string.close_session_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.close_session_confirm_body,
                        unmarkedCount,
                        FajrRulesEngine.formatCoinDelta(appSettings.absentCoins)
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCloseConfirm = false
                        onCloseSession(selectedSession.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsentFg)
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
