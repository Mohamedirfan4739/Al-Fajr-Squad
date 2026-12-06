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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.domain.model.AppLanguage
import com.fajrchampions.domain.rules.FajrRulesEngine
import com.fajrchampions.ui.components.AttendanceStatusPill
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.components.GamifiedHeader
import com.fajrchampions.ui.components.IslamicHeroCard
import com.fajrchampions.ui.components.MetricCard
import com.fajrchampions.ui.components.RewardStatusPill
import com.fajrchampions.ui.components.SectionHeader
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.PureWhite
import com.fajrchampions.ui.theme.SubtleGold
import com.fajrchampions.ui.theme.SubtleGoldDark
import com.fajrchampions.ui.viewmodel.FajrUiState

@Composable
fun StudentDashboardScreen(
    state: FajrUiState,
    onRefresh: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenCoinsHistory: () -> Unit,
    onOpenAttendanceHistory: () -> Unit,
    onOpenAttendanceCalendar: () -> Unit,
    onOpenStreakProgress: () -> Unit,
    onOpenSweaterRewards: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val student = state.myStudent
    val currentStreak = student?.currentStreak ?: 0
    val progressDays = when {
        currentStreak <= 0 -> 0
        currentStreak % FajrRulesEngine.SWEATER_STREAK_TARGET_DAYS == 0 -> FajrRulesEngine.SWEATER_STREAK_TARGET_DAYS
        else -> currentStreak % FajrRulesEngine.SWEATER_STREAK_TARGET_DAYS
    }
    val rewardStatus = FajrRulesEngine.resolveStudentRewardStatus(state.rewards)
    val latestDate = state.latestSession?.sessionDate
    val todayRecord = state.attendanceHistory.firstOrNull { it.sessionDate == latestDate }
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
                title = stringResource(R.string.student_dashboard_title),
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
                    IconButton(onClick = onOpenProfile) {
                        Icon(
                            Icons.Default.AccountCircle,
                            contentDescription = stringResource(R.string.my_profile),
                            tint = PureWhite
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
        val displayName = student?.safeFullName.takeIf { !it.isNullOrBlank() }
            ?: state.currentProfile?.safeFullName.takeIf { !it.isNullOrBlank() }
            ?: stringResource(R.string.role_student)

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
                name = displayName,
                coins = student?.coinBalance ?: 0,
                onNotificationsClick = onOpenNotifications
            )

            IslamicHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Level ${maxOf(1, currentStreak / 5)}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.student_hero_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SubtleGold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = PureWhite.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "🔥 $currentStreak Day Streak",
                                color = PureWhite,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Text(
                        text = "🏆",
                        style = MaterialTheme.typography.displayMedium
                    )
                }
            }

            // Today's Fajr Attendance Status
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.today_status_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (latestDate != null) {
                            Text(
                                text = latestDate,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    AttendanceStatusPill(status = todayRecord?.attendanceStatus)
                }
            }

            Card(
                onClick = onOpenAttendanceCalendar,
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.attendance_calendar_title),
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = stringResource(R.string.consecutive_streak_title),
                    value = stringResource(R.string.streak_days_count, currentStreak),
                    icon = Icons.Default.LocalFireDepartment,
                    accentColor = EmeraldGreen,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenStreakProgress
                )
                MetricCard(
                    title = stringResource(R.string.coins_history_menu),
                    value = "${student?.coinBalance ?: 0}",
                    icon = Icons.Default.MonetizationOn,
                    accentColor = SubtleGoldDark,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenCoinsHistory
                )
            }

            // 30-Day Sweater Progress Card
            Card(
                onClick = onOpenStreakProgress,
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sweater_progress_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        RewardStatusPill(status = rewardStatus)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progressDays / FajrRulesEngine.SWEATER_STREAK_TARGET_DAYS.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = EmeraldGreen,
                        trackColor = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.sweater_progress_days, progressDays),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Sweater Reward Card shortcut
            Card(
                onClick = onOpenSweaterRewards,
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, SubtleGold.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = SubtleGoldDark)
                        Column {
                            Text(
                                text = stringResource(R.string.reward_status_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.sweater_only_notice),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            SectionHeader(
                title = stringResource(R.string.recent_attendance_title),
                actionLabel = stringResource(R.string.view_all),
                onAction = onOpenAttendanceHistory
            )

            if (state.attendanceHistory.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_data),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                state.attendanceHistory.take(7).forEach { record ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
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
                            Text(
                                text = record.sessionDate,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                            AttendanceStatusPill(status = record.attendanceStatus)
                        }
                    }
                }
            }
        }
    }
}
