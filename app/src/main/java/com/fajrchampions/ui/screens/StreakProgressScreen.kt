package com.fajrchampions.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.domain.model.StreakInfo
import com.fajrchampions.domain.model.Student
import com.fajrchampions.domain.rules.FajrRulesEngine
import com.fajrchampions.ui.components.FajrBannerBadge
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.components.MetricCard
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.SubtleGold
import com.fajrchampions.ui.theme.SubtleGoldDark

@Composable
fun StreakProgressScreen(
    student: Student?,
    streakInfo: StreakInfo?,
    onBack: () -> Unit
) {
    val currentStreak = streakInfo?.currentStreak ?: student?.currentStreak ?: 0
    val bestStreak = streakInfo?.bestStreak ?: student?.bestStreak ?: 0
    val completedCycles = streakInfo?.completed30DayCycles ?: 0

    val progressDays = when {
        currentStreak <= 0 -> 0
        currentStreak % FajrRulesEngine.SWEATER_STREAK_TARGET_DAYS == 0 -> FajrRulesEngine.SWEATER_STREAK_TARGET_DAYS
        else -> currentStreak % FajrRulesEngine.SWEATER_STREAK_TARGET_DAYS
    }
    val remaining = if (progressDays == FajrRulesEngine.SWEATER_STREAK_TARGET_DAYS) {
        0
    } else {
        FajrRulesEngine.SWEATER_STREAK_TARGET_DAYS - progressDays
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FajrTopBar(
                title = stringResource(R.string.streak_screen_title),
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FajrBannerBadge(text = stringResource(R.string.streak_rule_explanation))

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { progressDays / FajrRulesEngine.SWEATER_STREAK_TARGET_DAYS.toFloat() },
                            modifier = Modifier.size(164.dp),
                            color = EmeraldGreen,
                            trackColor = MaterialTheme.colorScheme.outline,
                            strokeWidth = 14.dp
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$progressDays / 30",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.consecutive_streak_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.days_remaining_label, remaining),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.completed_cycles_label, completedCycles),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SubtleGoldDark,
                        fontWeight = FontWeight.SemiBold
                    )
                }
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
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = stringResource(R.string.best_streak_label),
                    value = stringResource(R.string.streak_days_count, bestStreak),
                    icon = Icons.Default.EmojiEvents,
                    accentColor = SubtleGold,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
