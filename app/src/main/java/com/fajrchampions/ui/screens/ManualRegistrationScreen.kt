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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import com.fajrchampions.ui.components.StatusMessageBanner
import com.fajrchampions.ui.theme.DeepNavy
import com.fajrchampions.ui.theme.EmeraldGreen
import com.fajrchampions.ui.theme.LocalIsDarkTheme
import com.fajrchampions.ui.theme.PureWhite
import com.fajrchampions.ui.theme.SubtleGoldSoft
import com.fajrchampions.ui.viewmodel.FajrUiState
import kotlinx.coroutines.delay

@Composable
fun ManualRegistrationScreen(
    state: FajrUiState,
    onBack: () -> Unit,
    onCreateStudent: (String, Int, String, String, Boolean) -> Unit,
    onClearResult: () -> Unit,
    onClearMessages: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var fullName by rememberSaveable { mutableStateOf("") }
    var ageText by rememberSaveable { mutableStateOf("") }
    var guardianName by rememberSaveable { mutableStateOf("") }
    var guardianPhone by rememberSaveable { mutableStateOf("") }
    var consentChecked by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    var copiedField by rememberSaveable { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val consentErrorText = stringResource(R.string.guardian_consent_required)

    LaunchedEffect(state.lastCreatedStudent) {
        if (state.lastCreatedStudent != null) {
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
                title = stringResource(R.string.register_student_title),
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
            state.lastCreatedStudent?.let { created ->
                val displayName = created.student.safeFullName.ifBlank { created.credentials.studentCode }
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
                                text = stringResource(R.string.credentials_generated_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = stringResource(R.string.credentials_generated_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        CredentialLine(
                            label = stringResource(R.string.student_name_label),
                            value = displayName,
                            isCopied = copiedField == "name",
                            onCopy = {
                                clipboard.setText(AnnotatedString(displayName))
                                copiedField = "name"
                            }
                        )
                        CredentialLine(
                            label = stringResource(R.string.student_code_label),
                            value = created.credentials.studentCode,
                            isCopied = copiedField == "code",
                            onCopy = {
                                clipboard.setText(AnnotatedString(created.credentials.studentCode))
                                copiedField = "code"
                            }
                        )
                        CredentialLine(
                            label = stringResource(R.string.login_email_label),
                            value = created.credentials.loginEmail,
                            isCopied = copiedField == "email",
                            onCopy = {
                                clipboard.setText(AnnotatedString(created.credentials.loginEmail))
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
                                ageText = ""
                                guardianName = ""
                                guardianPhone = ""
                                consentChecked = false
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

            FajrBannerBadge(text = stringResource(R.string.owner_registration_banner))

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
                        label = { Text(stringResource(R.string.student_full_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.student_age)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = guardianName,
                        onValueChange = { guardianName = it },
                        label = { Text(stringResource(R.string.guardian_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = guardianPhone,
                        onValueChange = { guardianPhone = it },
                        label = { Text(stringResource(R.string.guardian_phone)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = consentChecked,
                            onCheckedChange = { consentChecked = it },
                            colors = CheckboxDefaults.colors(checkedColor = EmeraldGreen)
                        )
                        Text(
                            text = stringResource(R.string.guardian_consent_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            val age = ageText.toIntOrNull()
                            when {
                                fullName.isBlank() || guardianName.isBlank() || guardianPhone.isBlank() -> {
                                    localError = "All required fields must be filled."
                                }
                                age == null || age !in 4..25 -> {
                                    localError = "Age must be between 4 and 25."
                                }
                                !consentChecked -> {
                                    localError = consentErrorText
                                }
                                else -> {
                                    localError = null
                                    onCreateStudent(
                                        fullName,
                                        age,
                                        guardianName,
                                        guardianPhone,
                                        consentChecked
                                    )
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
                                text = stringResource(R.string.create_student_button),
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
private fun CredentialLine(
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
