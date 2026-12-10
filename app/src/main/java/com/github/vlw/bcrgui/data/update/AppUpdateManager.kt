package com.github.vlw.bcrgui.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.github.vlw.bcrgui.BuildConfig
import com.github.vlw.bcrgui.data.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

@Immutable
data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val changelog: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val sha256SumsUrl: String?,
)

@Immutable
sealed interface UpdateState {
    data object Idle : UpdateState
    data class Checking(val manual: Boolean) : UpdateState
    data class UpToDate(val currentVersion: String, val manual: Boolean) : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(
        val release: ReleaseInfo,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : UpdateState {
        val progress: Float
            get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    }
    data class ReadyToInstall(
        val release: ReleaseInfo,
        val apkPath: String,
        val sha256Verified: Boolean,
    ) : UpdateState
    data class Error(
        val message: String,
        val release: ReleaseInfo? = null,
        val manual: Boolean = true,
    ) : UpdateState
}

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data class NeedsUnknownSourcesPermission(val settingsIntent: Intent) : InstallLaunchResult
    data class Failed(val reason: String) : InstallLaunchResult
}

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
internal data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String? = null,
)

object UpdateVersionUtils {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Parses a SemVer string (e.g. "v2.1.0", "2.0.0-debug", "2.0.1-rc1") into (major, minor, patch, isStable).
     */
    fun parseSemVer(raw: String): SemVer? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        val match = Regex("""^(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-(.+))?$""").find(cleaned) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].toIntOrNull() ?: 0
        val patch = match.groupValues[3].toIntOrNull() ?: 0
        val suffix = match.groupValues[4].takeIf { it.isNotBlank() }
        // Treat local "-debug" suffix as equal to base version so debug builds don't loop on same version
        val preRelease = suffix?.takeUnless { it.equals("debug", ignoreCase = true) }
        return SemVer(major, minor, patch, preRelease)
    }

    /**
     * Returns true if [candidateTag] represents a strictly newer version than [currentVersion].
     */
    fun isNewerVersion(candidateTag: String, currentVersion: String): Boolean {
        val cand = parseSemVer(candidateTag) ?: return false
        val curr = parseSemVer(currentVersion) ?: return false
        return cand > curr
    }

    /**
     * Parses GitHub's `/releases/latest` JSON payload into [ReleaseInfo], selecting the release APK
     * and optional `SHA256SUMS.txt` asset.
     */
    fun parseReleaseJson(rawJson: String): ReleaseInfo? {
        val dto = runCatching { json.decodeFromString<GitHubReleaseDto>(rawJson) }.getOrNull() ?: return null
        if (dto.draft || dto.tagName.isBlank()) return null

        val apkAsset = dto.assets.firstOrNull { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) && asset.browserDownloadUrl.isNotBlank()
        } ?: return null

        val shaAsset = dto.assets.firstOrNull { asset ->
            asset.name.equals("SHA256SUMS.txt", ignoreCase = true) ||
                asset.name.contains("sha256", ignoreCase = true)
        }

        return ReleaseInfo(
            tagName = dto.tagName.trim(),
            title = dto.name.ifBlank { dto.tagName.trim() },
            changelog = (dto.body ?: "").trim(),
            htmlUrl = dto.htmlUrl.ifBlank { "https://github.com/vlw/bcr-gui-x/releases/tag/${dto.tagName.trim()}" },
            publishedAt = dto.publishedAt.orEmpty(),
            apkName = apkAsset.name,
            apkDownloadUrl = apkAsset.browserDownloadUrl,
            apkSizeBytes = apkAsset.size,
            sha256SumsUrl = shaAsset?.browserDownloadUrl?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * Extracts the expected lowercase hex SHA-256 hash for [apkFileName] from a `SHA256SUMS.txt` file.
     */
    fun parseExpectedSha256(shaSumsContent: String, apkFileName: String): String? {
        for (line in shaSumsContent.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val parts = trimmed.split(Regex("""\s+"""), limit = 2)
            if (parts.size < 2) continue
            val hash = parts[0].lowercase()
            val fileRef = parts[1].trim().removePrefix("*").substringAfterLast('/')
            if (hash.matches(Regex("^[0-9a-f]{64}$")) && fileRef.equals(apkFileName, ignoreCase = true)) {
                return hash
            }
        }
        return null
    }

    data class SemVer(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preRelease: String? = null,
    ) : Comparable<SemVer> {
        override fun compareTo(other: SemVer): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            if (patch != other.patch) return patch.compareTo(other.patch)
            return when {
                preRelease == null && other.preRelease == null -> 0
                preRelease == null -> 1 // stable > pre-release
                other.preRelease == null -> -1
                else -> preRelease.compareTo(other.preRelease, ignoreCase = true)
            }
        }
    }
}

