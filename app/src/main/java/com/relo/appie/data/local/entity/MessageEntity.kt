package com.relo.appie.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * MESSAGE ENTITY - Room Database Entity for Offline Message Storage
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Used for:
 * - Offline-first messaging (store before sending)
 * - Message cache for faster loading
 * - Pending message queue for retry
 * - Local search functionality
 * 
 * Supports all WhatsApp-style features:
 * - Text, Images, Videos, Voice Notes, Documents
 * - Reply to message
 * - Message status tracking (ACK system)
 * - Disappearing messages
 * - View once media
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val messageId: String,
    
    // Sender info
    val senderId: String,
    val senderName: String = "",
    val senderPhoto: String? = null,
    val senderRole: String = SenderRole.COMPANION.name,
    
    // Content
    val text: String?,
    val type: MessageType,
    
    // Media fields
    val mediaUrl: String? = null,
    val thumbnailUrl: String? = null,
    val localUri: String? = null,
    val mediaSize: Long = 0,
    val mediaMimeType: String? = null,
    val mediaWidth: Int = 0,
    val mediaHeight: Int = 0,
    val durationSec: Int = 0,
    val waveform: String? = null, // Comma-separated integers
    val fileName: String? = null,
    
    // Status tracking (ACK system)
    val status: MessageStatus,
    val sentAt: Long? = null,
    val deliveredAt: Long? = null,
    val readAt: Long? = null,
    
    // Timestamps
    val timestamp: Long,
    
    // Reply feature
    val replyToId: String? = null,
    val replyToText: String? = null,
    val replyToSenderName: String? = null,
    val replyToType: String? = null,
    
    // Disappearing messages
    val expiresAt: Long? = null,
    val isViewOnce: Boolean = false,
    val viewedBy: String? = null, // Comma-separated user IDs
    val viewedAt: Long? = null,
    
    // Forward feature
    val isForwarded: Boolean = false,
    val forwardCount: Int = 0,
    
    // Edit/Delete
    val isEdited: Boolean = false,
    val editedAt: Long? = null,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    
    // Context fields
    val chatType: String = ChatFolderType.GLOBAL.name,
    val projectId: String? = null
) {
    /**
     * Convert to domain Message model
     */
    fun toDomain(): Message {
        return Message(
            messageId = messageId,
            senderId = senderId,
            senderName = senderName,
            senderPhoto = senderPhoto,
            senderRole = try { SenderRole.valueOf(senderRole) } catch (e: Exception) { SenderRole.COMPANION },
            text = text,
            type = type,
            mediaUrl = mediaUrl,
            thumbnailUrl = thumbnailUrl,
            localUri = localUri,
            mediaSize = mediaSize,
            mediaMimeType = mediaMimeType,
            mediaWidth = mediaWidth,
            mediaHeight = mediaHeight,
            durationSec = durationSec,
            waveform = waveform?.split(",")?.mapNotNull { it.trim().toIntOrNull() },
            fileName = fileName,
            status = status,
            sentAt = sentAt,
            deliveredAt = deliveredAt,
            readAt = readAt,
            timestamp = timestamp,
            replyToId = replyToId,
            replyToText = replyToText,
            replyToSenderName = replyToSenderName,
            replyToType = replyToType?.let { 
                try { MessageType.valueOf(it) } catch (e: Exception) { null } 
            },
            expiresAt = expiresAt,
            isViewOnce = isViewOnce,
            viewedBy = viewedBy?.split(",")?.filter { it.isNotBlank() },
            viewedAt = viewedAt,
            isForwarded = isForwarded,
            forwardCount = forwardCount,
            isEdited = isEdited,
            editedAt = editedAt,
            isDeleted = isDeleted,
            deletedAt = deletedAt,
            chatType = try { ChatFolderType.valueOf(chatType) } catch (e: Exception) { ChatFolderType.GLOBAL },
            projectId = projectId
        )
    }

    companion object {
        /**
         * Create entity from domain Message model
         */
        fun fromDomain(message: Message): MessageEntity {
            return MessageEntity(
                messageId = message.messageId,
                senderId = message.senderId,
                senderName = message.senderName,
                senderPhoto = message.senderPhoto,
                senderRole = message.senderRole.name,
                text = message.text,
                type = message.type,
                mediaUrl = message.mediaUrl,
                thumbnailUrl = message.thumbnailUrl,
                localUri = message.localUri,
                mediaSize = message.mediaSize,
                mediaMimeType = message.mediaMimeType,
                mediaWidth = message.mediaWidth,
                mediaHeight = message.mediaHeight,
                durationSec = message.durationSec,
                waveform = message.waveform?.joinToString(","),
                fileName = message.fileName,
                status = message.status,
                sentAt = message.sentAt,
                deliveredAt = message.deliveredAt,
                readAt = message.readAt,
                timestamp = message.timestamp,
                replyToId = message.replyToId,
                replyToText = message.replyToText,
                replyToSenderName = message.replyToSenderName,
                replyToType = message.replyToType?.name,
                expiresAt = message.expiresAt,
                isViewOnce = message.isViewOnce,
                viewedBy = message.viewedBy?.joinToString(","),
                viewedAt = message.viewedAt,
                isForwarded = message.isForwarded,
                forwardCount = message.forwardCount,
                isEdited = message.isEdited,
                editedAt = message.editedAt,
                isDeleted = message.isDeleted,
                deletedAt = message.deletedAt,
                chatType = message.chatType.name,
                projectId = message.projectId
            )
        }
    }
}
