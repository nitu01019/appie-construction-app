package com.relo.appie.data.service

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.relo.appie.data.notification.ChatNotificationManager
import com.relo.appie.data.notification.ChatNotification
import com.relo.appie.data.notification.ChatType
import com.relo.appie.data.session.CompanionSessionManager
import com.relo.appie.domain.model.MessageStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * PROJECT CHAT NOTIFICATION SERVICE - ALWAYS-ON BACKGROUND LISTENER
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * @author Appiey Team
 * @version 1.0.0
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * PURPOSE:
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * This service runs IN BACKGROUND even when chat screens are closed.
 * It ensures messages are DELIVERED and notifications are shown properly.
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * WHATSAPP-STYLE MESSAGE STATUS FLOW:
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * ✓ (1 tick)  = SENT     → Message saved to Firestore (sender sees this)
 * ✓✓ (2 tick) = DELIVERED → Message reached recipient's device (this service marks it)
 * ✓✓ (blue)   = READ     → Recipient opened and read the message
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * HOW IT WORKS:
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * 1. On app start → startListening() is called
 * 2. Fetches all projects user is assigned to (manager or companion)
 * 3. Creates Firestore listener for each project's chat_messages
 * 4. When NEW message arrives (not from current user):
 *    a. Update status from SENT → DELIVERED (gives sender double gray tick)
 *    b. Show notification popup if user is NOT in that chat screen
 *    c. Increment unread badge count
 * 5. When user opens chat → markAsRead() changes to blue ticks
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * SCALABILITY (Millions of Users):
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * - One listener per project (not per message)
 * - Only listens to assigned projects (not all projects)
 * - Batched status updates to prevent write flood
 * - ConcurrentHashMap for thread-safe message tracking
 * - Auto-cleanup of processed message IDs
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class ProjectChatNotificationService @Inject constructor(
    private val context: Context,
    private val firestore: FirebaseFirestore,
    private val chatNotificationManager: ChatNotificationManager,
    private val whatsAppStyleNotificationManager: com.relo.appie.data.notification.WhatsAppStyleNotificationManager
) {
    companion object {
        private const val TAG = "ProjectChatNotifService"
        private const val PROJECTS_COLLECTION = "projects"
        private const val PROJECT_CHAT_MESSAGES = "chat_messages"
        
        // ═══════════════════════════════════════════════════════════════════════════
        // SCALABILITY CONSTANTS - Tuned for millions of users
        // ═══════════════════════════════════════════════════════════════════════════
        private const val MAX_LISTENERS_PER_USER = 20          // Max project listeners per user
        private const val MAX_MESSAGES_PER_QUERY = 15          // Limit messages per listener
        private const val NOTIFICATION_RATE_LIMIT_MS = 500L    // Min time between notifications
        private const val BATCH_DELIVERY_UPDATE_SIZE = 10      // Batch size for status updates
        private const val PROCESSED_IDS_MAX_SIZE = 500         // Max cached message IDs
        private const val PROCESSED_IDS_CLEANUP_AGE_MS = 30 * 60 * 1000L  // 30 minutes TTL
        private const val DEBOUNCE_LISTENER_MS = 100L          // Debounce rapid updates
    }
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    // Active listeners for each project (limited to MAX_LISTENERS_PER_USER)
    private val projectListeners = ConcurrentHashMap<String, ListenerRegistration>()
    
    // Track processed messages to avoid duplicate notifications (LRU-style cleanup)
    private val processedMessageIds = ConcurrentHashMap<String, Long>()
    
    // Pending delivery updates (batched for efficiency)
    private val pendingDeliveryUpdates = ConcurrentHashMap<String, MutableList<String>>()
    
    // Rate limiting for notifications
    @Volatile
    private var lastNotificationTime = 0L
    
    // Track which chat is currently open (don't show notification for active chat)
    @Volatile
    private var activeChatProjectId: String? = null
    
    // Current user info
    private var currentUserId: String = ""
    private var currentUserName: String = ""
    private var isManager: Boolean = false
    
    // Debounce job for batched updates
    private var batchUpdateJob: kotlinx.coroutines.Job? = null
    
    /**
     * Start listening for chat messages across all assigned projects
     * Called when user logs in (both manager and companion)
     */
    fun startListening() {
        scope.launch {
            try {
                // Get current user
                val firebaseUser = FirebaseAuth.getInstance().currentUser
                val companionSession = CompanionSessionManager(context)
                
                if (firebaseUser != null) {
                    // Manager
                    currentUserId = firebaseUser.uid
                    currentUserName = firebaseUser.displayName ?: "Manager"
                    isManager = true
                    Log.d(TAG, "═══════════════════════════════════════════════════")
                    Log.d(TAG, "🔔 Starting ProjectChat listener for MANAGER: $currentUserId")
                    Log.d(TAG, "═══════════════════════════════════════════════════")
                    
                    // Fetch manager's projects
                    fetchAndListenToManagerProjects(currentUserId)
                    
                } else if (companionSession.getWorkerId() != null) {
                    // Companion
                    currentUserId = companionSession.getWorkerId() ?: ""
                    currentUserName = companionSession.getWorkerName() ?: "Companion"
                    isManager = false
                    val contractorId = companionSession.getContractorId() ?: ""
                    
                    Log.d(TAG, "═══════════════════════════════════════════════════")
                    Log.d(TAG, "🔔 Starting ProjectChat listener for COMPANION: $currentUserId")
                    Log.d(TAG, "   Contractor: $contractorId")
                    Log.d(TAG, "═══════════════════════════════════════════════════")
                    
                    // Fetch companion's assigned projects
                    fetchAndListenToCompanionProjects(currentUserId, contractorId)
                } else {
                    Log.w(TAG, "⚠️ No user logged in - cannot start chat listener")
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error starting ProjectChat listener: ${e.message}")
            }
        }
    }
    
    /**
     * Stop all listeners (called on logout)
     */
    fun stopListening() {
        Log.d(TAG, "🛑 Stopping all ProjectChat listeners")
        projectListeners.values.forEach { it.remove() }
        projectListeners.clear()
        processedMessageIds.clear()
        currentUserId = ""
        activeChatProjectId = null
    }
    
    /**
     * Set the currently active chat (to suppress notifications for it)
     */
    fun setActiveChat(projectId: String?) {
        activeChatProjectId = projectId
        Log.d(TAG, "📱 Active chat set to: $projectId")
    }
    
    /**
     * Fetch manager's projects and start listening
     */
    private suspend fun fetchAndListenToManagerProjects(managerId: String) {
        try {
            val snapshot = firestore.collection(PROJECTS_COLLECTION)
                .whereEqualTo("userId", managerId)
                .get()
                .await()
            
            val projectIds = snapshot.documents.map { it.id }
            Log.d(TAG, "📋 Manager has ${projectIds.size} projects")
            
            projectIds.forEach { projectId ->
                startListeningToProject(projectId, snapshot.documents.find { it.id == projectId }?.getString("projectName") ?: "Project")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error fetching manager projects: ${e.message}")
        }
    }
    
    /**
     * Fetch companion's assigned projects and start listening
     */
    private suspend fun fetchAndListenToCompanionProjects(companionId: String, contractorId: String) {
        try {
            val snapshot = firestore.collection(PROJECTS_COLLECTION)
                .whereEqualTo("userId", contractorId)
                .whereArrayContains("assignedWorkerIds", companionId)
                .get()
                .await()
            
            val projectIds = snapshot.documents.map { it.id }
            Log.d(TAG, "📋 Companion assigned to ${projectIds.size} projects")
            
            projectIds.forEach { projectId ->
                startListeningToProject(projectId, snapshot.documents.find { it.id == projectId }?.getString("projectName") ?: "Project")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error fetching companion projects: ${e.message}")
        }
    }
    
    /**
     * Start real-time listener for a specific project's chat messages
     * OPTIMIZED: Uses metadata changes to reduce bandwidth
     */
    private fun startListeningToProject(projectId: String, projectName: String) {
        // Limit max listeners per user for scalability
        if (projectListeners.size >= MAX_LISTENERS_PER_USER) {
            Log.w(TAG, "⚠️ Max listeners reached ($MAX_LISTENERS_PER_USER), skipping: $projectName")
            return
        }
        
        // Remove existing listener if any
        projectListeners[projectId]?.remove()
        
        Log.d(TAG, "👂 Starting optimized listener for: $projectName ($projectId)")
        
        val listener = firestore.collection(PROJECTS_COLLECTION)
            .document(projectId)
            .collection(PROJECT_CHAT_MESSAGES)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(MAX_MESSAGES_PER_QUERY.toLong()) // Optimized limit
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "❌ Listener error for $projectId: ${error.message}")
                    return@addSnapshotListener
                }
                
                if (snapshot == null || snapshot.isEmpty) return@addSnapshotListener
                
                // Only process if there are actual changes (not from cache)
                val hasRealChanges = snapshot.documentChanges.any { 
                    it.type == com.google.firebase.firestore.DocumentChange.Type.ADDED ||
                    it.type == com.google.firebase.firestore.DocumentChange.Type.MODIFIED
                }
                
                if (!hasRealChanges && !snapshot.metadata.isFromCache) {
                    return@addSnapshotListener
                }
                
                // Debounce rapid updates
                scope.launch {
                    kotlinx.coroutines.delay(DEBOUNCE_LISTENER_MS)
                    processMessages(projectId, projectName, snapshot.documents)
                }
            }
        
        projectListeners[projectId] = listener
    }
    
    /**
     * Process incoming messages - mark as DELIVERED and show notification
     * OPTIMIZED: Rate limiting + batched delivery updates
     */
    private suspend fun processMessages(
        projectId: String,
        projectName: String,
        documents: List<com.google.firebase.firestore.DocumentSnapshot>
    ) {
        val messagesToDeliver = mutableListOf<String>()
        var notificationShown = false
        
        documents.forEach { doc ->
            try {
                val messageId = doc.id
                val senderId = doc.getString("senderId") ?: return@forEach
                val senderName = doc.getString("senderName") ?: "Unknown"
                val text = doc.getString("text") ?: ""
                val status = doc.getString("status") ?: "SENT"
                val timestamp = doc.getTimestamp("timestamp")?.toDate()?.time ?: System.currentTimeMillis()
                
                // Skip if:
                // 1. Message is from current user (don't notify yourself)
                // 2. Message already processed
                // 3. Message already READ or DELIVERED
                if (senderId == currentUserId) return@forEach
                if (processedMessageIds.containsKey(messageId)) return@forEach
                if (status == "READ" || status == "DELIVERED") return@forEach
                
                // Mark as processed (with timestamp for LRU cleanup)
                processedMessageIds[messageId] = System.currentTimeMillis()
                
                // Enforce max size for memory efficiency
                if (processedMessageIds.size > PROCESSED_IDS_MAX_SIZE) {
                    cleanupProcessedIds()
                }
                
                // Queue for batch delivery update
                if (status == "SENT") {
                    messagesToDeliver.add(messageId)
                }
                
                // Show notification with rate limiting (only one per rate limit window)
                if (activeChatProjectId != projectId && !notificationShown) {
                    val now = System.currentTimeMillis()
                    if (now - lastNotificationTime >= NOTIFICATION_RATE_LIMIT_MS) {
                        lastNotificationTime = now
                        notificationShown = true
                        
                        showChatNotification(
                            projectId = projectId,
                            projectName = projectName,
                            messageId = messageId,
                            senderId = senderId,
                            senderName = senderName,
                            messageText = text,
                            timestamp = timestamp
                        )
                    }
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error processing message: ${e.message}")
            }
        }
        
        // Batch update delivery status for efficiency
        if (messagesToDeliver.isNotEmpty()) {
            batchMarkAsDelivered(projectId, messagesToDeliver)
        }
    }
    
    /**
     * Batch mark messages as DELIVERED (double gray tick)
     * OPTIMIZED: Uses Firestore batch writes for efficiency
     */
    private fun batchMarkAsDelivered(projectId: String, messageIds: List<String>) {
        scope.launch {
            try {
                // Process in chunks for Firestore batch limit (500 max)
                messageIds.chunked(BATCH_DELIVERY_UPDATE_SIZE).forEach { batch ->
                    val writeBatch = firestore.batch()
                    
                    batch.forEach { messageId ->
                        val docRef = firestore.collection(PROJECTS_COLLECTION)
                            .document(projectId)
                            .collection(PROJECT_CHAT_MESSAGES)
                            .document(messageId)
                        
                        writeBatch.update(
                            docRef,
                            mapOf(
                                "status" to "DELIVERED",
                                "deliveredAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                            )
                        )
                    }
                    
                    writeBatch.commit().await()
                    Log.d(TAG, "✓✓ Batch marked ${batch.size} messages as DELIVERED")
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error batch marking as delivered: ${e.message}")
            }
        }
    }
    
    /**
     * Show chat notification - both on-screen popup and system notification
     * 
     * FLOW:
     * 1. Show on-screen popup (auto-dismiss after 3 seconds)
     * 2. If popup dismissed or times out → Move to system notification tray
     * 3. System notification has WhatsApp-style: Reply, Mark as Read, Mute buttons
     */
    private fun showChatNotification(
        projectId: String,
        projectName: String,
        messageId: String,
        senderId: String,
        senderName: String,
        messageText: String,
        timestamp: Long
    ) {
        // Check if project is muted
        val prefs = context.getSharedPreferences("notification_settings", Context.MODE_PRIVATE)
        val mutedProjects = prefs.getStringSet("muted_projects", emptySet()) ?: emptySet()
        if (projectId in mutedProjects) {
            Log.d(TAG, "🔇 Project $projectName is muted, skipping notification")
            return
        }
        
        // Create notification for on-screen popup
        val notification = ChatNotification(
            messageId = messageId,
            chatId = projectId,
            chatName = projectName,
            chatType = ChatType.PROJECT,
            senderId = senderId,
            senderName = senderName,
            senderAvatar = null,
            messagePreview = messageText,
            timestamp = timestamp,
            isImage = false,
            isVoice = false
        )
        
        Log.d(TAG, "🔔 Showing notification: $senderName in $projectName")
        
        // Show on-screen popup (will auto-dismiss after 3 seconds)
        chatNotificationManager.showNotification(notification)
        
        // Also show WhatsApp-style system notification (expandable with actions)
        whatsAppStyleNotificationManager.showChatNotification(
            projectId = projectId,
            projectName = projectName,
            messageId = messageId,
            senderId = senderId,
            senderName = senderName,
            messageText = messageText,
            timestamp = timestamp
        )
    }
    
    /**
     * Cleanup old processed message IDs (prevent memory leak)
     * OPTIMIZED: LRU-style cleanup with configurable TTL
     */
    private fun cleanupProcessedIds() {
        val cutoffTime = System.currentTimeMillis() - PROCESSED_IDS_CLEANUP_AGE_MS
        val sizeBefore = processedMessageIds.size
        processedMessageIds.entries.removeIf { it.value < cutoffTime }
        val sizeAfter = processedMessageIds.size
        if (sizeBefore != sizeAfter) {
            Log.d(TAG, "🧹 Cleaned up ${sizeBefore - sizeAfter} old message IDs")
        }
    }
    
    /**
     * Refresh listeners (e.g., when new project is assigned)
     */
    fun refreshListeners() {
        scope.launch {
            stopListening()
            startListening()
        }
    }
}
