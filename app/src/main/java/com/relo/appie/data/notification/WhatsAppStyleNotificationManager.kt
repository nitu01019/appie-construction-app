package com.relo.appie.data.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.graphics.drawable.IconCompat
import com.relo.appie.R
import com.relo.appie.presentation.MainActivity
import com.relo.appie.data.local.preferences.ChatMutePreferences
import com.relo.appie.data.local.preferences.NotificationCachePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * WHATSAPP-STYLE NOTIFICATION MANAGER - EXPANDABLE GROUPED NOTIFICATIONS
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Creates WhatsApp-style system notifications with:
 * - Expandable message preview
 * - Group by project (like WhatsApp group chats)
 * - Action buttons: Reply, Mark as Read, Mute
 * - Direct reply from notification
 * - Message count badge
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION STYLE (Like WhatsApp):
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Collapsed:
 * ┌─────────────────────────────────────────────┐
 * │ 🟢 Appiey                           12:30  │
 * │ John Doe: Hello, how are you?              │
 * │ Project Alpha                        (3)   │
 * └─────────────────────────────────────────────┘
 * 
 * Expanded (swipe down):
 * ┌─────────────────────────────────────────────┐
 * │ 🟢 Appiey                           12:30  │
 * │ Project Alpha                              │
 * ├─────────────────────────────────────────────┤
 * │ John Doe: Hello, how are you?       12:28  │
 * │ Jane Smith: Meeting at 3pm          12:29  │
 * │ John Doe: See you there!            12:30  │
 * ├─────────────────────────────────────────────┤
 * │ [Reply]  │  [Mark as Read]  │  [Mute]     │
 * └─────────────────────────────────────────────┘
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class WhatsAppStyleNotificationManager @Inject constructor(
    private val context: Context,
    private val chatMutePreferences: ChatMutePreferences,
    private val notificationCachePreferences: NotificationCachePreferences
) {
    
    // Coroutine scope for async operations
    private val scope = CoroutineScope(Dispatchers.IO)
    companion object {
        private const val TAG = "WhatsAppNotifMgr"
        
        // Notification Channels
        const val CHANNEL_ID_CHAT = "chat_messages"
        const val CHANNEL_NAME_CHAT = "Chat Messages"
        const val CHANNEL_DESC_CHAT = "Notifications for new chat messages"
        
        // Notification Groups (for grouping by project)
        const val GROUP_KEY_CHAT = "com.relo.appie.CHAT_MESSAGES"
        
        // Summary notification ID
        const val SUMMARY_NOTIFICATION_ID = 0
        
        // Action keys
        const val ACTION_REPLY = "com.relo.appie.ACTION_REPLY"
        const val ACTION_MARK_READ = "com.relo.appie.ACTION_MARK_READ"
        const val ACTION_MUTE = "com.relo.appie.ACTION_MUTE"
        const val KEY_TEXT_REPLY = "key_text_reply"
        
        // Extra keys
        const val EXTRA_PROJECT_ID = "extra_project_id"
        const val EXTRA_PROJECT_NAME = "extra_project_name"
        const val EXTRA_MESSAGE_ID = "extra_message_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
    
    // Track messages per project for grouping
    private val projectMessages = mutableMapOf<String, MutableList<ChatMessageData>>()
    
    // Notification IDs per project
    private val projectNotificationIds = mutableMapOf<String, Int>()
    private var nextNotificationId = 1000
    
    init {
        createNotificationChannel()
    }
    
    /**
     * Create notification channel for Android 8+
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID_CHAT,
                CHANNEL_NAME_CHAT,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC_CHAT
                enableLights(true)
                lightColor = Color.GREEN
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 100, 250)
                setShowBadge(true)
            }
            
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "✅ Notification channel created: $CHANNEL_ID_CHAT")
        }
    }
    
    /**
     * Show WhatsApp-style notification for a new chat message
     * 
     * FEATURES:
     * - Checks mute status before showing (respects user preference)
     * - Updates unread badge count on bell icon
     * - Caches notification for offline access
     * - Groups by project (WhatsApp-style)
     */
    @Suppress("UNUSED_PARAMETER")
    fun showChatNotification(
        projectId: String,
        projectName: String,
        messageId: String,
        senderId: String,
        senderName: String,
        messageText: String,
        timestamp: Long,
        senderAvatarUrl: String? = null
    ) {
        Log.d(TAG, "🔔 Notification request: $senderName in $projectName: ${messageText.take(30)}...")
        
        // ═══════════════════════════════════════════════════════════════════
        // MUTE CHECK - Don't show notification if project is muted
        // ═══════════════════════════════════════════════════════════════════
        scope.launch {
            try {
                val isMuted = chatMutePreferences.isProjectChatMuted(projectId).first()
                if (isMuted) {
                    Log.d(TAG, "🔇 Notification suppressed - project '$projectName' is muted")
                    return@launch
                }
                
                // Also check SharedPreferences mute (from notification action)
                val prefs = context.getSharedPreferences("notification_settings", Context.MODE_PRIVATE)
                val mutedProjects = prefs.getStringSet("muted_projects", emptySet()) ?: emptySet()
                if (projectId in mutedProjects) {
                    Log.d(TAG, "🔇 Notification suppressed - project muted via notification action")
                    return@launch
                }
                
                // ═══════════════════════════════════════════════════════════════════
                // UPDATE BADGE COUNT - Increment unread count for bell icon
                // ═══════════════════════════════════════════════════════════════════
                notificationCachePreferences.addNotification(
                    NotificationCachePreferences.CachedNotification(
                        id = messageId,
                        type = NotificationCachePreferences.NotificationType.PROJECT_CHAT_MESSAGE,
                        title = projectName,
                        message = "$senderName: $messageText",
                        timestamp = timestamp,
                        isRead = false,
                        data = mapOf(
                            "projectId" to projectId,
                            "senderId" to senderId,
                            "senderName" to senderName
                        )
                    )
                )
                Log.d(TAG, "📊 Badge count updated for message: $messageId")
                
                // Show notification on main thread
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    showNotificationInternal(
                        projectId, projectName, messageId, senderId, senderName, messageText, timestamp
                    )
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error checking mute status: ${e.message}")
                // Show notification anyway if check fails
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    showNotificationInternal(
                        projectId, projectName, messageId, senderId, senderName, messageText, timestamp
                    )
                }
            }
        }
    }
    
    /**
     * Internal method to actually show the notification (called after mute check)
     */
    private fun showNotificationInternal(
        projectId: String,
        projectName: String,
        messageId: String,
        senderId: String,
        senderName: String,
        messageText: String,
        timestamp: Long
    ) {
        Log.d(TAG, "🔔 Showing notification: $senderName in $projectName")
        
        // Add message to project's message list
        val messageData = ChatMessageData(
            messageId = messageId,
            senderId = senderId,
            senderName = senderName,
            text = messageText,
            timestamp = timestamp
        )
        
        val messages = projectMessages.getOrPut(projectId) { mutableListOf() }
        messages.add(messageData)
        
        // Keep only last 10 messages per project
        if (messages.size > 10) {
            messages.removeAt(0)
        }
        
        // Get or create notification ID for this project
        val notificationId = projectNotificationIds.getOrPut(projectId) { nextNotificationId++ }
        
        // Build the notification
        val notification = buildProjectNotification(
            projectId = projectId,
            projectName = projectName,
            messages = messages,
            notificationId = notificationId
        )
        
        // Show notification
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            Log.d(TAG, "✅ Notification shown: ID=$notificationId, Project=$projectName")
            
            // Also show summary if multiple projects have notifications
            if (projectMessages.size > 1) {
                showSummaryNotification()
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "❌ Permission denied for notifications: ${e.message}")
        }
    }
    
    /**
     * Build WhatsApp-style notification for a project
     */
    private fun buildProjectNotification(
        projectId: String,
        projectName: String,
        messages: List<ChatMessageData>,
        notificationId: Int
    ): android.app.Notification {
        @Suppress("UNUSED_VARIABLE") val latestMessage = messages.lastOrNull()
        val messageCount = messages.size
        
        // Create person for each unique sender (for future avatar support)
        @Suppress("UNUSED_VARIABLE") val senderPersons = messages.map { msg ->
            Person.Builder()
                .setName(msg.senderName)
                .setKey(msg.senderId)
                .build()
        }.distinctBy { it.key }
        
        // Build messaging style for expandable messages
        val messagingStyle = NotificationCompat.MessagingStyle(
            Person.Builder().setName("Me").build()
        ).also { style ->
            style.conversationTitle = projectName
            style.isGroupConversation = true
            
            // Add each message
            messages.forEach { msg ->
                val person = Person.Builder()
                    .setName(msg.senderName)
                    .setKey(msg.senderId)
                    .build()
                style.addMessage(msg.text, msg.timestamp, person)
            }
        }
        
        // Intent to open chat
        val openChatIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PROJECT_ID, projectId)
            putExtra(EXTRA_PROJECT_NAME, projectName)
            putExtra("open_project_chat", true)
        }
        val openChatPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openChatIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // Reply action with direct reply
        val replyRemoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
            .setLabel("Type a message...")
            .build()
        
        val replyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_REPLY
            putExtra(EXTRA_PROJECT_ID, projectId)
            putExtra(EXTRA_PROJECT_NAME, projectName)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 1000,
            replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        
        val replyAction = NotificationCompat.Action.Builder(
            R.drawable.ic_launcher_foreground,
            "Reply",
            replyPendingIntent
        )
            .addRemoteInput(replyRemoteInput)
            .setAllowGeneratedReplies(true)
            .build()
        
        // Mark as Read action
        val markReadIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_MARK_READ
            putExtra(EXTRA_PROJECT_ID, projectId)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val markReadPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 2000,
            markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val markReadAction = NotificationCompat.Action.Builder(
            R.drawable.ic_launcher_foreground,
            "Mark as Read",
            markReadPendingIntent
        ).build()
        
        // Mute action
        val muteIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_MUTE
            putExtra(EXTRA_PROJECT_ID, projectId)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val mutePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 3000,
            muteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val muteAction = NotificationCompat.Action.Builder(
            R.drawable.ic_launcher_foreground,
            "Mute",
            mutePendingIntent
        ).build()
        
        // Build notification
        // NOTE: Using ic_launcher_foreground for small icon - this will be shown as monochrome
        // The setColor() determines the accent color shown behind the icon
        // Using app brand color (blue) instead of WhatsApp green for better branding
        return NotificationCompat.Builder(context, CHANNEL_ID_CHAT)
            .setSmallIcon(R.drawable.ic_launcher_foreground) // App icon (shown as monochrome in status bar)
            .setStyle(messagingStyle)
            .setContentIntent(openChatPendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setGroup(GROUP_KEY_CHAT)
            .setNumber(messageCount)
            .addAction(replyAction)
            .addAction(markReadAction)
            .addAction(muteAction)
            .setColor(0xFF1E88E5.toInt()) // App brand blue color (Material Blue 600)
            .build()
    }
    
    /**
     * Show summary notification when multiple projects have messages
     */
    private fun showSummaryNotification() {
        val totalMessages = projectMessages.values.sumOf { it.size }
        val projectCount = projectMessages.size
        
        val summaryNotification = NotificationCompat.Builder(context, CHANNEL_ID_CHAT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Appiey")
            .setContentText("$totalMessages messages from $projectCount projects")
            .setStyle(NotificationCompat.InboxStyle()
                .setBigContentTitle("$totalMessages new messages")
                .setSummaryText("$projectCount projects"))
            .setGroup(GROUP_KEY_CHAT)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setColor(0xFF1E88E5.toInt()) // App brand blue color
            .build()
        
        try {
            NotificationManagerCompat.from(context).notify(SUMMARY_NOTIFICATION_ID, summaryNotification)
        } catch (e: SecurityException) {
            Log.e(TAG, "❌ Permission denied for summary notification")
        }
    }
    
    /**
     * Clear notifications for a specific project (when user opens chat)
     */
    fun clearProjectNotifications(projectId: String) {
        val notificationId = projectNotificationIds[projectId] ?: return
        
        NotificationManagerCompat.from(context).cancel(notificationId)
        projectMessages.remove(projectId)
        projectNotificationIds.remove(projectId)
        
        Log.d(TAG, "🧹 Cleared notifications for project: $projectId")
        
        // Update summary if still have other projects
        if (projectMessages.isNotEmpty()) {
            showSummaryNotification()
        } else {
            NotificationManagerCompat.from(context).cancel(SUMMARY_NOTIFICATION_ID)
        }
    }
    
    /**
     * Clear all chat notifications
     */
    fun clearAllNotifications() {
        NotificationManagerCompat.from(context).cancelAll()
        projectMessages.clear()
        projectNotificationIds.clear()
        Log.d(TAG, "🧹 Cleared all notifications")
    }
    
    /**
     * Mark project messages as read (dismisses notification)
     */
    fun markProjectAsRead(projectId: String) {
        clearProjectNotifications(projectId)
    }
}

/**
 * Data class for chat message in notification
 */
data class ChatMessageData(
    val messageId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val timestamp: Long
)
