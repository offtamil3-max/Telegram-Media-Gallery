package com.offtamil.telegrammediagallery.data.telegram

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.math.min

/**
 * A loopback-only HTTP byte-range server for one authenticated TDLib media file.
 *
 * The server never exposes Telegram media to the LAN or the public Internet.
 * Each HTTP range is translated into bounded TDLib downloads and streamed
 * directly from TDLib's temporary local file to the requesting Media3 client.
 */
class LocalTelegramStreamingServer(
    private val gateway: TdLibGateway,
    private val fileId: Int,
    private val fileSizeBytes: Long,
    private val mimeType: String?,
) : Closeable {
    private val serverSocket = ServerSocket()
    private val executor = Executors.newCachedThreadPool { task ->
        Thread(task, "telegram-local-stream").apply { isDaemon = true }
    }
    private val accessToken = UUID.randomUUID().toString().replace("-", "")
    @Volatile private var closed = false

    val url: String
        get() = "http://127.0.0.1:${serverSocket.localPort}/$accessToken/$fileId"

    fun start(): String {
        if (fileId <= 0) throw IOException("Invalid Telegram video file")
        if (fileSizeBytes <= 0L) throw IOException("Telegram did not provide the video file size")
        serverSocket.reuseAddress = true
        serverSocket.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 8)
        executor.execute {
            while (!closed) {
                try {
                    val socket = serverSocket.accept()
                    executor.execute { handleClient(socket) }
                } catch (_: IOException) {
                    if (!closed) close()
                }
            }
        }
        return url
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            try {
                client.soTimeout = 20_000
                val input = BufferedInputStream(client.getInputStream())
                val output = BufferedOutputStream(client.getOutputStream())
                val requestLine = readLine(input) ?: return
                val requestParts = requestLine.split(' ')
                if (requestParts.size < 2) {
                    writeError(output, 400, "Bad Request")
                    return
                }
                val method = requestParts[0]
                val requestPath = requestParts[1]
                val headers = HashMap<String, String>()
                while (true) {
                    val line = readLine(input) ?: break
                    if (line.isEmpty()) break
                    val separator = line.indexOf(':')
                    if (separator > 0) {
                        headers[line.substring(0, separator).trim().lowercase()] =
                            line.substring(separator + 1).trim()
                    }
                }

                if (method != "GET" && method != "HEAD") {
                    writeError(output, 405, "Method Not Allowed")
                    return
                }
                val cleanPath = requestPath.substringBefore('?')
                if (cleanPath != "/$accessToken/$fileId") {
                    writeError(output, 404, "Not Found")
                    return
                }

                val rangeHeader = headers["range"]
                val range = parseRange(rangeHeader, fileSizeBytes)
                if (range == null) {
                    if (rangeHeader != null) {
                        output.write(
                            ("HTTP/1.1 416 Range Not Satisfiable\r\n" +
                                "Content-Range: bytes */$fileSizeBytes\r\n" +
                                "Content-Length: 0\r\nConnection: close\r\n\r\n").toByteArray()
                        )
                        output.flush()
                    } else {
                        writeError(output, 500, "Invalid media range")
                    }
                    return
                }

                val (start, end) = range
                val contentLength = end - start + 1L
                val status = if (rangeHeader == null) "200 OK" else "206 Partial Content"
                val resolvedMime = mimeType?.takeIf { it.isNotBlank() && it != "null" } ?: "video/mp4"
                val response = buildString {
                    append("HTTP/1.1 $status\r\n")
                    append("Content-Type: $resolvedMime\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    append("Content-Length: $contentLength\r\n")
                    if (rangeHeader != null) append("Content-Range: bytes $start-$end/$fileSizeBytes\r\n")
                    append("Cache-Control: no-store\r\n")
                    append("Connection: close\r\n\r\n")
                }
                output.write(response.toByteArray(Charsets.US_ASCII))
                output.flush()
                if (method == "HEAD") return

                streamRange(output, start, end)
                output.flush()
            } catch (_: Exception) {
                // A client may cancel a seek or close the player mid-range.
                // The next HTTP request will ask TDLib for the newly needed bytes.
            }
        }
    }

    private fun streamRange(output: BufferedOutputStream, start: Long, end: Long) {
        var cursor = start
        val segmentSize = SEGMENT_BYTES
        val buffer = ByteArray(32 * 1024)
        while (cursor <= end && !closed) {
            val segmentStart = (cursor / segmentSize) * segmentSize
            val segmentEndExclusive = min(segmentStart + segmentSize, fileSizeBytes)
            val segmentLength = segmentEndExclusive - segmentStart
            if (segmentLength <= 0L) throw IOException("Invalid Telegram segment boundary")

            val localFile = gateway.downloadMediaRangeBlocking(fileId, segmentStart, segmentLength)
                ?: throw IOException("Telegram could not provide byte range at $segmentStart")
            RandomAccessFile(localFile, "r").use { media ->
                media.seek(cursor)
                var remaining = min(segmentEndExclusive - cursor, end - cursor + 1L)
                while (remaining > 0L) {
                    val count = media.read(buffer, 0, min(buffer.size.toLong(), remaining).toInt())
                    if (count <= 0) throw IOException("Telegram video segment is incomplete")
                    output.write(buffer, 0, count)
                    remaining -= count
                    cursor += count
                }
            }
        }
    }

    private fun parseRange(header: String?, totalSize: Long): Pair<Long, Long>? {
        if (totalSize <= 0L) return null
        if (header == null) return 0L to (totalSize - 1L)
        if (!header.startsWith("bytes=")) return null
        val spec = header.removePrefix("bytes=").substringBefore(',')
        val dash = spec.indexOf('-')
        if (dash < 0) return null
        val left = spec.substring(0, dash).trim()
        val right = spec.substring(dash + 1).trim()
        return if (left.isEmpty()) {
            val suffixLength = right.toLongOrNull()?.takeIf { it > 0L } ?: return null
            val start = (totalSize - suffixLength).coerceAtLeast(0L)
            start to (totalSize - 1L)
        } else {
            val start = left.toLongOrNull()?.takeIf { it >= 0L && it < totalSize } ?: return null
            val end = if (right.isEmpty()) totalSize - 1L
            else right.toLongOrNull()?.takeIf { it >= start }?.coerceAtMost(totalSize - 1L) ?: return null
            start to end
        }
    }

    private fun readLine(input: BufferedInputStream): String? {
        val bytes = ArrayList<Byte>(128)
        while (bytes.size < MAX_HEADER_LINE_BYTES) {
            val value = input.read()
            if (value < 0) return if (bytes.isEmpty()) null else bytes.toByteArray().toString(Charsets.US_ASCII)
            if (value == 10) break
            if (value != 13) bytes.add(value.toByte())
        }
        if (bytes.size >= MAX_HEADER_LINE_BYTES) throw IOException("HTTP header line too long")
        return bytes.toByteArray().toString(Charsets.US_ASCII)
    }

    private fun writeError(output: BufferedOutputStream, code: Int, reason: String) {
        val body = reason.toByteArray(Charsets.UTF_8)
        output.write(
            ("HTTP/1.1 $code $reason\r\nContent-Type: text/plain; charset=utf-8\r\n" +
                "Content-Length: ${body.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII)
        )
        output.write(body)
        output.flush()
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { serverSocket.close() }
        executor.shutdownNow()
    }

    companion object {
        private const val SEGMENT_BYTES = 512L * 1024L
        private const val MAX_HEADER_LINE_BYTES = 8 * 1024
    }
}
