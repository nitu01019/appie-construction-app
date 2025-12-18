package com.relo.appie.domain.model

data class Chat(
    val chatId: String = "",
    val contractorId: String = "",
    val workerId: String = "",
    val workerName: String = "",
    val workerPhoto: String = "",
    val lastMessage: String = "",
    val lastMessageTime: Long = 0L,
    val unreadCount: Int = 0,
    val updatedAt: Long = 0L
)

data class Message(
    val messageId: String = "",
    val senderId: String = "",
    val text: String = "",
    val imageUrl: String = "",
    val timestamp: Long = 0L,
    val read: Boolean = false
)
