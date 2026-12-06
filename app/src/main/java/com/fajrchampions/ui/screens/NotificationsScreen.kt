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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.domain.model.AppLanguage
import com.fajrchampions.domain.model.AppNotification
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.EmeraldGreenSoft
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.SubtleGold

@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    language: AppLanguage,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FajrTopBar(
                title = stringResource(R.string.notifications_title),
                onBack = onBack
            )
        }
    ) { padding ->
        if (notifications.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.no_data),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { notif ->
                    val title = if (language == AppLanguage.TAMIL) notif.titleTa else notif.titleEn
                    val body = if (language == AppLanguage.TAMIL) notif.bodyTa else notif.bodyEn

                    val unreadCardColor = if (isDark) Color(0xFF0A4F3E) else EmeraldGreenSoft
                    val readCardColor = MaterialTheme.colorScheme.surface

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (notif.isRead) readCardColor else unreadCardColor
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (!notif.isRead) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(SubtleGold)
                                        )
                                    }
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (!notif.isRead) {
                                    TextButton(onClick = { onMarkRead(notif.id) }) {
                                        Text(
                                            text = stringResource(R.string.mark_read),
                                            color = EmeraldGreen
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.padding(2.dp))
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
