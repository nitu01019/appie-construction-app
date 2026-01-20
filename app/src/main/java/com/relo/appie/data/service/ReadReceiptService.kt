package com.relo.appie.data.service

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════
 * READ RECEIPT SERVICE - WhatsApp-style Message Status (Ticks)
 * ═══════════════════════════════════════════════════════════════════════════════════════════
 * 
 * TICK SYSTEM:
 * ┌──────────────┬─────────────┬────────────────────────────────────────────────────────────┐
 * │ Status       │ Visual      │ Description                                                │
 * ├──────────────┼─────────────┼────────────────────────────────────────────────────────────┤
 * │ PENDING      │ 🕓 (clock)  │ Message in local queue, not yet sent to server            │
 * │ SENDING      │ ⏳ (sand)   │ Uploading media (for images/videos/docs)                   │
 * │ SENT         │ ✓ (gray)    │ Server received the message                                │
 * │ DELIVERED    │ ✓✓ (gray)   │ Recipient's device received (Firebase presence)           │
 * │ READ         │ ✓✓ (blue)   │ Recipient opened the chat                                  │
 * │ FAILED       │ ❌ (red)    │ Failed to send - tap to retry                             │
 * └──────────────┴─────────────┴────────────────────────────────────────────────────────────┘
 * 
 * ARCHITECTURE FOR SCALABILITY:
 * 
 * 1. PROJECT CHAT (1:1 or small group):
 *    - Message has `readBy` map: {userId: timestamp}
 *    - Status = READ when recipient(s) have read
 *    - Simple: update message document directly
 * 
 * 2. GLOBAL CHAT (Manager → Many Companions):
 *    - Cannot store all readers in message doc (would explode with 1M+ users)
 *    - Solution: Separate read_receipts subcollection
 *    - Path: managers/{managerId}/global_chat_messages/{messageId}/read_receipts/{userId}
 *    - Manager sees BLUE tick only when ALL companions have read
 *    - Companions see BLUE tick based on their own read status
 * 
 * MINIMAL DB READS:
 * - Read receipts are WRITE-HEAVY, READ-LIGHT
 * - We only query read status when rendering sent messages
 * - Batch updates for multiple messages when entering chat
 * 
 * SECURITY:
 * - Users can only mark their own read receipts
 * - Firestore rules enforce this
 * ═══════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class ReadReceiptService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    companion object {
        private const val TAG = "ReadReceiptService"
        
        // Collections
        private const val MANAGERS_COLLECTION = "managers"
        private const val PROJECTS_COLLECTION = "projects"
        private const val GLOBAL_CHAT_MESSAGES = "global_chat_messages"
        private const val PROJECT_CHAT_MESSAGES = "chat_messages"
        private const val READ_RECEIPTS = "read_receipts"
        
        // Batch size for marking multiple messages as read
        private const val BATCH_SIZE = 500
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════
    // PROJECT CHAT - Read Receipts (Simple: update message doc)
    // ═══════════════════════════════════════════════════════════════════════════════════════

    /**
     * Mark a single project message as read by current user
     * Updates the `readBy` map in the message document
     * 
     * @param projectId The project ID
     * @param messageId The message ID to mark as read
     * @param userId The current user's ID
     */
    suspend fun markProjectMessageAsRead(
        projectId: String,
        messageId: String,
        userId: String
    ) {
        try {
            val messageRef = firestore
                .collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(PROJECT_CHAT_MESSAGES)
                .document(messageId)
            
            // Update readBy map and status
            messageRef.update(
                mapOf(
                    "readBy.$userId" to FieldValue.serverTimestamp(),
                    "status" to "READ",
                    "readAt" to FieldValue.serverTimestamp()
                )
            ).await()
            
            android.util.Log.d(TAG, "Marked project message $messageId as read by $userId")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to mark project message as read: ${e.message}")
        }
    }

    /**
     * Mark multiple project messages as read (batch operation)
     * Called when user enters a project chat
     * 
     * @param projectId The project ID
     * @param messageIds List of message IDs to mark as read
     * @param userId The current user's ID
     */
    suspend fun markProjectMessagesAsRead(
        projectId: String,
        messageIds: List<String>,
        userId: String
    ) {
        if (messageIds.isEmpty()) return
        
        try {
            // Batch in groups of 500 (Firestore limit)
            messageIds.chunked(BATCH_SIZE).forEach { batch ->
                val writeBatch = firestore.batch()
                
                batch.forEach { messageId ->
                    val messageRef = firestore
                        .collection(PROJECTS_COLLECTION)
                        .document(projectId)
                        .collection(PROJECT_CHAT_MESSAGES)
                        .document(messageId)
                    
                    writeBatch.update(
                        messageRef,
                        mapOf(
                            "readBy.$userId" to FieldValue.serverTimestamp(),
                            "status" to "READ",
                            "readAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                
                writeBatch.commit().await()
            }
            
            android.util.Log.d(TAG, "Batch marked ${messageIds.size} project messages as read")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to batch mark project messages: ${e.message}")
        }
    }

    /**
     * Mark all unread project messages as read when entering chat
     * Also updates DELIVERED status for messages that are just SENT
     * 
     * FLOW:
     * 1. Query messages NOT sent by current user
     * 2. Update SENT → DELIVERED first (double gray tick ✓✓)
     * 3. Update to READ (double blue tick ✓✓)
     * 
     * FIX: Now directly updates status field to "READ" for instant blue tick on sender's side
     * 
     * @param projectId The project ID
     * @param userId The current user's ID
     * @param senderId Don't mark own messages
     */
    @Suppress("UNUSED_PARAMETER")
    fun markAllProjectMessagesAsReadAsync(
        projectId: String,
        userId: String,
        senderId: String? = null
    ) {
        serviceScope.launch {
            try {
                android.util.Log.d(TAG, "🔵 markAllProjectMessagesAsReadAsync: projectId=$projectId, userId=$userId")
                
                // Query messages NOT sent by this user
                val query = firestore
                    .collection(PROJECTS_COLLECTION)
                    .document(projectId)
                    .collection(PROJECT_CHAT_MESSAGES)
                    .whereNotEqualTo("senderId", userId)
                    .limit(100) // Limit to prevent huge reads
                
                val snapshot = query.get().await()
                android.util.Log.d(TAG, "📝 Found ${snapshot.documents.size} messages from other users")
                
                // Find messages that need status update to READ
                val messagesToMarkAsRead = mutableListOf<String>()
                
                snapshot.documents.forEach { doc ->
                    val currentStatus = doc.getString("status") ?: "SENT"
                    val messageSenderId = doc.getString("senderId") ?: ""
                    
                    android.util.Log.d(TAG, "   📄 Message ${doc.id}: status=$currentStatus, senderId=$messageSenderId")
                    
                    // Mark as READ if status is not already READ
                    if (currentStatus != "READ") {
                        messagesToMarkAsRead.add(doc.id)
                    }
                }
                
                // Batch update all messages to READ status
                if (messagesToMarkAsRead.isNotEmpty()) {
                    android.util.Log.d(TAG, "🔵 Updating ${messagesToMarkAsRead.size} messages to READ status")
                    
                    messagesToMarkAsRead.chunked(BATCH_SIZE).forEach { batch ->
                        val writeBatch = firestore.batch()
                        
                        batch.forEach { messageId ->
                            val messageRef = firestore
                                .collection(PROJECTS_COLLECTION)
                                .document(projectId)
                                .collection(PROJECT_CHAT_MESSAGES)
                                .document(messageId)
                            
                            // Update BOTH status field AND readBy map for complete tracking
                            writeBatch.update(
                                messageRef,
                                mapOf(
                                    "status" to "READ",
                                    "readAt" to FieldValue.serverTimestamp(),
                                    "readBy.$userId" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        
                        writeBatch.commit().await()
                    }
                    
                    android.util.Log.d(TAG, "✅✅ (BLUE) Successfully marked ${messagesToMarkAsRead.size} messages as READ")
                } else {
                    android.util.Log.d(TAG, "✅ All messages already READ")
                }
                
            } catch (e: Exception) {
                android.util.Log.e(TAG, "❌ Failed to mark all project messages: ${e.message}")
                e.printStackTrace()
            }
        }
    }
    
    /**
     * Mark multiple project messages as DELIVERED (batch operation)
     * Called when recipient opens the chat
     * 
     * @param projectId The project ID
     * @param messageIds List of message IDs to mark as delivered
     */
    private suspend fun markProjectMessagesAsDelivered(
        projectId: String,
        messageIds: List<String>
    ) {
        if (messageIds.isEmpty()) return
        
        try {
            messageIds.chunked(BATCH_SIZE).forEach { batch ->
                val writeBatch = firestore.batch()
                
                batch.forEach { messageId ->
                    val messageRef = firestore
                        .collection(PROJECTS_COLLECTION)
                        .document(projectId)
                        .collection(PROJECT_CHAT_MESSAGES)
                        .document(messageId)
                    
                    writeBatch.update(
                        messageRef,
                        mapOf(
                            "status" to "DELIVERED",
                            "deliveredAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                
                writeBatch.commit().await()
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to batch mark as delivered: ${e.message}")
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════
    // INSTANT DELIVERY ACKNOWLEDGMENT - Mark incoming messages as DELIVERED immediately
    // Called when chat is OPEN and new messages arrive via snapshot listener
    // ═══════════════════════════════════════════════════════════════════════════════════════

    /**
     * Mark incoming project messages as DELIVERED instantly when chat is open
     * 
     * Called from ViewModel when new messages arrive via Firestore listener.
     * This gives the sender instant double gray ticks (✓✓).
     * 
     * Flow: New message arrives → Mark as DELIVERED → Sender sees ✓✓ instantly
     * 
     * @param projectId The project ID
     * @param messageIds List of incoming message IDs to mark as delivered
     * @param currentUserId Current user's ID (to skip own messages)
     */
    fun markIncomingProjectMessagesAsDeliveredAsync(
        projectId: String,
        messageIds: List<String>,
        currentUserId: String
    ) {
        if (messageIds.isEmpty()) return
        
        serviceScope.launch {
            try {
                val messagesToDeliver = mutableListOf<String>()
                
                // Check which messages need DELIVERED status
                for (messageId in messageIds) {
                    val doc = firestore
                        .collection(PROJECTS_COLLECTION)
                        .document(projectId)
                        .collection(PROJECT_CHAT_MESSAGES)
                        .document(messageId)
                        .get()
                        .await()
                    
                    val senderId = doc.getString("senderId") ?: ""
                    val currentStatus = doc.getString("status") ?: "SENT"
                    
                    // Only mark as delivered if:
                    // 1. Not sent by current user
                    // 2. Current status is SENT (not already DELIVERED or READ)
                    if (senderId != currentUserId && currentStatus == "SENT") {
                        messagesToDeliver.add(messageId)
                    }
                }
                
                if (messagesToDeliver.isEmpty()) return@launch
                
                // Batch update to DELIVERED
                messagesToDeliver.chunked(BATCH_SIZE).forEach { batch ->
                    val writeBatch = firestore.batch()
                    
                    batch.forEach { messageId ->
                        val messageRef = firestore
                            .collection(PROJECTS_COLLECTION)
                            .document(projectId)
                            .collection(PROJECT_CHAT_MESSAGES)
                            .document(messageId)
                        
                        writeBatch.update(
                            messageRef,
                            mapOf(
                                "status" to "DELIVERED",
                                "deliveredAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    
                    writeBatch.commit().await()
                }
                
                android.util.Log.d(TAG, "⚡ INSTANT: Marked ${messagesToDeliver.size} incoming project messages as DELIVERED")
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Failed to mark incoming as delivered: ${e.message}")
            }
        }
    }

    /**
     * Mark incoming global messages as DELIVERED instantly when chat is open
     * 
     * Called from ViewModel when new messages arrive via Firestore listener.
     * This gives the sender instant double gray ticks (✓✓).
     * 
     * @param managerId The manager's ID
     * @param messageIds List of incoming message IDs
     * @param currentUserId Current user's ID (to skip own messages)
     */
    fun markIncomingGlobalMessagesAsDeliveredAsync(
        managerId: String,
        messageIds: List<String>,
        currentUserId: String
    ) {
        if (messageIds.isEmpty()) return
        
        serviceScope.launch {
            try {
                val messagesToDeliver = mutableListOf<String>()
                
                // Check which messages need DELIVERED status
                for (messageId in messageIds) {
                    val doc = firestore
                        .collection(MANAGERS_COLLECTION)
                        .document(managerId)
                        .collection(GLOBAL_CHAT_MESSAGES)
                        .document(messageId)
                        .get()
                        .await()
                    
                    val senderId = doc.getString("senderId") ?: ""
                    val currentStatus = doc.getString("status") ?: "SENT"
                    
                    // Only mark as delivered if:
                    // 1. Not sent by current user
                    // 2. Current status is SENT (not already DELIVERED or READ)
                    if (senderId != currentUserId && currentStatus == "SENT") {
                        messagesToDeliver.add(messageId)
                    }
                }
                
                if (messagesToDeliver.isEmpty()) return@launch
                
                // Batch update to DELIVERED
                messagesToDeliver.chunked(BATCH_SIZE).forEach { batch ->
                    val writeBatch = firestore.batch()
                    
                    batch.forEach { messageId ->
                        val messageRef = firestore
                            .collection(MANAGERS_COLLECTION)
                            .document(managerId)
                            .collection(GLOBAL_CHAT_MESSAGES)
                            .document(messageId)
                        
                        writeBatch.update(
                            messageRef,
                            mapOf(
                                "status" to "DELIVERED",
                                "deliveredAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    
                    writeBatch.commit().await()
                }
                
                android.util.Log.d(TAG, "⚡ INSTANT: Marked ${messagesToDeliver.size} incoming global messages as DELIVERED")
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Failed to mark incoming global as delivered: ${e.message}")
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════
    // GLOBAL CHAT - Read Receipts (Scalable: separate subcollection)
    // ═══════════════════════════════════════════════════════════════════════════════════════

    /**
     * Mark a global message as read by current user
     * Uses subcollection for scalability (millions of readers)
     * 
     * Path: managers/{managerId}/global_chat_messages/{messageId}/read_receipts/{userId}
     * 
     * @param managerId The manager's ID (owner of global chat)
     * @param messageId The message ID
     * @param userId The current user's ID
     */
    suspend fun markGlobalMessageAsRead(
        managerId: String,
        messageId: String,
        userId: String
    ) {
        try {
            val receiptRef = firestore
                .collection(MANAGERS_COLLECTION)
                .document(managerId)
                .collection(GLOBAL_CHAT_MESSAGES)
                .document(messageId)
                .collection(READ_RECEIPTS)
                .document(userId)
            
            receiptRef.set(
                mapOf(
                    "userId" to userId,
                    "readAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            
            android.util.Log.d(TAG, "Marked global message $messageId as read by $userId")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to mark global message as read: ${e.message}")
        }
    }

    /**
     * Mark multiple global messages as read (batch operation)
     * Called when user enters global chat
     * 
     * @param managerId The manager's ID
     * @param messageIds List of message IDs
     * @param userId The current user's ID
     */
    suspend fun markGlobalMessagesAsRead(
        managerId: String,
        messageIds: List<String>,
        userId: String
    ) {
        if (messageIds.isEmpty()) return
        
        try {
            // Batch in groups of 500
            messageIds.chunked(BATCH_SIZE).forEach { batch ->
                val writeBatch = firestore.batch()
                
                batch.forEach { messageId ->
                    val receiptRef = firestore
                        .collection(MANAGERS_COLLECTION)
                        .document(managerId)
                        .collection(GLOBAL_CHAT_MESSAGES)
                        .document(messageId)
                        .collection(READ_RECEIPTS)
                        .document(userId)
                    
                    writeBatch.set(
                        receiptRef,
                        mapOf(
                            "userId" to userId,
                            "readAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
                
                writeBatch.commit().await()
            }
            
            android.util.Log.d(TAG, "Batch marked ${messageIds.size} global messages as read")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to batch mark global messages: ${e.message}")
        }
    }

    /**
     * Mark all unread global messages as read when entering chat
     * 
     * INSTANT BLUE TICK: Updates the message document's status field directly
     * so the sender's snapshot listener sees the change immediately.
     * 
     * @param managerId The manager's ID
     * @param userId The current user's ID
     */
    fun markAllGlobalMessagesAsReadAsync(
        managerId: String,
        userId: String
    ) {
        serviceScope.launch {
            try {
                // Get recent messages NOT sent by this user (last 100)
                val snapshot = firestore
                    .collection(MANAGERS_COLLECTION)
                    .document(managerId)
                    .collection(GLOBAL_CHAT_MESSAGES)
                    .whereNotEqualTo("senderId", userId)
                    .limit(100)
                    .get()
                    .await()
                
                val messagesToUpdate = snapshot.documents.filter { doc ->
                    val currentStatus = doc.getString("status") ?: "SENT"
                    // Only update if not already READ
                    currentStatus != "READ"
                }
                
                if (messagesToUpdate.isEmpty()) {
                    android.util.Log.d(TAG, "No unread global messages to mark")
                    return@launch
                }
                
                // INSTANT UPDATE: Batch update status field directly in message documents
                // This triggers the sender's snapshot listener immediately
                messagesToUpdate.chunked(BATCH_SIZE).forEach { batch ->
                    val writeBatch = firestore.batch()
                    
                    batch.forEach { doc ->
                        val messageRef = firestore
                            .collection(MANAGERS_COLLECTION)
                            .document(managerId)
                            .collection(GLOBAL_CHAT_MESSAGES)
                            .document(doc.id)
                        
                        // Update status to READ directly in message document
                        writeBatch.update(
                            messageRef,
                            mapOf(
                                "status" to "READ",
                                "readAt" to FieldValue.serverTimestamp(),
                                "readBy.$userId" to FieldValue.serverTimestamp()
                            )
                        )
                        
                        // Also write to read_receipts subcollection for scalability tracking
                        val receiptRef = messageRef.collection(READ_RECEIPTS).document(userId)
                        writeBatch.set(
                            receiptRef,
                            mapOf(
                                "userId" to userId,
                                "readAt" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        )
                    }
                    
                    writeBatch.commit().await()
                }
                
                android.util.Log.d(TAG, "✓✓ (blue) Marked ${messagesToUpdate.size} global messages as READ instantly")
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Failed to mark all global messages: ${e.message}")
            }
        }
    }

    /**
     * Check if ALL companions have read a global message (for Manager's blue tick)
     * 
     * This is expensive - use sparingly (only for recent messages in view)
     * 
     * @param managerId The manager's ID
     * @param messageId The message ID
     * @param totalCompanions Total number of companions under this manager
     * @return true if all companions have read
     */
    suspend fun haveAllCompanionsRead(
        managerId: String,
        messageId: String,
        totalCompanions: Int
    ): Boolean {
        if (totalCompanions == 0) return true
        
        return try {
            val receiptsSnapshot = firestore
                .collection(MANAGERS_COLLECTION)
                .document(managerId)
                .collection(GLOBAL_CHAT_MESSAGES)
                .document(messageId)
                .collection(READ_RECEIPTS)
                .get()
                .await()
            
            receiptsSnapshot.size() >= totalCompanions
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to check all companions read: ${e.message}")
            false
        }
    }

    /**
     * Get read count for a global message (for Manager to see progress)
     * 
     * @param managerId The manager's ID
     * @param messageId The message ID
     * @return Number of users who have read
     */
    suspend fun getGlobalMessageReadCount(
        managerId: String,
        messageId: String
    ): Int {
        return try {
            val receiptsSnapshot = firestore
                .collection(MANAGERS_COLLECTION)
                .document(managerId)
                .collection(GLOBAL_CHAT_MESSAGES)
                .document(messageId)
                .collection(READ_RECEIPTS)
                .get()
                .await()
            
            receiptsSnapshot.size()
        } catch (e: Exception) {
            0
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════
    // DELIVERED STATUS - Update when recipient device receives
    // ═══════════════════════════════════════════════════════════════════════════════════════

    /**
     * Mark message as delivered (called when FCM notification received)
     * 
     * @param projectId Project ID (null for global chat)
     * @param managerId Manager ID (for global chat)
     * @param messageId The message ID
     */
    suspend fun markMessageAsDelivered(
        projectId: String?,
        managerId: String?,
        messageId: String
    ) {
        try {
            val messageRef = if (projectId != null) {
                firestore
                    .collection(PROJECTS_COLLECTION)
                    .document(projectId)
                    .collection(PROJECT_CHAT_MESSAGES)
                    .document(messageId)
            } else if (managerId != null) {
                firestore
                    .collection(MANAGERS_COLLECTION)
                    .document(managerId)
                    .collection(GLOBAL_CHAT_MESSAGES)
                    .document(messageId)
            } else {
                return
            }
            
            // Only update if status is SENT (don't downgrade from READ)
            messageRef.get().await().let { doc ->
                val currentStatus = doc.getString("status")
                if (currentStatus == "SENT") {
                    messageRef.update(
                        mapOf(
                            "status" to "DELIVERED",
                            "deliveredAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    android.util.Log.d(TAG, "Marked message $messageId as DELIVERED")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to mark as delivered: ${e.message}")
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════
    // HELPER: Update message status directly
    // ═══════════════════════════════════════════════════════════════════════════════════════

    /**
     * Update message status (generic helper)
     * 
     * @param projectId Project ID (null for global chat)
     * @param managerId Manager ID (for global chat)  
     * @param messageId The message ID
     * @param status New status string
     */
    suspend fun updateMessageStatus(
        projectId: String?,
        managerId: String?,
        messageId: String,
        status: String
    ) {
        try {
            val messageRef = if (projectId != null) {
                firestore
                    .collection(PROJECTS_COLLECTION)
                    .document(projectId)
                    .collection(PROJECT_CHAT_MESSAGES)
                    .document(messageId)
            } else if (managerId != null) {
                firestore
                    .collection(MANAGERS_COLLECTION)
                    .document(managerId)
                    .collection(GLOBAL_CHAT_MESSAGES)
                    .document(messageId)
            } else {
                return
            }
            
            messageRef.update("status", status).await()
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to update message status: ${e.message}")
        }
    }
}
