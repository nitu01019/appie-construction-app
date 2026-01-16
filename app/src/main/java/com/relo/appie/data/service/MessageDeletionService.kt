package com.relo.appie.data.service

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * MESSAGE DELETION SERVICE - WhatsApp-style Message Deletion
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * DELETION TYPES:
 * ┌────────────────────────┬─────────────────────────────────────────────────────────────────────────┐
 * │ Type                   │ Behavior                                                                │
 * ├────────────────────────┼─────────────────────────────────────────────────────────────────────────┤
 * │ DELETE_FOR_ME          │ - Adds userId to 'deletedFor' array                                    │
 * │                        │ - Message completely hidden for this user only                          │
 * │                        │ - Other users still see the message normally                            │
 * │                        │ - Available to: ANYONE (for their own view)                            │
 * ├────────────────────────┼─────────────────────────────────────────────────────────────────────────┤
 * │ DELETE_FOR_EVERYONE    │ - Sets 'isDeletedForEveryone' = true                                   │
 * │                        │ - All users see "🚫 This message was deleted"                          │
 * │                        │ - Original content permanently hidden                                   │
 * │                        │ - Available to: SENDER ONLY (verified via senderId)                    │
 * └────────────────────────┴─────────────────────────────────────────────────────────────────────────┘
 * 
 * CHAT TYPES:
 * 1. GLOBAL CHAT: managers/{managerId}/global_chat_messages/{messageId}
 *    - Only sender can delete for everyone
 *    - Anyone can delete for themselves
 * 
 * 2. PROJECT CHAT: projects/{projectId}/chat_messages/{messageId}
 *    - Only sender can delete for everyone
 *    - Both sides can delete for themselves (their own messages)
 * 
 * SCALABILITY:
 * - Uses Firestore atomic updates (FieldValue.arrayUnion)
 * - No read-before-write for DELETE_FOR_ME
 * - Instant deletion, no background processing needed
 * - Works with millions of messages
 * 
 * SECURITY:
 * - DELETE_FOR_EVERYONE validates senderId at app level before calling
 * - Firestore rules allow update (app handles authorization)
 * - Cannot delete for everyone if not the sender
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class MessageDeletionService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "MessageDeletionService"
        
        // Collections
        private const val MANAGERS_COLLECTION = "managers"
        private const val PROJECTS_COLLECTION = "projects"
        private const val GLOBAL_CHAT_MESSAGES = "global_chat_messages"
        private const val PROJECT_CHAT_MESSAGES = "chat_messages"
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // GLOBAL CHAT DELETION
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    /**
     * Delete a global chat message for the current user only
     * Message will be hidden only for this user
     * 
     * @param managerId Manager ID (chat owner)
     * @param messageId Message to delete
     * @param userId Current user who wants to delete
     * @return Result success/failure
     */
    suspend fun deleteGlobalMessageForMe(
        managerId: String,
        messageId: String,
        userId: String
    ): Result<Unit> {
        return try {
            val messageRef = firestore
                .collection(MANAGERS_COLLECTION)
                .document(managerId)
                .collection(GLOBAL_CHAT_MESSAGES)
                .document(messageId)
            
            // Atomically add userId to deletedFor array
            messageRef.update(
                mapOf("deletedFor" to FieldValue.arrayUnion(userId))
            ).await()
            
            android.util.Log.d(TAG, "✅ Global message $messageId deleted for user $userId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to delete global message for me: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Delete a global chat message for everyone
     * Shows "This message was deleted" for all users
     * 
     * SECURITY: Only the sender can delete for everyone
     * Caller MUST verify senderId == userId before calling this
     * 
     * @param managerId Manager ID (chat owner)
     * @param messageId Message to delete
     * @param senderId Original sender (must match for security)
     * @return Result success/failure
     */
    suspend fun deleteGlobalMessageForEveryone(
        managerId: String,
        messageId: String,
        senderId: String
    ): Result<Unit> {
        return try {
            val messageRef = firestore
                .collection(MANAGERS_COLLECTION)
                .document(managerId)
                .collection(GLOBAL_CHAT_MESSAGES)
                .document(messageId)
            
            // First verify the sender (read before write for security)
            val doc = messageRef.get().await()
            val actualSenderId = doc.getString("senderId")
            
            if (actualSenderId != senderId) {
                android.util.Log.e(TAG, "❌ Security: User $senderId cannot delete message from $actualSenderId")
                return Result.failure(SecurityException("Only the sender can delete for everyone"))
            }
            
            // Mark as deleted for everyone
            messageRef.update(
                mapOf(
                    "isDeletedForEveryone" to true,
                    "deletedForEveryoneAt" to FieldValue.serverTimestamp(),
                    "deletedForEveryoneBy" to senderId,
                    // Clear sensitive content but keep structure
                    "text" to null,
                    "mediaUrl" to null,
                    "thumbnailUrl" to null,
                    "localUri" to null,
                    "fileName" to null,
                    "waveform" to null
                )
            ).await()
            
            android.util.Log.d(TAG, "✅ Global message $messageId deleted for everyone by $senderId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to delete global message for everyone: ${e.message}")
            Result.failure(e)
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PROJECT CHAT DELETION
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    /**
     * Delete a project chat message for the current user only
     * Message will be hidden only for this user
     * 
     * @param projectId Project ID
     * @param messageId Message to delete
     * @param userId Current user who wants to delete
     * @return Result success/failure
     */
    suspend fun deleteProjectMessageForMe(
        projectId: String,
        messageId: String,
        userId: String
    ): Result<Unit> {
        return try {
            val messageRef = firestore
                .collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(PROJECT_CHAT_MESSAGES)
                .document(messageId)
            
            // Atomically add userId to deletedFor array
            messageRef.update(
                mapOf("deletedFor" to FieldValue.arrayUnion(userId))
            ).await()
            
            android.util.Log.d(TAG, "✅ Project message $messageId deleted for user $userId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to delete project message for me: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Delete a project chat message for everyone
     * Shows "This message was deleted" for all users
     * 
     * SECURITY: Only the sender can delete for everyone
     * Caller MUST verify senderId == userId before calling this
     * 
     * @param projectId Project ID
     * @param messageId Message to delete
     * @param senderId Original sender (must match for security)
     * @return Result success/failure
     */
    suspend fun deleteProjectMessageForEveryone(
        projectId: String,
        messageId: String,
        senderId: String
    ): Result<Unit> {
        return try {
            val messageRef = firestore
                .collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(PROJECT_CHAT_MESSAGES)
                .document(messageId)
            
            // First verify the sender (read before write for security)
            val doc = messageRef.get().await()
            val actualSenderId = doc.getString("senderId")
            
            if (actualSenderId != senderId) {
                android.util.Log.e(TAG, "❌ Security: User $senderId cannot delete message from $actualSenderId")
                return Result.failure(SecurityException("Only the sender can delete for everyone"))
            }
            
            // Mark as deleted for everyone
            messageRef.update(
                mapOf(
                    "isDeletedForEveryone" to true,
                    "deletedForEveryoneAt" to FieldValue.serverTimestamp(),
                    "deletedForEveryoneBy" to senderId,
                    // Clear sensitive content but keep structure
                    "text" to null,
                    "mediaUrl" to null,
                    "thumbnailUrl" to null,
                    "localUri" to null,
                    "fileName" to null,
                    "waveform" to null
                )
            ).await()
            
            android.util.Log.d(TAG, "✅ Project message $messageId deleted for everyone by $senderId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to delete project message for everyone: ${e.message}")
            Result.failure(e)
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // UNIFIED DELETE METHOD
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    /**
     * Unified delete method - handles both chat types and deletion modes
     * 
     * @param chatType "global" or "project"
     * @param chatId managerId (for global) or projectId (for project)
     * @param messageId Message to delete
     * @param userId Current user ID
     * @param senderId Original message sender ID
     * @param deleteForEveryone true = delete for everyone, false = delete for me only
     * @return Result success/failure
     */
    suspend fun deleteMessage(
        chatType: String,
        chatId: String,
        messageId: String,
        userId: String,
        senderId: String,
        deleteForEveryone: Boolean
    ): Result<Unit> {
        return when {
            chatType == "global" && deleteForEveryone -> {
                if (userId != senderId) {
                    Result.failure(SecurityException("Only the sender can delete for everyone"))
                } else {
                    deleteGlobalMessageForEveryone(chatId, messageId, senderId)
                }
            }
            chatType == "global" && !deleteForEveryone -> {
                deleteGlobalMessageForMe(chatId, messageId, userId)
            }
            chatType == "project" && deleteForEveryone -> {
                if (userId != senderId) {
                    Result.failure(SecurityException("Only the sender can delete for everyone"))
                } else {
                    deleteProjectMessageForEveryone(chatId, messageId, senderId)
                }
            }
            chatType == "project" && !deleteForEveryone -> {
                deleteProjectMessageForMe(chatId, messageId, userId)
            }
            else -> Result.failure(IllegalArgumentException("Invalid chat type: $chatType"))
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // UNDO DELETE (Optional - for "Undo" feature within time window)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    /**
     * Undo delete for me - removes user from deletedFor array
     * Can be called within a short time window after deletion
     * 
     * @param chatType "global" or "project"
     * @param chatId managerId or projectId
     * @param messageId Message ID
     * @param userId User to remove from deletedFor
     */
    suspend fun undoDeleteForMe(
        chatType: String,
        chatId: String,
        messageId: String,
        userId: String
    ): Result<Unit> {
        return try {
            val messageRef = when (chatType) {
                "global" -> firestore
                    .collection(MANAGERS_COLLECTION)
                    .document(chatId)
                    .collection(GLOBAL_CHAT_MESSAGES)
                    .document(messageId)
                "project" -> firestore
                    .collection(PROJECTS_COLLECTION)
                    .document(chatId)
                    .collection(PROJECT_CHAT_MESSAGES)
                    .document(messageId)
                else -> return Result.failure(IllegalArgumentException("Invalid chat type"))
            }
            
            messageRef.update(
                mapOf("deletedFor" to FieldValue.arrayRemove(userId))
            ).await()
            
            android.util.Log.d(TAG, "✅ Undo delete for me: $messageId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to undo delete: ${e.message}")
            Result.failure(e)
        }
    }
}
