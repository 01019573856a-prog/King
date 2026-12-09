package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class WhatsappStatusItem(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val isVideo: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
)

object WhatsAppStatusScanner {

    fun buildInitialStatusesUri(): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val encodedPath = Uri.encode("primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses")
            Uri.parse("content://com.android.externalstorage.documents/document/$encodedPath")
        } else {
            null
        }
    }

    fun persistTreePermission(context: Context, treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
    }

    suspend fun scanStatuses(context: Context, treeUriString: String?): List<WhatsappStatusItem> =
        withContext(Dispatchers.IO) {
            if (treeUriString.isNullOrBlank()) return@withContext emptyList()
            val treeUri = treeUriString.toUri()
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
            if (!root.canRead()) return@withContext emptyList()

            val targetDir = findStatusesFolder(root) ?: root
            targetDir.listFiles()
                .asSequence()
                .filter { it.isFile && it.name != ".nomedia" }
                .mapNotNull { file ->
                    val name = file.name ?: return@mapNotNull null
                    val lower = name.lowercase()
                    val isVideo = lower.endsWith(".mp4") || lower.endsWith(".3gp") || lower.endsWith(".mkv") || lower.endsWith(".webm")
                    val isImage = lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")
                    if (!isVideo && !isImage) return@mapNotNull null

                    val mime = file.type ?: if (isVideo) "video/mp4" else "image/jpeg"
                    WhatsappStatusItem(
                        uri = file.uri,
                        name = name,
                        mimeType = mime,
                        isVideo = isVideo,
                        sizeBytes = file.length(),
                        lastModified = file.lastModified(),
                    )
                }
                .sortedByDescending { it.lastModified }
                .toList()
        }

    private fun findStatusesFolder(dir: DocumentFile): DocumentFile? {
        if (dir.name.equals(".Statuses", ignoreCase = true)) return dir
        dir.findFile(".Statuses")?.takeIf { it.isDirectory }?.let { return it }
        dir.findFile("Media")?.findFile(".Statuses")?.takeIf { it.isDirectory }?.let { return it }
        dir.findFile("WhatsApp")?.findFile("Media")?.findFile(".Statuses")?.takeIf { it.isDirectory }?.let { return it }
        return null
    }
}
