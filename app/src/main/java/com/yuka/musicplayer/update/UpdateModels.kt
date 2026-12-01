package com.yuka.musicplayer.update

import java.io.File

data class ReleaseInfo(
    val tagName: String,
    val name: String,
    val changelog: String,
    val apkDownloadUrl: String,
    val apkSize: Long,
    val isPrerelease: Boolean,
    val publishedAt: String
)

sealed class UpdateCheckState {
    object Idle : UpdateCheckState()
    object Checking : UpdateCheckState()
    data class UpToDate(val currentVersion: String, val latestTag: String, val release: ReleaseInfo? = null) : UpdateCheckState()
    data class UpdateAvailable(val release: ReleaseInfo, val currentVersion: String) : UpdateCheckState()
    data class Error(val message: String) : UpdateCheckState()
}

sealed class DownloadState {
    object Idle : DownloadState()
    data class Downloading(val progress: Float, val downloadedBytes: Long, val totalBytes: Long) : DownloadState()
    data class ReadyToInstall(val apkFile: File) : DownloadState()
    data class Error(val message: String) : DownloadState()
}
