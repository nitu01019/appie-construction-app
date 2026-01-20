package com.relo.appie.data.notification

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import android.graphics.Color
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION CHANNEL MANAGER - Centralized & Scalable
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * ARCHITECTURE FOR MILLIONS OF USERS:
 * ─────────────────────────────────────────────────────────────────────────────
 * This is a SINGLETON that manages ALL notification channels in the app.
 * 
 * WHY CENTRALIZED?
 * 1. Single source of truth for channel IDs (no typos, no mismatches)
 * 2. Easy to add new channels without touching multiple files
 * 3. Backend developers can see all channel IDs in one place
 * 4. Consistent configuration across the app
 * 
 * HOW IT WORKS:
 * ─────────────────────────────────────────────────────────────────────────────
 * 1. App starts → ConstructionManagerApp.onCreate() calls createAllChannels()
 * 2. All channels are registered with Android OS
 * 3. FCM/Cloud Functions send notifications with channelId
 * 4. Android routes notification to correct channel
 * 
 * FOR BACKEND DEVELOPERS:
 * ─────────────────────────────────────────────────────────────────────────────
 * When sending FCM from Cloud Functions, use these channel IDs:
 * 
 * | Channel ID              | Use Case                          | Priority |
 * |-------------------------|-----------------------------------|----------|
 * | companion_status        | Login/Logout notifications        | HIGH     |
 * | attendance_alerts       | Check-in/Check-out notifications  | MAX      |
 * | otp_requests            | OTP login requests                | MAX      |
 * | chat_messages           | Chat messages                     | HIGH     |
 * | project_updates         | Project notifications             | DEFAULT  |
 * | location_tracking       | Location updates                  | LOW      |
 * | reminders               | Voice/Project reminders           | HIGH     |
 * | job_applications        | Worker applications               | HIGH     |
 * 
 * EXAMPLE FCM PAYLOAD:
 * ```javascript
 * {
 *   token: fcmToken,
 *   notification: { title: "...", body: "..." },
 *   android: {
 *     priority: 'high',
 *     notification: {
 *       channelId: 'companion_status',  // ← Use from table above
 *       priority: 'high'
 *     }
 *   }
 * }
 * ```
 * 
 * @author Appie Development Team
 * @since 1.0.0
 */
