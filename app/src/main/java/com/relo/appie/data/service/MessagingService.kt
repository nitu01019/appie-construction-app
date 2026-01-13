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

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * FCM MESSAGING SERVICE - Push Notification Handler
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * SCALABILITY: Uses FCM Topics for O(1) message delivery
 * 
 * Topics:
 * - global_chat_{managerId}   → All companions of a manager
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
class MessagingService : FirebaseMessagingService() {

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
        fun subscribeToTopics(userId: String, managerId: String, projectIds: List<String> = emptyList()) {
            val messaging = FirebaseMessaging.getInstance()
            
            // Subscribe to global chat topic
            val globalTopic = "global_chat_$managerId"
            messaging.subscribeToTopic(globalTopic)
                .addOnSuccessListener {
                    android.util.Log.d(TAG, "✅ Subscribed to $globalTopic")
                }
                .addOnFailureListener { e ->
                    android.util.Log.e(TAG, "❌ Failed to subscribe to $globalTopic: ${e.message}")
                }
            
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
        fun unsubscribeFromAllTopics(managerId: String?, projectIds: List<String> = emptyList()) {
            val messaging = FirebaseMessaging.getInstance()
            
            managerId?.let {
                messaging.unsubscribeFromTopic("global_chat_$it")
            }
            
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
                
                // Save to users collection (for contractors/companions)
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(userId)
                    .set(tokenData, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                
                // Also save to workers collection
                FirebaseFirestore.getInstance()
                    .collection("workers")
                    .document(userId)
                    .set(tokenData, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                
                // Also save to hirers collection (for hirers)
                FirebaseFirestore.getInstance()
                    .collection("hirers")
                    .document(userId)
                    .set(tokenData, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                    
                // SECURITY FIX: Only log in debug builds
                if (com.relo.appie.BuildConfig.DEBUG) {
                    android.util.Log.d(TAG, "✅ FCM token saved successfully")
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
     */
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        
        android.util.Log.d("MessagingService", "📬 FCM Message received: ${remoteMessage.data}")

        val data = remoteMessage.data
        val type = data["type"] ?: "CHAT"
        
        when (type) {
            "CHECKIN", "CHECKOUT", "ATTENDANCE" -> showAttendanceNotification(data)
            "APPLICATION" -> showApplicationNotification(data)
            else -> showChatNotification(data)
        }
    }
    
    /**
     * Show attendance notification (CHECKIN/CHECKOUT)
     */
    private fun showAttendanceNotification(data: Map<String, String>) {
        createAttendanceChannel()
        
        val type = data["type"] ?: "ATTENDANCE"
        val title = data["title"] ?: when(type) {
            "CHECKIN" -> "✅ Check-In Alert"
            "CHECKOUT" -> "🏁 Check-Out Alert"
            else -> "📋 Attendance Update"
        }
        val message = data["message"] ?: "A companion has marked attendance"
        val companionId = data["companionId"] ?: ""
        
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

        val notification = NotificationCompat.Builder(this, ATTENDANCE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 300, 100, 300)) // Vibration pattern
            .build()

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(companionId.hashCode(), notification)
        
        android.util.Log.d("MessagingService", "🔔 Attendance notification shown: $title")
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
     */
    private fun showChatNotification(data: Map<String, String>) {
        createChatChannel()

        val senderName = data["senderName"] ?: "New Message"
        val messageText = data["messageText"] ?: "You have a new message"
        val chatId = data["chatId"] ?: ""
        val senderId = data["senderId"] ?: ""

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
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time attendance alerts from companions"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 100, 300)
                enableLights(true)
                lightColor = android.graphics.Color.GREEN
            }
            
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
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
