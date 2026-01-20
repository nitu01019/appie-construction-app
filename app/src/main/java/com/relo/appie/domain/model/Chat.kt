package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CHAT SYSTEM DATA MODELS
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Architecture: TWO chat types only (no 1:1 private chats)
 * 
 * 1. GLOBAL CHAT - Manager broadcasts to ALL companions
 *    - Path: managers/{managerId}/global_chat/messages/{messageId}
 *    - All companions of a manager see the same global chat
 * 
 * 2. PROJECT CHAT - Context-bound chat within a project
 *    - Path: projects/{projectId}/chat/messages/{messageId}
 *    - Only assigned companions + manager can see/send messages
 *    - Auto-created when companion is added to project
 * 
 * SCALABILITY: Designed for millions of users
 * - Messages are partitioned by manager (global) or project (project chat)
 * - No cross-collection queries needed
 * - Real-time listeners scoped to specific paths
 * ═══════════════════════════════════════════════════════════════════════════════
 */

/**
 * Represents a chat folder in the chat list
 * @Immutable - Compose stability optimization
 */
@Immutable
data class ChatFolder(
    val id: String = "",                    // "global" or projectId
    val type: ChatFolderType = ChatFolderType.GLOBAL,
    val name: String = "",                  // "Global Chat" or project name
    val lastMessage: String = "",
    val lastMessageTime: Long = 0L,
    val lastMessageSenderId: String = "",
    val lastMessageSenderName: String = "",
    val unreadCount: Int = 0,
    val managerId: String = "",             // Owner manager
    val projectId: String? = null,          // Only for PROJECT type
    val participantCount: Int = 0,          // For showing "X members"
    val isActive: Boolean = true            // Project can be completed
)

/**
 * Chat folder types - only two types supported
 */
enum class ChatFolderType {
    GLOBAL,     // Manager's broadcast channel to all companions
    PROJECT     // Project-specific group chat
}

/**
 * Chat message - used in both Global and Project chats
 * @Immutable - Compose stability optimization (reduces recompositions in chat lists)
 * 
 * Supports all WhatsApp-style features:
 * - Text, Images, Videos, Voice Notes, Documents
 * - Reply to message
 * - Message status (sent, delivered, read)
 * - Disappearing messages
 * - View once media
 */
