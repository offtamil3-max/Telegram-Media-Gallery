package com.offtamil.telegrammediagallery.domain.model

data class TelegramChat(
    val id: Long,
    val title: String,
    val kind: String,
    val lastMessagePreview: String,
    val unreadCount: Int,
    val order: Long,
    val avatarFileId: Int? = null,
    val avatarPath: String? = null,
    val isPinned: Boolean = false,
    val isMember: Boolean = true,
)
