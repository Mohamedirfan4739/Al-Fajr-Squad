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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.fajrchampions.domain.model.RewardStatus
import com.fajrchampions.domain.model.Student
import com.fajrchampions.domain.model.SweaterReward
import com.fajrchampions.domain.model.UserRole
import com.fajrchampions.ui.components.FajrBannerBadge
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.components.RewardStatusPill
import com.fajrchampions.ui.components.StatusMessageBanner
import com.fajrchampions.ui.theme.EmeraldGreen

@Composable
fun SweaterRewardsScreen(
    rewards: List<SweaterReward>,
    students: List<Student>,
    viewerRole: UserRole,
    errorMessage: String?,
    infoMessage: String?,
    onBack: () -> Unit,
    onMarkDelivered: (String, String?) -> Unit,
    onClearMessages: () -> Unit
) {
    val studentsById = remember(students) { students.associateBy { it.id } }
    var deliveringReward by remember { mutableStateOf<SweaterReward?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FajrTopBar(
                title = stringResource(R.string.sweater_rewards_title),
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
                FajrBannerBadge(text = stringResource(R.string.sweater_only_notice))
                Spacer(modifier = Modifier.height(8.dp))
                StatusMessageBanner(
                    errorMessage = errorMessage,
                    infoMessage = infoMessage,
                    onDismiss = onClearMessages
                )
            }

            if (rewards.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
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
                            Text(
                                text = stringResource(R.string.no_data),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            RewardStatusPill(status = RewardStatus.LOCKED)
                        }
                    }
                }
            } else {
                items(rewards, key = { it.id }) { reward ->
                    val studentName = studentsById[reward.studentId]?.fullName ?: ""
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (studentName.isNotBlank()) {
                                            "$studentName • #${reward.milestoneCycle}"
                                        } else {
                                            "Sweater #${reward.milestoneCycle}"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${reward.achievedStartDate} → ${reward.achievedEndDate} (30 Days)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                RewardStatusPill(status = reward.rewardStatus)
                            }

                            if (reward.rewardStatus == RewardStatus.DELIVERED && !reward.deliveredAt.isNullOrBlank()) {
                                Text(
                                    text = stringResource(R.string.delivered_on, reward.deliveredAt.take(10)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldGreen
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.unlocked_on, reward.achievedEndDate),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!reward.deliveryNotes.isNullOrBlank()) {
                                Text(
                                    text = reward.deliveryNotes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (viewerRole == UserRole.OWNER && reward.rewardStatus == RewardStatus.UNLOCKED) {
                                Button(
                                    onClick = { deliveringReward = reward },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(stringResource(R.string.mark_delivered), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deliveringReward?.let { reward ->
        DeliverSweaterDialog(
            onDismiss = { deliveringReward = null },
            onConfirm = { notes ->
                onMarkDelivered(reward.id, notes)
                deliveringReward = null
            }
        )
    }
}

@Composable
private fun DeliverSweaterDialog(
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit
) {
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mark_delivered)) },
        text = {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.delivery_notes_label)) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(notes.ifBlank { null }) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen)
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