@Immutable
data class Message(
    val messageId: String = "",
    val senderId: String = "",
    val senderName: String = "",            // Display name of sender
    val senderPhoto: String? = null,        // Profile photo URL
    val senderRole: SenderRole = SenderRole.COMPANION,
    val text: String? = null,
    val type: MessageType = MessageType.TEXT,
    
    // Media fields
    val mediaUrl: String? = null,           // Firebase Storage URL
    val thumbnailUrl: String? = null,       // Thumbnail for images/videos
    val localUri: String? = null,           // Local file path (offline-first)
    val mediaSize: Long = 0,                // File size in bytes
    val mediaMimeType: String? = null,      // MIME type
    val mediaWidth: Int = 0,                // Image/video width
    val mediaHeight: Int = 0,               // Image/video height
    val durationSec: Int = 0,               // For audio/video duration
    val waveform: List<Int>? = null,        // Voice note waveform visualization
    val fileName: String? = null,           // Original filename (for documents)
    
    // Status tracking (ACK system)
    val status: MessageStatus = MessageStatus.PENDING,
    val sentAt: Long? = null,               // Server timestamp when sent
    val deliveredAt: Long? = null,          // When delivered to recipient
    val readAt: Long? = null,               // When read by recipient
    
    // Timestamps
    val timestamp: Long = System.currentTimeMillis(),
    
    // Reply feature
    val replyToId: String? = null,          // Message ID being replied to
    val replyToText: String? = null,        // Preview of replied message
    val replyToSenderName: String? = null,  // Name of original sender
    val replyToType: MessageType? = null,   // Type of replied message
    
    // Disappearing messages
    val expiresAt: Long? = null,            // Expiry timestamp (null = never)
    val isViewOnce: Boolean = false,        // Delete after first view
    val viewedBy: List<String>? = null,     // Users who viewed (view-once)
    val viewedAt: Long? = null,             // When first viewed
    
    // Forward feature
    val isForwarded: Boolean = false,       // Is this a forwarded message
    val forwardCount: Int = 0,              // Times forwarded (shows "Forwarded many times")
    
    // Edit/Delete
    val isEdited: Boolean = false,          // Message was edited
    val editedAt: Long? = null,             // When edited
    val isDeleted: Boolean = false,         // DEPRECATED: Use isDeletedForEveryone instead
    val deletedAt: Long? = null,            // DEPRECATED: Use deletedForEveryoneAt instead
    
    // ═══════════════════════════════════════════════════════════════════════════
    // WhatsApp-style Deletion System
    // ═══════════════════════════════════════════════════════════════════════════
    // 
    // DELETE_FOR_ME: Message hidden only for specific user(s)
    //   - User IDs added to deletedFor list
    //   - Message still visible to others
    //   - UI: Don't show message at all for users in deletedFor
    //
    // DELETE_FOR_EVERYONE: Message deleted for all participants
    //   - isDeletedForEveryone = true
    //   - UI: Shows "🚫 This message was deleted" for everyone
    //   - SECURITY: Only sender (senderId) can delete for everyone
    //
    // ═══════════════════════════════════════════════════════════════════════════
    val deletedFor: List<String> = emptyList(),     // User IDs who deleted "for me"
    val isDeletedForEveryone: Boolean = false,      // Shows "This message was deleted"
    val deletedForEveryoneAt: Long? = null,         // When deleted for everyone
    val deletedForEveryoneBy: String? = null,       // Who deleted (should match senderId)
    
    // Context fields
    val chatType: ChatFolderType = ChatFolderType.GLOBAL,
    val projectId: String? = null           // Only for PROJECT messages
) {
    /**
     * Check if message has expired
     */
    fun isExpired(): Boolean {
        return expiresAt != null && System.currentTimeMillis() > expiresAt
    }
    
    /**
     * Check if current user can view this view-once message
     */
    fun canView(userId: String): Boolean {
        if (!isViewOnce) return true
        if (senderId == userId) return true // Sender can always view
        return viewedBy?.contains(userId) != true // Not yet viewed
    }
    
    /**
     * Check if message should be visible to user
     * Returns false if deleted for this user
     */
    fun isVisibleTo(userId: String): Boolean {
        // If deleted for everyone, still show (but as "deleted" message)
        // If in deletedFor list, completely hide
        return !deletedFor.contains(userId)
    }
    
    /**
     * Check if message should show "This message was deleted" placeholder
     */
    fun shouldShowDeletedPlaceholder(): Boolean {
        return isDeletedForEveryone || isDeleted
    }
    
    /**
     * Check if user can delete this message for everyone
     * Only sender can delete for everyone
     */
    fun canDeleteForEveryone(userId: String): Boolean {
        // Only sender can delete for everyone
        // Also check it's not already deleted
        return senderId == userId && !isDeletedForEveryone
    }
    
    /**
     * Check if user can delete this message for themselves
     */
    fun canDeleteForMe(userId: String): Boolean {
        // Anyone can delete for themselves, unless already deleted for them
        return !deletedFor.contains(userId)
    }
    
    /**
     * Get display text for message preview
     */
    fun getPreviewText(): String {
        if (isDeletedForEveryone || isDeleted) return "🚫 This message was deleted"
        return when (type) {
            MessageType.TEXT -> text ?: ""
            MessageType.IMAGE -> "📷 Photo"
            MessageType.VIDEO -> "🎬 Video"
            MessageType.AUDIO -> "🎙️ Voice message"
            MessageType.DOCUMENT -> "📄 ${fileName ?: "Document"}"
        }
    }
    
    /**
     * Get waveform data for voice messages
     * Returns default waveform if not available
     */
    fun getWaveformData(): List<Int> {
        return waveform ?: generateDefaultWaveform()
    }
    
    private fun generateDefaultWaveform(): List<Int> {
        // Generate a default waveform pattern if none exists
        return List(30) { index ->
            val normalized = index.toFloat() / 30
            val wave = kotlin.math.sin(normalized * kotlin.math.PI * 4).toFloat()
            ((wave + 1) * 50).toInt().coerceIn(10, 100)
        }
    }
}

