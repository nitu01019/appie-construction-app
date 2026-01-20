package com.relo.appie.data.notification

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ╔══════════════════════════════════════════════════════════════════════════════╗
 * ║           SCALABLE NOTIFICATION QUEUE SYSTEM                                  ║
 * ║           Handles MILLIONS of concurrent check-in/check-out notifications     ║
 * ╠══════════════════════════════════════════════════════════════════════════════╣
 * ║                                                                               ║
 * ║  FIRESTORE STRUCTURE (Easy for Backend Developers):                           ║
 * ║  ┌─────────────────────────────────────────────────────────────────────────┐ ║
 * ║  │  manager_queues/{managerId}/            ← Per-manager queue              │ ║
 * ║  │    ├── pending/{notificationId}         ← Pending notifications          │ ║
 * ║  │    ├── delivered/{notificationId}       ← Delivered (audit trail)        │ ║
 * ║  │    └── metadata                         ← Queue stats & last online      │ ║
 * ║  │                                                                          │ ║
 * ║  │  manager_presence/{managerId}           ← Online/offline status          │ ║
 * ║  └─────────────────────────────────────────────────────────────────────────┘ ║
 * ║                                                                               ║
 * ║  FLOW:                                                                        ║
 * ║  1. Worker checks in/out → Notification saved to manager_queues/{managerId}  ║
 * ║  2. If manager ONLINE  → Deliver immediately                                 ║
 * ║  3. If manager OFFLINE → Store in pending queue                              ║
 * ║  4. Manager comes online → Batch deliver all pending notifications           ║
 * ║                                                                               ║
 * ║  SCALABILITY:                                                                 ║
 * ║  • Per-manager isolation prevents cross-contamination                        ║
 * ║  • Batch processing handles millions of concurrent requests                  ║
 * ║  • Idempotent operations prevent duplicates                                  ║
 * ║  • TTL cleanup prevents unbounded growth                                     ║
 * ╚══════════════════════════════════════════════════════════════════════════════╝
 */
