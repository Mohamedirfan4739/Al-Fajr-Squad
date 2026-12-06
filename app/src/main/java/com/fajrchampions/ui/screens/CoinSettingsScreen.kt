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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.domain.model.AppSettings
import com.fajrchampions.domain.rules.FajrRulesEngine
import com.fajrchampions.ui.components.FajrBannerBadge
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.components.StatusMessageBanner
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.PureWhite
import com.fajrchampions.ui.theme.StatusAbsentFg
import com.fajrchampions.ui.theme.StatusAbsentFgDark
import com.fajrchampions.ui.theme.SubtleGold
import com.fajrchampions.ui.theme.SubtleGoldSoft
import kotlin.math.abs

@Composable
fun CoinSettingsScreen(
    settings: AppSettings,
    isLoading: Boolean,
    errorMessage: String?,
    infoMessage: String?,
    onBack: () -> Unit,
    onSaveCoinSettings: (presentCoins: Int, absentCoins: Int, approvedLeaveCoins: Int) -> Unit,
    onClearMessages: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var presentText by remember(settings.presentCoins) {
        mutableStateOf(settings.presentCoins.toString())
    }
    var absentDeductionText by remember(settings.absentCoins) {
        mutableStateOf(abs(settings.absentCoins).toString())
    }
    var leaveDeductionText by remember(settings.approvedLeaveCoins) {
        mutableStateOf(abs(settings.approvedLeaveCoins).toString())
    }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    val invalidErrorText = stringResource(R.string.coin_settings_invalid_error)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FajrTopBar(
                title = stringResource(R.string.coin_settings_title),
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FajrBannerBadge(text = stringResource(R.string.coin_settings_future_note))

            StatusMessageBanner(
                errorMessage = localError ?: errorMessage,
                infoMessage = infoMessage,
                onDismiss = {
                    localError = null
                    onClearMessages()
                }
            )

            // Currently Active Values card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) Color(0xFF382A00) else SubtleGoldSoft
                ),
                border = BorderStroke(1.dp, SubtleGold),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.active_coin_settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ActiveValueRow(
                        label = stringResource(R.string.status_present),
                        value = FajrRulesEngine.formatCoinDelta(settings.presentCoins),
                        isPositive = true
                    )
                    ActiveValueRow(
                        label = stringResource(R.string.status_absent),
                        value = FajrRulesEngine.formatCoinDelta(settings.absentCoins),
                        isPositive = false
                    )
                    ActiveValueRow(
                        label = stringResource(R.string.status_approved_leave),
                        value = FajrRulesEngine.formatCoinDelta(settings.approvedLeaveCoins),
                        isPositive = false
                    )
                }
            }

            // Edit Coin Settings card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.coin_settings_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = presentText,
                        onValueChange = { input ->
                            presentText = input.filter { it.isDigit() }.take(4)
                        },
                        label = { Text(stringResource(R.string.present_coins_label)) },
                        prefix = { Text("+", fontWeight = FontWeight.Bold, color = EmeraldGreen) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = absentDeductionText,
                        onValueChange = { input ->
                            absentDeductionText = input.filter { it.isDigit() }.take(4)
                        },
                        label = { Text(stringResource(R.string.absent_deduction_label)) },
                        prefix = {
                            Text(
                                "-",
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) StatusAbsentFgDark else StatusAbsentFg
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = leaveDeductionText,
                        onValueChange = { input ->
                            leaveDeductionText = input.filter { it.isDigit() }.take(4)
                        },
                        label = { Text(stringResource(R.string.approved_leave_deduction_label)) },
                        prefix = {
                            Text(
                                "-",
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) StatusAbsentFgDark else StatusAbsentFg
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            val present = presentText.toIntOrNull()
                            val absentMag = absentDeductionText.toIntOrNull()
                            val leaveMag = leaveDeductionText.toIntOrNull()
                            if (present == null || absentMag == null || leaveMag == null) {
                                localError = invalidErrorText
                                return@Button
                            }
                            val absentVal = if (absentMag == 0) 0 else -absentMag
                            val leaveVal = if (leaveMag == 0) 0 else -leaveMag
                            if (!FajrRulesEngine.validateCoinSettings(present, absentVal, leaveVal)) {
                                localError = invalidErrorText
                                return@Button
                            }
                            localError = null
                            onSaveCoinSettings(present, absentVal, leaveVal)
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = PureWhite)
                        } else {
                            Text(
                                text = stringResource(R.string.save_coin_settings),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveValueRow(
    label: String,
    value: String,
    isPositive: Boolean
) {
    val isDark = LocalIsDarkTheme.current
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
            text = "$value ${stringResource(R.string.coins_unit)}",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = if (isPositive) EmeraldGreen else (if (isDark) StatusAbsentFgDark else StatusAbsentFg)
        )
    }
}
