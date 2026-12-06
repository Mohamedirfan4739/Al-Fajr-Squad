package com.fajrchampions.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.decodeFromString
import io.ktor.http.HttpHeaders
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

private const val RELEASE_API =
    "https://api.github.com/repos/Mohamedirfan4739/Al-Fajr-Squad/releases/latest"
private const val APK_ASSET_NAME = "app-release.apk"
private const val EXPECTED_PACKAGE = "com.fajrchampions"
private const val RELEASE_ASSET_PATH_PREFIX =
    "/Mohamedirfan4739/Al-Fajr-Squad/releases/download/"

@Serializable
data class GitHubRelease(
    val tag_name: String,
    val assets: List<GitHubReleaseAsset> = emptyList()
)

@Serializable
data class GitHubReleaseAsset(
    val name: String,
    val browser_download_url: String,
    val updated_at: String? = null
)

class UpdateException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class DownloadProgress(val bytesDownloaded: Long, val totalBytes: Long?) {
    val fraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let {
            (bytesDownloaded.toFloat() / it).coerceIn(0f, 1f)
        }
}

data class AvailableUpdate(
    val versionName: String,
    val versionCode: Long,
    val apkFile: File
)

sealed interface UpdateCheckResult {
    data class Available(val update: AvailableUpdate) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
}

object UpdatePolicy {
    fun isNewerVersion(installedVersionCode: Long, releaseVersionCode: Long): Boolean =
        releaseVersionCode > installedVersionCode

    fun findApkAsset(assets: List<GitHubReleaseAsset>): GitHubReleaseAsset? =
        assets.firstOrNull { it.name == APK_ASSET_NAME }

    fun requireApkAsset(assets: List<GitHubReleaseAsset>): GitHubReleaseAsset =
        findApkAsset(assets) ?: throw UpdateException(
            "The latest GitHub release does not contain app-release.apk."
        )

    fun validateAssetDownloadUrl(rawUrl: String): String {
        val url = try {
            Url(rawUrl)
        } catch (error: Exception) {
            throw UpdateException("GitHub returned an invalid APK download URL.", error)
        }
        if (url.protocol != URLProtocol.HTTPS ||
            url.host != "github.com" ||
            !url.encodedPath.startsWith(RELEASE_ASSET_PATH_PREFIX) ||
            !url.encodedPath.endsWith("/app-release.apk")
        ) {
            throw UpdateException("The APK asset URL is not a trusted HTTPS GitHub release URL.")
        }
        return url.toString()
    }

    fun errorMessage(error: Throwable): String =
        (error as? UpdateException)?.message ?: "Couldn't check for updates. Please try again later."
}

class GitHubReleaseUpdater(context: Context) {
    private val appContext = context.applicationContext
    private val client = HttpClient(OkHttp)
    private val json = Json { ignoreUnknownKeys = true }
    private val updatePrefs = appContext.getSharedPreferences("github_release_update", Context.MODE_PRIVATE)

    suspend fun checkForUpdate(
        onProgress: (DownloadProgress) -> Unit
    ): UpdateCheckResult {
        try {
            val releaseResponse = client.get(RELEASE_API) {
                header(HttpHeaders.Accept, "application/vnd.github+json")
                header(HttpHeaders.UserAgent, "Al-Fajr-Squad-Android")
            }
            if (releaseResponse.call.request.url.protocol != URLProtocol.HTTPS ||
                releaseResponse.call.request.url.host != "api.github.com"
            ) {
                throw UpdateException("The GitHub release API response did not use its trusted HTTPS endpoint.")
            }
            if (!releaseResponse.status.isSuccess()) {
                throw UpdateException("GitHub returned HTTP ${releaseResponse.status.value}.")
            }

            val release = json.decodeFromString<GitHubRelease>(releaseResponse.bodyAsText())
            val asset = UpdatePolicy.requireApkAsset(release.assets)
            val installedVersionCode = packageVersionCode(getInstalledPackageInfo())
            val updateDirectory = File(appContext.filesDir, "updates")
            val apkFile = File(updateDirectory, APK_ASSET_NAME)
            val cachedAssetUpdatedAt = updatePrefs.getString("asset_updated_at", null)
            val cachedVersionCode = updatePrefs.getLong("apk_version_code", -1L)

            if (asset.updated_at != null && asset.updated_at == cachedAssetUpdatedAt &&
                cachedVersionCode >= 0L
            ) {
                if (!UpdatePolicy.isNewerVersion(installedVersionCode, cachedVersionCode)) {
                    apkFile.delete()
                    return UpdateCheckResult.UpToDate
                }
                if (apkFile.isFile) {
                    val cachedInfo = getArchivePackageInfo(apkFile)
                    if (cachedInfo?.packageName == EXPECTED_PACKAGE &&
                        packageVersionCode(cachedInfo) == cachedVersionCode
                    ) {
                        verifySigningCertificate(cachedInfo)
                        return UpdateCheckResult.Available(
                            AvailableUpdate(
                                cachedInfo.versionName.orEmpty(),
                                cachedVersionCode,
                                apkFile
                            )
                        )
                    }
                    apkFile.delete()
                }
            }

            val apk = downloadApk(asset.browser_download_url, onProgress)
            val archiveInfo = getArchivePackageInfo(apk)
                ?: throw UpdateException("The downloaded file is not a valid Android APK.")
            if (archiveInfo.packageName != EXPECTED_PACKAGE) {
                throw UpdateException("The downloaded APK belongs to an unexpected app.")
            }
            verifySigningCertificate(archiveInfo)

            val archiveVersionCode = packageVersionCode(archiveInfo)
            if (asset.updated_at != null) {
                updatePrefs.edit()
                    .putString("asset_updated_at", asset.updated_at)
                    .putLong("apk_version_code", archiveVersionCode)
                    .apply()
            }
            if (!UpdatePolicy.isNewerVersion(installedVersionCode, archiveVersionCode)) {
                apk.delete()
                return UpdateCheckResult.UpToDate
            }

            return UpdateCheckResult.Available(
                AvailableUpdate(
                    versionName = archiveInfo.versionName.orEmpty(),
                    versionCode = archiveVersionCode,
                    apkFile = apk
                )
            )
        } catch (error: UpdateException) {
            throw error
        } catch (error: Exception) {
            throw UpdateException(UpdatePolicy.errorMessage(error), error)
        }
    }

