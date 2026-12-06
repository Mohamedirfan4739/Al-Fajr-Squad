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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fajrchampions.R
import com.fajrchampions.ui.components.FajrBannerBadge
import com.fajrchampions.ui.components.FajrTopBar
import com.fajrchampions.ui.components.SectionHeader
import com.fajrchampions.ui.components.StatusMessageBanner
import com.fajrchampions.ui.theme.DeepNavy
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.EmeraldGreenSoft
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.PureWhite
import com.fajrchampions.ui.theme.SubtleGoldSoft
import com.fajrchampions.ui.viewmodel.FajrUiState
import kotlinx.coroutines.delay

@Composable
fun AddOwnerScreen(
    state: FajrUiState,
    onBack: () -> Unit,
    onCreateOwner: (fullName: String, email: String) -> Unit,
    onClearResult: () -> Unit,
    onClearMessages: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    var copiedField by rememberSaveable { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val invalidNameMsg = stringResource(R.string.invalid_owner_name_error)
    val invalidEmailMsg = stringResource(R.string.invalid_email_error)

    LaunchedEffect(state.lastCreatedOwner) {
        if (state.lastCreatedOwner != null) {
            focusManager.clearFocus()
            keyboardController?.hide()
            scrollState.animateScrollTo(0)
        }
    }

    LaunchedEffect(copiedField) {
        if (copiedField != null) {
            delay(2000L)
            copiedField = null
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FajrTopBar(
                title = stringResource(R.string.add_owner_title),
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.lastCreatedOwner?.let { created ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) Color(0xFF382A00) else SubtleGoldSoft
                    ),
                    border = BorderStroke(2.dp, EmeraldGreen),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldGreen
                            )
                            Text(
                                text = stringResource(R.string.owner_credentials_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = stringResource(R.string.owner_credentials_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OwnerCredentialLine(
                            label = stringResource(R.string.owner_full_name_label).replace("*", "").trim(),
                            value = created.credentials.fullName,
                            isCopied = copiedField == "name",
                            onCopy = {
                                clipboard.setText(AnnotatedString(created.credentials.fullName))
                                copiedField = "name"
                            }
                        )
                        OwnerCredentialLine(
                            label = stringResource(R.string.login_email_label),
                            value = created.credentials.email,
                            isCopied = copiedField == "email",
                            onCopy = {
                                clipboard.setText(AnnotatedString(created.credentials.email))
                                copiedField = "email"
                            }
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
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.temp_password_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    SelectionContainer {
                                        Text(
                                            text = created.credentials.temporaryPassword,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(created.credentials.temporaryPassword))
                                        copiedField = "password"
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (copiedField == "password") EmeraldGreen else DeepNavy,
                                        contentColor = PureWhite
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (copiedField == "password") {
                                            Icons.Default.Check
                                        } else {
                                            Icons.Default.ContentCopy
                                        },
                                        contentDescription = stringResource(R.string.copy),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (copiedField == "password") R.string.copied else R.string.copy
                                        ),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onClearResult()
                                fullName = ""
                                email = ""
                                localError = null
                                copiedField = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldGreen,
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.done),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            FajrBannerBadge(text = stringResource(R.string.add_owner_subtitle))

            StatusMessageBanner(
                errorMessage = localError ?: state.errorMessage,
                infoMessage = null,
                onDismiss = {
                    localError = null
                    onClearMessages()
                }
            )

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
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(stringResource(R.string.owner_full_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text(stringResource(R.string.owner_email_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val trimmedName = fullName.trim()
                            val trimmedEmail = email.trim().lowercase()
                            when {
                                trimmedName.length < 2 -> localError = invalidNameMsg
                                !trimmedEmail.contains("@") ||
                                    !trimmedEmail.contains(".") ||
                                    trimmedEmail.endsWith(".local") -> localError = invalidEmailMsg
                                else -> {
                                    localError = null
                                    onCreateOwner(trimmedName, trimmedEmail)
                                }
                            }
                        },
                        enabled = !state.isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(color = PureWhite)
                        } else {
                            Text(
                                text = stringResource(R.string.create_owner_button),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (state.owners.isNotEmpty()) {
                SectionHeader(title = stringResource(R.string.current_owners_title))
                state.owners.forEach { owner ->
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = EmeraldGreen
                                )
                                Column {
                                    Text(
                                        text = owner.safeFullName.ifBlank { stringResource(R.string.role_owner) },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!owner.email.isNullOrBlank()) {
                                        Text(
                                            text = owner.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = if (isDark) Color(0xFF0A4F3E) else EmeraldGreenSoft,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.owner_badge),
                                    color = if (isDark) Color(0xFFAAF2D8) else EmeraldGreen,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (state.adminAuditLogs.isNotEmpty()) {
                SectionHeader(title = stringResource(R.string.admin_activity_title))
                state.adminAuditLogs.take(15).forEach { log ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = log.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            log.createdAt?.let { ts ->
                                Text(
                                    text = ts.take(16).replace("T", " "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerCredentialLine(
    label: String,
    value: String,
    isCopied: Boolean,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SelectionContainer {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        IconButton(onClick = onCopy) {
            Icon(
                imageVector = if (isCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                contentDescription = stringResource(if (isCopied) R.string.copied else R.string.copy),
                tint = EmeraldGreen
            )
        }
    }
}
