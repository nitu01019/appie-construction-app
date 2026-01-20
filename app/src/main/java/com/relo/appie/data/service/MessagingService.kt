package com.relo.appie.data.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.relo.appie.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.relo.appie.data.notification.ChatNotificationManager
import com.relo.appie.data.notification.ChatNotification
import com.relo.appie.data.notification.ChatType
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * FCM MESSAGING SERVICE - Push Notification Handler
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * SCALABILITY: Uses FCM Topics for O(1) message delivery
 * 
 * Topics:
 * - project_chat_{projectId}  → All members of a project
 * 
 * Flow:
 * 1. User logs in → subscribes to relevant topics
 * 2. Message sent → Cloud Function triggers
 * 3. FCM sends to topic → ALL subscribers receive instantly
 * 
 * This is scalable to MILLIONS because:
 * - 1 API call reaches all topic subscribers
 * - No individual token lookups needed
 * - Firestore triggers are lightweight
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@AndroidEntryPoint
class MessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var chatNotificationManager: ChatNotificationManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val CHAT_CHANNEL_ID = "chat_messages"
        private const val CHAT_CHANNEL_NAME = "Chat Messages"
        
        private const val ATTENDANCE_CHANNEL_ID = "attendance_alerts"
        private const val ATTENDANCE_CHANNEL_NAME = "Attendance Alerts"
        
        private const val APPLICATION_CHANNEL_ID = "job_applications"
        private const val APPLICATION_CHANNEL_NAME = "Job Applications"
        
        private const val TAG = "MessagingService"
        
        /**
         * Subscribe user to their relevant FCM topics.
         * Call this after successful login.
         * 
         * @param userId Current user's ID
         * @param managerId Manager's ID (for companions) or own ID (for managers)
         * @param projectIds List of project IDs the user is part of
         */
        @Suppress("UNUSED_PARAMETER")
        fun subscribeToTopics(userId: String, managerId: String, projectIds: List<String> = emptyList()) {
            val messaging = FirebaseMessaging.getInstance()
            
            // Subscribe to project chat topics
            projectIds.forEach { projectId ->
                val projectTopic = "project_chat_$projectId"
                messaging.subscribeToTopic(projectTopic)
                    .addOnSuccessListener {
                        android.util.Log.d(TAG, "✅ Subscribed to $projectTopic")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e(TAG, "❌ Failed to subscribe to $projectTopic: ${e.message}")
                    }
            }
            
            android.util.Log.d(TAG, "📌 Topic subscription initiated for user $userId")
        }
        
        /**
         * Subscribe to a specific project's chat topic.
         * Call when user is added to a new project.
         */
        fun subscribeToProjectChat(projectId: String) {
            val topic = "project_chat_$projectId"
            FirebaseMessaging.getInstance().subscribeToTopic(topic)
                .addOnSuccessListener {
                    android.util.Log.d(TAG, "✅ Subscribed to $topic")
                }
                .addOnFailureListener { e ->
                    android.util.Log.e(TAG, "❌ Failed to subscribe to $topic: ${e.message}")
                }
        }
        
        /**
         * Unsubscribe from all topics.
         * Call on logout.
         */
        @Suppress("UNUSED_PARAMETER")
        fun unsubscribeFromAllTopics(managerId: String?, projectIds: List<String> = emptyList()) {
            val messaging = FirebaseMessaging.getInstance()
            
            projectIds.forEach { projectId ->
                messaging.unsubscribeFromTopic("project_chat_$projectId")
            }
            
            android.util.Log.d(TAG, "🔓 Unsubscribed from all topics")
        }
    }

    /**
     * Called when FCM token is created or refreshed.
     * Store this token in Firestore so Cloud Functions can send notifications.
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // SECURITY FIX: Only log in debug builds to prevent token exposure
        if (com.relo.appie.BuildConfig.DEBUG) {
            android.util.Log.d(TAG, "🔑 FCM token refreshed")
        }
        saveTokenToFirestore(token)
    }

    private fun saveTokenToFirestore(token: String) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        
        serviceScope.launch {
            try {
                val tokenData = mapOf(
                    "fcmToken" to token,
                    "tokenUpdatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                )
                
                val firestore = FirebaseFirestore.getInstance()
                
                // Save to users collection (for contractors/companions)
                firestore
                    .collection("users")
                    .document(userId)
                    .set(tokenData, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                
                // Also save to managers collection (CRITICAL for Cloud Functions to notify managers)
                firestore
                    .collection("managers")
                    .document(userId)
                    .set(tokenData, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                
                // Also save to workers collection
                firestore
                    .collection("workers")
                    .document(userId)
                    .set(tokenData, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                
                // Also save to hirers collection (for hirers)
                firestore
                    .collection("hirers")
                    .document(userId)
                    .set(tokenData, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                    
                // SECURITY FIX: Only log in debug builds
                if (com.relo.appie.BuildConfig.DEBUG) {
                    android.util.Log.d(TAG, "✅ FCM token saved to all collections")
                }
            } catch (e: Exception) {
                // SECURITY FIX: Only log errors in debug builds
                if (com.relo.appie.BuildConfig.DEBUG) {
                    android.util.Log.e(TAG, "❌ Failed to save FCM token: ${e.message}")
                }
            }
        }
    }

    /**
     * Called when a message is received from FCM.
     * Routes to appropriate handler based on notification type.
     * 
     * IMPORTANT: Also marks chat messages as DELIVERED (double gray tick ✓✓)
     * This enables WhatsApp-style delivery receipts.
     */
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        
        android.util.Log.d("MessagingService", "📬 FCM Message received: ${remoteMessage.data}")

        val data = remoteMessage.data
        val type = data["type"] ?: "CHAT"
        
        when (type) {
            // ═══════════════════════════════════════════════════════════════════════
            // ATTENDANCE NOTIFICATIONS - Individual & Batch
            // ═══════════════════════════════════════════════════════════════════════
            "CHECKIN", "CHECKOUT", "ATTENDANCE", "CHECK_IN", "CHECK_OUT" -> showAttendanceNotification(data)
            
            // Batch delivery when manager comes online after being offline
            "BATCH_DELIVERY" -> showBatchDeliveryNotification(data)
            
            // On-demand location request
            com.relo.appie.data.location.OnDemandLocation.FCM_TYPE -> showOnDemandLocationRequest(data)
            
            // Job application notification
            "APPLICATION" -> showApplicationNotification(data)
            
            // Chat message notification
            "CHAT_MESSAGE" -> {
                // Mark message as DELIVERED when FCM notification arrives
                markMessageAsDelivered(data)
                showChatNotification(data)
            }
            
            // Default fallback
            else -> showChatNotification(data)
        }
    }
    
    /**
     * Show batch delivery notification when manager comes online
     * 
     * ═══════════════════════════════════════════════════════════════════════════
     * BATCH DELIVERY NOTIFICATION
     * ═══════════════════════════════════════════════════════════════════════════
     * Shown when manager was offline and multiple workers checked in/out.
     * Displays summary: "5 notifications while you were away"
     */
    private fun showBatchDeliveryNotification(data: Map<String, String>) {
        createAttendanceChannel()
        
        val count = data["count"]?.toIntOrNull() ?: 0
        val title = data["title"] ?: "📬 $count notifications while you were away"
        val message = data["body"] ?: data["message"] ?: "Tap to view attendance updates"
        
        android.util.Log.d(TAG, "═══════════════════════════════════════════════════════════")
        android.util.Log.d(TAG, "📬 BATCH DELIVERY NOTIFICATION")
        android.util.Log.d(TAG, "   Count: $count notifications")
        android.util.Log.d(TAG, "═══════════════════════════════════════════════════════════")
        
        // Deep link to notification center / attendance dashboard
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("navigateTo", "notifications")
            putExtra("batchDelivery", true)
            putExtra("notificationCount", count)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            "batch_delivery".hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Full-screen intent for maximum visibility
        val fullScreenIntent = PendingIntent.getActivity(
            this,
            "batch_delivery_full".hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, ATTENDANCE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION))
            .setVibrate(longArrayOf(0, 300, 150, 300))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(fullScreenIntent, true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setNumber(count) // Show count badge
            .build()

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify("batch_delivery".hashCode(), notification)
        
        android.util.Log.d(TAG, "🔔 Batch delivery notification shown: $count notifications")
    }
    
    /**
     * ═══════════════════════════════════════════════════════════════════════════
     * DELIVERED STATUS - WhatsApp-style double gray tick (✓✓)
     * ═══════════════════════════════════════════════════════════════════════════
     * 
     * When FCM notification is received on device, update message status to DELIVERED.
     * This shows the sender that the message reached recipient's device.
     * 
     * Status flow: SENT (✓) → DELIVERED (✓✓) → READ (✓✓ blue)
     * 
     * SCALABILITY: 
     * - Single Firestore update per message
     * - Only updates if status is currently SENT (prevents downgrade from READ)
     */
    private fun markMessageAsDelivered(data: Map<String, String>) {
        val messageId = data["messageId"] ?: return
        val chatType = data["chatType"] ?: return
        val projectId = data["projectId"]
        @Suppress("UNUSED_VARIABLE") val managerId = data["managerId"]
        
        android.util.Log.d(TAG, "📨 Marking message as DELIVERED: $messageId")
        
        serviceScope.launch {
            try {
                val messageRef = when (chatType) {
                    "PROJECT" -> {
                        if (projectId.isNullOrEmpty()) return@launch
                        FirebaseFirestore.getInstance()
                            .collection("projects")
                            .document(projectId)
                            .collection("chat_messages")
                            .document(messageId)
                    }
                    else -> return@launch
                }
                
                // Only update if status is SENT (don't downgrade from READ)
                val doc = messageRef.get().await()
                val currentStatus = doc.getString("status")
                
                if (currentStatus == "SENT") {
                    messageRef.update(
                        mapOf(
                            "status" to "DELIVERED",
                            "deliveredAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                        )
                    ).await()
                    android.util.Log.d(TAG, "✅ Message $messageId marked as DELIVERED")
                } else {
                    android.util.Log.d(TAG, "⏭️ Message $messageId status is $currentStatus, not updating")
                }
            } catch (e: Exception) {
                android.util.Log.e(TAG, "❌ Failed to mark as delivered: ${e.message}")
            }
        }
    }
    
    /**
     * Show attendance notification (CHECKIN/CHECKOUT)
     * 
     * ═══════════════════════════════════════════════════════════════════════════
     * INSTANT HEADS-UP NOTIFICATION WITH SOUND
     * ═══════════════════════════════════════════════════════════════════════════
     * - Appears as overlay on top of screen
     * - Plays default notification sound
     * - Strong vibration pattern
     * - Works even when app is in background
     */
    private fun showAttendanceNotification(data: Map<String, String>) {
        createAttendanceChannel()
        
        val type = data["type"] ?: "ATTENDANCE"
        val title = data["title"] ?: when(type) {
            "CHECKIN" -> "Check-In Alert"
            "CHECKOUT" -> "Check-Out Alert"
            else -> "Attendance Update"
        }
        val message = data["message"] ?: "A companion has marked attendance"
        val companionId = data["companionId"] ?: ""
        val companionName = data["companionName"] ?: "Companion"
        val projectName = data["projectName"] ?: ""
        val location = data["location"] ?: ""
        
        // Build rich notification message
        val fullMessage = buildString {
            append(message)
            if (projectName.isNotEmpty()) {
                append("\nProject: $projectName")
            }
            if (location.isNotEmpty()) {
                append("\nLocation: $location")
            }
        }
        
        // Deep link to attendance dashboard
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("navigateTo", "attendance")
            putExtra("companionId", companionId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Full-screen intent for maximum visibility (heads-up)
        val fullScreenIntent = PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt() + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, ATTENDANCE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullMessage))
            // ═══════════════════════════════════════════════════════════════
            // HEADS-UP NOTIFICATION TRIGGERS
            // ═══════════════════════════════════════════════════════════════
            .setPriority(NotificationCompat.PRIORITY_MAX) // Maximum priority for heads-up
            .setCategory(NotificationCompat.CATEGORY_ALARM) // Alarm category = highest priority
            .setDefaults(NotificationCompat.DEFAULT_ALL) // Sound + Vibration + Lights
            .setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION))
            .setVibrate(longArrayOf(0, 400, 200, 400, 200, 400)) // Strong vibration pattern
            .setLights(android.graphics.Color.GREEN, 500, 500)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(fullScreenIntent, true) // Full-screen intent for heads-up
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // Show on lock screen
            .setOngoing(false)
            .build()

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        
        // Use unique notification ID to prevent overwriting
        val notificationId = (companionId + System.currentTimeMillis()).hashCode()
        notificationManager.notify(notificationId, notification)
        
        android.util.Log.d(TAG, "🔔 Attendance notification shown (heads-up + sound): $title for $companionName")
    }
    
    /**
     * On-demand location request (manager clicks "See location")
     *
     * Uses a full-screen intent activity to create an immediate overlay-style prompt.
     */
    private fun showOnDemandLocationRequest(data: Map<String, String>) {
        createAttendanceChannel() // Reuse existing high-importance channel for heads-up

        val requesterId = data["requesterId"] ?: ""
        val requesterName = data["requesterName"] ?: "Manager"
        val sessionId = data["sessionId"] ?: ""

        val intent = Intent(this, com.relo.appie.presentation.ui.location.LocationRequestOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(com.relo.appie.presentation.ui.location.LocationRequestOverlayActivity.EXTRA_REQUESTER_ID, requesterId)
            putExtra(com.relo.appie.presentation.ui.location.LocationRequestOverlayActivity.EXTRA_REQUESTER_NAME, requesterName)
            putExtra(com.relo.appie.presentation.ui.location.LocationRequestOverlayActivity.EXTRA_SESSION_ID, sessionId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            ("on_demand_loc_" + System.currentTimeMillis()).hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "Location requested"
        val message = "$requesterName is requesting your location"

        val notification = NotificationCompat.Builder(this, ATTENDANCE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_location_small)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setFullScreenIntent(pendingIntent, true)
            .setContentIntent(pendingIntent)
            .build()

        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(("on_demand_loc_" + sessionId).hashCode(), notification)
    }

    /**
     * Show job application notification (for Hirers)
     */
    private fun showApplicationNotification(data: Map<String, String>) {
        createApplicationChannel()
        
        val title = data["title"] ?: "📩 New Application"
        val message = data["message"] ?: "Someone applied to your job posting"
        val jobId = data["jobId"] ?: ""
        val applicantName = data["applicantName"] ?: ""
        
        // Deep link to posting detail
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("navigateTo", "posting_detail")
            putExtra("postingId", jobId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, APPLICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 200, 100, 200))
            .build()

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(jobId.hashCode() + applicantName.hashCode(), notification)
        
        android.util.Log.d("MessagingService", "🔔 Application notification shown: $title")
    }
    
    /**
     * Show chat message notification
     * 
     * ═══════════════════════════════════════════════════════════════════════════
     * DUAL NOTIFICATION SYSTEM:
     * 1. On-screen popup (via ChatNotificationManager) - 3 second display
     * 2. System notification tray (fallback after popup auto-dismiss)
     * ═══════════════════════════════════════════════════════════════════════════
     */
    private fun showChatNotification(data: Map<String, String>) {
        createChatChannel()

        val senderName = data["senderName"] ?: "New Message"
        val messageText = data["messageText"] ?: "You have a new message"
        val chatId = data["chatId"] ?: ""
        val senderId = data["senderId"] ?: ""
        val messageId = data["messageId"] ?: System.currentTimeMillis().toString()
        val chatType = data["chatType"] ?: "GLOBAL"
        val chatName = data["chatName"] ?: data["projectName"]
        val senderAvatar = data["senderAvatar"]
        val isImage = data["isImage"]?.toBoolean() ?: false
        val isVoice = data["isVoice"]?.toBoolean() ?: false
        
        // ═══════════════════════════════════════════════════════════════════════
        // TRIGGER ON-SCREEN POPUP via ChatNotificationManager
        // ═══════════════════════════════════════════════════════════════════════
        try {
            if (::chatNotificationManager.isInitialized) {
                val chatNotification = ChatNotification(
                    messageId = messageId,
                    chatId = chatId,
                    chatType = when (chatType.uppercase()) {
                        "PROJECT" -> ChatType.PROJECT
                        "DIRECT" -> ChatType.DIRECT
                        else -> ChatType.PROJECT // Default to PROJECT chat (GLOBAL removed)
                    },
                    chatName = chatName,
                    senderId = senderId,
                    senderName = senderName,
                    senderAvatar = senderAvatar,
                    messagePreview = messageText,
                    timestamp = System.currentTimeMillis(),
                    isImage = isImage,
                    isVoice = isVoice
                )
                
                // Show on-screen popup (will auto-move to system tray after 3 seconds)
                chatNotificationManager.showNotification(chatNotification)
                
                android.util.Log.d(TAG, "📱 Chat popup triggered for: $senderName")
                return // ChatNotificationManager handles system notification after timeout
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to show chat popup: ${e.message}")
        }
        
        // ═══════════════════════════════════════════════════════════════════════
        // FALLBACK: Direct system notification if ChatNotificationManager unavailable
        // ═══════════════════════════════════════════════════════════════════════
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("chatId", chatId)
            putExtra("senderId", senderId)
            putExtra("senderName", senderName)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            chatId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHAT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(senderName)
            .setContentText(messageText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(chatId.hashCode(), notification)
    }

    private fun createChatChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHAT_CHANNEL_ID,
                CHAT_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for new chat messages"
                enableVibration(true)
            }
            
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    private fun createAttendanceChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                ATTENDANCE_CHANNEL_ID,
                ATTENDANCE_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH // IMPORTANCE_HIGH = Heads-up notification
            ).apply {
                description = "Real-time attendance alerts from companions"
                
                // ═══════════════════════════════════════════════════════════════
                // HEADS-UP NOTIFICATION SETTINGS
                // ═══════════════════════════════════════════════════════════════
                
                // Sound - Use default notification sound
                setSound(
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION),
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                
                // Vibration pattern for attention
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400) // Strong vibration
                
                // Visual alerts
                enableLights(true)
                lightColor = android.graphics.Color.GREEN
                
                // Show on lock screen
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                
                // Bypass Do Not Disturb (optional - comment out if not needed)
                setBypassDnd(true)
                
                // Show badge on app icon
                setShowBadge(true)
            }
            
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
            
            android.util.Log.d(TAG, "✅ Attendance notification channel created with sound + heads-up")
        }
    }
    
    private fun createApplicationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                APPLICATION_CHANNEL_ID,
                APPLICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when workers apply to your job postings"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 200, 100, 200)
                enableLights(true)
                lightColor = android.graphics.Color.BLUE
            }
            
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