    fun installerUri(apkFile: File): Uri =
        FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile
        )

    fun close() {
        client.close()
    }

    private suspend fun downloadApk(
        url: String,
        onProgress: (DownloadProgress) -> Unit
    ): File {
        val safeUrl = UpdatePolicy.validateAssetDownloadUrl(url)
        val response = client.get(safeUrl) {
            header(HttpHeaders.UserAgent, "Al-Fajr-Squad-Android")
        }
        if (!response.status.isSuccess()) {
            throw UpdateException("APK download failed with HTTP ${response.status.value}.")
        }
        val finalUrl = response.call.request.url
        if (finalUrl.protocol != URLProtocol.HTTPS ||
            finalUrl.host !in setOf("github.com", "release-assets.githubusercontent.com")
        ) {
            throw UpdateException("The APK download left GitHub's trusted HTTPS asset hosts.")
        }

        val totalBytes = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
        val updateDirectory = File(appContext.filesDir, "updates").apply { mkdirs() }
        val temporaryFile = File(updateDirectory, "app-release.apk.part")
        val apkFile = File(updateDirectory, APK_ASSET_NAME)
        temporaryFile.delete()

        try {
            FileOutputStream(temporaryFile).use { output ->
                val channel: ByteReadChannel = response.bodyAsChannel()
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var downloaded = 0L
                while (true) {
                    val read = channel.readAvailable(buffer, 0, buffer.size)
                    if (read == -1) break
                    if (read == 0) continue
                    output.write(buffer, 0, read)
                    downloaded += read
                    onProgress(DownloadProgress(downloaded, totalBytes))
                }
            }
            if (temporaryFile.length() == 0L ||
                (totalBytes != null && temporaryFile.length() != totalBytes)
            ) {
                throw UpdateException("The APK download was incomplete. Please try again.")
            }
            if (apkFile.exists() && !apkFile.delete()) {
                throw UpdateException("Couldn't prepare the downloaded APK for installation.")
            }
            if (!temporaryFile.renameTo(apkFile)) {
                throw UpdateException("Couldn't save the downloaded APK.")
            }
            return apkFile
        } catch (error: Exception) {
            temporaryFile.delete()
            if (error is UpdateException) throw error
            throw UpdateException("APK download failed. Check your connection and try again.", error)
        }
    }

    @Suppress("DEPRECATION")
    private fun packageVersionCode(packageInfo: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            packageInfo.versionCode.toLong()
        }

    private fun getInstalledPackageInfo(): PackageInfo {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        @Suppress("DEPRECATION")
        return appContext.packageManager.getPackageInfo(appContext.packageName, flags)
    }

    private fun getArchivePackageInfo(apk: File): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        @Suppress("DEPRECATION")
        return appContext.packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
    }

    private fun verifySigningCertificate(archiveInfo: PackageInfo) {
        val installedInfo = getInstalledPackageInfo()
        val installedSigners = signingCertificates(installedInfo)
        val downloadedSigners = signingCertificates(archiveInfo)
        if (installedSigners.isEmpty() || installedSigners != downloadedSigners) {
            throw UpdateException("The downloaded APK is not signed with this app's signing certificate.")
        }
    }

    @Suppress("DEPRECATION")
    private fun signingCertificates(packageInfo: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo ?: return emptySet()
            signingInfo.apkContentsSigners
        } else {
            packageInfo.signatures ?: return emptySet()
        }
        return signatures.map { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString("") { byte -> "%02x".format(byte) }
        }.toSet()
    }
}
