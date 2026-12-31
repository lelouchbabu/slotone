package com.nitc.slotone.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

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

data class AppDownloadProgress(
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val fraction: Float,
    val bytesPerSecond: Long,
)

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object NeedsPermission : InstallLaunchResult
    data class Failed(val reason: String) : InstallLaunchResult
}

data class ReleaseNoteBlock(
    val heading: String?,
    val items: List<String>,
)

/**
 * Reliable, rate-limit-resilient GitHub Releases in-app auto-updater for `lelouchbabu/slotone`.
 *
 * - Primary check uses GitHub REST API; automatically falls back to GitHub web redirect +
 *   expanded_assets when shared campus Wi-Fi NAT hits unauthenticated API rate limits (403/429).
 * - Manually follows cross-host redirects (github.com -> objects.githubusercontent.com) and
 *   verifies HTTP 200 before streaming.
 * - Supports instant cancellation, cached APK reuse, ZIP + PackageManager archive validation,
 *   and throttled progress reporting with live speed.
 */
object AppUpdater {

    const val REPO_OWNER = "lelouchbabu"
    const val REPO_NAME = "slotone"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val LATEST_RELEASE_WEB = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val RELEASES_BASE_WEB = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
    private const val MAX_REDIRECTS = 8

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
            val apiResult = runCatching { fetchViaApi(currentVersion) }
            val release = apiResult.getOrNull() ?: fetchViaWebFallback(currentVersion)
            release
        }
    }

    private fun fetchViaApi(currentVersion: String): AppReleaseInfo? {
        val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9_000
            readTimeout = 9_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "SlotOne-Android/$currentVersion")
        }
        return try {
            val code = conn.responseCode
            if (code == 404) return null
            if (code !in 200..299) {
                throw IllegalStateException("GitHub API HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val release = json.decodeFromString<GitHubReleaseResponse>(body)
            if (release.draft || release.tagName.isBlank()) return null

            val cleanVersion = release.tagName.removePrefix("v").removePrefix("V")
            if (!isNewerVersion(cleanVersion, currentVersion)) return null

            val apkAsset = pickBestApkAsset(release.assets) ?: return null
            AppReleaseInfo(
                versionName = cleanVersion,
                tagName = release.tagName,
                releaseTitle = release.name.ifBlank { "SlotOne v$cleanVersion" },
                releaseNotes = release.body.trim().ifBlank { "Improvements and bug fixes." },
                apkDownloadUrl = apkAsset.browserDownloadUrl,
                apkFileName = apkAsset.name,
                apkSizeBytes = apkAsset.size,
                htmlUrl = release.htmlUrl.ifBlank { "$RELEASES_BASE_WEB/tag/${release.tagName}" },
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun pickBestApkAsset(assets: List<GitHubAsset>): GitHubAsset? {
        val apks = assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
        }
        if (apks.isEmpty()) return null
        return apks.firstOrNull { it.name.startsWith("SlotOne-v", ignoreCase = true) }
            ?: apks.firstOrNull { it.name.contains("SlotOne", ignoreCase = true) }
            ?: apks.first()
    }

    /**
     * Rate-limit-free fallback when `api.github.com` returns 403/429 on shared campus Wi-Fi NAT.
     * Follows the public `/releases/latest` redirect to resolve the tag and discovers the APK
     * asset from `/releases/expanded_assets/<tag>`.
     */
    private fun fetchViaWebFallback(currentVersion: String): AppReleaseInfo? {
        val conn = (URL(LATEST_RELEASE_WEB).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = 9_000
            readTimeout = 9_000
            setRequestProperty("User-Agent", "SlotOne-Android/$currentVersion")
        }
        val tagName = try {
            val code = conn.responseCode
            val location = conn.getHeaderField("Location").orEmpty()
            if (code !in 300..399 || !location.contains("/releases/tag/")) {
                if (code == 404) return null
                throw IllegalStateException("Could not resolve latest release (HTTP $code)")
            }
            location.substringAfter("/releases/tag/").substringBefore("?").substringBefore("#").trim()
        } finally {
            conn.disconnect()
        }

        if (tagName.isBlank()) return null
        val cleanVersion = tagName.removePrefix("v").removePrefix("V")
        if (!isNewerVersion(cleanVersion, currentVersion)) return null

        val expandedUrl = "$RELEASES_BASE_WEB/expanded_assets/$tagName"
        var apkFileName = "SlotOne-$tagName.apk"
        var apkDownloadUrl = "$RELEASES_BASE_WEB/download/$tagName/$apkFileName"

        runCatching {
            val assetsConn = (URL(expandedUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 9_000
                readTimeout = 9_000
                setRequestProperty("User-Agent", "SlotOne-Android/$currentVersion")
            }
            try {
                if (assetsConn.responseCode in 200..299) {
                    val html = assetsConn.inputStream.bufferedReader().use { it.readText() }
                    val regex = Regex("""href="(/$REPO_OWNER/$REPO_NAME/releases/download/[^"]+\.apk)"""", RegexOption.IGNORE_CASE)
                    val matches = regex.findAll(html).map { it.groupValues[1] }.toList()
                    val bestPath = matches.firstOrNull { it.contains("SlotOne-v", ignoreCase = true) }
                        ?: matches.firstOrNull()
                    if (bestPath != null) {
                        apkDownloadUrl = "https://github.com$bestPath"
                        apkFileName = bestPath.substringAfterLast("/")
                    }
                }
            } finally {
                assetsConn.disconnect()
            }
        }

        return AppReleaseInfo(
            versionName = cleanVersion,
            tagName = tagName,
            releaseTitle = "SlotOne v$cleanVersion",
            releaseNotes = "Latest SlotOne release for Android.",
            apkDownloadUrl = apkDownloadUrl,
            apkFileName = apkFileName,
            apkSizeBytes = 0L,
            htmlUrl = "$RELEASES_BASE_WEB/tag/$tagName",
        )
    }

    /**
     * Checks if a verified APK for [release] is already cached on device so the user
     * can install immediately without re-downloading.
     */
    fun findCachedValidApk(context: Context, release: AppReleaseInfo): File? {
        val updatesDir = File(context.cacheDir, "updates")
        val candidate = File(updatesDir, apkCacheName(release.versionName))
        if (!candidate.exists() || !candidate.isFile) return null
        if (release.apkSizeBytes > 0L && candidate.length() != release.apkSizeBytes) {
            candidate.delete()
            return null
        }
        return if (isValidSlotOneApk(context, candidate)) candidate else {
            candidate.delete()
            null
        }
    }

    fun cleanupOldApks(context: Context, keepVersionName: String? = null) {
        val updatesDir = File(context.cacheDir, "updates")
        if (!updatesDir.exists()) return
        val keepName = keepVersionName?.let(::apkCacheName)
        updatesDir.listFiles()?.forEach { file ->
            if (file.name != keepName) {
                runCatching { file.delete() }
            }
        }
    }

    private fun apkCacheName(versionName: String): String =
        "slotone-${versionName.filter { it.isLetterOrDigit() || it == '.' || it == '-' }}.apk"

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (AppDownloadProgress) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val outFile = File(updatesDir, apkCacheName(release.versionName))
        val tmpFile = File(updatesDir, "${outFile.name}.part")

        try {
            cleanupOldApks(context, keepVersionName = release.versionName)
            findCachedValidApk(context, release)?.let { cached ->
                val size = cached.length()
                onProgress(AppDownloadProgress(size, size, 1f, 0L))
                return@withContext Result.success(cached)
            }

            if (tmpFile.exists()) tmpFile.delete()

            val conn = openFollowingRedirects(release.apkDownloadUrl)
            try {
                val contentType = conn.contentType.orEmpty().lowercase(Locale.ENGLISH)
                if (contentType.contains("text/html")) {
                    throw IllegalStateException("Release asset unavailable (received web page instead of APK).")
                }

                val total = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
                var downloaded = 0L
                val startedAt = System.currentTimeMillis()
                var lastEmitAt = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitAt >= 120L || (total > 0L && downloaded >= total)) {
                                lastEmitAt = now
                                val elapsedSec = ((now - startedAt).coerceAtLeast(200L)) / 1000.0
                                val speed = (downloaded / elapsedSec).toLong()
                                val frac = if (total > 0L) {
                                    (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                onProgress(AppDownloadProgress(downloaded, total, frac, speed))
                            }
                        }
                        output.flush()
                    }
                }

                if (total > 0L && downloaded < total) {
                    throw IllegalStateException("Download incomplete (${formatFileSize(downloaded)} of ${formatFileSize(total)}).")
                }
                if (downloaded < 100_000L || !hasZipMagicHeader(tmpFile)) {
                    throw IllegalStateException("Downloaded file is not a valid Android APK.")
                }
                if (!isValidSlotOneApk(context, tmpFile)) {
                    throw IllegalStateException("APK package verification failed. Try downloading from GitHub.")
                }

                if (outFile.exists()) outFile.delete()
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
                onProgress(AppDownloadProgress(downloaded, downloaded, 1f, 0L))
                Result.success(outFile)
            } finally {
                conn.disconnect()
            }
        } catch (cancel: CancellationException) {
            runCatching { tmpFile.delete() }
            throw cancel
        } catch (err: Throwable) {
            runCatching { tmpFile.delete() }
            Result.failure(err)
        }
    }

    private fun openFollowingRedirects(startUrl: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS) {
            val url = URL(currentUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "SlotOne-Android")
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
            }
            val code = conn.responseCode
            when (code) {
                HttpURLConnection.HTTP_MOVED_PERM,
                HttpURLConnection.HTTP_MOVED_TEMP,
                HttpURLConnection.HTTP_SEE_OTHER,
                307,
                308 -> {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        throw IllegalStateException("Redirect missing Location header (HTTP $code).")
                    }
                    currentUrl = URL(url, location).toString()
                }
                in 200..299 -> return conn
                else -> {
                    conn.disconnect()
                    throw IllegalStateException("Server returned HTTP $code while downloading update.")
                }
            }
        }
        throw IllegalStateException("Too many redirects while downloading update.")
    }

    private fun hasZipMagicHeader(file: File): Boolean = runCatching {
        FileInputStream(file).use { fis ->
            val header = ByteArray(4)
            fis.read(header) == 4 &&
                header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun isValidSlotOneApk(context: Context, apkFile: File): Boolean {
        if (!hasZipMagicHeader(apkFile)) return false
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0))
            } else {
                pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
            info != null && info.packageName == context.packageName
        }.getOrDefault(false)
    }

    fun launchApkInstaller(activity: Activity, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || !isValidSlotOneApk(activity, apkFile)) {
            return InstallLaunchResult.Failed("Downloaded APK is missing or corrupted. Please download again.")
        }
        if (!activity.packageManager.canRequestPackageInstalls()) {
            return runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${activity.packageName}"),
                )
                activity.startActivity(permIntent)
                InstallLaunchResult.NeedsPermission
            }.getOrElse {
                InstallLaunchResult.Failed("Open Android Settings → Install unknown apps for SlotOne.")
            }
        }

        val apkUri = runCatching {
            FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", apkFile)
        }.getOrElse { err ->
            return InstallLaunchResult.Failed(err.message ?: "Unable to prepare installer URI.")
        }

        val primaryIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            activity.startActivity(primaryIntent)
            InstallLaunchResult.Launched
        }.getOrElse {
            @Suppress("DEPRECATION")
            val fallbackIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = apkUri
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                activity.startActivity(fallbackIntent)
                InstallLaunchResult.Launched
            }.getOrElse { err ->
                InstallLaunchResult.Failed(err.message ?: "Could not open Android package installer.")
            }
        }
    }

    fun openReleaseInBrowser(context: Context, url: String) {
        val target = url.ifBlank { LATEST_RELEASE_WEB }
        runCatching {
            CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(target))
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    /**
     * Parses raw GitHub Markdown release notes into clean headings and bullet lines
     * so the update sheet never displays raw `##`, `**`, or backtick clutter.
     */
    fun parseReleaseNotes(raw: String): List<ReleaseNoteBlock> {
        val blocks = mutableListOf<ReleaseNoteBlock>()
        var currentHeading: String? = null
        val currentItems = mutableListOf<String>()

        fun flush() {
            if (currentHeading != null || currentItems.isNotEmpty()) {
                blocks += ReleaseNoteBlock(currentHeading, currentItems.toList())
                currentHeading = null
                currentItems.clear()
            }
        }

        raw.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            if (trimmed.startsWith("#")) {
                flush()
                currentHeading = cleanInlineMarkdown(trimmed.trimStart('#').trim())
            } else if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ")) {
                val cleaned = cleanInlineMarkdown(trimmed.drop(2).trim())
                if (cleaned.isNotEmpty()) currentItems += cleaned
            } else {
                val cleaned = cleanInlineMarkdown(trimmed)
                if (cleaned.isNotEmpty()) currentItems += cleaned
            }
        }
        flush()
        return blocks
    }

    private fun cleanInlineMarkdown(text: String): String = text
        .replace(Regex("""\[([^\]]+)\]\([^)]+\)"""), "$1")
        .replace("**", "")
        .replace("__", "")
        .replace("`", "")
        .trim()

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.ENGLISH, "%.1f MB", mb)
        } else {
            val kb = bytes / 1024.0
            String.format(Locale.ENGLISH, "%.0f KB", kb)
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        val mbps = bytesPerSec / (1024.0 * 1024.0)
        return if (mbps >= 1.0) {
            String.format(Locale.ENGLISH, "%.1f MB/s", mbps)
        } else {
            val kbps = bytesPerSec / 1024.0
            String.format(Locale.ENGLISH, "%.0f KB/s", kbps)
        }
    }
}
