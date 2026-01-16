package com.relo.appie.data.service

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * MESSAGE FORWARDING SERVICE - WhatsApp-Style Message Forwarding
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Handles forwarding messages between chats (Global ↔ Project chats).
 * 
 * FORWARDING FLOW:
 * ┌─────────────────┐     ┌──────────────────────────┐     ┌─────────────────────┐
 * │  Select Message │ --> │  Select Target Chat(s)   │ --> │  Create New Message │
 * │  in Source Chat │     │  (Global / Projects)     │     │  with isForwarded   │
 * └─────────────────┘     └──────────────────────────┘     └─────────────────────┘
 * 
 * RULES:
 * - Can forward from Global Chat → Project Chat(s)
 * - Can forward from Project Chat → Global Chat
 * - Can forward from Project Chat → Other Project Chat(s)
 * - Media URLs are copied (not re-uploaded)
 * - forwardCount increments on original message
 * - New message gets isForwarded = true
 * 
 * SCALABILITY:
 * - Batch processing for multiple targets
 * - Parallel writes using coroutines
 * - Optimistic UI updates
 * - No blocking operations
 * 
 * SECURITY:
 * - Only authenticated users can forward
 * - Message content is copied (no reference to original)
 * - Original senderId is NOT preserved (new message shows forwarder as sender)
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

