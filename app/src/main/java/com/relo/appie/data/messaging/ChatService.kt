package com.relo.appie.data.messaging

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CHAT SERVICE - Core messaging service with completely separate pipelines
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * TWO COMPLETELY SEPARATE CHAT PIPELINES:
 * 
 * ┌─────────────────────────────────────────────────────────────────────────────┐
 * │  PIPELINE 1: GLOBAL CHAT                                                    │
 * │  ─────────────────────────────────────────────────────────────────────────  │
 * │  Path: managers/{managerId}/global_chat_messages/{messageId}               │
 * │                                                                             │
 * │  WHO CAN ACCESS:                                                            │
 * │  • Manager (owner) - can send and receive                                   │
 * │  • All Companions linked to this manager - can send and receive             │
 * │                                                                             │
 * │  HOW IT WORKS:                                                              │
 * │  1. Manager sends → All companions receive                                  │
 * │  2. Companion sends → Manager + all companions receive                      │
 * │  3. Messages stored under manager's document                                │
 * └─────────────────────────────────────────────────────────────────────────────┘
 * 
 * ┌─────────────────────────────────────────────────────────────────────────────┐
 * │  PIPELINE 2: PROJECT CHAT                                                   │
 * │  ─────────────────────────────────────────────────────────────────────────  │
 * │  Path: projects/{projectId}/chat_messages/{messageId}                      │
 * │                                                                             │
 * │  WHO CAN ACCESS:                                                            │
 * │  • Manager (project owner) - can send and receive                           │
 * │  • Companions assigned to this project (in assignedWorkerIds array)        │
 * │                                                                             │
 * │  HOW IT WORKS:                                                              │
 * │  1. Manager sends → Only assigned companions receive                        │
 * │  2. Companion sends → Manager + assigned companions receive                 │
 * │  3. Messages stored under project's document                                │
 * │  4. When companion added to project → they see project chat                 │
 * └─────────────────────────────────────────────────────────────────────────────┘
 * 
 * MESSAGE FLOW:
 * 
 *   Sender                    Firestore                     Recipients
 *     │                          │                              │
 *     │  1. Send message         │                              │
 *     │─────────────────────────>│                              │
 *     │                          │                              │
 *     │  2. Save & timestamp     │                              │
 *     │                          │                              │
 *     │                          │  3. Real-time listener       │
 *     │                          │  pushes to all subscribers   │
 *     │                          │─────────────────────────────>│
 *     │                          │                              │
 *     │  4. Status: SENT ✓       │                              │
 *     │<─────────────────────────│                              │
 *     │                          │                              │
 *     │                          │  5. Recipient online         │
 *     │                          │     Status: DELIVERED ✓✓     │
 *     │<─────────────────────────│─────────────────────────────>│
 *     │                          │                              │
 *     │                          │  6. Recipient opens chat     │
 *     │                          │     Status: READ ✓✓ (blue)   │
 *     │<─────────────────────────│─────────────────────────────>│
 * 
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class ChatService @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    companion object {
        private const val TAG = "ChatService"
        
        // Firestore collections
        private const val MANAGERS = "managers"
        private const val PROJECTS = "projects"
        private const val USERS = "users"
        private const val WORKERS = "workers"
        
        // Subcollections
        private const val GLOBAL_MESSAGES = "global_chat_messages"
        private const val PROJECT_MESSAGES = "chat_messages"
        private const val CHAT_META = "chat_meta"
    }

    private val currentUserId: String
        get() = auth.currentUser?.uid ?: ""

    // ═══════════════════════════════════════════════════════════════════════════
    // 🌐 GLOBAL CHAT PIPELINE
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Send message to GLOBAL chat
     * 
     * @param managerId The manager's ID (owner of global chat)
     * @param text Message text
     * @param senderName Display name of sender
     * @param senderRole MANAGER or COMPANION
     * @return Result with messageId on success
     */
    suspend fun sendGlobalMessage(
        managerId: String,
        text: String,
        senderName: String,
        senderPhoto: String? = null,
        senderRole: SenderRole = SenderRole.COMPANION
    ): Result<String> {
        return try {
            val senderId = currentUserId
            if (senderId.isEmpty()) {
                return Result.failure(Exception("User not authenticated"))
            }

            // Generate unique message ID
            val messageId = firestore.collection("_").document().id
            
            // Build message document
            val messageData = hashMapOf(
                "messageId" to messageId,
                "senderId" to senderId,
                "senderName" to senderName,
                "senderPhoto" to senderPhoto,
                "senderRole" to senderRole.name,
                "text" to text,
                "type" to MessageType.TEXT.name,
                "status" to MessageStatus.SENT.name,
                "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "chatType" to ChatFolderType.GLOBAL.name
            )

            // Save to: managers/{managerId}/global_chat_messages/{messageId}
            firestore.collection(MANAGERS)
                .document(managerId)
                .collection(GLOBAL_MESSAGES)
                .document(messageId)
                .set(messageData)
                .await()

            // Update chat metadata for last message preview
            val metaData = hashMapOf(
                "lastMessage" to text,
                "lastMessageTime" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "lastMessageSenderId" to senderId,
                "lastMessageSenderName" to senderName
            )
            
            firestore.collection(MANAGERS)
                .document(managerId)
                .set(hashMapOf("global_chat_meta" to metaData), SetOptions.merge())
                .await()

            android.util.Log.d(TAG, "✅ Global message sent: $messageId")
            Result.success(messageId)

        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Global message failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Listen to GLOBAL chat messages in real-time
     * 
     * @param managerId The manager's ID
     * @return Flow of messages, sorted by timestamp
     */
    fun observeGlobalMessages(managerId: String): Flow<List<Message>> = callbackFlow {
        android.util.Log.d(TAG, "📡 Subscribing to global chat: $managerId")

        val query = firestore.collection(MANAGERS)
            .document(managerId)
            .collection(GLOBAL_MESSAGES)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .limitToLast(100)

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                android.util.Log.e(TAG, "❌ Global messages error: ${error.message}")
                trySend(emptyList())
                return@addSnapshotListener
            }

            val messages = snapshot?.documents?.mapNotNull { doc ->
                parseMessage(doc)
            } ?: emptyList()

            android.util.Log.d(TAG, "📨 Global messages received: ${messages.size}")
            trySend(messages)
        }

        awaitClose { 
            android.util.Log.d(TAG, "🔌 Unsubscribed from global chat")
            listener.remove() 
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 🏗️ PROJECT CHAT PIPELINE (Completely Separate)
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Send message to PROJECT chat
     * 
     * @param projectId The project's ID
     * @param text Message text
     * @param senderName Display name of sender
     * @param senderRole MANAGER or COMPANION
     * @return Result with messageId on success
     */
    suspend fun sendProjectMessage(
        projectId: String,
        text: String,
        senderName: String,
        senderPhoto: String? = null,
        senderRole: SenderRole = SenderRole.COMPANION
    ): Result<String> {
        return try {
            val senderId = currentUserId
            if (senderId.isEmpty()) {
                return Result.failure(Exception("User not authenticated"))
            }

            // Generate unique message ID
            val messageId = firestore.collection("_").document().id
            
            // Build message document
            val messageData = hashMapOf(
                "messageId" to messageId,
                "senderId" to senderId,
                "senderName" to senderName,
                "senderPhoto" to senderPhoto,
                "senderRole" to senderRole.name,
                "text" to text,
                "type" to MessageType.TEXT.name,
                "status" to MessageStatus.SENT.name,
                "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "chatType" to ChatFolderType.PROJECT.name,
                "projectId" to projectId
            )

            // Save to: projects/{projectId}/chat_messages/{messageId}
            firestore.collection(PROJECTS)
                .document(projectId)
                .collection(PROJECT_MESSAGES)
                .document(messageId)
                .set(messageData)
                .await()

            // Update chat metadata for last message preview
            val metaData = hashMapOf(
                "lastMessage" to text,
                "lastMessageTime" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "lastMessageSenderId" to senderId,
                "lastMessageSenderName" to senderName
            )
            
            firestore.collection(PROJECTS)
                .document(projectId)
                .update("chat_meta", metaData)
                .await()

            android.util.Log.d(TAG, "✅ Project message sent: $messageId to project $projectId")
            Result.success(messageId)

        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Project message failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Listen to PROJECT chat messages in real-time
     * 
     * @param projectId The project's ID
     * @return Flow of messages, sorted by timestamp
     */
    fun observeProjectMessages(projectId: String): Flow<List<Message>> = callbackFlow {
        android.util.Log.d(TAG, "📡 Subscribing to project chat: $projectId")

        val query = firestore.collection(PROJECTS)
            .document(projectId)
            .collection(PROJECT_MESSAGES)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .limitToLast(100)

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                android.util.Log.e(TAG, "❌ Project messages error: ${error.message}")
                trySend(emptyList())
                return@addSnapshotListener
            }

            val messages = snapshot?.documents?.mapNotNull { doc ->
                parseMessage(doc)
            } ?: emptyList()

            android.util.Log.d(TAG, "📨 Project messages received: ${messages.size} for project $projectId")
            trySend(messages)
        }

        awaitClose { 
            android.util.Log.d(TAG, "🔌 Unsubscribed from project chat: $projectId")
            listener.remove() 
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 📊 MESSAGE STATUS UPDATES (ACK System)
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Update message status to DELIVERED
     * Called when recipient comes online
     */
    suspend fun markAsDelivered(
        chatType: ChatFolderType,
        targetId: String,
        messageId: String
    ) {
        try {
            val docRef = when (chatType) {
                ChatFolderType.GLOBAL -> firestore.collection(MANAGERS)
                    .document(targetId)
                    .collection(GLOBAL_MESSAGES)
                    .document(messageId)
                    
                ChatFolderType.PROJECT -> firestore.collection(PROJECTS)
                    .document(targetId)
                    .collection(PROJECT_MESSAGES)
                    .document(messageId)
            }

            docRef.update(
                mapOf(
                    "status" to MessageStatus.DELIVERED.name,
                    "deliveredAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                )
            ).await()

            android.util.Log.d(TAG, "✓✓ Message delivered: $messageId")

        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to mark as delivered: ${e.message}")
        }
    }

    /**
     * Update message status to READ
     * Called when recipient opens the chat
     */
    suspend fun markAsRead(
        chatType: ChatFolderType,
        targetId: String,
        messageId: String
    ) {
        try {
            val docRef = when (chatType) {
                ChatFolderType.GLOBAL -> firestore.collection(MANAGERS)
                    .document(targetId)
                    .collection(GLOBAL_MESSAGES)
                    .document(messageId)
                    
                ChatFolderType.PROJECT -> firestore.collection(PROJECTS)
                    .document(targetId)
                    .collection(PROJECT_MESSAGES)
                    .document(messageId)
            }

            docRef.update(
                mapOf(
                    "status" to MessageStatus.READ.name,
                    "readAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                )
            ).await()

            android.util.Log.d(TAG, "✓✓ (blue) Message read: $messageId")

        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to mark as read: ${e.message}")
        }
    }

    /**
     * Mark all unread messages in a chat as READ
     */
    suspend fun markAllAsRead(
        chatType: ChatFolderType,
        targetId: String
    ) {
        try {
            val userId = currentUserId
            if (userId.isEmpty()) return

            val collectionRef = when (chatType) {
                ChatFolderType.GLOBAL -> firestore.collection(MANAGERS)
                    .document(targetId)
                    .collection(GLOBAL_MESSAGES)
                    
                ChatFolderType.PROJECT -> firestore.collection(PROJECTS)
                    .document(targetId)
                    .collection(PROJECT_MESSAGES)
            }

            // Get unread messages not sent by current user
            val unreadMessages = collectionRef
                .whereIn("status", listOf(MessageStatus.SENT.name, MessageStatus.DELIVERED.name))
                .whereNotEqualTo("senderId", userId)
                .get()
                .await()

            if (unreadMessages.isEmpty) return

            // Batch update all to READ
            val batch = firestore.batch()
            val now = com.google.firebase.firestore.FieldValue.serverTimestamp()
            
            unreadMessages.documents.forEach { doc ->
                batch.update(doc.reference, mapOf(
                    "status" to MessageStatus.READ.name,
                    "readAt" to now
                ))
            }
            
            batch.commit().await()

            android.util.Log.d(TAG, "✓✓ (blue) Marked ${unreadMessages.size()} messages as read")

        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to mark all as read: ${e.message}")
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 👤 USER HELPERS
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Get manager ID for current user
     * - If user is Manager: returns their own ID
     * - If user is Companion: returns their linked manager's ID
     */
    suspend fun getManagerIdForCurrentUser(): String? {
        val userId = currentUserId
        if (userId.isEmpty()) return null

        return try {
            // First check if user is a manager
            val userDoc = firestore.collection(USERS).document(userId).get().await()
            val role = userDoc.getString("role") ?: userDoc.getString("userType") ?: ""
            
            if (role.lowercase() in listOf("manager", "contractor", "admin")) {
                return userId // User is the manager
            }

            // User is a companion - get their manager ID
            val contractorId = userDoc.getString("contractorId") ?: userDoc.getString("managerId")
            if (contractorId != null) return contractorId

            // Check workers collection
            val workerDoc = firestore.collection(WORKERS).document(userId).get().await()
            workerDoc.getString("contractorId")

        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to get manager ID: ${e.message}")
            null
        }
    }

    /**
     * Get projects assigned to current user
     */
    suspend fun getAssignedProjects(): List<String> {
        val userId = currentUserId
        if (userId.isEmpty()) return emptyList()

        return try {
            val snapshot = firestore.collection(PROJECTS)
                .whereArrayContains("assignedWorkerIds", userId)
                .get()
                .await()

            snapshot.documents.mapNotNull { it.id }

        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to get assigned projects: ${e.message}")
            emptyList()
        }
    }

    /**
     * Check if current user is assigned to a project
     */
    suspend fun isUserAssignedToProject(projectId: String): Boolean {
        val userId = currentUserId
        if (userId.isEmpty()) return false

        return try {
            val projectDoc = firestore.collection(PROJECTS).document(projectId).get().await()
            val assignedWorkerIds = projectDoc.get("assignedWorkerIds") as? List<*> ?: emptyList<String>()
            val contractorId = projectDoc.getString("contractorId")
            
            // User is either the manager or an assigned worker
            userId == contractorId || assignedWorkerIds.contains(userId)

        } catch (e: Exception) {
            false
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 🔧 HELPERS
    // ═══════════════════════════════════════════════════════════════════════════

    private fun parseMessage(doc: com.google.firebase.firestore.DocumentSnapshot): Message? {
        return try {
            Message(
                messageId = doc.getString("messageId") ?: return null,
                senderId = doc.getString("senderId") ?: "",
                senderName = doc.getString("senderName") ?: "",
                senderPhoto = doc.getString("senderPhoto"),
                senderRole = try { 
                    SenderRole.valueOf(doc.getString("senderRole") ?: "COMPANION") 
                } catch (e: Exception) { 
                    SenderRole.COMPANION 
                },
                text = doc.getString("text"),
                type = try { 
                    MessageType.valueOf(doc.getString("type") ?: "TEXT") 
                } catch (e: Exception) { 
                    MessageType.TEXT 
                },
                mediaUrl = doc.getString("mediaUrl"),
                thumbnailUrl = doc.getString("thumbnailUrl"),
                localUri = doc.getString("localUri"),
                mediaSize = doc.getLong("mediaSize") ?: 0,
                durationSec = doc.getLong("durationSec")?.toInt() ?: 0,
                status = try { 
                    MessageStatus.valueOf(doc.getString("status") ?: "SENT") 
                } catch (e: Exception) { 
                    MessageStatus.SENT 
                },
                timestamp = doc.getTimestamp("timestamp")?.toDate()?.time ?: System.currentTimeMillis(),
                sentAt = doc.getTimestamp("sentAt")?.toDate()?.time,
                deliveredAt = doc.getTimestamp("deliveredAt")?.toDate()?.time,
                readAt = doc.getTimestamp("readAt")?.toDate()?.time,
                replyToId = doc.getString("replyToId"),
                replyToText = doc.getString("replyToText"),
                chatType = try { 
                    ChatFolderType.valueOf(doc.getString("chatType") ?: "GLOBAL") 
                } catch (e: Exception) { 
                    ChatFolderType.GLOBAL 
                },
                projectId = doc.getString("projectId")
            )
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to parse message: ${e.message}")
            null
        }
    }
}
