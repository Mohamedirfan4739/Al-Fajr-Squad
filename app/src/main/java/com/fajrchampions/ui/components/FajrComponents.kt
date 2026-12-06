package com.fajrchampions.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.domain.model.AttendanceStatus
import com.fajrchampions.domain.model.RewardStatus
import com.fajrchampions.ui.theme.DeepNavy
import com.fajrchampions.ui.theme.DeepNavyLight
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.EmeraldGreenSoft
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.PureWhite
import com.fajrchampions.ui.theme.SoftBorder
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
import com.fajrchampions.ui.theme.SubtleGold
import com.fajrchampions.ui.theme.SubtleGoldDark
import com.fajrchampions.ui.theme.SubtleGoldSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FajrTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    CenterAlignedTopAppBar(
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.fajr_only_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = SubtleGold
                )
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = PureWhite
                    )
                }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = DeepNavy
        )
    )
}

@Composable
fun IslamicHeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, SubtleGold.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(DeepNavy, DeepNavyLight, EmeraldGreen)
                    )
                )
                .padding(20.dp)
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val cardModifier = modifier.fillMaxWidth()
    Card(
        modifier = cardModifier,
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
fun AttendanceStatusPill(status: AttendanceStatus?) {
    val isDark = LocalIsDarkTheme.current
    val (bg, fg, labelRes) = when (status) {
        AttendanceStatus.PRESENT -> Triple(
            if (isDark) StatusPresentBgDark else StatusPresentBg,
            if (isDark) StatusPresentFgDark else StatusPresentFg,
            R.string.status_present
        )
        AttendanceStatus.ABSENT -> Triple(
            if (isDark) StatusAbsentBgDark else StatusAbsentBg,
            if (isDark) StatusAbsentFgDark else StatusAbsentFg,
            R.string.status_absent
        )
        AttendanceStatus.APPROVED_LEAVE -> Triple(
            if (isDark) StatusLeaveBgDark else StatusLeaveBg,
            if (isDark) StatusLeaveFgDark else StatusLeaveFg,
            R.string.status_approved_leave
        )
        null -> Triple(
            if (isDark) MaterialTheme.colorScheme.surfaceVariant else SoftBorder.copy(alpha = 0.4f),
            MaterialTheme.colorScheme.onSurfaceVariant,
            R.string.status_not_marked
        )
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = stringResource(labelRes),
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun RewardStatusPill(status: RewardStatus) {
    val isDark = LocalIsDarkTheme.current
    val (bg, fg, labelRes) = when (status) {
        RewardStatus.LOCKED -> Triple(
            if (isDark) MaterialTheme.colorScheme.surfaceVariant else SoftBorder.copy(alpha = 0.5f),
            MaterialTheme.colorScheme.onSurfaceVariant,
            R.string.reward_locked
        )
        RewardStatus.UNLOCKED -> Triple(
            if (isDark) Color(0xFF4A3A00) else SubtleGoldSoft,
            if (isDark) Color(0xFFFFDF89) else SubtleGoldDark,
            R.string.reward_unlocked
        )
        RewardStatus.DELIVERED -> Triple(
            if (isDark) Color(0xFF0A4F3E) else EmeraldGreenSoft,
            if (isDark) Color(0xFFAAF2D8) else EmeraldGreen,
            R.string.reward_delivered
        )
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.3f))
    ) {
        Text(
            text = stringResource(labelRes),
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun FajrBannerBadge(text: String) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        color = if (isDark) Color(0xFF2A2200) else SubtleGoldSoft,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isDark) Color(0xFF7A6010) else SubtleGold.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.NightsStay,
                contentDescription = null,
                tint = if (isDark) Color(0xFFFFDF89) else SubtleGoldDark,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isDark) Color(0xFFFFDF89) else DeepNavy
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (actionLabel != null && onAction != null) {
            androidx.compose.material3.TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun StatusMessageBanner(
    errorMessage: String?,
    infoMessage: String?,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    if (errorMessage != null) {
        val bg = if (isDark) StatusAbsentBgDark else StatusAbsentBg
        val fg = if (isDark) StatusAbsentFgDark else StatusAbsentFg
        Surface(
            color = bg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            onClick = onDismiss
        ) {
            Text(
                text = errorMessage,
                color = fg,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp)
            )
        }
    } else if (infoMessage != null) {
        val bg = if (isDark) StatusPresentBgDark else EmeraldGreenSoft
        val fg = if (isDark) StatusPresentFgDark else EmeraldGreen
        Surface(
            color = bg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            onClick = onDismiss
        ) {
            Text(
                text = infoMessage,
                color = fg,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
fun GamifiedHeader(
    greeting: String,
    name: String,
    coins: Int? = null,
    onNotificationsClick: (() -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        if (isDark) Color(0xFF261D00) else SubtleGoldSoft.copy(alpha = 0.8f),
                        Color.Transparent
                    )
                )
            )
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SubtleGold)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(DeepNavy),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.NightsStay,
                    contentDescription = null,
                    tint = SubtleGold,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (coins != null) {
                Surface(
                    color = if (isDark) Color(0xFF3B2E00) else SubtleGold.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, SubtleGold)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = "🪙", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "$coins",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFFFFDF89) else DeepNavy
                        )
                    }
                }
            }

            if (onNotificationsClick != null) {
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Icon(
                        imageVector = Icons.Default.NightsStay,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