@Singleton
class MessageForwardingService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "MessageForwardingService"
        
        // Collections
        private const val MANAGERS_COLLECTION = "managers"
        private const val PROJECTS_COLLECTION = "projects"
        private const val GLOBAL_CHAT_MESSAGES = "global_chat_messages"
        private const val PROJECT_CHAT_MESSAGES = "chat_messages"
        
        // Batch limits (Firestore max is 500)
        private const val MAX_BATCH_SIZE = 100
    }
    
    /**
     * Target chat for forwarding
     */
    data class ForwardTarget(
        val chatType: ChatFolderType,
        val chatId: String,           // managerId (for Global) or projectId (for Project)
        val chatName: String,         // Display name for UI
        val managerId: String? = null // Required for Global chat
    )
    
    /**
     * Result of forwarding operation
     */
    data class ForwardResult(
        val successCount: Int,
        val failedCount: Int,
        val failedTargets: List<String> = emptyList()
    )
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MAIN FORWARD METHOD
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Forward messages to one or more target chats
     * 
     * @param messages List of messages to forward
     * @param targets List of target chats (can be Global or Project)
     * @param senderId Current user ID (will be the sender of forwarded messages)
     * @param senderName Current user name
     * @param senderRole Current user role (COMPANION or MANAGER)
     * @return Result with success/failure counts
     * 
     * SCALABILITY: Uses parallel processing for multiple targets
     */
    suspend fun forwardMessages(
        messages: List<Message>,
        targets: List<ForwardTarget>,
        senderId: String,
        senderName: String,
        senderRole: SenderRole = SenderRole.COMPANION
    ): Result<ForwardResult> = coroutineScope {
        try {
            android.util.Log.d(TAG, "📤 Forwarding ${messages.size} messages to ${targets.size} targets")
            
            var successCount = 0
            var failedCount = 0
            val failedTargets = mutableListOf<String>()
            
            // Process each target in parallel
            val results = targets.map { target ->
                async {
                    try {
                        // Forward all messages to this target
                        forwardToTarget(
                            messages = messages,
                            target = target,
                            senderId = senderId,
                            senderName = senderName,
                            senderRole = senderRole
                        )
                        Pair(target.chatName, true)
                    } catch (e: Exception) {
                        android.util.Log.e(TAG, "❌ Failed to forward to ${target.chatName}: ${e.message}")
                        Pair(target.chatName, false)
                    }
                }
            }.awaitAll()
            
            // Count results
            results.forEach { (targetName, success) ->
                if (success) {
                    successCount++
                } else {
                    failedCount++
                    failedTargets.add(targetName)
                }
            }
            
            // Increment forward count on original messages (fire and forget)
            incrementForwardCounts(messages)
            
            android.util.Log.d(TAG, "✅ Forward complete: $successCount success, $failedCount failed")
            
            Result.success(ForwardResult(
                successCount = successCount,
                failedCount = failedCount,
                failedTargets = failedTargets
            ))
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Forward failed: ${e.message}")
            Result.failure(e)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // INTERNAL METHODS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Forward messages to a single target chat
     */
    private suspend fun forwardToTarget(
        messages: List<Message>,
        target: ForwardTarget,
        senderId: String,
        senderName: String,
        senderRole: SenderRole
    ) {
        val collectionRef = when (target.chatType) {
            ChatFolderType.GLOBAL -> {
                val managerId = target.managerId ?: target.chatId
                firestore
                    .collection(MANAGERS_COLLECTION)
                    .document(managerId)
                    .collection(GLOBAL_CHAT_MESSAGES)
            }
            ChatFolderType.PROJECT -> {
                firestore
                    .collection(PROJECTS_COLLECTION)
                    .document(target.chatId)
                    .collection(PROJECT_CHAT_MESSAGES)
            }
        }
        
        // Create forwarded messages
        val batch = firestore.batch()
        var batchCount = 0
        
        for (message in messages) {
            // Don't forward deleted messages
            if (message.isDeletedForEveryone) continue
            
            val newMessageId = UUID.randomUUID().toString()
            val newMessageRef = collectionRef.document(newMessageId)
            
            val forwardedMessage = createForwardedMessage(
                original = message,
                newMessageId = newMessageId,
                senderId = senderId,
                senderName = senderName,
                senderRole = senderRole,
                targetChatType = target.chatType,
                targetChatId = if (target.chatType == ChatFolderType.PROJECT) target.chatId else null
            )
            
            batch.set(newMessageRef, forwardedMessage)
            batchCount++
            
            // Commit batch if reaching limit
            if (batchCount >= MAX_BATCH_SIZE) {
                batch.commit().await()
                batchCount = 0
            }
        }
        
        // Commit remaining
        if (batchCount > 0) {
            batch.commit().await()
        }
        
        android.util.Log.d(TAG, "✅ Forwarded ${messages.size} messages to ${target.chatName}")
    }
    
    /**
     * Create a forwarded message from original
     */
    private fun createForwardedMessage(
        original: Message,
        newMessageId: String,
        senderId: String,
        senderName: String,
        senderRole: SenderRole,
        targetChatType: ChatFolderType,
        targetChatId: String?
    ): Map<String, Any?> {
        val now = System.currentTimeMillis()
        
        return mapOf(
            "messageId" to newMessageId,
            "senderId" to senderId,
            "senderName" to senderName,
            "senderRole" to senderRole.name,
            "text" to original.text,
            "type" to original.type.name,
            
            // Copy media fields
            "mediaUrl" to original.mediaUrl,
            "thumbnailUrl" to original.thumbnailUrl,
            "mediaSize" to original.mediaSize,
            "mediaMimeType" to original.mediaMimeType,
            "mediaWidth" to original.mediaWidth,
            "mediaHeight" to original.mediaHeight,
            "durationSec" to original.durationSec,
            "waveform" to original.waveform,
            "fileName" to original.fileName,
            
            // Timestamps
            "timestamp" to now,
            "sentAt" to FieldValue.serverTimestamp(),
            "status" to MessageStatus.SENT.name,
            
            // Forward metadata
            "isForwarded" to true,
            "forwardCount" to (original.forwardCount + 1),
            
            // Context
            "chatType" to targetChatType.name,
            "projectId" to targetChatId,
            
            // Reset reply (forwarded messages don't maintain reply chain)
            "replyToId" to null,
            "replyToText" to null,
            "replyToSenderName" to null,
            "replyToType" to null,
            
            // Reset deletion state
            "deletedFor" to emptyList<String>(),
            "isDeletedForEveryone" to false
        )
    }
    
    /**
     * Increment forward count on original messages
     * This is best-effort (fire and forget)
     */
    private fun incrementForwardCounts(messages: List<Message>) {
        messages.forEach { message ->
            try {
                val messageRef = when (message.chatType) {
                    ChatFolderType.GLOBAL -> {
                        // Need managerId - we'll skip if not available
                        // In practice, this should be handled at the caller level
                        return@forEach
                    }
                    ChatFolderType.PROJECT -> {
                        message.projectId?.let { projectId ->
                            firestore
                                .collection(PROJECTS_COLLECTION)
                                .document(projectId)
                                .collection(PROJECT_CHAT_MESSAGES)
                                .document(message.messageId)
                        }
                    }
                }
                
                messageRef?.update("forwardCount", FieldValue.increment(1))
            } catch (e: Exception) {
                // Best effort - don't fail if increment fails
                android.util.Log.w(TAG, "⚠️ Failed to increment forwardCount: ${e.message}")
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // HELPER METHODS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Get available forward targets for a user
     * Returns Global Chat + all assigned projects
     * 
     * @param managerId Manager ID for global chat
     * @param projectIds List of project IDs user is assigned to
     * @param projectNames Map of project ID to name
     */
    fun getForwardTargets(
        managerId: String,
        projectIds: List<String>,
        projectNames: Map<String, String>
    ): List<ForwardTarget> {
        val targets = mutableListOf<ForwardTarget>()
        
        // Add Global Chat
        targets.add(ForwardTarget(
            chatType = ChatFolderType.GLOBAL,
            chatId = managerId,
            chatName = "Global Chat",
            managerId = managerId
        ))
        
        // Add Project Chats
        projectIds.forEach { projectId ->
            targets.add(ForwardTarget(
                chatType = ChatFolderType.PROJECT,
                chatId = projectId,
                chatName = projectNames[projectId] ?: "Project"
            ))
        }
        
        return targets
    }
}
