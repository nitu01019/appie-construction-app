package com.relo.appie.data.service

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * STARRED MESSAGES SERVICE - WhatsApp-Style Message Starring
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Manages starred/favorite messages for users.
 * 
 * STORAGE STRUCTURE:
 * users/{userId}/starred_messages/{messageId}
 * ├── messageId: String
 * ├── chatType: "GLOBAL" | "PROJECT"
 * ├── chatId: String (managerId or projectId)
 * ├── chatName: String
 * ├── text: String?
 * ├── type: MessageType
 * ├── senderName: String
 * ├── timestamp: Long (original message time)
 * ├── starredAt: Long (when user starred)
 * └── mediaUrl: String? (for media preview)
 * 
 * WHY SEPARATE COLLECTION:
 * - Fast retrieval of all starred messages (no cross-collection queries)
 * - User-specific (each user has their own starred list)
 * - Original message can be deleted without affecting starred copy
 * - Scalable to millions of users
 * 
 * FEATURES:
 * - Star/Unstar messages
 * - View all starred messages
 * - Navigate to original message location
 * - Real-time updates via Flow
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

@Singleton
class StarredMessagesService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "StarredMessagesService"
        private const val USERS_COLLECTION = "users"
        private const val STARRED_MESSAGES = "starred_messages"
    }
    
    /**
     * Starred message data (stored in user's collection)
     */
    data class StarredMessage(
        val messageId: String = "",
        val chatType: ChatFolderType = ChatFolderType.GLOBAL,
        val chatId: String = "",          // managerId or projectId
        val chatName: String = "",        // "Global Chat" or project name
        val text: String? = null,
        val type: MessageType = MessageType.TEXT,
        val senderName: String = "",
        val senderId: String = "",
        val timestamp: Long = 0L,         // Original message time
        val starredAt: Long = 0L,         // When starred
        val mediaUrl: String? = null,
        val thumbnailUrl: String? = null
    )
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // STAR / UNSTAR OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Star a message
     * 
     * @param userId Current user ID
     * @param message Message to star
     * @param chatId Chat ID (managerId for Global, projectId for Project)
     * @param chatName Display name of the chat
     */
    suspend fun starMessage(
        userId: String,
        message: Message,
        chatId: String,
        chatName: String
    ): Result<Unit> {
        return try {
            val starredMessage = mapOf(
                "messageId" to message.messageId,
                "chatType" to message.chatType.name,
                "chatId" to chatId,
                "chatName" to chatName,
                "text" to message.text,
                "type" to message.type.name,
                "senderName" to message.senderName,
                "senderId" to message.senderId,
                "timestamp" to message.timestamp,
                "starredAt" to System.currentTimeMillis(),
                "mediaUrl" to message.mediaUrl,
                "thumbnailUrl" to message.thumbnailUrl
            )
            
            firestore
                .collection(USERS_COLLECTION)
                .document(userId)
                .collection(STARRED_MESSAGES)
                .document(message.messageId)
                .set(starredMessage)
                .await()
            
            android.util.Log.d(TAG, "⭐ Message ${message.messageId} starred by $userId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to star message: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * Unstar a message
     * 
     * @param userId Current user ID
     * @param messageId Message ID to unstar
     */
    suspend fun unstarMessage(
        userId: String,
        messageId: String
    ): Result<Unit> {
        return try {
            firestore
                .collection(USERS_COLLECTION)
                .document(userId)
                .collection(STARRED_MESSAGES)
                .document(messageId)
                .delete()
                .await()
            
            android.util.Log.d(TAG, "☆ Message $messageId unstarred by $userId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to unstar message: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * Toggle star status for a message
     */
    suspend fun toggleStar(
        userId: String,
        message: Message,
        chatId: String,
        chatName: String
    ): Result<Boolean> {
        return try {
            val isCurrentlyStarred = isMessageStarred(userId, message.messageId)
            
            if (isCurrentlyStarred) {
                unstarMessage(userId, message.messageId)
                Result.success(false) // Now unstarred
            } else {
                starMessage(userId, message, chatId, chatName)
                Result.success(true) // Now starred
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Check if a message is starred
     */
    suspend fun isMessageStarred(userId: String, messageId: String): Boolean {
        return try {
            val doc = firestore
                .collection(USERS_COLLECTION)
                .document(userId)
                .collection(STARRED_MESSAGES)
                .document(messageId)
                .get()
                .await()
            
            doc.exists()
        } catch (e: Exception) {
            false
        }
    }
    
    /**
     * Star multiple messages at once
     */
    suspend fun starMessages(
        userId: String,
        messages: List<Message>,
        chatId: String,
        chatName: String
    ): Result<Int> {
        return try {
            val batch = firestore.batch()
            var count = 0
            
            messages.forEach { message ->
                val docRef = firestore
                    .collection(USERS_COLLECTION)
                    .document(userId)
                    .collection(STARRED_MESSAGES)
                    .document(message.messageId)
                
                val starredMessage = mapOf(
                    "messageId" to message.messageId,
                    "chatType" to message.chatType.name,
                    "chatId" to chatId,
                    "chatName" to chatName,
                    "text" to message.text,
                    "type" to message.type.name,
                    "senderName" to message.senderName,
                    "senderId" to message.senderId,
                    "timestamp" to message.timestamp,
                    "starredAt" to System.currentTimeMillis(),
                    "mediaUrl" to message.mediaUrl,
                    "thumbnailUrl" to message.thumbnailUrl
                )
                
                batch.set(docRef, starredMessage)
                count++
            }
            
            batch.commit().await()
            android.util.Log.d(TAG, "⭐ Starred $count messages")
            Result.success(count)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to star messages: ${e.message}")
            Result.failure(e)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // QUERY OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Get all starred messages for a user (real-time updates)
     */
    fun getStarredMessagesFlow(userId: String): Flow<List<StarredMessage>> = callbackFlow {
        val listener = firestore
            .collection(USERS_COLLECTION)
            .document(userId)
            .collection(STARRED_MESSAGES)
            .orderBy("starredAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e(TAG, "❌ Starred messages listener error: ${error.message}")
                    return@addSnapshotListener
                }
                
                val messages = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        StarredMessage(
                            messageId = doc.getString("messageId") ?: "",
                            chatType = ChatFolderType.valueOf(doc.getString("chatType") ?: "GLOBAL"),
                            chatId = doc.getString("chatId") ?: "",
                            chatName = doc.getString("chatName") ?: "",
                            text = doc.getString("text"),
                            type = MessageType.valueOf(doc.getString("type") ?: "TEXT"),
                            senderName = doc.getString("senderName") ?: "",
                            senderId = doc.getString("senderId") ?: "",
                            timestamp = doc.getLong("timestamp") ?: 0L,
                            starredAt = doc.getLong("starredAt") ?: 0L,
                            mediaUrl = doc.getString("mediaUrl"),
                            thumbnailUrl = doc.getString("thumbnailUrl")
                        )
                    } catch (e: Exception) {
                        null
                    }
                } ?: emptyList()
                
                trySend(messages)
            }
        
        awaitClose { listener.remove() }
    }
    
    /**
     * Get starred messages one-time fetch
     */
    suspend fun getStarredMessages(userId: String): List<StarredMessage> {
        return try {
            val snapshot = firestore
                .collection(USERS_COLLECTION)
                .document(userId)
                .collection(STARRED_MESSAGES)
                .orderBy("starredAt", Query.Direction.DESCENDING)
                .get()
                .await()
            
            snapshot.documents.mapNotNull { doc ->
                try {
                    StarredMessage(
                        messageId = doc.getString("messageId") ?: "",
                        chatType = ChatFolderType.valueOf(doc.getString("chatType") ?: "GLOBAL"),
                        chatId = doc.getString("chatId") ?: "",
                        chatName = doc.getString("chatName") ?: "",
                        text = doc.getString("text"),
                        type = MessageType.valueOf(doc.getString("type") ?: "TEXT"),
                        senderName = doc.getString("senderName") ?: "",
                        senderId = doc.getString("senderId") ?: "",
                        timestamp = doc.getLong("timestamp") ?: 0L,
                        starredAt = doc.getLong("starredAt") ?: 0L,
                        mediaUrl = doc.getString("mediaUrl"),
                        thumbnailUrl = doc.getString("thumbnailUrl")
                    )
                } catch (e: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to get starred messages: ${e.message}")
            emptyList()
        }
    }
    
    /**
     * Get starred message IDs for quick lookup
     */
    suspend fun getStarredMessageIds(userId: String): Set<String> {
        return try {
            val snapshot = firestore
                .collection(USERS_COLLECTION)
                .document(userId)
                .collection(STARRED_MESSAGES)
                .get()
                .await()
            
            snapshot.documents.mapNotNull { it.getString("messageId") }.toSet()
        } catch (e: Exception) {
            emptySet()
        }
    }
    
    /**
     * Get starred messages count
     */
    suspend fun getStarredCount(userId: String): Int {
        return try {
            val snapshot = firestore
                .collection(USERS_COLLECTION)
                .document(userId)
                .collection(STARRED_MESSAGES)
                .get()
                .await()
            
            snapshot.size()
        } catch (e: Exception) {
            0
        }
    }
}
