package com.offtamil.telegrammediagallery.domain.model

data class TelegramMessage(
    val id: Long,
    val chatId: Long,
    val dateUnix: Int,
    val mediaType: String,
    val preview: String,
    val fileId: Int? = null,
    val thumbnailFileId: Int? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    val localPath: String? = null,
    val thumbnailFileId: Int? = null,
    val thumbnailLocalPath: String? = null,
    val thumbnailPath: String? = null,
)
