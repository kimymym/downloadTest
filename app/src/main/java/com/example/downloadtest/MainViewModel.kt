package com.example.downloadtest

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.core.database.getIntOrNull
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.downloadtest.model.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainViewModel: ViewModel() {
    private val _downloadStatus: MutableStateFlow<DownloadStatus> = MutableStateFlow(DownloadStatus.None)
    val downloadStatus = _downloadStatus.asStateFlow()

    fun hasPermissions(context: Context, vararg permissions: String): Boolean {
        for (p in permissions) {
            if (ContextCompat.checkSelfPermission(context, p) != PackageManager.PERMISSION_GRANTED) {
                return false
            }
        }
        return true
    }

    fun createFilePath(): String {
        val targetPath = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "downloadTest").apply {
            if (this.parentFile?.exists() == false) {
                this.parentFile?.mkdirs()
            }
        }

        return targetPath.absolutePath
    }

    fun startDownload(context: Context) {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: throw IllegalStateException("DownloadManager is null")

        val request = createDownloadRequest(
            //url = "https://live.staticflickr.com/7151/6760135001_6ee14f23cd_4k.jpg",
            url = "https://www.flickr.com/photo_download.gne?size=4k&id=6760135001&secret=6ee14f23cd",
            filepath = createFilePath()
        )
        val downloadId = manager.enqueue(request)
        observeDownloadStatus(manager, downloadId)
    }

    private fun createDownloadRequest(url: String, filepath: String): DownloadManager.Request {
        val uri = url.toUri()
        val filename = filepath.substringAfterLast("/")
        val newFilename = filename.ifBlank { uri.lastPathSegment } ?: ""
        val newFilePath = if (filename.isBlank()) filepath + newFilename else filepath

        return DownloadManager.Request(uri).apply {
            setTitle(newFilename)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)

            val mimeType =
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(MimeTypeMap.getFileExtensionFromUrl(uri.toString()))
            setMimeType(mimeType)

            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "/$newFilePath")

            // Android 16 다운로드 안정화 플래그 추가
            setAllowedNetworkTypes(DownloadManager.Request.NETWORK_MOBILE or DownloadManager.Request.NETWORK_WIFI)
            setAllowedOverMetered(true)       // 데이터 세이버 무시
            setAllowedOverRoaming(true)
            setRequiresCharging(false)        // 충전 여부 무시
            setRequiresDeviceIdle(false)      // Doze 모드 무시 (가장 중요)
        }
    }

    private fun observeDownloadStatus(downloadManager: DownloadManager, downloadId: Long) = viewModelScope.launch(Dispatchers.IO) {
        var startTimeMillis = System.currentTimeMillis()
        val timeoutMillis = TimeUnit.SECONDS.toMillis(5)

        while (true) {
            delay(300)

            val currentTimeMillis = System.currentTimeMillis()
            if (currentTimeMillis - startTimeMillis > timeoutMillis) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                downloadManager.query(query).use { cursor ->
                    if (cursor.moveToFirst()) {
                        val status = cursor.getIntOrNull(DownloadManager.COLUMN_STATUS)
                        val reason = cursor.getIntOrNull(DownloadManager.COLUMN_REASON)
                        if (status == DownloadManager.STATUS_SUCCESSFUL) {
                            return@use
                        }

                        _downloadStatus.update { DownloadStatus.Failed("Download timed out. Status: $status, Reason: $reason") }
                        return@launch
                        //throw IllegalStateException("Download timed out. Status: $status, Reason: $reason")
                    } else {
                        _downloadStatus.update { DownloadStatus.Failed("Download timed out. Cursor empty.") }
                        return@launch
                        //throw IllegalStateException("Download timed out. Cursor empty.")
                    }
                }
            }

            when (val status = queryDownloadStatus(downloadId, downloadManager)) {
                null -> continue

                is DownloadStatus.Progress -> {
                    if (downloadStatus.value is DownloadStatus.Progress && (downloadStatus.value as DownloadStatus.Progress).progress == status.progress) {
                        continue
                    } else {
                        _downloadStatus.update { status }
                        startTimeMillis = System.currentTimeMillis()
                    }
                }

                is DownloadStatus.Failed,
                is DownloadStatus.Success -> {
                    _downloadStatus.update { status }
                    return@launch
                }
                else -> {
                    continue
                }
            }
        }
    }

    private fun queryDownloadStatus(downloadId: Long, downloadManager: DownloadManager): DownloadStatus? {
        val query = DownloadManager.Query().setFilterById(downloadId)
        downloadManager.query(query).use { cursor ->
            val status = if (cursor.moveToFirst()) {
                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            } else {
                return null
            }

            return when (status) {
                DownloadManager.STATUS_FAILED -> {
                    val columnReason: Int = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                    val reasonCode: Int =
                        if (columnReason != -1) cursor.getInt(columnReason) else DownloadManager.ERROR_UNKNOWN

                    return DownloadStatus.Failed(reasonCode.toString())
                }

                DownloadManager.STATUS_SUCCESSFUL -> {
                    return DownloadStatus.Success
                }

                DownloadManager.STATUS_RUNNING -> {
                    val totalSizeBytes =
                        cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val bytesDownloadedSoFar = cursor.getLong(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),
                    )
                    if (totalSizeBytes > 0) {
                        return DownloadStatus.Progress(progress = (bytesDownloadedSoFar / totalSizeBytes).toInt())
                    } else {
                        return DownloadStatus.Progress(progress = 0)
                    }
                }

                else -> null
            }
        }
    }
}