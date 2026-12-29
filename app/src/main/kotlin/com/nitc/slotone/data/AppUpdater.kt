package com.nitc.slotone.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppReleaseInfo(
    val versionName: String,
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
)

/**
 * Lightweight, zero-dependency GitHub Releases in-app auto-updater for `lelouchbabu/slotone`.
 */
object AppUpdater {

    const val REPO_OWNER = "lelouchbabu"
    const val REPO_NAME = "slotone"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class GitHubAsset(
        val name: String = "",
        val size: Long = 0L,
        @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    )

    @Serializable
    private data class GitHubReleaseResponse(
        @SerialName("tag_name") val tagName: String = "",
        val name: String = "",
        val body: String = "",
        @SerialName("html_url") val htmlUrl: String = "",
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<GitHubAsset> = emptyList(),
    )

    /**
     * Pure semantic version comparator (e.g., `"v2.3.0"` > `"2.2.0"`, `"2.2.1"` > `"2.2.0"`).
     */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseSemver(remoteTag)
        val currentParts = parseSemver(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseSemver(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        return cleaned.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    }

    suspend fun checkForUpdate(currentVersion: String): Result<AppReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SlotOne-Android/$currentVersion")
            }
            val code = conn.responseCode
            if (code == 404) {
                conn.disconnect()
                return@runCatching null // No releases published yet
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("GitHub API returned HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val release = json.decodeFromString<GitHubReleaseResponse>(body)
            if (release.draft || release.tagName.isBlank()) return@runCatching null

            val cleanVersion = release.tagName.removePrefix("v").removePrefix("V")
            if (!isNewerVersion(cleanVersion, currentVersion)) {
                return@runCatching null
            }

            val apkAsset = release.assets.firstOrNull {
                it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
            } ?: return@runCatching null

            AppReleaseInfo(
                versionName = cleanVersion,
                tagName = release.tagName,
                releaseTitle = release.name.ifBlank { "SlotOne v$cleanVersion" },
                releaseNotes = release.body.trim().ifBlank { "Bug fixes and UI/UX improvements." },
                apkDownloadUrl = apkAsset.browserDownloadUrl,
                apkFileName = apkAsset.name,
                apkSizeBytes = apkAsset.size,
                htmlUrl = release.htmlUrl,
            )
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "slotone-${release.versionName}.apk")
            val tmpFile = File(updatesDir, "slotone-${release.versionName}.apk.part")
            if (tmpFile.exists()) tmpFile.delete()

            val conn = (URL(release.apkDownloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "SlotOne-Android")
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSizeBytes
            conn.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0) {
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }
            conn.disconnect()

            if (outFile.exists()) outFile.delete()
            tmpFile.renameTo(outFile)
            onProgress(1f)
            outFile
        }
    }

    /**
     * Launches the native Android APK installer via FileProvider.
     * Returns false if the user still needs to grant "Install unknown apps" permission first.
     */
    fun launchApkInstaller(activity: Activity, apkFile: File): Boolean {
        if (!activity.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(permIntent)
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            activity,
            "${activity.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activity.startActivity(installIntent)
        return true
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.ENGLISH, "%.1f MB", mb)
    }
}