/**
 * Deletion type - WhatsApp style
 */
enum class DeletionType {
    DELETE_FOR_ME,      // Only hide for current user
    DELETE_FOR_EVERYONE // Show "This message was deleted" for all
}

/**
 * Who sent the message - for UI styling
 */
enum class SenderRole {
    MANAGER,    // Manager/Contractor - show differently
    COMPANION   // Worker/Companion
}

/**
 * Message content types
 */
enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    AUDIO,      // Voice note
    DOCUMENT
}

/**
 * Message delivery status - WhatsApp style tick marks
 * 
 * Visual representation:
 * - PENDING:   (no tick - sending in progress)
 * - SENDING:   (no tick - uploading media)
 * - SENT:      ✓  (single gray tick)
 * - DELIVERED: ✓✓ (double gray ticks)
 * - READ:      ✓✓ (double BLUE ticks)
 * - FAILED:    ❌ (error icon)
 */
enum class MessageStatus {
    PENDING,    // Created locally, not yet sent (no tick shown)
    SENDING,    // Uploading media (no tick shown)
    SENT,       // Server received - ✓ single gray tick
    DELIVERED,  // Recipient device received - ✓✓ double gray ticks
    READ,       // Recipient opened chat - ✓✓ double BLUE ticks
    FAILED      // Failed to send - ❌ error icon
}

/**
 * User's chat metadata - for tracking unread counts
 * Stored at: users/{userId}/chatMeta/{chatId}
 */
data class ChatMeta(
    val chatId: String = "",                // "global_{managerId}" or "project_{projectId}"
    val unreadCount: Int = 0,
    val lastSeenTimestamp: Long = 0L,
    val lastReadMessageId: String? = null,
    val isMuted: Boolean = false
)

/**
 * Legacy Chat class - kept for backward compatibility during migration
 * @Deprecated Use ChatFolder instead
 */
@Deprecated("Use ChatFolder instead", ReplaceWith("ChatFolder"))
data class Chat(
    val chatId: String = "",
    val contractorId: String = "",
    val workerId: String = "",
    val recipientId: String = "",
    val workerName: String = "",
    val workerPhoto: String = "",
    val lastMessage: String = "",
    val lastMessageTime: Long = 0L,
    val unreadCount: Int = 0,
    val updatedAt: Long = 0L,
    val projectId: String? = null,
    val isProjectActive: Boolean = true
)

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * REACTION MODELS - WhatsApp-style emoji reactions
 * ═══════════════════════════════════════════════════════════════════════════════
 */

/**
 * Represents a single reaction on a message
 * @Immutable - Compose stability optimization
 */
@Immutable
data class Reaction(
    val reactionId: String = "",
    val messageId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userPhoto: String? = null,
    val emoji: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Quick reactions - default emoji set for fast reactions
 */
object QuickReactions {
    // Named constants for common reactions
    const val THUMBS_UP = "👍"
    const val THUMBS_DOWN = "👎"
    const val HEART = "❤️"
    const val FIRE = "🔥"
    const val CLAP = "👏"
    const val LAUGH = "😂"
    const val SURPRISED = "😮"
    const val SAD = "😢"
    const val ANGRY = "😡"
    const val PRAY = "🙏"
    const val PARTY = "🎉"
    const val HUNDRED = "💯"
    const val CHECK = "✅"
    const val CROSS = "❌"
    const val EYES = "👀"
    const val MUSCLE = "💪"
    const val HANDSHAKE = "🤝"
    const val WAVE = "👋"
    const val RAISED_HANDS = "🙌"
    const val HEARTS = "💕"
    
    val DEFAULT_REACTIONS = listOf(THUMBS_UP, HEART, LAUGH, SURPRISED, SAD, PRAY)
    
    val EXTENDED_REACTIONS = listOf(
        THUMBS_UP, THUMBS_DOWN, HEART, FIRE, CLAP, LAUGH, SURPRISED, SAD, ANGRY, PRAY,
        PARTY, HUNDRED, CHECK, CROSS, EYES, MUSCLE, HANDSHAKE, WAVE, RAISED_HANDS, HEARTS
    )
    
    val ALL_REACTIONS = EXTENDED_REACTIONS
}
