package com.relo.appie.data.location

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.relo.appie.R
import com.relo.appie.presentation.MainActivity
import com.relo.appie.worker.LocationUpdateWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * LOCATION FCM SERVICE - Firebase Cloud Messaging for Location Wake-up
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Handles push notifications from Firebase to:
 * 1. Wake up the app and request location update
 * 2. Show notifications to companions
 * 3. Handle manager's location request
 * 
 * FCM MESSAGE TYPES:
 * - "location_request": Manager requests immediate location update
 * - "location_reminder": Reminder to enable location sharing
 * - "check_in_reminder": Reminder to check in
 * 
 * SCALABILITY:
 * - Uses FCM topics for broadcast to all companions
 * - Data-only messages for background processing
 * - Handles high-priority messages for immediate wake-up
 * 
 * BACKEND INTEGRATION:
 * To send location request from backend:
 * 
 * POST https://fcm.googleapis.com/fcm/send
 * {
 *   "to": "/topics/location_updates" OR "device_token",
 *   "data": {
 *     "type": "location_request",
 *     "requesterId": "manager_id",
 *     "timestamp": "1234567890"
 *   },
 *   "priority": "high"
 * }
 */
@AndroidEntryPoint
class LocationFcmService : FirebaseMessagingService() {
    
    @Inject
    lateinit var locationProvider: LocationProvider
    
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        android.util.Log.d(TAG, "🔑 New FCM token: $token")
        // TODO: Send token to backend for storage
        saveTokenToFirestore(token)
    }
    
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        android.util.Log.d(TAG, "📩 FCM message received: ${message.data}")
        
        val messageType = message.data["type"] ?: return
        
        when (messageType) {
            MESSAGE_TYPE_LOCATION_REQUEST -> handleLocationRequest(message)
            MESSAGE_TYPE_LOCATION_REMINDER -> handleLocationReminder(message)
            MESSAGE_TYPE_CHECK_IN_REMINDER -> handleCheckInReminder(message)
            else -> android.util.Log.w(TAG, "⚠️ Unknown message type: $messageType")
        }
    }
    
    /**
     * Handle location request from manager
     * Immediately triggers location update using AGGRESSIVE provider
     */
    private fun handleLocationRequest(message: RemoteMessage) {
        android.util.Log.d(TAG, "📍 Location request received")
        
        val requesterId = message.data["requesterId"] ?: "Unknown"
        android.util.Log.d(TAG, "Requested by: $requesterId")
        
        // Trigger immediate location update via WorkManager
        LocationUpdateWorker.triggerImmediate(applicationContext)
        
        // Also trigger aggressive location fetch (works even without GPS)
        @OptIn(DelicateCoroutinesApi::class)
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val aggressiveProvider = AggressiveLocationProvider(
                    applicationContext,
                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                )
                val autoService = AutoLocationService(
                    applicationContext,
                    aggressiveProvider,
                    com.google.firebase.firestore.FirebaseFirestore.getInstance(),
                    com.google.firebase.auth.FirebaseAuth.getInstance()
                )
                autoService.forceLocationUpdate()
                android.util.Log.d(TAG, "✅ Aggressive location update triggered")
            } catch (e: Exception) {
                android.util.Log.e(TAG, "❌ Aggressive location failed: ${e.message}")
            }
        }
        
        // Optionally show notification
        if (shouldShowNotification()) {
            showNotification(
                title = "Location Requested",
                body = "Your manager requested your location",
                channelId = CHANNEL_LOCATION
            )
        }
    }
    
    /**
     * Handle location reminder
     * Shows notification to enable location sharing
     */
    @Suppress("UNUSED_PARAMETER")
    private fun handleLocationReminder(message: RemoteMessage) {
        android.util.Log.d(TAG, "🔔 Location reminder received")
        
        showNotification(
            title = "Enable Location Sharing",
            body = "Your manager needs to see your location. Please enable location sharing.",
            channelId = CHANNEL_REMINDERS
        )
    }
    
    /**
     * Handle check-in reminder
     */
    @Suppress("UNUSED_PARAMETER")
    private fun handleCheckInReminder(message: RemoteMessage) {
        android.util.Log.d(TAG, "🔔 Check-in reminder received")
        
        showNotification(
            title = "Don't forget to check in!",
            body = "Start your day by checking in to share your location with your manager.",
            channelId = CHANNEL_REMINDERS
        )
    }
    
    /**
     * Save FCM token to Firestore for this user
     */
    @Suppress("UNUSED_PARAMETER")
    private fun saveTokenToFirestore(token: String) {
        // Implementation depends on your auth flow
        // This will be called from companion login/registration
        android.util.Log.d(TAG, "📤 Saving FCM token to Firestore")
    }
    
    /**
     * Check if we should show notification
     * Respects user preferences
     */
    private fun shouldShowNotification(): Boolean {
        val prefs = getSharedPreferences("notification_prefs", Context.MODE_PRIVATE)
        return prefs.getBoolean("show_location_notifications", true)
    }
    
    /**
     * Show notification to user
     */
    private fun showNotification(title: String, body: String, channelId: String) {
        createNotificationChannels()
        
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(R.drawable.ic_location_small)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }
    
    /**
     * Create notification channels for Android 8.0+
     */
    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)
            
            // Location channel
            val locationChannel = NotificationChannel(
                CHANNEL_LOCATION,
                "Location Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications about location sharing"
            }
            
            // Reminders channel
            val remindersChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Check-in and location reminders"
            }
            
            notificationManager.createNotificationChannels(listOf(locationChannel, remindersChannel))
        }
    }
    
    companion object {
        private const val TAG = "LocationFcmService"
        
        // FCM Message Types
        const val MESSAGE_TYPE_LOCATION_REQUEST = "location_request"
        const val MESSAGE_TYPE_LOCATION_REMINDER = "location_reminder"
        const val MESSAGE_TYPE_CHECK_IN_REMINDER = "check_in_reminder"
        
        // Notification Channels
        const val CHANNEL_LOCATION = "location_channel"
        const val CHANNEL_REMINDERS = "reminders_channel"
        
        /**
         * Subscribe to location updates topic
         * Call when companion logs in
         */
        @Suppress("UNUSED_PARAMETER")
        fun subscribeToLocationTopic(context: Context) {
            com.google.firebase.messaging.FirebaseMessaging.getInstance()
                .subscribeToTopic(LocationConfig.FCM_LOCATION_TOPIC)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        android.util.Log.d(TAG, "✅ Subscribed to location topic")
                    } else {
                        android.util.Log.e(TAG, "❌ Failed to subscribe to topic")
                    }
                }
        }
        
        /**
         * Unsubscribe from location updates topic
         * Call when companion logs out
         */
        fun unsubscribeFromLocationTopic() {
            com.google.firebase.messaging.FirebaseMessaging.getInstance()
                .unsubscribeFromTopic(LocationConfig.FCM_LOCATION_TOPIC)
        }
    }
}
