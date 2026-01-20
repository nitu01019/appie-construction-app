package com.relo.appie.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION ACTION RECEIVER - HANDLES NOTIFICATION BUTTON CLICKS
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Handles actions when user interacts with notification:
 * - REPLY: Direct reply from notification (sends message)
 * - MARK_AS_READ: Marks all messages in project as read
 * - MUTE: Mutes notifications for the project (stores preference)
 * 
 * NOTE: Not using Hilt injection since BroadcastReceivers have limited lifecycle.
 * Using direct Firestore access instead.
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════════════
 */
class NotificationActionReceiver : BroadcastReceiver() {
    
    companion object {
        private const val TAG = "NotifActionReceiver"
        private const val PROJECTS_COLLECTION = "projects"
        private const val PROJECT_CHAT_MESSAGES = "chat_messages"
    }
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val projectId = intent.getStringExtra(WhatsAppStyleNotificationManager.EXTRA_PROJECT_ID) ?: return
        val notificationId = intent.getIntExtra(WhatsAppStyleNotificationManager.EXTRA_NOTIFICATION_ID, -1)
        
        Log.d(TAG, "📬 Received action: $action for project: $projectId")
        
        when (action) {
            WhatsAppStyleNotificationManager.ACTION_REPLY -> {
                handleReply(context, intent, projectId, notificationId)
            }
            WhatsAppStyleNotificationManager.ACTION_MARK_READ -> {
                handleMarkAsRead(context, projectId, notificationId)
            }
            WhatsAppStyleNotificationManager.ACTION_MUTE -> {
                handleMute(context, projectId, notificationId)
            }
        }
    }
    
    /**
     * Handle direct reply from notification
     */
    private fun handleReply(context: Context, intent: Intent, projectId: String, notificationId: Int) {
        val remoteInput = RemoteInput.getResultsFromIntent(intent) ?: return
        val replyText = remoteInput.getCharSequence(WhatsAppStyleNotificationManager.KEY_TEXT_REPLY)?.toString()
        
        if (replyText.isNullOrBlank()) {
            Log.w(TAG, "⚠️ Empty reply text")
            return
        }
        
        Log.d(TAG, "💬 Replying to project $projectId: $replyText")
        
        scope.launch {
            try {
                val firestore = FirebaseFirestore.getInstance()
                
                // Get current user info
                val currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                val senderId: String
                val senderName: String
                
                if (currentUser != null) {
                    senderId = currentUser.uid
                    senderName = currentUser.displayName ?: "Manager"
                } else {
                    // Companion user
                    val prefs = context.getSharedPreferences("companion_session", Context.MODE_PRIVATE)
                    senderId = prefs.getString("worker_id", "") ?: ""
                    senderName = prefs.getString("worker_name", "Companion") ?: "Companion"
                }
                
                if (senderId.isEmpty()) {
                    Log.e(TAG, "❌ No user logged in, cannot reply")
                    return@launch
                }
                
                // Send message to Firestore
                val message = hashMapOf(
                    "senderId" to senderId,
                    "senderName" to senderName,
                    "text" to replyText,
                    "timestamp" to FieldValue.serverTimestamp(),
                    "status" to "SENT",
                    "type" to "TEXT"
                )
                
                firestore.collection(PROJECTS_COLLECTION)
                    .document(projectId)
                    .collection(PROJECT_CHAT_MESSAGES)
                    .add(message)
                    .await()
                
                Log.d(TAG, "✅ Reply sent successfully")
                
                // Update notification to show "Sent"
                updateNotificationWithSentStatus(context, projectId, notificationId, replyText)
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error sending reply: ${e.message}")
            }
        }
    }
    
    /**
     * Update notification to show sent message
     */
    @Suppress("UNUSED_PARAMETER")
    private fun updateNotificationWithSentStatus(
        context: Context,
        projectId: String,
        notificationId: Int,
        sentText: String
    ) {
        // For now, just dismiss the notification
        // In a full implementation, we'd update it to show "Message sent"
        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
    }
    
    /**
     * Handle mark as read action
     */
    private fun handleMarkAsRead(context: Context, projectId: String, notificationId: Int) {
        Log.d(TAG, "✅ Marking project $projectId as read")
        
        scope.launch {
            try {
                val firestore = FirebaseFirestore.getInstance()
                
                // Get current user ID
                val currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                val userId: String = if (currentUser != null) {
                    currentUser.uid
                } else {
                    val prefs = context.getSharedPreferences("companion_session", Context.MODE_PRIVATE)
                    prefs.getString("worker_id", "") ?: ""
                }
                
                if (userId.isEmpty()) {
                    Log.e(TAG, "❌ No user logged in")
                    return@launch
                }
                
                // Get unread messages (not from current user, status != READ)
                val snapshot = firestore.collection(PROJECTS_COLLECTION)
                    .document(projectId)
                    .collection(PROJECT_CHAT_MESSAGES)
                    .whereNotEqualTo("senderId", userId)
                    .get()
                    .await()
                
                // Batch update to READ
                val batch = firestore.batch()
                var updateCount = 0
                
                snapshot.documents.forEach { doc ->
                    val status = doc.getString("status") ?: ""
                    if (status != "READ") {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "status" to "READ",
                                "readAt" to FieldValue.serverTimestamp(),
                                "readBy.${userId}" to FieldValue.serverTimestamp()
                            )
                        )
                        updateCount++
                    }
                }
                
                if (updateCount > 0) {
                    batch.commit().await()
                    Log.d(TAG, "✅ Marked $updateCount messages as READ")
                }
                
                // Clear notification
                if (notificationId != -1) {
                    NotificationManagerCompat.from(context).cancel(notificationId)
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error marking as read: ${e.message}")
            }
        }
    }
    
    /**
     * Handle mute action
     * 
     * NOTE: Stores mute in BOTH SharedPreferences (for quick access) AND 
     * ChatMutePreferences DataStore (for proper sync with UI).
     * Default mute duration: 8 hours (can be changed in chat settings)
     */
    private fun handleMute(context: Context, projectId: String, notificationId: Int) {
        Log.d(TAG, "🔇 Muting project $projectId")
        
        scope.launch {
            try {
                // Store mute preference in SharedPreferences (for quick access in notification manager)
                val prefs = context.getSharedPreferences("notification_settings", Context.MODE_PRIVATE)
                val mutedProjects = prefs.getStringSet("muted_projects", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
                mutedProjects.add(projectId)
                prefs.edit().putStringSet("muted_projects", mutedProjects).apply()
                
                // Also store in ChatMutePreferences DataStore (for UI sync)
                // This ensures the mute status is reflected in the chat screen
                try {
                    val chatMutePreferences = com.relo.appie.data.local.preferences.ChatMutePreferences(context)
                    chatMutePreferences.muteChat(
                        chatId = projectId,
                        chatName = "Project Chat", // Project name not available here
                        duration = com.relo.appie.data.local.preferences.ChatMutePreferences.MuteDuration.EIGHT_HOURS
                    )
                    Log.d(TAG, "✅ Project muted in DataStore: $projectId (8 hours)")
                } catch (e: Exception) {
                    Log.w(TAG, "⚠️ Could not sync mute to DataStore: ${e.message}")
                }
                
                Log.d(TAG, "✅ Project muted: $projectId")
                
                // Clear notification
                if (notificationId != -1) {
                    NotificationManagerCompat.from(context).cancel(notificationId)
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error muting project: ${e.message}")
            }
        }
    }
    
    /**
     * Check if a project is muted
     */
    fun isProjectMuted(context: Context, projectId: String): Boolean {
        val prefs = context.getSharedPreferences("notification_settings", Context.MODE_PRIVATE)
        val mutedProjects = prefs.getStringSet("muted_projects", emptySet()) ?: emptySet()
        return projectId in mutedProjects
    }
}
