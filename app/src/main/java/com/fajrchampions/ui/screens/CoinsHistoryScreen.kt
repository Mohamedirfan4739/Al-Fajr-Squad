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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.domain.model.AppSettings
import com.fajrchampions.domain.model.CoinTransaction
import com.fajrchampions.domain.model.Student
import com.fajrchampions.domain.model.UserRole
import com.fajrchampions.domain.rules.FajrRulesEngine
import com.fajrchampions.ui.components.FajrBannerBadge
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.theme.DeepNavy
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.PureWhite
import com.fajrchampions.ui.theme.StatusAbsentFg
import com.fajrchampions.ui.theme.StatusAbsentFgDark
import com.fajrchampions.ui.theme.StatusLeaveBg
import com.fajrchampions.ui.theme.StatusLeaveBgDark
import com.fajrchampions.ui.theme.StatusLeaveFg
import com.fajrchampions.ui.theme.StatusLeaveFgDark
import com.fajrchampions.ui.theme.SubtleGold

@Composable
fun CoinsHistoryScreen(
    transactions: List<CoinTransaction>,
    currentBalance: Int,
    student: Student?,
    appSettings: AppSettings,
    viewerRole: UserRole,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FajrTopBar(
                title = stringResource(R.string.coins_history_title),
                onBack = onBack,
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.refresh),
                            tint = PureWhite
                        )
                    }
                }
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (viewerRole == UserRole.STUDENT) {
                        FajrBannerBadge(
                            text = stringResource(R.string.student_coins_readonly_banner)
                        )
                    }
                    FajrBannerBadge(
                        text = stringResource(
                            R.string.strict_coins_banner,
                            appSettings.presentCoins,
                            appSettings.absentCoins,
                            appSettings.approvedLeaveCoins
                        )
                    )
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DeepNavy),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        if (student != null) {
                            Text(
                                text = "${student.safeFullName.ifBlank { student.studentCode }} • ${student.studentCode}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SubtleGold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        Text(
                            text = stringResource(R.string.current_fajr_coins),
                            style = MaterialTheme.typography.labelLarge,
                            color = PureWhite.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "$currentBalance ${stringResource(R.string.coins_unit)}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    }
                }
            }

            if (transactions.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.no_data),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(transactions, key = { it.id }) { tx ->
                    val (reasonLabel, descriptionText) = when (tx.reasonType) {
                        "FAJR_PRESENT" -> Pair(
                            stringResource(R.string.status_present),
                            stringResource(R.string.tx_desc_present)
                        )
                        "FAJR_APPROVED_LEAVE" -> Pair(
                            stringResource(R.string.status_approved_leave),
                            stringResource(R.string.tx_desc_approved_leave)
                        )
                        else -> Pair(
                            stringResource(R.string.status_absent),
                            stringResource(R.string.tx_desc_absent)
                        )
                    }
                    val amountColor = when {
                        tx.amount > 0 -> EmeraldGreen
                        tx.amount < 0 -> if (isDark) StatusAbsentFgDark else StatusAbsentFg
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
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
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "$reasonLabel • ${tx.sessionDate}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = descriptionText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val formattedCreatedAt = FajrRulesEngine.formatSubmissionTimestamp(
                                    isoTimestamp = tx.createdAt,
                                    timezone = appSettings.timezone
                                )
                                if (formattedCreatedAt.isNotBlank()) {
                                    Text(
                                        text = stringResource(
                                            R.string.submitted_at_label,
                                            formattedCreatedAt
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (tx.isVoided) {
                                    Surface(
                                        color = if (isDark) StatusLeaveBgDark else StatusLeaveBg,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        Text(
                                            text = "${stringResource(R.string.voided_tag)}: ${tx.voidedReason.orEmpty()}",
                                            color = if (isDark) StatusLeaveFgDark else StatusLeaveFg,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = FajrRulesEngine.formatCoinDelta(tx.amount),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = amountColor,
                                textDecoration = if (tx.isVoided) TextDecoration.LineThrough else TextDecoration.None
                            )
                        }
                    }
                }
            }
        }
    }
}
