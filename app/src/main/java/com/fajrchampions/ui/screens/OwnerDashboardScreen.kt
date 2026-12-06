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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.domain.model.AppLanguage
import com.fajrchampions.domain.model.AttendanceStatus
import com.fajrchampions.domain.model.RewardStatus
import com.fajrchampions.domain.model.SessionStatus
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.components.GamifiedHeader
import com.fajrchampions.ui.components.IslamicHeroCard
import com.fajrchampions.ui.components.MetricCard
import com.fajrchampions.ui.components.SectionHeader
import com.fajrchampions.ui.components.StatusMessageBanner
import com.fajrchampions.ui.theme.DeepNavy
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.PureWhite
import com.fajrchampions.ui.theme.StatusAbsentFg
import com.fajrchampions.ui.theme.StatusAbsentFgDark
import com.fajrchampions.ui.theme.SubtleGold
import com.fajrchampions.ui.theme.SubtleGoldDark
import com.fajrchampions.ui.theme.SubtleGoldSoft
import com.fajrchampions.ui.viewmodel.FajrUiState

@Composable
fun OwnerDashboardScreen(
    state: FajrUiState,
    onRefresh: () -> Unit,
    onOpenDailyAttendance: () -> Unit,
    onOpenRegisterStudent: () -> Unit,
    onOpenStudentList: () -> Unit,
    onOpenAttendanceHistory: () -> Unit,
    onOpenSweaterRewards: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenCoinSettings: () -> Unit,
    onOpenAddOwner: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val activeStudents = state.students.filter { it.isActive }
    val presentCount = state.sessionAttendance.count { it.attendanceStatus == AttendanceStatus.PRESENT }
    val absentCount = state.sessionAttendance.count {
        it.attendanceStatus == AttendanceStatus.ABSENT || it.attendanceStatus == AttendanceStatus.APPROVED_LEAVE
    }
    val pendingSweaters = state.rewards.filter { it.rewardStatus == RewardStatus.UNLOCKED }
    val unreadNotifs = state.notifications.count { !it.isRead }

    val mosqueTitle = if (state.language == AppLanguage.TAMIL) {
        state.appSettings.mosqueNameTa
    } else {
        state.appSettings.mosqueNameEn
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FajrTopBar(
                title = stringResource(R.string.owner_dashboard_title),
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = PureWhite)
                    }
                    IconButton(onClick = onOpenNotifications) {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = stringResource(R.string.notifications_menu),
                            tint = if (unreadNotifs > 0) SubtleGold else PureWhite
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings_menu),
                            tint = PureWhite
                        )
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GamifiedHeader(
                greeting = mosqueTitle,
                name = state.currentProfile?.safeFullName?.ifBlank { null }
                    ?: stringResource(R.string.role_owner),
                coins = null,
                onNotificationsClick = onOpenNotifications
            )

            StatusMessageBanner(
                errorMessage = state.errorMessage,
                infoMessage = state.infoMessage,
                onDismiss = {}
            )

            IslamicHeroCard {
                Text(
                    text = stringResource(R.string.owner_command_center),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.today_fajr_session) +
                        (state.latestSession?.let { " • ${it.sessionDate}" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SubtleGold
                )
                Spacer(modifier = Modifier.height(10.dp))
                val sessionStatusText = when (state.latestSession?.sessionStatus) {
                    SessionStatus.OPEN -> stringResource(R.string.session_open)
                    SessionStatus.CLOSED -> stringResource(R.string.session_closed)
                    null -> stringResource(R.string.session_not_opened)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = PureWhite.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = sessionStatusText,
                            color = PureWhite,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.attendance_completion,
                            state.sessionAttendance.size,
                            activeStudents.size
                        ),
                        color = PureWhite.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onOpenDailyAttendance,
                    colors = ButtonDefaults.buttonColors(containerColor = SubtleGold, contentColor = DeepNavy),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.EventAvailable, contentDescription = null)
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text(
                        text = stringResource(R.string.mark_fajr_attendance),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (pendingSweaters.isNotEmpty()) {
                Card(
                    onClick = onOpenSweaterRewards,
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) androidx.compose.ui.graphics.Color(0xFF382A00) else SubtleGoldSoft
                    ),
                    border = BorderStroke(1.dp, SubtleGold)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CardGiftcard,
                            contentDescription = null,
                            tint = SubtleGold
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.reward_alerts_banner),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${pendingSweaters.size} ${stringResource(R.string.pending_sweaters)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SubtleGold
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = stringResource(R.string.total_students),
                    value = activeStudents.size.toString(),
                    icon = Icons.Default.Group,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenStudentList
                )
                MetricCard(
                    title = stringResource(R.string.pending_sweaters),
                    value = pendingSweaters.size.toString(),
                    icon = Icons.Default.CardGiftcard,
                    accentColor = SubtleGoldDark,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenSweaterRewards
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = stringResource(R.string.present_today),
                    value = presentCount.toString(),
                    icon = Icons.Default.CheckCircle,
                    accentColor = EmeraldGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = stringResource(R.string.absent_today),
                    value = absentCount.toString(),
                    icon = Icons.Default.Warning,
                    accentColor = if (isDark) StatusAbsentFgDark else StatusAbsentFg,
                    modifier = Modifier.weight(1f)
                )
            }

            SectionHeader(title = stringResource(R.string.quick_actions))

            OwnerActionRow(
                icon = Icons.Default.PersonAdd,
                title = stringResource(R.string.register_student),
                onClick = onOpenRegisterStudent
            )
            OwnerActionRow(
                icon = Icons.Default.Group,
                title = stringResource(R.string.students_list_menu),
                onClick = onOpenStudentList
            )
            OwnerActionRow(
                icon = Icons.Default.History,
                title = stringResource(R.string.attendance_history_menu),
                onClick = onOpenAttendanceHistory
            )
            OwnerActionRow(
                icon = Icons.Default.CardGiftcard,
                title = stringResource(R.string.sweater_rewards_menu),
                onClick = onOpenSweaterRewards
            )
            OwnerActionRow(
                icon = Icons.Default.MonetizationOn,
                title = stringResource(R.string.coin_settings_title),
                onClick = onOpenCoinSettings
            )
            OwnerActionRow(
                icon = Icons.Default.AdminPanelSettings,
                title = stringResource(R.string.add_owner_title),
                onClick = onOpenAddOwner
            )
            OwnerActionRow(
                icon = Icons.Default.Notifications,
                title = "${stringResource(R.string.notifications_menu)} ($unreadNotifs)",
                onClick = onOpenNotifications
            )
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.padding(4.dp))
                Text(
                    text = stringResource(R.string.settings_menu),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun OwnerActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = EmeraldGreen)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "›",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
