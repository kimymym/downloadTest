package com.example.downloadtest.model

sealed class DownloadStatus {
    object None: DownloadStatus()
    object Success : DownloadStatus()
    data class Progress(val progress: Int) : DownloadStatus()
    data class Failed(val error: String) : DownloadStatus()
}