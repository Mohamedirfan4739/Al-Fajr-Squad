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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.fajrchampions.domain.model.AuditLog
import com.fajrchampions.domain.model.Student
import com.fajrchampions.domain.model.UserRole
import com.fajrchampions.domain.rules.FajrRulesEngine
import com.fajrchampions.ui.components.AttendanceStatusPill
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.components.SectionHeader
import com.fajrchampions.ui.components.StatusMessageBanner
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.SubtleGoldSoft

@Composable
fun AttendanceHistoryScreen(
    records: List<AttendanceRecord>,
    students: List<Student>,
    auditLogs: List<AuditLog>,
    appSettings: AppSettings,
    viewerRole: UserRole,
    errorMessage: String?,
    infoMessage: String?,
    onBack: () -> Unit,
    onCorrectAttendance: (String, AttendanceStatus, String) -> Unit,
    onClearMessages: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var statusFilter by remember { mutableStateOf<AttendanceStatus?>(null) }
    var editingRecord by remember { mutableStateOf<AttendanceRecord?>(null) }
    val studentsMap = remember(students) { students.associateBy { it.id } }

    val filteredRecords = records.filter { rec ->
        statusFilter == null || rec.attendanceStatus == statusFilter
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FajrTopBar(
                title = stringResource(R.string.attendance_history_title),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                StatusMessageBanner(
                    errorMessage = errorMessage,
                    infoMessage = infoMessage,
                    onDismiss = onClearMessages
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text(stringResource(R.string.filter_all)) }
                    )
                    FilterChip(
                        selected = statusFilter == AttendanceStatus.PRESENT,
                        onClick = { statusFilter = AttendanceStatus.PRESENT },
                        label = { Text(stringResource(R.string.status_present)) }
                    )
                    FilterChip(
                        selected = statusFilter == AttendanceStatus.ABSENT,
                        onClick = { statusFilter = AttendanceStatus.ABSENT },
                        label = { Text(stringResource(R.string.status_absent)) }
                    )
                }
            }

            if (filteredRecords.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.no_data),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(filteredRecords, key = { it.id }) { record ->
                    val studentName = studentsMap[record.studentId]?.fullName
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
                                    text = studentName ?: record.sessionDate,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = record.sessionDate,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AttendanceStatusPill(status = record.attendanceStatus)
                                if (viewerRole == UserRole.OWNER) {
                                    IconButton(onClick = { editingRecord = record }) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = stringResource(R.string.correct_attendance),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (viewerRole == UserRole.OWNER && auditLogs.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionHeader(title = stringResource(R.string.audit_history_title))
                }
                items(auditLogs, key = { it.id }) { log ->
                    val name = studentsMap[log.studentId]?.fullName ?: log.studentId
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) androidx.compose.ui.graphics.Color(0xFF382A00) else SubtleGoldSoft
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "$name • ${log.sessionDate}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${log.previousStatus} (${log.previousCoinAmount}) → ${log.newStatus} (${log.newCoinAmount})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = log.reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    editingRecord?.let { target ->
        CorrectionDialog(
            record = target,
            appSettings = appSettings,
            onDismiss = { editingRecord = null },
            onConfirm = { newStatus, reason ->
                onCorrectAttendance(target.id, newStatus, reason)
                editingRecord = null
            }
        )
    }
}

@Composable
private fun CorrectionDialog(
    record: AttendanceRecord,
    appSettings: AppSettings,
    onDismiss: () -> Unit,
    onConfirm: (AttendanceStatus, String) -> Unit
) {
    var selectedStatus by remember { mutableStateOf(record.attendanceStatus) }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.correct_attendance)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = record.sessionDate,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.new_status_label),
                    style = MaterialTheme.typography.labelLarge
                )
                AttendanceStatus.entries.forEach { status ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RadioButton(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = status }
                        )
                        Text(
                            text = when (status) {
                                AttendanceStatus.PRESENT -> "${stringResource(R.string.status_present)} (${
                                    FajrRulesEngine.formatCoinDelta(appSettings.presentCoins)
                                })"
                                AttendanceStatus.ABSENT -> "${stringResource(R.string.status_absent)} (${
                                    FajrRulesEngine.formatCoinDelta(appSettings.absentCoins)
                                })"
                                AttendanceStatus.APPROVED_LEAVE -> "${stringResource(R.string.status_approved_leave)} (${
                                    FajrRulesEngine.formatCoinDelta(appSettings.approvedLeaveCoins)
                                })"
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.correction_reason_label)) },
                    placeholder = { Text(stringResource(R.string.correction_reason_hint)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedStatus, reason) },
                enabled = reason.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen)
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