class AppUpdateManager(
    private val context: Context,
    private val settingsRepo: SettingsRepository,
) {
    companion object {
        const val REPO_OWNER = "vlw"
        const val REPO_NAME = "bcr-gui-x"
        const val RELEASES_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
        private const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        private const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 20_000
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var activeJob: Job? = null

    private val updatesDir: File
        get() = File(context.cacheDir, "updates").apply { mkdirs() }

    /**
     * Triggered when the app launches. Respects [AppSettings.autoCheckUpdates] and throttles
     * automatic checks to once every 6 hours to avoid GitHub API rate limits.
     */
    fun checkOnStartup() {
        scope.launch {
            val settings = settingsRepo.current()
            if (!settings.autoCheckUpdates) return@launch

            val now = System.currentTimeMillis()
            val currentState = _state.value
            if (currentState is UpdateState.Downloading || currentState is UpdateState.ReadyToInstall) {
                return@launch
            }
            if (now - settings.lastUpdateCheckMs < AUTO_CHECK_INTERVAL_MS && currentState is UpdateState.Idle) {
                // Still surface an already-downloaded newer APK from cache if one exists
                restoreCachedReadyApkIfAny()
                return@launch
            }
            checkForUpdatesInternal(manual = false)
        }
    }

    /**
     * Triggered explicitly by the user from Settings or About. Always bypasses throttle & dismissed state.
     */
    fun checkNow() {
        val current = _state.value
        if (current is UpdateState.Checking || current is UpdateState.Downloading) return
        activeJob?.cancel()
        activeJob = scope.launch {
            checkForUpdatesInternal(manual = true)
        }
    }

    fun downloadUpdate(release: ReleaseInfo) {
        val current = _state.value
        if (current is UpdateState.Downloading && current.release.tagName == release.tagName) return
        activeJob?.cancel()
        activeJob = scope.launch {
            downloadAndVerify(release, manual = true)
        }
    }

    fun dismissBannerFor(tagName: String) {
        scope.launch {
            settingsRepo.setDismissedUpdateTag(tagName)
        }
    }

    fun launchInstaller(activityContext: Context, apkPath: String): InstallLaunchResult {
        val apkFile = File(apkPath)
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return InstallLaunchResult.Failed("APK file not found")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activityContext.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activityContext.packageName}"),
            )
            return InstallLaunchResult.NeedsUnknownSourcesPermission(permIntent)
        }

        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                activityContext,
                "${activityContext.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activityContext.startActivity(installIntent)
            InstallLaunchResult.Launched
        }.getOrElse { err ->
            InstallLaunchResult.Failed(err.message ?: "Unable to start package installer")
        }
    }

    private suspend fun checkForUpdatesInternal(manual: Boolean) {
        _state.value = UpdateState.Checking(manual = manual)
        val settings = settingsRepo.current()

        try {
            val responseJson = httpGetText(LATEST_RELEASE_API_URL)
            settingsRepo.setLastUpdateCheckMs(System.currentTimeMillis())

            val release = UpdateVersionUtils.parseReleaseJson(responseJson)
            if (release == null) {
                _state.value = UpdateState.UpToDate(BuildConfig.VERSION_NAME, manual = manual)
                return
            }

            if (!UpdateVersionUtils.isNewerVersion(release.tagName, BuildConfig.VERSION_NAME)) {
                cleanupOldApks(keepFileName = null)
                _state.value = UpdateState.UpToDate(BuildConfig.VERSION_NAME, manual = manual)
                return
            }

            // Clear previously dismissed tag if a newer version arrived
            if (manual && settings.dismissedUpdateTag == release.tagName) {
                settingsRepo.setDismissedUpdateTag("")
            }

            val targetFile = File(updatesDir, sanitizeFileName(release.apkName))
            if (targetFile.isFile && targetFile.length() > 0L) {
                val expectedSha = release.sha256SumsUrl?.let { fetchExpectedSha256(it, release.apkName) }
                val cachedOk = if (expectedSha != null) {
                    computeSha256(targetFile).equals(expectedSha, ignoreCase = true)
                } else {
                    release.apkSizeBytes <= 0L || targetFile.length() == release.apkSizeBytes
                }
                if (cachedOk) {
                    _state.value = UpdateState.ReadyToInstall(
                        release = release,
                        apkPath = targetFile.absolutePath,
                        sha256Verified = expectedSha != null,
                    )
                    return
                } else {
                    targetFile.delete()
                }
            }

            if (settings.autoDownloadUpdates) {
                downloadAndVerify(release, manual = manual)
            } else {
                _state.value = UpdateState.Available(release)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.value = UpdateState.Error(
                message = e.message ?: "Network error",
                release = null,
                manual = manual,
            )
        }
    }

    private suspend fun downloadAndVerify(release: ReleaseInfo, manual: Boolean) {
        val safeName = sanitizeFileName(release.apkName)
        val finalFile = File(updatesDir, safeName)
        val tempFile = File(updatesDir, "$safeName.part")

        _state.value = UpdateState.Downloading(
            release = release,
            bytesDownloaded = 0L,
            totalBytes = release.apkSizeBytes,
        )

        try {
            val expectedSha = release.sha256SumsUrl?.let { fetchExpectedSha256(it, release.apkName) }
            val conn = openConnectionFollowingRedirects(release.apkDownloadUrl)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IOException("HTTP $code")
                }
                val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastEmitTime = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 80L || downloaded == contentLength) {
                                lastEmitTime = now
                                _state.value = UpdateState.Downloading(
                                    release = release,
                                    bytesDownloaded = downloaded,
                                    totalBytes = contentLength,
                                )
                            }
                        }
                        output.flush()
                    }
                }

                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (expectedSha != null && !actualSha.equals(expectedSha, ignoreCase = true)) {
                    tempFile.delete()
                    throw IOException("SHA-256 verification failed")
                }

                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                cleanupOldApks(keepFileName = finalFile.name)

                _state.value = UpdateState.ReadyToInstall(
                    release = release,
                    apkPath = finalFile.absolutePath,
                    sha256Verified = expectedSha != null,
                )
            } finally {
                conn.disconnect()
            }
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            _state.value = UpdateState.Error(
                message = e.message ?: "Download failed",
                release = release,
                manual = manual,
            )
        }
    }

    private fun restoreCachedReadyApkIfAny() {
        // Nothing to restore without release metadata; stale files from installed versions are cleaned
        updatesDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".part")) file.delete()
        }
    }

    private fun cleanupOldApks(keepFileName: String?) {
        updatesDir.listFiles()?.forEach { file ->
            if (file.name != keepFileName) {
                file.delete()
            }
        }
    }

    private fun fetchExpectedSha256(url: String, apkFileName: String): String? =
        runCatching {
            val content = httpGetText(url)
            UpdateVersionUtils.parseExpectedSha256(content, apkFileName)
        }.getOrNull()

    private fun httpGetText(urlStr: String): String {
        val conn = openConnectionFollowingRedirects(urlStr)
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnectionFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "BCR-GUI-X/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect without Location header")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IOException("Too many redirects")
    }

    private suspend fun computeSha256(file: File): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sanitizeFileName(name: String): String =
        name.replace(Regex("""[^A-Za-z0-9._-]"""), "_").ifBlank { "update.apk" }
}
