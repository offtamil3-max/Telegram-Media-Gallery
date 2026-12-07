package com.offtamil.telegrammediagallery.domain.model

data class TelegramMessage(
    val id: Long,
    val chatId: Long,
    val dateUnix: Int,
    val mediaType: String,
    val preview: String,
)
