package com.offtamil.telegrammediagallery.data.telegram

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import java.io.RandomAccessFile

/** Reads Telegram video in bounded byte ranges instead of downloading the full file. */
class TdLibVideoDataSource(
    private val gateway: NativeTdLibGateway,
    private val fileId: Int,
    private val fileSize: Long,
) : BaseDataSource(false) {
    private var uri: Uri? = null
    private var position = 0L
    private var endPosition = C.LENGTH_UNSET.toLong()
    private var randomAccessFile: RandomAccessFile? = null
    private var cachedWindowStart = -1L
    private var cachedWindowEnd = -1L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        position = dataSpec.position
        endPosition = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> position + dataSpec.length
            fileSize > 0L -> fileSize
            else -> C.LENGTH_UNSET.toLong()
        }
        opened = true
        transferInitializing(dataSpec)
        transferStarted(dataSpec)
        return if (endPosition == C.LENGTH_UNSET.toLong()) C.LENGTH_UNSET.toLong() else endPosition - position
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (endPosition != C.LENGTH_UNSET.toLong() && position >= endPosition) return C.RESULT_END_OF_INPUT
        val rangeSize = 512L * 1024L
        val remaining = if (endPosition == C.LENGTH_UNSET.toLong()) rangeSize else endPosition - position
        val requested = minOf(rangeSize, remaining).coerceAtLeast(1L)
        if (randomAccessFile == null || position < cachedWindowStart || position >= cachedWindowEnd) {
            val file = gateway.downloadMediaRangeBlocking(fileId, position, requested)
                ?: throw java.io.IOException("Unable to load the next Telegram video segment")
            randomAccessFile?.close()
            randomAccessFile = RandomAccessFile(file, "r")
            cachedWindowStart = position
            cachedWindowEnd = position + requested
        }
        val raf = randomAccessFile ?: throw java.io.IOException("Telegram video cache is unavailable")
        raf.seek(position)
        val count = raf.read(buffer, offset, minOf(length.toLong(), cachedWindowEnd - position).toInt())
        if (count <= 0) throw java.io.IOException("Telegram video segment is not ready")
        position += count
        bytesTransferred(count)
        return count
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        try {
            randomAccessFile?.close()
        } finally {
            randomAccessFile = null
            cachedWindowStart = -1L
            cachedWindowEnd = -1L
            if (opened) transferEnded()
            opened = false
            uri = null
        }
    }
}