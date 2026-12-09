package com.example.service

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import com.example.data.local.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream

object MediaStorageHelper {

    fun sanitizeFileName(rawTitle: String, extension: String): String {
        val cleaned = rawTitle
            .replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]+"), "_")
            .trim()
            .take(64)
            .ifBlank { "media_${System.currentTimeMillis()}" }
        val ext = extension.trimStart('.').lowercase().ifBlank { "mp4" }
        return if (cleaned.lowercase().endsWith(".$ext")) cleaned else "$cleaned.$ext"
    }

    fun inferExtension(url: String, mimeType: String?, mediaType: MediaType): String {
        if (mediaType == MediaType.SUBTITLE) return "srt"

        val fromMime = mimeType?.let {
            runCatching {
                MimeTypeMap.getSingleton().getExtensionFromMimeType(it.substringBefore(';').trim())
            }.getOrNull()
        }
        if (!fromMime.isNullOrBlank()) return fromMime

        val cleanUrl = url.substringBefore('?').substringBefore('#')
        val candidate = cleanUrl.substringAfterLast('.', "").lowercase()
        if (candidate in listOf("mp4", "mkv", "webm", "mov", "3gp", "mp3", "m4a", "aac", "ogg", "wav", "jpg", "jpeg", "png", "webp", "srt")) {
            return candidate
        }
        return when (mediaType) {
            MediaType.AUDIO -> "mp3"
            MediaType.IMAGE -> "jpg"
            MediaType.SUBTITLE -> "srt"
            MediaType.VIDEO, MediaType.STATUS -> "mp4"
        }
    }

    fun getTempPartialFile(context: Context, id: String): File {
        val dir = File(context.filesDir, "partial_downloads").apply { if (!exists()) mkdirs() }
        return File(dir, "$id.part")
    }

    suspend fun saveFileToPublicMediaStore(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String,
        mediaType: MediaType,
    ): String = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val (collection, relativePath) = when (mediaType) {
                MediaType.VIDEO, MediaType.STATUS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/MediaFlow"
                MediaType.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MUSIC}/MediaFlow"
                MediaType.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/MediaFlow"
                MediaType.SUBTITLE -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/MediaFlow"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val itemUri = resolver.insert(collection, values)
                ?: return@withContext saveFallbackAppFile(context, sourceFile, fileName)

            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                    }
                }
                val finalizeValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(itemUri, finalizeValues, null, null)
                sourceFile.delete()
                itemUri.toString()
            } catch (e: Exception) {
                runCatching { resolver.delete(itemUri, null, null) }
                saveFallbackAppFile(context, sourceFile, fileName)
            }
        } else {
            saveFallbackAppFile(context, sourceFile, fileName)
        }
    }

    suspend fun copyContentUriToLibrary(
        context: Context,
        sourceUri: Uri,
        fileName: String,
        mimeType: String,
        mediaType: MediaType,
    ): Pair<String, Long> = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "import_${System.currentTimeMillis()}_$fileName")
        var copiedBytes = 0L
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            tempFile.outputStream().use { out ->
                copiedBytes = copyWithCount(input, out)
            }
        } ?: throw IllegalStateException("تعذر فتح الملف المحدد")

        val finalUri = saveFileToPublicMediaStore(
            context = context,
            sourceFile = tempFile,
            fileName = fileName,
            mimeType = mimeType,
            mediaType = mediaType,
        )
        finalUri to copiedBytes
    }

    private fun saveFallbackAppFile(context: Context, sourceFile: File, fileName: String): String {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val targetDir = File(baseDir, "MediaFlow").apply { if (!exists()) mkdirs() }
        val targetFile = File(targetDir, fileName)
        sourceFile.copyTo(targetFile, overwrite = true)
        sourceFile.delete()
        return Uri.fromFile(targetFile).toString()
    }

    private fun copyWithCount(input: InputStream, output: OutputStream): Long {
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            total += read
        }
        output.flush()
        return total
    }

    fun deleteMediaUri(context: Context, uriString: String?) {
        if (uriString.isNullOrBlank()) return
        runCatching {
            val uri = uriString.toUri()
            if (uri.scheme == "content") {
                context.contentResolver.delete(uri, null, null)
            } else if (uri.scheme == "file" && uri.path != null) {
                File(uri.path!!).delete()
            }
        }
    }
}
