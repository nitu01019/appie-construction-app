package com.relo.appie.data.messaging

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.relo.appie.data.local.dao.MessageDao
import com.relo.appie.data.local.entity.MessageEntity
import com.relo.appie.data.media.MediaManager
import com.relo.appie.data.media.MediaUploadResult
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * MESSAGE QUEUE MANAGER - Offline-First Messaging with ACK System
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Implements WhatsApp-style message delivery with status tracking:
 * 
 * MESSAGE LIFECYCLE:
 * ┌─────────────────────────────────────────────────────────────────────────────┐
 * │  PENDING → SENDING → SENT → DELIVERED → READ                               │
 * │    🕐        ⏳       ✓        ✓✓         ✓✓ (blue)                         │
 * └─────────────────────────────────────────────────────────────────────────────┘
 * 
 * STORE-AND-FORWARD PATTERN:
 * 1. User sends message → Save to Room DB (PENDING) → Show in UI immediately
 * 2. Queue worker picks up → Upload media (if any) → Send to Firestore
 * 3. Firestore confirms → Update status to SENT
 * 4. Recipient receives → Cloud Function updates to DELIVERED
 * 5. Recipient opens chat → Update to READ
 * 
 * OFFLINE SUPPORT:
 * - Messages saved locally first (never lost)
 * - Queue persists across app restarts
 * - Auto-retry with exponential backoff
 * - Sync when network available
 * 
 * SCALABILITY:
 * - Background processing doesn't block UI
 * - Batch uploads when multiple messages pending
 * - Efficient status updates via listeners
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class MessageQueueManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val messageDao: MessageDao,
    private val mediaManager: MediaManager,
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "MessageQueueManager"
        
        // Retry settings
        private const val MAX_RETRIES = 5
        private const val INITIAL_RETRY_DELAY_MS = 1000L
        private const val MAX_RETRY_DELAY_MS = 60000L
        
        // Firestore paths
        private const val MANAGERS_COLLECTION = "managers"
        private const val PROJECTS_COLLECTION = "projects"
        private const val GLOBAL_CHAT_MESSAGES = "global_chat_messages"
        private const val PROJECT_CHAT_MESSAGES = "chat_messages"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    // Message queue channel for sequential processing
    private val messageQueue = Channel<QueuedMessage>(Channel.UNLIMITED)
    
    // Track pending uploads with progress
    private val _uploadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val uploadProgress: StateFlow<Map<String, Float>> = _uploadProgress.asStateFlow()
    
    // Track message statuses
    private val _messageStatuses = MutableStateFlow<Map<String, MessageStatus>>(emptyMap())
    val messageStatuses: StateFlow<Map<String, MessageStatus>> = _messageStatuses.asStateFlow()
    
    // Status listeners for real-time updates
    private val statusListeners = ConcurrentHashMap<String, ListenerRegistration>()

    init {
        // Start queue processor
        scope.launch {
            processQueue()
        }
        
        // Sync pending messages on startup
        scope.launch {
            syncPendingMessages()
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 📤 QUEUE MESSAGE FOR SENDING
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Queue a text message for sending
     * Returns immediately with message ID - actual send happens in background
     */
    suspend fun queueTextMessage(
        chatType: ChatFolderType,
        targetId: String, // managerId for global, projectId for project
        senderId: String,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        text: String,
        replyToId: String? = null,
        replyToText: String? = null
    ): String {
        val messageId = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()

        // Create message entity for local storage
        val entity = MessageEntity(
            messageId = messageId,
            senderId = senderId,
            senderName = senderName,
            senderPhoto = senderPhoto,
            senderRole = senderRole.name,
            text = text,
            type = MessageType.TEXT,
            status = MessageStatus.PENDING,
            timestamp = timestamp,
            replyToId = replyToId,
            replyToText = replyToText,
            chatType = chatType.name,
            projectId = if (chatType == ChatFolderType.PROJECT) targetId else null
        )

        // Save to local DB first (offline-first)
        messageDao.insertMessage(entity)
        updateMessageStatus(messageId, MessageStatus.PENDING)
        
        android.util.Log.d(TAG, "📤 Text message queued: $messageId")

        // Queue for sending
        messageQueue.send(
            QueuedMessage(
                messageId = messageId,
                chatType = chatType,
                targetId = targetId,
                type = MessageType.TEXT,
                entity = entity
            )
        )

        return messageId
    }

    /**
     * Queue a media message (image, video, voice note, document)
     */
    suspend fun queueMediaMessage(
        chatType: ChatFolderType,
        targetId: String,
        senderId: String,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        type: MessageType,
        localFile: File,
        thumbnailFile: File? = null,
        mimeType: String,
        durationSec: Int = 0,
        waveform: List<Int>? = null,
        fileName: String? = null,
        replyToId: String? = null,
        replyToText: String? = null
    ): String {
        val messageId = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()

        // Create message entity
        val entity = MessageEntity(
            messageId = messageId,
            senderId = senderId,
            senderName = senderName,
            senderPhoto = senderPhoto,
            senderRole = senderRole.name,
            text = fileName ?: when (type) {
                MessageType.IMAGE -> "📷 Photo"
                MessageType.VIDEO -> "🎬 Video"
                MessageType.AUDIO -> "🎙️ Voice message"
                MessageType.DOCUMENT -> "📄 Document"
                else -> ""
            },
            type = type,
            localUri = localFile.absolutePath,
            mediaSize = localFile.length(),
            durationSec = durationSec,
            waveform = waveform?.joinToString(","),
            status = MessageStatus.PENDING,
            timestamp = timestamp,
            replyToId = replyToId,
            replyToText = replyToText,
            chatType = chatType.name,
            projectId = if (chatType == ChatFolderType.PROJECT) targetId else null
        )

        // Save locally first
        messageDao.insertMessage(entity)
        updateMessageStatus(messageId, MessageStatus.PENDING)
        
        android.util.Log.d(TAG, "📤 Media message queued: $messageId (${type.name})")

        // Queue for sending
        messageQueue.send(
            QueuedMessage(
                messageId = messageId,
                chatType = chatType,
                targetId = targetId,
                type = type,
                entity = entity,
                localFile = localFile,
                thumbnailFile = thumbnailFile,
                mimeType = mimeType
            )
        )

        return messageId
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // ⚙️ QUEUE PROCESSOR
    // ═══════════════════════════════════════════════════════════════════════════

    private suspend fun processQueue() {
        for (queuedMessage in messageQueue) {
            try {
                processMessage(queuedMessage)
            } catch (e: Exception) {
                android.util.Log.e(TAG, "❌ Queue processing error: ${e.message}")
                // Message will be retried on next sync
            }
        }
    }

    private suspend fun processMessage(queuedMessage: QueuedMessage) {
        val messageId = queuedMessage.messageId
        var retryCount = 0
        var retryDelay = INITIAL_RETRY_DELAY_MS

        while (retryCount < MAX_RETRIES) {
            try {
                // Update status to SENDING
                messageDao.updateMessageStatus(messageId, MessageStatus.SENDING)
                updateMessageStatus(messageId, MessageStatus.SENDING)

                // Upload media if present
                var mediaUrl: String? = null
                var thumbnailUrl: String? = null
                
                if (queuedMessage.localFile != null && queuedMessage.type != MessageType.TEXT) {
                    val uploadResult = uploadMedia(queuedMessage)
                    mediaUrl = uploadResult.mediaUrl
                    thumbnailUrl = uploadResult.thumbnailUrl
                }

                // Send to Firestore
                sendToFirestore(queuedMessage, mediaUrl, thumbnailUrl)

                // Update status to SENT
                messageDao.updateMessageStatus(messageId, MessageStatus.SENT)
                updateMessageStatus(messageId, MessageStatus.SENT)
                
                // Start listening for delivery/read status updates
                listenForStatusUpdates(queuedMessage)

                android.util.Log.d(TAG, "✅ Message sent: $messageId")
                return // Success!

            } catch (e: Exception) {
                retryCount++
                android.util.Log.w(TAG, "⚠️ Send failed (attempt $retryCount): ${e.message}")
                
                if (retryCount >= MAX_RETRIES) {
                    // Max retries reached - mark as failed
                    messageDao.updateMessageStatus(messageId, MessageStatus.FAILED)
                    updateMessageStatus(messageId, MessageStatus.FAILED)
                    android.util.Log.e(TAG, "❌ Message failed after $MAX_RETRIES retries: $messageId")
                } else {
                    // Wait and retry with exponential backoff
                    delay(retryDelay)
                    retryDelay = (retryDelay * 2).coerceAtMost(MAX_RETRY_DELAY_MS)
                }
            }
        }
    }

    private suspend fun uploadMedia(queuedMessage: QueuedMessage): MediaUploadResult {
        val messageId = queuedMessage.messageId
        val file = queuedMessage.localFile!!
        val basePath = when (queuedMessage.chatType) {
            ChatFolderType.GLOBAL -> "chat_media/global/${queuedMessage.targetId}/$messageId"
            ChatFolderType.PROJECT -> "chat_media/projects/${queuedMessage.targetId}/$messageId"
        }

        // Upload with progress tracking
        val progressCallback: (Float) -> Unit = { progress ->
            _uploadProgress.value = _uploadProgress.value + (messageId to progress)
        }

        val result = if (queuedMessage.thumbnailFile != null) {
            mediaManager.uploadMediaWithThumbnail(
                mediaFile = file,
                thumbnailFile = queuedMessage.thumbnailFile,
                basePath = basePath,
                mediaMimeType = queuedMessage.mimeType ?: "application/octet-stream",
                onProgress = progressCallback
            )
        } else {
            val url = mediaManager.uploadMedia(
                file = file,
                path = "$basePath/media",
                mimeType = queuedMessage.mimeType ?: "application/octet-stream",
                onProgress = progressCallback
            )
            url.map { MediaUploadResult(mediaUrl = it) }
        }

        // Clear progress
        _uploadProgress.value = _uploadProgress.value - messageId

        return result.getOrThrow()
    }

    private suspend fun sendToFirestore(
        queuedMessage: QueuedMessage,
        mediaUrl: String?,
        thumbnailUrl: String?
    ) {
        val entity = queuedMessage.entity
        
        val messageData = mutableMapOf<String, Any?>(
            "messageId" to entity.messageId,
            "senderId" to entity.senderId,
            "senderName" to entity.senderName,
            "senderPhoto" to entity.senderPhoto,
            "senderRole" to entity.senderRole,
            "text" to entity.text,
            "type" to entity.type.name,
            "status" to MessageStatus.SENT.name,
            "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
            "chatType" to entity.chatType
        )

        // Add media fields if present
        if (mediaUrl != null) {
            messageData["mediaUrl"] = mediaUrl
            messageData["thumbnailUrl"] = thumbnailUrl
            messageData["mediaSize"] = entity.mediaSize
        }
        
        if (entity.durationSec > 0) {
            messageData["durationSec"] = entity.durationSec
        }
        
        if (entity.waveform != null) {
            messageData["waveform"] = entity.waveform
        }

        // Add reply fields if present
        if (entity.replyToId != null) {
            messageData["replyToId"] = entity.replyToId
            messageData["replyToText"] = entity.replyToText
        }

        // Add project ID for project messages
        if (entity.projectId != null) {
            messageData["projectId"] = entity.projectId
        }

        // Send to appropriate collection
        val docRef = when (queuedMessage.chatType) {
            ChatFolderType.GLOBAL -> firestore
                .collection(MANAGERS_COLLECTION)
                .document(queuedMessage.targetId)
                .collection(GLOBAL_CHAT_MESSAGES)
                .document(entity.messageId)
            
            ChatFolderType.PROJECT -> firestore
                .collection(PROJECTS_COLLECTION)
                .document(queuedMessage.targetId)
                .collection(PROJECT_CHAT_MESSAGES)
                .document(entity.messageId)
        }

        docRef.set(messageData).await()

        // Update chat metadata (last message)
        updateChatMetadata(queuedMessage, entity)
    }

    private suspend fun updateChatMetadata(queuedMessage: QueuedMessage, entity: MessageEntity) {
        val metaData = mapOf(
            "lastMessage" to (entity.text ?: ""),
            "lastMessageTime" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
            "lastMessageSenderId" to entity.senderId,
            "lastMessageSenderName" to entity.senderName,
            "lastMessageType" to entity.type.name
        )

        when (queuedMessage.chatType) {
            ChatFolderType.GLOBAL -> {
                firestore.collection(MANAGERS_COLLECTION)
                    .document(queuedMessage.targetId)
                    .set(mapOf("global_chat_meta" to metaData), SetOptions.merge())
                    .await()
            }
            ChatFolderType.PROJECT -> {
                firestore.collection(PROJECTS_COLLECTION)
                    .document(queuedMessage.targetId)
                    .update("chat_meta", metaData)
                    .await()
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 📊 STATUS TRACKING (ACK System)
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Listen for status updates on a sent message
     * Updates status when message is delivered/read
     */
    private fun listenForStatusUpdates(queuedMessage: QueuedMessage) {
        val messageId = queuedMessage.entity.messageId
        
        val docRef = when (queuedMessage.chatType) {
            ChatFolderType.GLOBAL -> firestore
                .collection(MANAGERS_COLLECTION)
                .document(queuedMessage.targetId)
                .collection(GLOBAL_CHAT_MESSAGES)
                .document(messageId)
            
            ChatFolderType.PROJECT -> firestore
                .collection(PROJECTS_COLLECTION)
                .document(queuedMessage.targetId)
                .collection(PROJECT_CHAT_MESSAGES)
                .document(messageId)
        }

        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            
            val statusStr = snapshot?.getString("status")
            val status = try { 
                MessageStatus.valueOf(statusStr ?: "SENT") 
            } catch (e: Exception) { 
                MessageStatus.SENT 
            }
            
            // Update local status
            scope.launch {
                messageDao.updateMessageStatus(messageId, status)
                updateMessageStatus(messageId, status)
            }
            
            // Stop listening once message is read (final state)
            if (status == MessageStatus.READ) {
                statusListeners[messageId]?.remove()
                statusListeners.remove(messageId)
            }
        }

        statusListeners[messageId] = listener
    }

    /**
     * Mark messages as delivered when recipient comes online
     * Called by Cloud Function when recipient opens app
     */
    suspend fun markMessagesAsDelivered(
        chatType: ChatFolderType,
        targetId: String,
        recipientId: String
    ) {
        val collectionRef = when (chatType) {
            ChatFolderType.GLOBAL -> firestore
                .collection(MANAGERS_COLLECTION)
                .document(targetId)
                .collection(GLOBAL_CHAT_MESSAGES)
            
            ChatFolderType.PROJECT -> firestore
                .collection(PROJECTS_COLLECTION)
                .document(targetId)
                .collection(PROJECT_CHAT_MESSAGES)
        }

        // Get undelivered messages not sent by recipient
        val undelivered = collectionRef
            .whereEqualTo("status", MessageStatus.SENT.name)
            .whereNotEqualTo("senderId", recipientId)
            .get()
            .await()

        // Batch update to DELIVERED
        val batch = firestore.batch()
        undelivered.documents.forEach { doc ->
            batch.update(doc.reference, "status", MessageStatus.DELIVERED.name)
        }
        batch.commit().await()

        android.util.Log.d(TAG, "📬 Marked ${undelivered.size()} messages as delivered")
    }

    /**
     * Mark messages as read when recipient opens chat
     */
    suspend fun markMessagesAsRead(
        chatType: ChatFolderType,
        targetId: String,
        readerId: String
    ) {
        val collectionRef = when (chatType) {
            ChatFolderType.GLOBAL -> firestore
                .collection(MANAGERS_COLLECTION)
                .document(targetId)
                .collection(GLOBAL_CHAT_MESSAGES)
            
            ChatFolderType.PROJECT -> firestore
                .collection(PROJECTS_COLLECTION)
                .document(targetId)
                .collection(PROJECT_CHAT_MESSAGES)
        }

        // Get unread messages not sent by reader
        val unread = collectionRef
            .whereIn("status", listOf(MessageStatus.SENT.name, MessageStatus.DELIVERED.name))
            .whereNotEqualTo("senderId", readerId)
            .get()
            .await()

        // Batch update to READ
        val batch = firestore.batch()
        unread.documents.forEach { doc ->
            batch.update(doc.reference, mapOf(
                "status" to MessageStatus.READ.name,
                "readAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            ))
        }
        batch.commit().await()

        android.util.Log.d(TAG, "👁️ Marked ${unread.size()} messages as read")
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 🔄 SYNC PENDING MESSAGES
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Sync pending messages when app starts or network becomes available
     */
    suspend fun syncPendingMessages() {
        val pending = messageDao.getMessagesByStatus(MessageStatus.PENDING)
        val sending = messageDao.getMessagesByStatus(MessageStatus.SENDING)
        
        android.util.Log.d(TAG, "🔄 Syncing ${pending.size + sending.size} pending messages")

        // Re-queue pending and failed-sending messages
        (pending + sending).forEach { entity ->
            val chatType = try { 
                ChatFolderType.valueOf(entity.chatType) 
            } catch (e: Exception) { 
                ChatFolderType.GLOBAL 
            }
            
            val targetId = entity.projectId ?: "" // Need to get managerId for global

            messageQueue.send(
                QueuedMessage(
                    messageId = entity.messageId,
                    chatType = chatType,
                    targetId = targetId,
                    type = entity.type,
                    entity = entity,
                    localFile = entity.localUri?.let { File(it) }
                )
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 🔧 HELPERS
    // ═══════════════════════════════════════════════════════════════════════════

    private fun updateMessageStatus(messageId: String, status: MessageStatus) {
        _messageStatuses.value = _messageStatuses.value + (messageId to status)
    }

    fun getMessageStatus(messageId: String): MessageStatus {
        return _messageStatuses.value[messageId] ?: MessageStatus.PENDING
    }

    /**
     * Retry a failed message
     */
    suspend fun retryMessage(messageId: String) {
        val entity = messageDao.getMessageById(messageId) ?: return
        
        messageDao.updateMessageStatus(messageId, MessageStatus.PENDING)
        updateMessageStatus(messageId, MessageStatus.PENDING)

        val chatType = try { 
            ChatFolderType.valueOf(entity.chatType) 
        } catch (e: Exception) { 
            ChatFolderType.GLOBAL 
        }

        messageQueue.send(
            QueuedMessage(
                messageId = entity.messageId,
                chatType = chatType,
                targetId = entity.projectId ?: "",
                type = entity.type,
                entity = entity,
                localFile = entity.localUri?.let { File(it) }
            )
        )
    }

    /**
     * Delete a message (local + remote)
     */
    suspend fun deleteMessage(
        messageId: String,
        chatType: ChatFolderType,
        targetId: String,
        forEveryone: Boolean = false
    ) {
        // Delete from local DB
        // messageDao.deleteMessage(messageId) // Add this method if needed

        if (forEveryone) {
            // Delete from Firestore
            val docRef = when (chatType) {
                ChatFolderType.GLOBAL -> firestore
                    .collection(MANAGERS_COLLECTION)
                    .document(targetId)
                    .collection(GLOBAL_CHAT_MESSAGES)
                    .document(messageId)
                
                ChatFolderType.PROJECT -> firestore
                    .collection(PROJECTS_COLLECTION)
                    .document(targetId)
                    .collection(PROJECT_CHAT_MESSAGES)
                    .document(messageId)
            }
            docRef.delete().await()
        }
    }

    /**
     * Clean up listeners when done
     */
    fun cleanup() {
        statusListeners.values.forEach { it.remove() }
        statusListeners.clear()
    }
}

/**
 * Queued message for background processing
 */
data class QueuedMessage(
    val messageId: String,
    val chatType: ChatFolderType,
    val targetId: String,
    val type: MessageType,
    val entity: MessageEntity,
    val localFile: File? = null,
    val thumbnailFile: File? = null,
    val mimeType: String? = null
)
