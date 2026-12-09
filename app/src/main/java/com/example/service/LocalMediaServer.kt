package com.example.service

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

data class LocalServerStatus(
    val isRunning: Boolean = false,
    val serverUrl: String? = null,
    val port: Int = 8787,
    val lastError: String? = null,
)

class LocalMediaServer(
    private val context: Context,
    private val downloadDao: DownloadDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    private val _status = MutableStateFlow(LocalServerStatus())
    val status: StateFlow<LocalServerStatus> = _status.asStateFlow()

    fun start() {
        if (acceptJob?.isActive == true) return
        acceptJob = scope.launch {
            try {
                val socket = runCatching { ServerSocket(DEFAULT_PORT) }
                    .getOrElse { ServerSocket(0) }
                serverSocket = socket
                val port = socket.localPort
                val hostIp = resolveDeviceIpv4()
                _status.value = LocalServerStatus(
                    isRunning = true,
                    serverUrl = "http://$hostIp:$port",
                    port = port,
                    lastError = null,
                )

                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) {
                        handleClient(client)
                    }
                }
            } catch (e: Exception) {
                _status.value = LocalServerStatus(
                    isRunning = false,
                    serverUrl = null,
                    lastError = e.message,
                )
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        _status.value = LocalServerStatus(isRunning = false, serverUrl = null)
    }

    suspend fun measureInternetLatencyMs(client: OkHttpClient): Long? = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val req = Request.Builder()
            .url("https://www.google.com/generate_204")
            .head()
            .build()
        runCatching {
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful || res.code == 204) {
                    (System.currentTimeMillis() - start).coerceAtLeast(1L)
                } else null
            }
        }.getOrNull()
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { s ->
            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
            val requestLine = reader.readLine() ?: return
            var rangeHeader: String? = null
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) break
                if (line.startsWith("Range:", ignoreCase = true)) {
                    rangeHeader = line.substringAfter(':').trim()
                }
            }

            val path = requestLine.split(" ").getOrNull(1).orEmpty()
            val out = s.getOutputStream()

            if (path.startsWith("/stream/")) {
                val id = path.removePrefix("/stream/").substringBefore('?')
                serveMediaFile(id, rangeHeader, out)
            } else {
                serveLibraryIndex(out)
            }
        }
    }

    private suspend fun serveLibraryIndex(out: OutputStream) {
        val completed = downloadDao.observeAllDownloads().first()
            .filter { it.status == DownloadStatus.COMPLETED && !it.localUri.isNullOrBlank() }

        val itemsHtml = if (completed.isEmpty()) {
            "<p style='color:#94a3b8'>لا توجد ملفات مكتملة بعد.</p>"
        } else {
            completed.joinToString("\n") { item ->
                "<div style='background:#1e293b;padding:14px;border-radius:14px;margin-bottom:10px'>" +
                    "<div style='font-weight:bold;margin-bottom:6px'>${escapeHtml(item.title)}</div>" +
                    "<a href='/stream/${item.id}' style='color:#22d3ee;text-decoration:none'>تشغيل / تنزيل (${escapeHtml(item.qualityLabel)})</a>" +
                    "</div>"
            }
        }

        val html = """
            <!DOCTYPE html>
            <html lang="ar" dir="rtl">
            <head>
              <meta charset="utf-8"/>
              <meta name="viewport" content="width=device-width,initial-scale=1"/>
              <title>سيرفر الكينج المحلي</title>
            </head>
            <body style="background:#0b1120;color:#f8fafc;font-family:sans-serif;padding:20px;max-width:640px;margin:auto">
              <h2 style="color:#ff5a36">سيرفر الكينج للبث المحلي</h2>
              <p style="color:#94a3b8">شغّل أو نزّل ملفاتك مباشرة عبر شبكة Wi-Fi:</p>
              $itemsHtml
            </body>
            </html>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val headers = "HTTP/1.1 200 OK\r\n" +
            "Content-Type: text/html; charset=utf-8\r\n" +
            "Content-Length: ${html.size}\r\n" +
            "Connection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.write(html)
        out.flush()
    }

    private suspend fun serveMediaFile(id: String, rangeHeader: String?, out: OutputStream) {
        val item = downloadDao.getById(id)
        val uriString = item?.localUri
        if (item == null || uriString.isNullOrBlank()) {
            val notFound = "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
            out.write(notFound.toByteArray(Charsets.UTF_8))
            out.flush()
            return
        }

        val uri: Uri = uriString.toUri()
        val totalLen = item.bytesDownloaded.takeIf { it > 0L } ?: 0L
        var startOffset = 0L
        var isPartial = false

        if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=")) {
            val parsedStart = rangeHeader.removePrefix("bytes=").substringBefore('-').toLongOrNull()
            if (parsedStart != null && parsedStart > 0L && (totalLen <= 0L || parsedStart < totalLen)) {
                startOffset = parsedStart
                isPartial = true
            }
        }

        val statusLine = if (isPartial && totalLen > 0L) "HTTP/1.1 206 Partial Content" else "HTTP/1.1 200 OK"
        val remaining = if (totalLen > 0L) (totalLen - startOffset).coerceAtLeast(0L) else -1L
        val headerBuilder = StringBuilder()
            .append(statusLine).append("\r\n")
            .append("Content-Type: ").append(item.mimeType).append("\r\n")
            .append("Accept-Ranges: bytes\r\n")
        if (remaining >= 0L) {
            headerBuilder.append("Content-Length: ").append(remaining).append("\r\n")
        }
        if (isPartial && totalLen > 0L) {
            headerBuilder.append("Content-Range: bytes $startOffset-${totalLen - 1}/$totalLen\r\n")
        }
        headerBuilder.append("Connection: close\r\n\r\n")
        out.write(headerBuilder.toString().toByteArray(Charsets.UTF_8))

        context.contentResolver.openInputStream(uri)?.use { input ->
            if (startOffset > 0L) {
                var toSkip = startOffset
                while (toSkip > 0L) {
                    val skipped = input.skip(toSkip)
                    if (skipped <= 0L) break
                    toSkip -= skipped
                }
            }
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                out.write(buffer, 0, read)
            }
        }
        out.flush()
    }

    private fun resolveDeviceIpv4(): String {
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val ip = addr.hostAddress
                        if (!ip.isNullOrBlank()) return ip
                    }
                }
            }
        }
        return "127.0.0.1"
    }

    private fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    companion object {
        const val DEFAULT_PORT = 8787
    }
}