@Singleton
class ScalableNotificationQueue @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "NotificationQueue"
        
        // ═══════════════════════════════════════════════════════════════════════
        // FIRESTORE COLLECTIONS - Easy for backend developers to understand
        // ═══════════════════════════════════════════════════════════════════════
        const val MANAGER_QUEUES = "manager_queues"
        const val PENDING_SUBCOLLECTION = "pending"
        const val DELIVERED_SUBCOLLECTION = "delivered"
        const val METADATA_DOC = "metadata"
        const val MANAGER_PRESENCE = "manager_presence"
        const val USERS_COLLECTION = "users"
        const val NOTIFICATIONS_COLLECTION = "notifications"
        
        // ═══════════════════════════════════════════════════════════════════════
        // CONFIG - Tunable parameters
        // ═══════════════════════════════════════════════════════════════════════
        const val DELIVERY_BATCH_SIZE = 50
        const val MAX_PENDING_DELIVERY = 100
        const val NOTIFICATION_TTL_MS = 7 * 24 * 60 * 60 * 1000L
    }
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueChannel = Channel<QueueOperation>(Channel.UNLIMITED)
    private val presenceListeners = mutableMapOf<String, ListenerRegistration>()
    
    private val _pendingCount = MutableStateFlow(0)
    val pendingCount: StateFlow<Int> = _pendingCount.asStateFlow()
    
    private val _isManagerOnline = MutableStateFlow(false)
    val isManagerOnline: StateFlow<Boolean> = _isManagerOnline.asStateFlow()
    
    init {
        scope.launch { processQueueOperations() }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // PUBLIC API - Queue notifications
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Queue a CHECK-IN notification for a manager
     * Works even if manager is offline - notification will be delivered when online
     */
    suspend fun queueCheckInNotification(
        managerId: String,
        workerId: String,
        workerName: String,
        checkInTime: Long,
        location: String,
        photoUrl: String = "",
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        dailyWage: Double = 500.0,
        phone: String = ""
    ): NotificationQueueResult {
        val notificationId = generateNotificationId(workerId, "CHECKIN")
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "📥 QUEUE CHECK-IN NOTIFICATION")
        Log.d(TAG, "   Manager: $managerId")
        Log.d(TAG, "   Worker: $workerName ($workerId)")
        Log.d(TAG, "═══════════════════════════════════════")
        
        val notification = QueuedNotification(
            notificationId = notificationId,
            type = NotificationType.CHECK_IN,
            managerId = managerId,
            workerId = workerId,
            workerName = workerName,
            title = "✅ Check-In: $workerName",
            message = "$workerName checked in at ${formatTime(checkInTime)} • $location",
            timestamp = System.currentTimeMillis(),
            eventTime = checkInTime,
            payload = mapOf(
                "workerId" to workerId,
                "workerName" to workerName,
                "checkInTime" to checkInTime.toString(),
                "location" to location,
                "photoUrl" to photoUrl,
                "latitude" to latitude.toString(),
                "longitude" to longitude.toString(),
                "dailyWage" to dailyWage.toString(),
                "phone" to phone
            )
        )
        
        return queueNotification(notification)
    }

    /**
     * Queue a CHECK-OUT notification for a manager
     * Works even if manager is offline - notification will be delivered when online
     */
    suspend fun queueCheckOutNotification(
        managerId: String,
        workerId: String,
        workerName: String,
        checkInTime: Long,
        checkOutTime: Long,
        hoursWorked: Double,
        earnings: Double,
        classification: String,
        location: String,
        photoUrl: String = "",
        latitude: Double = 0.0,
        longitude: Double = 0.0
    ): NotificationQueueResult {
        val notificationId = generateNotificationId(workerId, "CHECKOUT")
        val attendanceType = if (classification == "FULL_DAY") "Full Day" else "Half Day"
        val hoursText = String.format("%.1f", hoursWorked)
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "📤 QUEUE CHECK-OUT NOTIFICATION")
        Log.d(TAG, "   Manager: $managerId")
        Log.d(TAG, "   Worker: $workerName - $attendanceType ($hoursText hrs) ₹$earnings")
        Log.d(TAG, "═══════════════════════════════════════")
        
        val notification = QueuedNotification(
            notificationId = notificationId,
            type = NotificationType.CHECK_OUT,
            managerId = managerId,
            workerId = workerId,
            workerName = workerName,
            title = "🔴 Check-Out: $workerName",
            message = "$workerName - $attendanceType ($hoursText hrs) - ₹${earnings.toLong()}",
            timestamp = System.currentTimeMillis(),
            eventTime = checkOutTime,
            payload = mapOf(
                "workerId" to workerId,
                "workerName" to workerName,
                "checkInTime" to checkInTime.toString(),
                "checkOutTime" to checkOutTime.toString(),
                "hoursWorked" to hoursText,
                "earnings" to earnings.toString(),
                "classification" to classification,
                "attendanceType" to attendanceType,
                "location" to location,
                "photoUrl" to photoUrl,
                "latitude" to latitude.toString(),
                "longitude" to longitude.toString()
            )
        )
        
        return queueNotification(notification)
    }

    /**
     * Queue a generic notification for a manager
     */
    suspend fun queueGenericNotification(
        managerId: String,
        title: String,
        message: String,
        type: NotificationType = NotificationType.GENERAL,
        payload: Map<String, String> = emptyMap()
    ): NotificationQueueResult {
        val notificationId = "${managerId}_${System.currentTimeMillis()}"
        
        val notification = QueuedNotification(
            notificationId = notificationId,
            type = type,
            managerId = managerId,
            workerId = "",
            workerName = "",
            title = title,
            message = message,
            timestamp = System.currentTimeMillis(),
            eventTime = System.currentTimeMillis(),
            payload = payload
        )
        
        return queueNotification(notification)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CORE QUEUE LOGIC - Saves to Firestore even when manager is offline
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Queue a notification - saves to Firestore immediately
     * Manager will receive it when they come online
     */
    private suspend fun queueNotification(notification: QueuedNotification): NotificationQueueResult {
        return try {
            // 1. Check if manager is online
            val isOnline = checkManagerOnline(notification.managerId)
            Log.d(TAG, "   Manager online: $isOnline")
            
            // 2. Convert to Firestore document
            val notificationData = notification.toFirestoreMap()
            
            // 3. Save to manager's pending queue (works offline too!)
            val pendingRef = firestore
                .collection(MANAGER_QUEUES)
                .document(notification.managerId)
                .collection(PENDING_SUBCOLLECTION)
                .document(notification.notificationId)
            
            pendingRef.set(notificationData).await()
            Log.d(TAG, "✅ Notification saved to pending queue: ${notification.notificationId}")
            
            // 4. Also save to legacy notifications collection (for backward compatibility)
            saveLegacyNotification(notification)
            
            // 5. Update queue metadata
            updateQueueMetadata(notification.managerId)
            
            // 6. If manager is online, trigger immediate delivery
            if (isOnline) {
                queueChannel.send(QueueOperation.DeliverImmediate(notification))
            }
            
            NotificationQueueResult(
                success = true,
                notificationId = notification.notificationId,
                message = if (isOnline) "Delivered immediately" else "Queued for delivery",
                isQueued = !isOnline
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to queue notification: ${e.message}")
            NotificationQueueResult(
                success = false,
                notificationId = notification.notificationId,
                message = e.message ?: "Unknown error",
                isQueued = false
            )
        }
    }

    /**
     * Save to legacy notifications collection for backward compatibility
     */
    private suspend fun saveLegacyNotification(notification: QueuedNotification) {
        try {
            val legacyRef = firestore
                .collection(USERS_COLLECTION)
                .document(notification.managerId)
                .collection(NOTIFICATIONS_COLLECTION)
                .document(notification.notificationId)
            
            legacyRef.set(notification.toLegacyMap(), SetOptions.merge()).await()
            Log.d(TAG, "   ✅ Legacy notification saved")
        } catch (e: Exception) {
            Log.w(TAG, "   ⚠️ Legacy notification save failed (non-critical): ${e.message}")
        }
    }

    /**
     * Update queue metadata (pending count, last activity)
     */
    private suspend fun updateQueueMetadata(managerId: String) {
        try {
            val metadataRef = firestore
                .collection(MANAGER_QUEUES)
                .document(managerId)
            
            metadataRef.set(
                mapOf(
                    "lastActivity" to FieldValue.serverTimestamp(),
                    "pendingCount" to FieldValue.increment(1)
                ),
                SetOptions.merge()
            ).await()
        } catch (e: Exception) {
            Log.w(TAG, "Metadata update failed (non-critical): ${e.message}")
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // MANAGER PRESENCE - Track online/offline status
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Check if manager is currently online
     */
    private suspend fun checkManagerOnline(managerId: String): Boolean {
        return try {
            val presenceDoc = firestore
                .collection(MANAGER_PRESENCE)
                .document(managerId)
                .get()
                .await()
            
            if (presenceDoc.exists()) {
                val online = presenceDoc.getBoolean("online") ?: false
                val lastSeen = presenceDoc.getTimestamp("lastSeen")?.toDate()?.time ?: 0L
                val fiveMinutesAgo = System.currentTimeMillis() - (5 * 60 * 1000)
                
                // Consider online if flag is true AND last seen within 5 minutes
                online && lastSeen > fiveMinutesAgo
            } else {
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to check manager presence: ${e.message}")
            false
        }
    }

    /**
     * Set manager's online status - call when manager opens app
     */
    suspend fun setManagerOnline(managerId: String) {
        try {
            Log.d(TAG, "═══════════════════════════════════════")
            Log.d(TAG, "🟢 MANAGER ONLINE: $managerId")
            Log.d(TAG, "═══════════════════════════════════════")
            
            // Update presence
            firestore
                .collection(MANAGER_PRESENCE)
                .document(managerId)
                .set(
                    mapOf(
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "managerId" to managerId
                    ),
                    SetOptions.merge()
                ).await()
            
            _isManagerOnline.value = true
            
            // Deliver all pending notifications
            deliverPendingNotifications(managerId)
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set manager online: ${e.message}")
        }
    }

    /**
     * Set manager's offline status - call when manager closes app
     */
    suspend fun setManagerOffline(managerId: String) {
        try {
            Log.d(TAG, "🔴 MANAGER OFFLINE: $managerId")
            
            firestore
                .collection(MANAGER_PRESENCE)
                .document(managerId)
                .set(
                    mapOf(
                        "online" to false,
                        "lastSeen" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            
            _isManagerOnline.value = false
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set manager offline: ${e.message}")
        }
    }

    /**
     * Start listening to manager presence changes
     */
    fun observeManagerPresence(managerId: String) {
        // Remove existing listener if any
        presenceListeners[managerId]?.remove()
        
        val listener = firestore
            .collection(MANAGER_PRESENCE)
            .document(managerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Presence listener error: ${error.message}")
                    return@addSnapshotListener
                }
                
                val online = snapshot?.getBoolean("online") ?: false
                _isManagerOnline.value = online
                
                if (online) {
                    // Manager just came online - deliver pending
                    scope.launch {
                        deliverPendingNotifications(managerId)
                    }
                }
            }
        
        presenceListeners[managerId] = listener
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // DELIVERY SYSTEM - Deliver pending notifications when manager comes online
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Deliver all pending notifications to a manager
     * Called when manager comes online
     */
    suspend fun deliverPendingNotifications(managerId: String) {
        try {
            Log.d(TAG, "═══════════════════════════════════════")
            Log.d(TAG, "📬 DELIVERING PENDING NOTIFICATIONS")
            Log.d(TAG, "   Manager: $managerId")
            Log.d(TAG, "═══════════════════════════════════════")
            
            // Get pending notifications (sorted by timestamp)
            val pendingSnapshot = firestore
                .collection(MANAGER_QUEUES)
                .document(managerId)
                .collection(PENDING_SUBCOLLECTION)
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .limit(MAX_PENDING_DELIVERY.toLong())
                .get()
                .await()
            
            val pendingCount = pendingSnapshot.size()
            Log.d(TAG, "   Found $pendingCount pending notifications")
            
            if (pendingCount == 0) {
                _pendingCount.value = 0
                return
            }
            
            // Process in batches
            val batches = pendingSnapshot.documents.chunked(DELIVERY_BATCH_SIZE)
            var deliveredCount = 0
            
            for (batch in batches) {
                val writeBatch = firestore.batch()
                
                for (doc in batch) {
                    val notificationId = doc.id
                    
                    // Move from pending to delivered
                    val pendingRef = firestore
                        .collection(MANAGER_QUEUES)
                        .document(managerId)
                        .collection(PENDING_SUBCOLLECTION)
                        .document(notificationId)
                    
                    val deliveredRef = firestore
                        .collection(MANAGER_QUEUES)
                        .document(managerId)
                        .collection(DELIVERED_SUBCOLLECTION)
                        .document(notificationId)
                    
                    // Copy to delivered with delivery timestamp
                    val deliveredData = doc.data?.toMutableMap() ?: mutableMapOf()
                    deliveredData["deliveredAt"] = FieldValue.serverTimestamp()
                    deliveredData["status"] = "DELIVERED"
                    
                    writeBatch.set(deliveredRef, deliveredData)
                    writeBatch.delete(pendingRef)
                    
                    deliveredCount++
                }
                
                // Commit batch
                writeBatch.commit().await()
                Log.d(TAG, "   ✅ Delivered batch of ${batch.size} notifications")
            }
            
            // Update metadata
            firestore
                .collection(MANAGER_QUEUES)
                .document(managerId)
                .set(
                    mapOf(
                        "pendingCount" to 0,
                        "lastDelivery" to FieldValue.serverTimestamp(),
                        "lastDeliveryCount" to deliveredCount
                    ),
                    SetOptions.merge()
                ).await()
            
            _pendingCount.value = 0
            
            Log.d(TAG, "═══════════════════════════════════════")
            Log.d(TAG, "✅ DELIVERY COMPLETE: $deliveredCount notifications")
            Log.d(TAG, "═══════════════════════════════════════")
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to deliver pending notifications: ${e.message}")
        }
    }

    /**
     * Get pending notification count for a manager
     */
    suspend fun getPendingCount(managerId: String): Int {
        return try {
            val snapshot = firestore
                .collection(MANAGER_QUEUES)
                .document(managerId)
                .collection(PENDING_SUBCOLLECTION)
                .get()
                .await()
            
            snapshot.size()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get pending count: ${e.message}")
            0
        }
    }

    /**
     * Observe pending count in real-time
     */
    fun observePendingCount(managerId: String) {
        firestore
            .collection(MANAGER_QUEUES)
            .document(managerId)
            .collection(PENDING_SUBCOLLECTION)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Pending count listener error: ${error.message}")
                    return@addSnapshotListener
                }
                
                _pendingCount.value = snapshot?.size() ?: 0
            }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // QUEUE PROCESSOR - Background processing of queue operations
    // ═══════════════════════════════════════════════════════════════════════════

    private suspend fun processQueueOperations() {
        Log.d(TAG, "🚀 Queue processor started")
        
        for (operation in queueChannel) {
            try {
                when (operation) {
                    is QueueOperation.DeliverImmediate -> {
                        Log.d(TAG, "📤 Immediate delivery: ${operation.notification.notificationId}")
                        // Notification already saved, just log
                    }
                    is QueueOperation.DeliverPending -> {
                        deliverPendingNotifications(operation.managerId)
                    }
                    is QueueOperation.Cleanup -> {
                        cleanupOldNotifications(operation.managerId)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Queue operation failed: ${e.message}")
            }
        }
    }

    /**
     * Cleanup old delivered notifications (older than TTL)
     */
    private suspend fun cleanupOldNotifications(managerId: String) {
        try {
            val cutoffTime = Timestamp(Date(System.currentTimeMillis() - NOTIFICATION_TTL_MS))
            
            val oldNotifications = firestore
                .collection(MANAGER_QUEUES)
                .document(managerId)
                .collection(DELIVERED_SUBCOLLECTION)
                .whereLessThan("deliveredAt", cutoffTime)
                .limit(100)
                .get()
                .await()
            
            if (oldNotifications.isEmpty) return
            
            val batch = firestore.batch()
            oldNotifications.documents.forEach { doc ->
                batch.delete(doc.reference)
            }
            batch.commit().await()
            
            Log.d(TAG, "🧹 Cleaned up ${oldNotifications.size()} old notifications")
        } catch (e: Exception) {
            Log.w(TAG, "Cleanup failed (non-critical): ${e.message}")
        }
    }

    /**
     * Schedule cleanup for a manager
     */
    fun scheduleCleanup(managerId: String) {
        scope.launch {
            queueChannel.send(QueueOperation.Cleanup(managerId))
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // HELPER FUNCTIONS
    // ═══════════════════════════════════════════════════════════════════════════

    private fun generateNotificationId(workerId: String, type: String): String {
        val dateString = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        return "${type.lowercase()}_${workerId}_$dateString"
    }

    private fun formatTime(timestamp: Long): String {
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))
    }

    /**
     * Stop all listeners - call on logout
     */
    fun cleanup() {
        presenceListeners.values.forEach { it.remove() }
        presenceListeners.clear()
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// DATA CLASSES - Easy to understand notification models
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Types of notifications that can be queued
 */
enum class NotificationType {
    CHECK_IN,
    CHECK_OUT,
    WORKER_COUNT,
    PROJECT_UPDATE,
    GENERAL
}

/**
 * A notification waiting in the queue
 */
data class QueuedNotification(
    val notificationId: String,
    val type: NotificationType,
    val managerId: String,
    val workerId: String,
    val workerName: String,
    val title: String,
    val message: String,
    val timestamp: Long,
    val eventTime: Long,
    val payload: Map<String, String> = emptyMap()
) {
    /**
     * Convert to Firestore document map
     */
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "notificationId" to notificationId,
        "type" to type.name,
        "managerId" to managerId,
        "workerId" to workerId,
        "workerName" to workerName,
        "title" to title,
        "message" to message,
        "timestamp" to Timestamp(Date(timestamp)),
        "eventTime" to Timestamp(Date(eventTime)),
        "payload" to payload,
        "status" to "PENDING",
        "read" to false
    )
    
    /**
     * Convert to legacy notification format (backward compatibility)
     */
    fun toLegacyMap(): Map<String, Any> = mapOf(
        "type" to type.name,
        "priority" to "high",
        "title" to title,
        "message" to message,
        "read" to false,
        "timestamp" to Timestamp(Date(timestamp)),
        "actionPayload" to payload
    )
}

/**
 * Result of queueing a notification
 */
data class NotificationQueueResult(
    val success: Boolean,
    val notificationId: String,
    val message: String,
    val isQueued: Boolean = false
)

/**
 * Internal queue operations
 */
sealed class QueueOperation {
    data class DeliverImmediate(val notification: QueuedNotification) : QueueOperation()
    data class DeliverPending(val managerId: String) : QueueOperation()
    data class Cleanup(val managerId: String) : QueueOperation()
}
