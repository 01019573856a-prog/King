package com.example.service

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.charset.Charset
import java.util.Locale

data class SrtCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

object SrtHelper {

    private val TIME_LINE_REGEX = Regex(
        """(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3}).*""",
    )

    fun parseSrt(rawContent: String): List<SrtCue> {
        val normalized = rawContent
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
        if (normalized.isBlank()) return emptyList()

        val source = if (normalized.startsWith("WEBVTT", ignoreCase = true)) {
            convertVttToSrt(normalized)
        } else {
            normalized
        }

        val blocks = source.split(Regex("""\n\s*\n+"""))
        val cues = mutableListOf<SrtCue>()
        var autoIndex = 1

        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue

            val timeLineIdx = lines.indexOfFirst { TIME_LINE_REGEX.matches(it.trim()) }
            if (timeLineIdx == -1) continue

            val match = TIME_LINE_REGEX.matchEntire(lines[timeLineIdx].trim()) ?: continue
            val startMs = parseTimestampMs(
                hours = match.groupValues[1].trimEnd(':').toLongOrNull() ?: 0L,
                minutes = match.groupValues[2].toLongOrNull() ?: 0L,
                seconds = match.groupValues[3].toLongOrNull() ?: 0L,
                millis = match.groupValues[4].toLongOrNull() ?: 0L,
            )
            val endMs = parseTimestampMs(
                hours = match.groupValues[5].trimEnd(':').toLongOrNull() ?: 0L,
                minutes = match.groupValues[6].toLongOrNull() ?: 0L,
                seconds = match.groupValues[7].toLongOrNull() ?: 0L,
                millis = match.groupValues[8].toLongOrNull() ?: 0L,
            )

            val explicitIndex = if (timeLineIdx > 0) lines[0].trim().toIntOrNull() else null
            val textLines = lines.drop(timeLineIdx + 1)
                .joinToString("\n") { stripHtmlTags(it) }
                .trim()

            if (textLines.isNotBlank() && endMs >= startMs) {
                cues.add(
                    SrtCue(
                        index = explicitIndex ?: autoIndex,
                        startMs = startMs,
                        endMs = endMs,
                        text = textLines,
                    ),
                )
                autoIndex++
            }
        }
        return cues
    }

    fun convertVttToSrt(vttContent: String): String {
        val normalized = vttContent
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        val blocks = normalized.split(Regex("""\n\s*\n+"""))
        val out = StringBuilder()
        var index = 1

        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val first = lines.first().trim()
            if (first.startsWith("WEBVTT", ignoreCase = true) ||
                first.startsWith("NOTE", ignoreCase = true) ||
                first.startsWith("STYLE", ignoreCase = true)
            ) {
                continue
            }

            val timeIdx = lines.indexOfFirst { TIME_LINE_REGEX.matches(it.trim()) }
            if (timeIdx == -1) continue

            val match = TIME_LINE_REGEX.matchEntire(lines[timeIdx].trim()) ?: continue
            val startH = match.groupValues[1].trimEnd(':').padStart(2, '0')
            val startM = match.groupValues[2]
            val startS = match.groupValues[3]
            val startMs = match.groupValues[4]

            val endH = match.groupValues[5].trimEnd(':').padStart(2, '0')
            val endM = match.groupValues[6]
            val endS = match.groupValues[7]
            val endMs = match.groupValues[8]

            val text = lines.drop(timeIdx + 1).joinToString("\n") { stripHtmlTags(it) }.trim()
            if (text.isNotBlank()) {
                out.append(index++).append('\n')
                out.append("$startH:$startM:$startS,$startMs --> $endH:$endM:$endS,$endMs").append('\n')
                out.append(text).append("\n\n")
            }
        }
        return out.toString().trim()
    }

    suspend fun loadSrtCues(context: Context, uri: Uri): List<SrtCue> = withContext(Dispatchers.IO) {
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return@withContext emptyList()

        val text = decodeSubtitleBytes(bytes)
        parseSrt(text)
    }

    fun decodeSubtitleBytes(bytes: ByteArray): String {
        val utf8 = bytes.toString(Charsets.UTF_8)
        return if (utf8.contains('\uFFFD')) {
            runCatching { String(bytes, Charset.forName("windows-1256")) }.getOrDefault(utf8)
        } else {
            utf8
        }
    }

    fun findActiveCue(cues: List<SrtCue>, positionMs: Long): SrtCue? {
        if (cues.isEmpty() || positionMs < 0L) return null
        return cues.firstOrNull { positionMs in it.startMs..it.endMs }
    }

    fun formatTimestamp(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    private fun parseTimestampMs(hours: Long, minutes: Long, seconds: Long, millis: Long): Long =
        (hours * 3600L + minutes * 60L + seconds) * 1000L + millis

    private fun stripHtmlTags(line: String): String =
        line.replace(Regex("<[^>]+>"), "").trim()
}
