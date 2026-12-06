package com.fajrchampions.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.domain.model.Student
import com.fajrchampions.domain.model.TempPasswordResult
import com.fajrchampions.domain.model.UserRole
import com.fajrchampions.ui.components.FajrBannerBadge
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.components.IslamicHeroCard
import com.fajrchampions.ui.components.MetricCard
import com.fajrchampions.ui.components.StatusMessageBanner
import com.fajrchampions.ui.theme.DeepNavy
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.PureWhite
import com.fajrchampions.ui.theme.StatusAbsentFg
import com.fajrchampions.ui.theme.StatusAbsentFgDark
import com.fajrchampions.ui.theme.SubtleGold
import com.fajrchampions.ui.theme.SubtleGoldDark

@Composable
fun StudentProfileScreen(
    student: Student?,
    viewerRole: UserRole,
    errorMessage: String?,
    infoMessage: String?,
    lastGeneratedTempPassword: TempPasswordResult?,
    onBack: () -> Unit,
    onUpdateStudent: (String, String, Int, String, String, Boolean) -> Unit,
    onGenerateTempPassword: (String) -> Unit,
    onClearTempPasswordResult: () -> Unit,
    onOpenAttendanceHistory: () -> Unit,
    onOpenAttendanceCalendar: () -> Unit,
    onOpenCoinsHistory: () -> Unit,
    onOpenStreakProgress: () -> Unit,
    onOpenSweaterRewards: () -> Unit,
    onClearMessages: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showGenerateConfirm by remember { mutableStateOf(false) }
    var copiedTempPassword by remember { mutableStateOf(false) }

    LaunchedEffect(lastGeneratedTempPassword) {
        if (lastGeneratedTempPassword != null) {
            copiedTempPassword = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FajrTopBar(
                title = stringResource(R.string.student_profile_title),
                onBack = onBack,
                actions = {
                    if (viewerRole == UserRole.OWNER && student != null) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = stringResource(R.string.edit_student_details),
                                tint = PureWhite
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusMessageBanner(
                errorMessage = errorMessage,
                infoMessage = infoMessage,
                onDismiss = onClearMessages
            )

            if (student == null) {
                Text(
                    text = stringResource(R.string.no_data),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                IslamicHeroCard {
                    Text(
                        text = student.safeFullName.ifBlank { student.studentCode },
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${student.studentCode} • ${student.age} yrs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SubtleGold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.student_coin_balance_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite.copy(alpha = 0.8f)
                    )
                    Text(
                        text = "${student.coinBalance} ${stringResource(R.string.coins_unit)}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SubtleGold,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (viewerRole == UserRole.STUDENT) {
                    FajrBannerBadge(text = stringResource(R.string.readonly_student_note))
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileDetailRow(
                            label = stringResource(R.string.guardian_name),
                            value = student.guardianName
                        )
                        ProfileDetailRow(
                            label = stringResource(R.string.guardian_phone),
                            value = student.guardianPhone
                        )
                        ProfileDetailRow(
                            label = stringResource(R.string.best_streak_label),
                            value = stringResource(R.string.streak_days_count, student.bestStreak)
                        )
                    }
                }

                if (viewerRole == UserRole.OWNER) {
                    Button(
                        onClick = { showGenerateConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = SubtleGold)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text(
                            text = stringResource(R.string.generate_temp_password_button),
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        title = stringResource(R.string.total_present_label),
                        value = student.totalPresent.toString(),
                        icon = Icons.Default.LocalFireDepartment,
                        accentColor = EmeraldGreen,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = stringResource(R.string.total_absent_label),
                        value = student.totalAbsent.toString(),
                        icon = Icons.Default.History,
                        accentColor = if (isDark) StatusAbsentFgDark else StatusAbsentFg,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedButton(
                    onClick = onOpenAttendanceHistory,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text(
                        stringResource(R.string.attendance_history_menu),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                OutlinedButton(
                    onClick = onOpenAttendanceCalendar,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, tint = EmeraldGreen)
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text(
                        stringResource(R.string.attendance_calendar_title),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Button(
                    onClick = onOpenCoinsHistory,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = SubtleGold)
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text(
                        text = stringResource(R.string.view_coin_history),
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onOpenStreakProgress,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = EmeraldGreen)
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text(
                        stringResource(R.string.streak_progress_menu),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                OutlinedButton(
                    onClick = onOpenSweaterRewards,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = SubtleGoldDark)
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text(
                        stringResource(R.string.sweater_rewards_menu),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (showEditDialog && student != null && viewerRole == UserRole.OWNER) {
        EditStudentDialog(
            student = student,
            onDismiss = { showEditDialog = false },
            onSave = { name, age, gName, gPhone, active ->
                onUpdateStudent(student.id, name, age, gName, gPhone, active)
                showEditDialog = false
            }
        )
    }

    if (showGenerateConfirm && student != null && viewerRole == UserRole.OWNER) {
        AlertDialog(
            onDismissRequest = { showGenerateConfirm = false },
            title = { Text(stringResource(R.string.generate_temp_password_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.generate_temp_password_confirm_message,
                        student.safeFullName.ifBlank { student.studentCode }
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGenerateConfirm = false
                        onGenerateTempPassword(student.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen)
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showGenerateConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    lastGeneratedTempPassword?.let { tempResult ->
        val clipboard = LocalClipboardManager.current
        val context = LocalContext.current

        AlertDialog(
            onDismissRequest = onClearTempPasswordResult,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldGreen)
                    Text(stringResource(R.string.temp_password_dialog_title))
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.temp_password_dialog_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ProfileDetailRow(
                        label = stringResource(R.string.student_name_label),
                        value = tempResult.fullName
                    )
                    ProfileDetailRow(
                        label = stringResource(R.string.student_code_label),
                        value = tempResult.studentCode
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, EmeraldGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = stringResource(R.string.temp_password_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                SelectionContainer {
                                    Text(
                                        text = tempResult.temporaryPassword,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString(tempResult.temporaryPassword))
                                    copiedTempPassword = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (copiedTempPassword) EmeraldGreen else DeepNavy,
                                    contentColor = PureWhite
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (copiedTempPassword) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = stringResource(R.string.copy),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(if (copiedTempPassword) R.string.copied else R.string.copy),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val shareText = "Al-Fajr Squad - Student Login Details\nName: ${tempResult.fullName}\nStudent Code: ${tempResult.studentCode}\nTemporary Password: ${tempResult.temporaryPassword}\n\nShare this temporary password securely with the student. Anyone who has this password can access the student's account."
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            val shareIntent = Intent.createChooser(sendIntent, null)
                            context.startActivity(shareIntent)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.share_password),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onClearTempPasswordResult,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(R.string.done), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EditStudentDialog(
    student: Student,
    onDismiss: () -> Unit,
    onSave: (String, Int, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(student.fullName) }
    var ageText by remember { mutableStateOf(student.age.toString()) }
    var guardianName by remember { mutableStateOf(student.guardianName) }
    var guardianPhone by remember { mutableStateOf(student.guardianPhone) }
    var isActive by remember { mutableStateOf(student.isActive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_student_details)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.student_full_name)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { ageText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.student_age)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = guardianName,
                    onValueChange = { guardianName = it },
                    label = { Text(stringResource(R.string.guardian_name)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = guardianPhone,
                    onValueChange = { guardianPhone = it },
                    label = { Text(stringResource(R.string.guardian_phone)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.student_active_toggle))
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val age = ageText.toIntOrNull() ?: student.age
                    if (name.isNotBlank() && guardianName.isNotBlank() && guardianPhone.isNotBlank() && age in 4..25) {
                        onSave(name, age, guardianName, guardianPhone, isActive)
                    }
                },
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