@Singleton
class NotificationChannelManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    
    companion object {
        private const val TAG = "NotificationChannels"
        
        // ═══════════════════════════════════════════════════════════════════════
        // CHANNEL IDS - Use these in Cloud Functions
        // ═══════════════════════════════════════════════════════════════════════
        
        /** Companion online/offline status notifications */
        const val CHANNEL_COMPANION_STATUS = "companion_status"
        
        /** Attendance check-in/check-out notifications */
        const val CHANNEL_ATTENDANCE = "attendance_alerts"
        
        /** OTP login request notifications */
        const val CHANNEL_OTP = "otp_requests"
        
        /** Chat message notifications */
        const val CHANNEL_CHAT = "chat_messages"
        
        /** Project update notifications */
        const val CHANNEL_PROJECT = "project_updates"
        
        /** Location tracking notifications (foreground service) */
        const val CHANNEL_LOCATION = "location_tracking"
        
        /** Reminder notifications (voice, project) */
        const val CHANNEL_REMINDERS = "reminders"
        
        /** Job application notifications */
        const val CHANNEL_APPLICATIONS = "job_applications"
        
        // ═══════════════════════════════════════════════════════════════════════
        // CHANNEL GROUPS - Organize channels in Settings
        // ═══════════════════════════════════════════════════════════════════════
        
        private const val GROUP_COMPANION = "companion_group"
        private const val GROUP_WORK = "work_group"
        private const val GROUP_COMMUNICATION = "communication_group"
        private const val GROUP_SYSTEM = "system_group"
    }
    
    private val notificationManager: NotificationManager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }
    
    /**
     * Create all notification channels.
     * Call this ONCE at app startup (in Application.onCreate)
     * 
     * Safe to call multiple times - Android ignores duplicate channel creation.
     */
    fun createAllChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Log.d(TAG, "📢 Creating notification channels...")
            
            // Create groups first (for organization in Settings)
            createChannelGroups()
            
            // Create all channels
            val channels = listOf(
                createCompanionStatusChannel(),
                createAttendanceChannel(),
                createOtpChannel(),
                createChatChannel(),
                createProjectChannel(),
                createLocationChannel(),
                createRemindersChannel(),
                createApplicationsChannel()
            )
            
            // Register all channels at once (efficient batch operation)
            notificationManager.createNotificationChannels(channels)
            
            Log.d(TAG, "✅ ${channels.size} notification channels created")
            channels.forEach { channel ->
                Log.d(TAG, "   - ${channel.id}: ${channel.name}")
            }
        }
    }
    
    @RequiresApi(Build.VERSION_CODES.O)
    private fun createChannelGroups() {
        val groups = listOf(
            NotificationChannelGroup(GROUP_COMPANION, "Companion Updates"),
            NotificationChannelGroup(GROUP_WORK, "Work & Attendance"),
            NotificationChannelGroup(GROUP_COMMUNICATION, "Messages & Chat"),
            NotificationChannelGroup(GROUP_SYSTEM, "System")
        )
        notificationManager.createNotificationChannelGroups(groups)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // CHANNEL DEFINITIONS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * COMPANION STATUS CHANNEL
     * For: Login, Logout, Online/Offline notifications
     * Priority: HIGH - Manager needs to know immediately when companion status changes
     */
    @RequiresApi(Build.VERSION_CODES.O)
    private fun createCompanionStatusChannel(): NotificationChannel {
        return NotificationChannel(
            CHANNEL_COMPANION_STATUS,
            "Companion Status",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_COMPANION
            description = "Notifications when companions go online/offline"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 100, 250)
            enableLights(true)
            lightColor = Color.GREEN
            setShowBadge(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
    }
    
    /**
     * ATTENDANCE CHANNEL
     * For: Check-in, Check-out notifications
     * Priority: MAX - Most important for construction site management
     */
    @RequiresApi(Build.VERSION_CODES.O)
    private fun createAttendanceChannel(): NotificationChannel {
        return NotificationChannel(
            CHANNEL_ATTENDANCE,
            "Attendance Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_WORK
            description = "Notifications for companion check-in and check-out"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 100, 300, 100, 300)
            enableLights(true)
            lightColor = Color.BLUE
            setShowBadge(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            // Use default notification sound for high visibility
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
    }
    
    /**
     * OTP CHANNEL
     * For: OTP login request notifications
     * Priority: MAX - Time-sensitive, OTP expires in 5 minutes
     */
    @RequiresApi(Build.VERSION_CODES.O)
    private fun createOtpChannel(): NotificationChannel {
        return NotificationChannel(
            CHANNEL_OTP,
            "OTP Requests",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_COMPANION
            description = "OTP login requests from companions - Time sensitive!"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 200, 500) // Urgent pattern
            enableLights(true)
            lightColor = Color.RED
            setShowBadge(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
    }
    
    /**
     * CHAT CHANNEL
     * For: Chat messages
     * Priority: HIGH - Important for communication
     */
    @RequiresApi(Build.VERSION_CODES.O)
    private fun createChatChannel(): NotificationChannel {
        return NotificationChannel(
            CHANNEL_CHAT,
            "Chat Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_COMMUNICATION
            description = "Notifications for new chat messages"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 200, 100, 200)
            enableLights(true)
            lightColor = Color.CYAN
            setShowBadge(true)
        }
    }
    
    /**
     * PROJECT CHANNEL
     * For: Project updates, worker assignments
     * Priority: DEFAULT - Important but not urgent
     */
    @RequiresApi(Build.VERSION_CODES.O)
    private fun createProjectChannel(): NotificationChannel {
        return NotificationChannel(
            CHANNEL_PROJECT,
            "Project Updates",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            group = GROUP_WORK
            description = "Updates about your projects"
            enableVibration(true)
            setShowBadge(true)
        }
    }
    
    /**
     * LOCATION CHANNEL
     * For: Location tracking foreground service
     * Priority: LOW - Silent, just shows tracking is active
     */
    @RequiresApi(Build.VERSION_CODES.O)
    private fun createLocationChannel(): NotificationChannel {
        return NotificationChannel(
            CHANNEL_LOCATION,
            "Location Tracking",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            group = GROUP_SYSTEM
            description = "Shows when location tracking is active"
            enableVibration(false)
            setShowBadge(false)
            setSound(null, null) // Silent
        }
    }
    
    /**
     * REMINDERS CHANNEL
     * For: Voice reminders, project reminders
     * Priority: HIGH - User-set reminders are important
     */
    @RequiresApi(Build.VERSION_CODES.O)
    private fun createRemindersChannel(): NotificationChannel {
        return NotificationChannel(
            CHANNEL_REMINDERS,
            "Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_WORK
            description = "Voice reminders and project reminders"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 400)
            enableLights(true)
            lightColor = Color.YELLOW
            setShowBadge(true)
        }
    }
    
    /**
     * APPLICATIONS CHANNEL
     * For: Job application notifications
     * Priority: HIGH - Manager needs to see new applications
     */
    @RequiresApi(Build.VERSION_CODES.O)
    private fun createApplicationsChannel(): NotificationChannel {
        return NotificationChannel(
            CHANNEL_APPLICATIONS,
            "Job Applications",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_WORK
            description = "Notifications when workers apply to your job postings"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 200, 100, 200)
            enableLights(true)
            lightColor = Color.BLUE
            setShowBadge(true)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // UTILITY METHODS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Check if a specific channel is enabled by the user
     */
    fun isChannelEnabled(channelId: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = notificationManager.getNotificationChannel(channelId)
            return channel?.importance != NotificationManager.IMPORTANCE_NONE
        }
        return true // Pre-Oreo always enabled
    }
    
    /**
     * Get all channel IDs for reference
     */
    fun getAllChannelIds(): List<String> = listOf(
        CHANNEL_COMPANION_STATUS,
        CHANNEL_ATTENDANCE,
        CHANNEL_OTP,
        CHANNEL_CHAT,
        CHANNEL_PROJECT,
        CHANNEL_LOCATION,
        CHANNEL_REMINDERS,
        CHANNEL_APPLICATIONS
    )
    
    /**
     * Log all channels and their status (for debugging)
     */
    fun logChannelStatus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Log.d(TAG, "═══════════════════════════════════════════")
            Log.d(TAG, "NOTIFICATION CHANNEL STATUS")
            Log.d(TAG, "═══════════════════════════════════════════")
            getAllChannelIds().forEach { channelId ->
                val channel = notificationManager.getNotificationChannel(channelId)
                val status = when {
                    channel == null -> "❌ NOT CREATED"
                    channel.importance == NotificationManager.IMPORTANCE_NONE -> "🔇 DISABLED BY USER"
                    else -> "✅ ENABLED (importance: ${channel.importance})"
                }
                Log.d(TAG, "$channelId: $status")
            }
            Log.d(TAG, "═══════════════════════════════════════════")
        }
    }
}
