package com.fajrchampions

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.fajrchampions.data.update.AvailableUpdate
import com.fajrchampions.data.update.DownloadProgress
import com.fajrchampions.data.update.GitHubReleaseUpdater
import com.fajrchampions.data.update.UpdateCheckResult
import com.fajrchampions.data.update.UpdatePolicy
import com.fajrchampions.ui.navigation.FajrNavGraph
import com.fajrchampions.ui.theme.FajrChampionsTheme
import com.fajrchampions.ui.viewmodel.FajrViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class UpdaterUiState(
    val checking: Boolean = false,
    val progress: DownloadProgress? = null,
    val available: AvailableUpdate? = null,
    val error: String? = null,
    val manualCheck: Boolean = false,
    val latestVersion: Boolean = false,
    val showInstallPermissionExplanation: Boolean = false
)

class MainActivity : AppCompatActivity() {

    private val viewModel: FajrViewModel by viewModels()
    private val updater by lazy { GitHubReleaseUpdater(applicationContext) }
    private var updaterUiState by mutableStateOf(UpdaterUiState())
    private var pendingInstallFile: File? = null
    private var awaitingInstallPermissionReturn = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private val installPermissionSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        // onResume checks the special app-install access and resumes installation when granted.
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            FajrChampionsTheme(appTheme = state.appTheme) {
                Box(Modifier.fillMaxSize()) {
                    FajrNavGraph(
                        viewModel = viewModel,
                        isCheckingUpdates = updaterUiState.checking,
                        isLatestVersion = updaterUiState.manualCheck && updaterUiState.latestVersion,
                        updateCheckFailed = updaterUiState.manualCheck && updaterUiState.error != null,
                        onCheckForUpdates = { checkForUpdates(manualCheck = true) }
                    )
                    UpdaterDialogs()

                    if (updaterUiState.checking && !updaterUiState.manualCheck) {
                        Snackbar(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(16.dp)
                        ) {
                            Column {
                                Text(getString(R.string.checking_for_updates))
                                val progress = updaterUiState.progress
                                val fraction = progress?.fraction
                                if (fraction != null) {
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                    )
                                }
                                progress?.let {
                                    val total = it.totalBytes
                                    Text(
                                        if (total != null && total > 0L) {
                                            "${it.bytesDownloaded / 1024} KB of ${total / 1024} KB"
                                        } else {
                                            "${it.bytesDownloaded / 1024} KB downloaded"
                                        },
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        updaterUiState.error?.takeIf { !updaterUiState.manualCheck }?.let {
                            Snackbar(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp),
                                action = {
                                    TextButton(onClick = { checkForUpdates(manualCheck = false) }) {
                                        Text(getString(R.string.retry))
                                    }
                                },
                                dismissAction = {
                                    TextButton(onClick = {
                                        updaterUiState = UpdaterUiState()
                                    }) { Text("Dismiss") }
                                }
                            ) {
                                Text(getString(R.string.update_check_error))
                            }
                        }
                    }
                }
            }
        }
        checkForUpdates(manualCheck = false)
    }

    override fun onResume() {
        super.onResume()
        if (awaitingInstallPermissionReturn) {
            awaitingInstallPermissionReturn = false
            if (canInstallUnknownApps()) {
                pendingInstallFile?.let(::launchPackageInstaller)
            } else {
                updaterUiState = updaterUiState.copy(showInstallPermissionExplanation = true)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        updater.close()
    }

    private fun checkForUpdates(manualCheck: Boolean) {
        if (updaterUiState.checking) return
        updaterUiState = UpdaterUiState(checking = true, manualCheck = manualCheck)
        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    updater.checkForUpdate { progress ->
                        runOnUiThread {
                            updaterUiState = updaterUiState.copy(progress = progress)
                        }
                    }
                }
                updaterUiState = when (result) {
                    is UpdateCheckResult.Available ->
                        UpdaterUiState(available = result.update)
                    UpdateCheckResult.UpToDate -> UpdaterUiState(
                        manualCheck = manualCheck,
                        latestVersion = manualCheck
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                updaterUiState = UpdaterUiState(
                    error = UpdatePolicy.errorMessage(error),
                    manualCheck = manualCheck
                )
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun UpdaterDialogs() {
        val update = updaterUiState.available
        when {
            updaterUiState.showInstallPermissionExplanation -> AlertDialog(
                onDismissRequest = {
                    updaterUiState = updaterUiState.copy(showInstallPermissionExplanation = false)
                },
                title = { Text("Allow app installation") },
                text = {
                    Text(
                        "Android requires you to allow Al-Fajr Squad to install this downloaded update. " +
                            "On the next screen, enable “Allow from this source”. Android will then show " +
                            "its installation confirmation."
                    )
                },
                confirmButton = {
                    TextButton(onClick = ::openInstallPermissionSettings) {
                        Text("Continue")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        updaterUiState = updaterUiState.copy(showInstallPermissionExplanation = false)
                    }) { Text("Cancel") }
                }
            )

            update != null -> AlertDialog(
                onDismissRequest = { dismissAvailableUpdate() },
                title = { Text(getString(R.string.update_available_title)) },
                text = {
                    Text(
                        getString(R.string.update_available_message, update.versionName)
                    )
                },
                confirmButton = {
                    TextButton(onClick = { beginInstallation(update) }) {
                        Text(getString(R.string.install_update))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { dismissAvailableUpdate() }) {
                        Text(getString(R.string.later))
                    }
                }
            )
        }
    }

    private fun beginInstallation(update: AvailableUpdate) {
        pendingInstallFile = update.apkFile
        if (canInstallUnknownApps()) {
            launchPackageInstaller(update.apkFile)
        } else {
            updaterUiState = updaterUiState.copy(showInstallPermissionExplanation = true)
        }
    }

    private fun canInstallUnknownApps(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            packageManager.canRequestPackageInstalls()

    private fun openInstallPermissionSettings() {
        updaterUiState = updaterUiState.copy(showInstallPermissionExplanation = false)
        awaitingInstallPermissionReturn = true
        val intent = Intent(
            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:$packageName")
        )
        try {
            installPermissionSettingsLauncher.launch(intent)
        } catch (error: Exception) {
            awaitingInstallPermissionReturn = false
            updaterUiState = updaterUiState.copy(
                error = "Couldn't open Android's install permission settings."
            )
        }
    }

    private fun launchPackageInstaller(apkFile: File) {
        try {
            val apkUri = updater.installerUri(apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                clipData = ClipData.newRawUri("Al-Fajr Squad update", apkUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            pendingInstallFile = null
            updaterUiState = UpdaterUiState()
            startActivity(intent)
        } catch (error: Exception) {
            pendingInstallFile = null
            updaterUiState = UpdaterUiState(
                error = "Couldn't open Android's package installer. Please try again."
            )
        }
    }

    private fun dismissAvailableUpdate() {
        updaterUiState = UpdaterUiState()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
