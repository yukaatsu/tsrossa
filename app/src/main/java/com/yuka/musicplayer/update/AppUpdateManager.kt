package com.yuka.musicplayer.update

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object AppUpdateManager {
    private const val GITHUB_RELEASES_URL = "https://api.github.com/repos/yukaatsu/tsrossa/releases"
    private const val PROGRESS_EMIT_BYTES_THRESHOLD = 64L * 1024L
    private const val PROGRESS_EMIT_INTERVAL_MS = 50L

    /**
     * Checks GitHub releases for the latest valid release containing an APK.
     */
    suspend fun checkForUpdates(currentVersion: String): UpdateCheckState = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(GITHUB_RELEASES_URL)
            conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "tsrossa-updater")
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
            conn.connectTimeout = 10000
            conn.readTimeout = 10000

            val responseCode = conn.responseCode
            if (responseCode != 200) {
                return@withContext UpdateCheckState.Error("HTTP $responseCode: ${conn.responseMessage}")
            }

            val responseText = conn.inputStream.bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(responseText)
            if (jsonArray.length() == 0) {
                return@withContext UpdateCheckState.UpToDate(currentVersion, currentVersion)
            }

            val targetRelease = findLatestApkRelease(jsonArray)
                ?: return@withContext UpdateCheckState.Error("No valid release with APK asset found")

            if (isNewerVersion(targetRelease.tagName, currentVersion)) {
                UpdateCheckState.UpdateAvailable(targetRelease, currentVersion)
            } else {
                UpdateCheckState.UpToDate(currentVersion, targetRelease.tagName, targetRelease)
            }
        } catch (e: Exception) {
            UpdateCheckState.Error(e.message ?: "Failed to connect to update server")
        } finally {
            conn?.disconnect()
        }
    }

    private fun findLatestApkRelease(jsonArray: JSONArray): ReleaseInfo? {
        for (i in 0 until jsonArray.length()) {
            val relObj = jsonArray.getJSONObject(i)
            if (relObj.optBoolean("draft", false)) continue

            val tagName = relObj.optString("tag_name", "")
            val releaseName = relObj.optString("name", tagName)
            val body = relObj.optString("body", "")
            val isPrerelease = relObj.optBoolean("prerelease", false)
            val publishedAt = relObj.optString("published_at", "")

            val assets = relObj.optJSONArray("assets") ?: continue
            var apkUrl: String? = null
            var apkSize = 0L

            for (j in 0 until assets.length()) {
                val asset = assets.getJSONObject(j)
                val assetName = asset.optString("name", "")
                if (assetName.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", "")
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }

            if (apkUrl != null) {
                return ReleaseInfo(
                    tagName = tagName,
                    name = releaseName,
                    changelog = body,
                    apkDownloadUrl = apkUrl,
                    apkSize = apkSize,
                    isPrerelease = isPrerelease,
                    publishedAt = publishedAt
                )
            }
        }
        return null
    }

    /**
     * Downloads the APK file to the application cache with throttled progress updates.
     */
    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        expectedSize: Long,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            var currentUrl = downloadUrl
            var redirectCount = 0

            while (true) {
                val u = URL(currentUrl)
                conn = u.openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = true
                conn.requestMethod = "GET"
                conn.setRequestProperty("User-Agent", "tsrossa-updater")
                conn.connectTimeout = 15000
                conn.readTimeout = 30000

                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    if (location != null && redirectCount < 5) {
                        currentUrl = location
                        redirectCount++
                        conn.disconnect()
                        conn = null
                        continue
                    }
                }
                break
            }

            val activeConn = conn ?: return@withContext Result.failure(
                java.io.IOException("Failed to open update connection")
            )
            val totalBytes = if (activeConn.contentLengthLong > 0) activeConn.contentLengthLong else expectedSize
            val updateDir = File(context.cacheDir, "updates")
            if (!updateDir.exists()) updateDir.mkdirs()
            val apkFile = File(updateDir, "tsrossa-update.apk")
            if (apkFile.exists()) apkFile.delete()

            activeConn.inputStream.use { input ->
                FileOutputStream(apkFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var downloadedBytes = 0L
                    var lastEmittedBytes = 0L
                    var lastEmittedMs = System.currentTimeMillis()

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead
                        val nowMs = System.currentTimeMillis()
                        if ((downloadedBytes - lastEmittedBytes) >= PROGRESS_EMIT_BYTES_THRESHOLD ||
                            (nowMs - lastEmittedMs) >= PROGRESS_EMIT_INTERVAL_MS
                        ) {
                            val progress = if (totalBytes > 0) {
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            onProgress(progress, downloadedBytes, totalBytes)
                            lastEmittedBytes = downloadedBytes
                            lastEmittedMs = nowMs
                        }
                    }
                    val finalProgress = if (totalBytes > 0) {
                        (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else 1f
                    onProgress(finalProgress, downloadedBytes, totalBytes)
                    output.flush()
                }
            }

            if (totalBytes > 0 && apkFile.length() < totalBytes) {
                apkFile.delete()
                return@withContext Result.failure(
                    java.io.IOException("Incomplete APK download (${apkFile.length()} / $totalBytes bytes)")
                )
            }

            val packageInfo = context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            if (packageInfo == null || packageInfo.packageName != context.packageName) {
                apkFile.delete()
                return@withContext Result.failure(
                    java.io.IOException("Invalid or corrupt APK file downloaded (signature/package mismatch)")
                )
            }

            Result.success(apkFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean = ApkInstaller.canInstallPackages(context)

    fun openInstallPermissionSettings(context: Context) = ApkInstaller.openInstallPermissionSettings(context)

    fun installApk(context: Context, apkFile: File) = ApkInstaller.installApk(context, apkFile)

    fun comparePreReleaseSuffix(remote: String, current: String): Int =
        SemVerComparator.comparePreReleaseSuffix(remote, current)

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean =
        SemVerComparator.isNewerVersion(remoteTag, currentVersion)
}
