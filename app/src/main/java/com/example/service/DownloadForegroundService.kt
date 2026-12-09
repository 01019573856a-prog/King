package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.MediaFlowApp
import com.example.R
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class DownloadForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pausedIds = ConcurrentHashMap.newKeySet<String>()
    private val canceledIds = ConcurrentHashMap.newKeySet<String>()

    private lateinit var downloadDao: DownloadDao
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        val app = application as MediaFlowApp
        downloadDao = app.database.downloadDao()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val downloadId = intent?.getStringExtra(EXTRA_DOWNLOAD_ID)

        if (downloadId == null) {
            stopSelfIfIdle()
            return START_NOT_STICKY
        }

        when (action) {
            ACTION_START -> {
                pausedIds.remove(downloadId)
                canceledIds.remove(downloadId)
                promoteToForeground("جارٍ الاتصال السريع...", 0, true)
                startOrResumeJob(downloadId)
            }
            ACTION_PAUSE -> {
                pausedIds.add(downloadId)
                activeJobs[downloadId]?.cancel()
                serviceScope.launch {
                    downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED, null)
                    updateSummaryNotification()
                    stopSelfIfIdle()
                }
            }
            ACTION_CANCEL -> {
                canceledIds.add(downloadId)
                activeJobs[downloadId]?.cancel()
                cleanupTempFiles(downloadId)
                serviceScope.launch {
                    downloadDao.deleteById(downloadId)
                    updateSummaryNotification()
                    stopSelfIfIdle()
                }
            }
        }

        return START_NOT_STICKY
    }

    private fun startOrResumeJob(downloadId: String) {
        if (activeJobs.containsKey(downloadId)) return

        val job = serviceScope.launch {
            try {
                val item = downloadDao.getById(downloadId) ?: return@launch
                val app = application as MediaFlowApp

                if (app.preferences.wifiOnlyFlow.first() && !isWifiConnected()) {
                    downloadDao.updateStatus(
                        downloadId,
                        DownloadStatus.PAUSED,
                        "في انتظار اتصال Wi-Fi حسب الإعدادات",
                    )
                    return@launch
                }

                executeTurboDownload(item, app.downloadOkHttpClient)
            } catch (e: CancellationException) {
                if (pausedIds.contains(downloadId)) {
                    downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED, null)
                }
            } catch (e: Exception) {
                downloadDao.updateStatus(
                    downloadId,
                    DownloadStatus.FAILED,
                    e.message ?: "تعذر إكمال التحميل، تحقق من الاتصال أو الرابط",
                )
            } finally {
                activeJobs.remove(downloadId)
                updateSummaryNotification()
                stopSelfIfIdle()
            }
        }
        activeJobs[downloadId] = job
    }

    private data class ProbeMeta(
        val totalBytes: Long,
        val supportsRange: Boolean,
        val mimeType: String?,
    )

    private fun probeRemoteFile(client: OkHttpClient, item: DownloadEntity): ProbeMeta? {
        val req = buildBaseRequest(item).head().build()
        return runCatching {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val length = res.header("Content-Length")?.toLongOrNull() ?: -1L
                val acceptRanges = res.header("Accept-Ranges")?.lowercase().orEmpty()
                val supportsRange = acceptRanges.contains("bytes") && length > 0L
                val mime = res.header("Content-Type")
                    ?.substringBefore(';')
                    ?.trim()
                    ?.takeIf { it.contains('/') && !it.startsWith("text/") }
                ProbeMeta(length, supportsRange, mime)
            }
        }.getOrNull()
    }

    private suspend fun executeTurboDownload(item: DownloadEntity, client: OkHttpClient) {
        val partialFile = MediaStorageHelper.getTempPartialFile(this, item.id)
        val chunk0Exists = getChunkFile(item.id, 0).exists()
        val probe = if (!partialFile.exists() || chunk0Exists) probeRemoteFile(client, item) else null

        val knownTotal = probe?.totalBytes?.takeIf { it > 0L } ?: item.totalBytes
        val canParallelize = (probe?.supportsRange == true || chunk0Exists) &&
            knownTotal >= MIN_PARALLEL_BYTES &&
            !partialFile.exists()

        val detectedMime: String
        val finalTotalBytes: Long
        val finalDownloadedBytes: Long

        if (canParallelize) {
            val (downloaded, total, mime) = executeParallelSegmentedDownload(
                item = item,
                client = client,
                totalBytes = knownTotal,
                fallbackMime = probe?.mimeType ?: item.mimeType,
                partialFile = partialFile,
            )
            finalDownloadedBytes = downloaded
            finalTotalBytes = total
            detectedMime = mime
        } else {
            val (downloaded, total, mime) = executeSingleStreamWithRetry(
                item = item,
                client = client,
                partialFile = partialFile,
                knownTotal = knownTotal,
                fallbackMime = probe?.mimeType ?: item.mimeType,
            )
            finalDownloadedBytes = downloaded
            finalTotalBytes = total
            detectedMime = mime
        }

        if (item.mediaType == com.example.data.local.MediaType.SUBTITLE && partialFile.exists()) {
            val rawBytes = partialFile.readBytes()
            val decoded = SrtHelper.decodeSubtitleBytes(rawBytes)
            if (decoded.trimStart('\uFEFF', ' ', '\n', '\r').startsWith("WEBVTT", ignoreCase = true)) {
                val srtText = SrtHelper.convertVttToSrt(decoded)
                partialFile.writeText(srtText, Charsets.UTF_8)
            }
        }

        val savedUri = MediaStorageHelper.saveFileToPublicMediaStore(
            context = this,
            sourceFile = partialFile,
            fileName = item.fileName,
            mimeType = detectedMime,
            mediaType = item.mediaType,
        )

        cleanupChunkFiles(item.id)
        downloadDao.markCompleted(
            id = item.id,
            localUri = savedUri,
            bytesDownloaded = finalDownloadedBytes,
            totalBytes = finalTotalBytes,
        )
        postCompletionNotification(item.title, item.id.hashCode())
    }

    private suspend fun executeParallelSegmentedDownload(
        item: DownloadEntity,
        client: OkHttpClient,
        totalBytes: Long,
        fallbackMime: String,
        partialFile: File,
    ): Triple<Long, Long, String> = coroutineScope {
        val segments = SEGMENT_COUNT
        val segmentSize = totalBytes / segments
        val chunkFiles = List(segments) { idx -> getChunkFile(item.id, idx) }
        val totalDownloaded = AtomicLong(chunkFiles.sumOf { if (it.exists()) it.length() else 0L })

        downloadDao.updateProgress(
            id = item.id,
            status = DownloadStatus.DOWNLOADING,
            bytesDownloaded = totalDownloaded.get(),
            totalBytes = totalBytes,
            speed = 0L,
        )

        // Launch progress reporter coroutine decoupled from I/O hot loop (zero jank)
        val monitorJob = launch {
            var lastBytes = totalDownloaded.get()
            var lastSpeedSample = System.currentTimeMillis()
            var smoothedSpeed = 0L
            var lastNotifTime = 0L

            while (isActive) {
                delay(500L)
                val now = System.currentTimeMillis()
                val currentBytes = totalDownloaded.get()
                val deltaBytes = (currentBytes - lastBytes).coerceAtLeast(0L)
                val elapsed = (now - lastSpeedSample).coerceAtLeast(1L)
                val instantSpeed = (deltaBytes * 1000L) / elapsed
                smoothedSpeed = if (smoothedSpeed == 0L) instantSpeed else ((smoothedSpeed * 3 + instantSpeed * 2) / 5)
                lastBytes = currentBytes
                lastSpeedSample = now

                downloadDao.updateProgress(
                    id = item.id,
                    status = DownloadStatus.DOWNLOADING,
                    bytesDownloaded = currentBytes,
                    totalBytes = totalBytes,
                    speed = smoothedSpeed,
                )

                if (now - lastNotifTime >= 1000L) {
                    lastNotifTime = now
                    val percent = ((currentBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                    promoteToForeground(item.title, percent, false)
                }
            }
        }

        try {
            val mimeResults = (0 until segments).map { idx ->
                val start = idx * segmentSize
                val end = if (idx == segments - 1) totalBytes - 1 else ((idx + 1) * segmentSize) - 1
                async(Dispatchers.IO) {
                    downloadChunkWithRetry(
                        item = item,
                        client = client,
                        chunkFile = chunkFiles[idx],
                        rangeStart = start,
                        rangeEnd = end,
                        totalCounter = totalDownloaded,
                    )
                }
            }.awaitAll()

            monitorJob.cancel()

            // Merge chunks sequentially into partialFile with 128 KB buffer
            BufferedOutputStream(FileOutputStream(partialFile, false), IO_BUFFER_SIZE).use { out ->
                val mergeBuf = ByteArray(IO_BUFFER_SIZE)
                chunkFiles.forEach { chunk ->
                    chunk.inputStream().use { input ->
                        while (true) {
                            val read = input.read(mergeBuf)
                            if (read == -1) break
                            out.write(mergeBuf, 0, read)
                        }
                    }
                    chunk.delete()
                }
                out.flush()
            }

            val resolvedMime = mimeResults.firstOrNull { !it.isNullOrBlank() } ?: fallbackMime
            Triple(totalDownloaded.get(), totalBytes, resolvedMime)
        } finally {
            monitorJob.cancel()
        }
    }

    private suspend fun downloadChunkWithRetry(
        item: DownloadEntity,
        client: OkHttpClient,
        chunkFile: File,
        rangeStart: Long,
        rangeEnd: Long,
        totalCounter: AtomicLong,
    ): String? {
        val expectedLength = (rangeEnd - rangeStart) + 1L
        var lastError: Exception? = null

        for (attempt in 0 until MAX_RETRIES) {
            if (pausedIds.contains(item.id) || canceledIds.contains(item.id)) {
                throw CancellationException("Download interrupted by user")
            }

            val existingChunkLen = if (chunkFile.exists()) chunkFile.length() else 0L
            if (existingChunkLen >= expectedLength) {
                return null
            }

            val currentStart = rangeStart + existingChunkLen
            val req = buildBaseRequest(item)
                .header("Range", "bytes=$currentStart-$rangeEnd")
                .build()

            try {
                client.newCall(req).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        if (response.code in 500..599) {
                            throw IOException("خطأ مؤقت من الخادم (${response.code})")
                        }
                        throw IllegalStateException("خطأ من الخادم (${response.code})")
                    }

                    val body = response.body ?: throw IOException("استجابة فارغة من الخادم")
                    val append = response.code == 206 && existingChunkLen > 0L
                    if (!append && existingChunkLen > 0L) {
                        totalCounter.addAndGet(-existingChunkLen)
                    }

                    BufferedOutputStream(FileOutputStream(chunkFile, append), IO_BUFFER_SIZE).use { out ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(STREAM_BUFFER_SIZE)
                            while (true) {
                                if (pausedIds.contains(item.id) || canceledIds.contains(item.id)) {
                                    throw CancellationException("Download interrupted by user")
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                out.write(buffer, 0, read)
                                totalCounter.addAndGet(read.toLong())
                            }
                            out.flush()
                        }
                    }

                    return response.header("Content-Type")
                        ?.substringBefore(';')
                        ?.trim()
                        ?.takeIf { it.contains('/') && !it.startsWith("text/") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < MAX_RETRIES - 1 && e !is IllegalStateException) {
                    delay(600L * (attempt + 1))
                } else {
                    throw e
                }
            }
        }
        throw lastError ?: IOException("تعذر إكمال التحميل")
    }

    private suspend fun executeSingleStreamWithRetry(
        item: DownloadEntity,
        client: OkHttpClient,
        partialFile: File,
        knownTotal: Long,
        fallbackMime: String,
    ): Triple<Long, Long, String> {
        var lastError: Exception? = null

        for (attempt in 0 until MAX_RETRIES) {
            if (pausedIds.contains(item.id) || canceledIds.contains(item.id)) {
                throw CancellationException("Download interrupted by user")
            }

            val existingLength = if (partialFile.exists()) partialFile.length() else 0L
            val requestBuilder = buildBaseRequest(item)
            if (existingLength > 0L) {
                requestBuilder.header("Range", "bytes=$existingLength-")
            }

            downloadDao.updateProgress(
                id = item.id,
                status = DownloadStatus.DOWNLOADING,
                bytesDownloaded = existingLength,
                totalBytes = knownTotal,
                speed = 0L,
            )

            try {
                client.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        if (response.code == 416 && existingLength > 0L) {
                            partialFile.delete()
                            continue
                        }
                        if (response.code in 500..599) {
                            throw IOException("خطأ مؤقت من الخادم (${response.code})")
                        }
                        throw IllegalStateException("خطأ من الخادم (${response.code})")
                    }

                    val body = response.body ?: throw IOException("لم يُرجع الخادم بيانات قابلة للتحميل")
                    val isAppend = response.code == 206 && existingLength > 0L
                    val contentLength = body.contentLength()
                    val totalBytes = when {
                        isAppend && contentLength > 0L -> existingLength + contentLength
                        contentLength > 0L -> contentLength
                        else -> knownTotal
                    }

                    var downloaded = if (isAppend) existingLength else 0L
                    var lastDbUpdate = System.currentTimeMillis()
                    var lastNotifTime = 0L
                    var lastSpeedSampleTime = lastDbUpdate
                    var bytesSinceLastSample = 0L
                    var smoothedSpeed = 0L

                    BufferedOutputStream(FileOutputStream(partialFile, isAppend), IO_BUFFER_SIZE).use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(STREAM_BUFFER_SIZE)
                            while (true) {
                                if (pausedIds.contains(item.id) || canceledIds.contains(item.id)) {
                                    throw CancellationException("Download interrupted by user")
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                bytesSinceLastSample += read

                                val now = System.currentTimeMillis()
                                val speedElapsed = now - lastSpeedSampleTime
                                if (speedElapsed >= 700L) {
                                    val instantSpeed = (bytesSinceLastSample * 1000L) / speedElapsed.coerceAtLeast(1L)
                                    smoothedSpeed = if (smoothedSpeed == 0L) instantSpeed else ((smoothedSpeed * 3 + instantSpeed * 2) / 5)
                                    lastSpeedSampleTime = now
                                    bytesSinceLastSample = 0L
                                }

                                if (now - lastDbUpdate >= 500L) {
                                    lastDbUpdate = now
                                    downloadDao.updateProgress(
                                        id = item.id,
                                        status = DownloadStatus.DOWNLOADING,
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalBytes,
                                        speed = smoothedSpeed,
                                    )
                                    if (now - lastNotifTime >= 1000L) {
                                        lastNotifTime = now
                                        val percent = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt() else 0
                                        promoteToForeground(
                                            title = item.title,
                                            progress = percent.coerceIn(0, 100),
                                            indeterminate = totalBytes <= 0L,
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    val detectedMime = response.header("Content-Type")
                        ?.substringBefore(';')
                        ?.trim()
                        ?.takeIf { it.contains('/') && !it.startsWith("text/") }
                        ?: fallbackMime

                    val finalTotal = if (totalBytes > 0L) totalBytes else downloaded
                    return Triple(downloaded, finalTotal, detectedMime)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < MAX_RETRIES - 1 && e !is IllegalStateException) {
                    delay(700L * (attempt + 1))
                } else {
                    throw e
                }
            }
        }
        throw lastError ?: IOException("تعذر إكمال التحميل")
    }

    private fun buildBaseRequest(item: DownloadEntity): Request.Builder {
        return Request.Builder()
            .url(item.mediaUrl)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
            )
            .apply {
                if (item.sourceUrl.startsWith("http")) {
                    header("Referer", item.sourceUrl)
                }
            }
    }

    private fun getChunkFile(id: String, index: Int): File {
        val base = MediaStorageHelper.getTempPartialFile(this, id)
        return File(base.parentFile, "${base.name}.$index")
    }

    private fun cleanupChunkFiles(id: String) {
        for (i in 0 until SEGMENT_COUNT) {
            getChunkFile(id, i).delete()
        }
    }

    private fun cleanupTempFiles(id: String) {
        MediaStorageHelper.getTempPartialFile(this, id).delete()
        cleanupChunkFiles(id)
    }

    private fun promoteToForeground(title: String, progress: Int, indeterminate: Boolean) {
        val notification = buildProgressNotification(title, progress, indeterminate)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, FOREGROUND_NOTIFICATION_ID, notification, fgType)
    }

    private fun buildProgressNotification(title: String, progress: Int, indeterminate: Boolean): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val activeCount = activeJobs.size.coerceAtLeast(1)
        val subtitle = if (indeterminate) "جارٍ التحميل..." else "$progress% • $activeCount ملف نشط"

        return NotificationCompat.Builder(this, MediaFlowApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun postCompletionNotification(title: String, notifId: Int) {
        val pendingIntent = PendingIntent.getActivity(
            this,
            notifId,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_DOWNLOADS, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, MediaFlowApp.CHANNEL_COMPLETED)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("اكتمل التحميل")
            .setContentText(title)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        notificationManager.notify(notifId, notification)
    }

    private fun updateSummaryNotification() {
        if (activeJobs.isEmpty()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    private fun stopSelfIfIdle() {
        if (activeJobs.isEmpty()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun isWifiConnected(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.START_DOWNLOAD"
        const val ACTION_PAUSE = "com.example.action.PAUSE_DOWNLOAD"
        const val ACTION_CANCEL = "com.example.action.CANCEL_DOWNLOAD"
        const val EXTRA_DOWNLOAD_ID = "extra_download_id"
        const val EXTRA_OPEN_DOWNLOADS = "extra_open_downloads"
        private const val FOREGROUND_NOTIFICATION_ID = 1001
        private const val SEGMENT_COUNT = 4
        private const val MIN_PARALLEL_BYTES = 1_500_000L
        private const val STREAM_BUFFER_SIZE = 64 * 1024
        private const val IO_BUFFER_SIZE = 128 * 1024
        private const val MAX_RETRIES = 3
    }
}
