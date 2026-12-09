package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import com.example.data.local.BookmarkDao
import com.example.data.local.BookmarkEntity
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.data.local.MediaType
import com.example.service.DownloadForegroundService
import com.example.service.MediaStorageHelper
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class DownloadRepository(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val bookmarkDao: BookmarkDao,
) {
    val allDownloads: Flow<List<DownloadEntity>> = downloadDao.observeAllDownloads()
    val activeDownloads: Flow<List<DownloadEntity>> = downloadDao.observeActiveDownloads()
    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeBookmarks()

    suspend fun enqueueDownload(
        title: String,
        sourceUrl: String,
        mediaUrl: String,
        thumbnailUrl: String?,
        mediaType: MediaType,
        mimeType: String,
        qualityLabel: String,
        sourcePlatform: String,
        estimatedBytes: Long = -1L,
    ): String {
        val id = UUID.randomUUID().toString()
        val ext = MediaStorageHelper.inferExtension(mediaUrl, mimeType, mediaType)
        val fileName = MediaStorageHelper.sanitizeFileName(title, ext)
        val entity = DownloadEntity(
            id = id,
            title = title.ifBlank { fileName },
            sourceUrl = sourceUrl,
            mediaUrl = mediaUrl,
            thumbnailUrl = thumbnailUrl,
            mediaType = mediaType,
            mimeType = mimeType,
            qualityLabel = qualityLabel,
            sourcePlatform = sourcePlatform,
            status = DownloadStatus.QUEUED,
            totalBytes = estimatedBytes,
            fileName = fileName,
        )
        downloadDao.upsert(entity)
        startDownloadService(id)
        return id
    }

    suspend fun importSharedMedia(
        sourceUri: Uri,
        titleHint: String?,
        mimeTypeHint: String?,
        sourcePlatform: String = "مشاركة",
        isWhatsappStatus: Boolean = false,
    ): DownloadEntity {
        val displayName = queryDisplayName(sourceUri) ?: titleHint ?: "media_${System.currentTimeMillis()}"
        val rawMime = mimeTypeHint ?: context.contentResolver.getType(sourceUri) ?: "video/mp4"
        val lowerName = displayName.lowercase()
        val isSub = !isWhatsappStatus && (
            rawMime.contains("subrip", ignoreCase = true) ||
                rawMime.contains("vtt", ignoreCase = true) ||
                lowerName.endsWith(".srt") ||
                lowerName.endsWith(".vtt")
            )

        val resolvedMime = if (isSub) "application/x-subrip" else rawMime
        val mediaType = when {
            isWhatsappStatus -> MediaType.STATUS
            isSub -> MediaType.SUBTITLE
            resolvedMime.startsWith("audio/") -> MediaType.AUDIO
            resolvedMime.startsWith("image/") -> MediaType.IMAGE
            else -> MediaType.VIDEO
        }
        val ext = MediaStorageHelper.inferExtension(displayName, resolvedMime, mediaType)
        val fileName = MediaStorageHelper.sanitizeFileName(displayName.substringBeforeLast('.'), ext)

        val (savedUri, byteCount) = MediaStorageHelper.copyContentUriToLibrary(
            context = context,
            sourceUri = sourceUri,
            fileName = fileName,
            mimeType = resolvedMime,
            mediaType = mediaType,
        )

        val qualityLabel = when {
            isWhatsappStatus -> "حالة واتساب"
            isSub -> "ترجمة SRT"
            else -> ext.uppercase()
        }

        val entity = DownloadEntity(
            id = UUID.randomUUID().toString(),
            title = displayName.substringBeforeLast('.').ifBlank { fileName },
            sourceUrl = sourceUri.toString(),
            mediaUrl = sourceUri.toString(),
            mediaType = mediaType,
            mimeType = resolvedMime,
            qualityLabel = qualityLabel,
            sourcePlatform = sourcePlatform,
            status = DownloadStatus.COMPLETED,
            bytesDownloaded = byteCount,
            totalBytes = byteCount,
            localUri = savedUri,
            fileName = fileName,
            completedAt = System.currentTimeMillis(),
        )
        downloadDao.upsert(entity)
        return entity
    }

    fun pauseDownload(id: String) {
        val intent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_PAUSE
            putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, id)
        }
        context.startService(intent)
    }

    fun resumeDownload(id: String) {
        startDownloadService(id)
    }

    suspend fun deleteDownload(entity: DownloadEntity) {
        if (entity.status == DownloadStatus.DOWNLOADING || entity.status == DownloadStatus.QUEUED) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = DownloadForegroundService.ACTION_CANCEL
                putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, entity.id)
            }
            context.startService(intent)
        }
        MediaStorageHelper.getTempPartialFile(context, entity.id).let { partial ->
            partial.delete()
            for (i in 0 until 4) {
                java.io.File(partial.parentFile, "${partial.name}.$i").delete()
            }
        }
        MediaStorageHelper.deleteMediaUri(context, entity.localUri)
        downloadDao.deleteById(entity.id)
    }

    suspend fun clearCompletedHistory() {
        downloadDao.clearCompletedHistory()
    }

    suspend fun saveBookmark(url: String, title: String, category: String = "المتصفح") {
        bookmarkDao.insertBookmark(BookmarkEntity(url = url, title = title, category = category))
    }

    suspend fun removeBookmark(url: String) {
        bookmarkDao.deleteBookmark(url)
    }

    private fun startDownloadService(id: String) {
        val intent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_START
            putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, id)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull()
}
