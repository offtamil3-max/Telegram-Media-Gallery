package com.offtamil.telegrammediagallery.data.telegram

import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.domain.model.TelegramChat
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalTelegramStreamingServerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeTdLibGateway(private val mediaFile: File) : TdLibGateway {
        override val authorizationState: StateFlow<TelegramAuthState> =
            MutableStateFlow(TelegramAuthState.Ready)
        override val authError: StateFlow<String?> = MutableStateFlow(null)
        override val chatMessages: StateFlow<List<TelegramMessage>> = MutableStateFlow(emptyList())
        override val downloadedFiles: StateFlow<Map<Int, String>> = MutableStateFlow(emptyMap())
        override val activeChatId: StateFlow<Long?> = MutableStateFlow(null)
        override val chats: StateFlow<List<TelegramChat>> = MutableStateFlow(emptyList())

        val requestedRanges = mutableListOf<Pair<Long, Long>>()

        override suspend fun initialize(parameters: TdLibParameters) = Unit
        override suspend fun retryInitialization() = Unit
        override suspend fun setPhoneNumber(phoneNumber: String) = Unit
        override suspend fun checkAuthenticationCode(code: String) = Unit
        override suspend fun checkAuthenticationPassword(password: String) = Unit
        override suspend fun openChat(chatId: Long, limit: Int) = Unit
        override suspend fun refreshActiveChat() = Unit
        override suspend fun downloadMedia(fileId: Int) = Unit
        override suspend fun downloadMediaAndAwait(fileId: Int, timeoutMs: Long): String? = null
        override suspend fun resolveMessage(chatId: Long, messageId: Long): TelegramMessage? = null
        override fun deleteTemporaryMedia(fileId: Int) = Unit
        override suspend fun loadMoreMessages(limit: Int) = Unit
        override suspend fun loadMoreChats(limit: Int) = Unit
        override suspend fun close() = Unit

        override fun downloadMediaRangeBlocking(fileId: Int, offset: Long, limit: Long): File? {
            requestedRanges += offset to limit
            return mediaFile
        }
    }

    @Test
    fun `serves multi-segment byte ranges and sanitizes null mime type`() {
        val totalBytes = 600 * 1024
        val payload = ByteArray(totalBytes) { index -> (index % 251).toByte() }
        val file = tempFolder.newFile("sample.mkv").apply { writeBytes(payload) }
        val gateway = FakeTdLibGateway(file)

        LocalTelegramStreamingServer(
            gateway = gateway,
            fileId = 42,
            fileSizeBytes = totalBytes.toLong(),
            mimeType = "null",
        ).use { server ->
            val url = server.start()

            // Byte range crossing the 512 KiB segment boundary.
            val start = 510 * 1024
            val end = 520 * 1024 - 1
            val conn = (URL("$url?ignored=1").openConnection() as HttpURLConnection).apply {
                setRequestProperty("Range", "bytes=$start-$end")
            }
            assertEquals(206, conn.responseCode)
            assertEquals("video/mp4", conn.contentType)
            assertEquals("bytes $start-$end/$totalBytes", conn.getHeaderField("Content-Range"))
            val body = conn.inputStream.readBytes()
            assertArrayEquals(payload.copyOfRange(start, end + 1), body)
            assertTrue(gateway.requestedRanges.size >= 2)
        }
    }

    @Test
    fun `returns 416 for unsatisfiable range and 404 for wrong token`() {
        val payload = ByteArray(1024) { 7 }
        val file = tempFolder.newFile("clip.mp4").apply { writeBytes(payload) }
        val gateway = FakeTdLibGateway(file)

        LocalTelegramStreamingServer(
            gateway = gateway,
            fileId = 99,
            fileSizeBytes = payload.size.toLong(),
            mimeType = "video/mp4",
        ).use { server ->
            val url = server.start()

            val badRange = (URL(url).openConnection() as HttpURLConnection).apply {
                setRequestProperty("Range", "bytes=5000-6000")
            }
            assertEquals(416, badRange.responseCode)

            val wrongPathUrl = url.substringBeforeLast('/') + "/wrong"
            val notFound = URL(wrongPathUrl).openConnection() as HttpURLConnection
            assertEquals(404, notFound.responseCode)
        }
    }
}
