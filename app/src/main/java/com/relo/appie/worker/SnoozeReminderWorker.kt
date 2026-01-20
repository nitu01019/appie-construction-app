package com.relo.appie.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.relo.appie.R
import com.relo.appie.data.notification.NotificationSnoozeManager
import com.relo.appie.presentation.MainActivity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * SNOOZE REMINDER WORKER - Re-shows snoozed notifications
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * WorkManager job that:
 * - Triggers when snooze timer expires
 * - Re-displays the original notification
 * - Updates snooze state in storage
 * - Handles notification display with sound/vibration
 * ═══════════════════════════════════════════════════════════════════════════════
 */

@HiltWorker
class SnoozeReminderWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted workerParams: WorkerParameters,
    private val snoozeManager: NotificationSnoozeManager
) : CoroutineWorker(context, workerParams) {
    
    companion object {
        const val WORK_NAME = "snooze_reminder_worker"
        const val NOTIFICATION_ID_KEY = "notification_id"
        const val SNOOZE_UNTIL_KEY = "snooze_until"
        
        private const val CHANNEL_ID = "snoozed_notifications"
        private const val CHANNEL_NAME = "Snoozed Notifications"
    }
    
    override suspend fun doWork(): Result {
        val notificationId = inputData.getString(NOTIFICATION_ID_KEY)
            ?: return Result.failure()
        
        android.util.Log.d("SnoozeWorker", "Processing snoozed notification: $notificationId")
        
        return try {
            // Get the original notification
            val snoozeInfo = snoozeManager.getSnoozeInfo(notificationId)
            
            if (snoozeInfo != null) {
                // Unsnooze and get original notification
                val originalNotification = snoozeManager.unsnoozeNotification(notificationId)
                
                if (originalNotification != null) {
                    // Show system notification
                    showSystemNotification(
                        title = "📬 ${originalNotification.title}",
                        message = originalNotification.message,
                        notificationId = notificationId.hashCode()
                    )
                    
                    android.util.Log.d("SnoozeWorker", "Re-showed snoozed notification: ${originalNotification.title}")
                }
            }
            
            Result.success()
        } catch (e: Exception) {
            android.util.Log.e("SnoozeWorker", "Error processing snooze: ${e.message}")
            Result.failure()
        }
    }
    
    private fun showSystemNotification(
        title: String,
        message: String,
        notificationId: Int
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) 
            as NotificationManager
        
        // Create channel for Android O+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications that were snoozed"
                enableVibration(true)
                enableLights(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
        
        // Create intent to open app
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "notifications")
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // Build notification
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        
        notificationManager.notify(notificationId, notification)
    }
}
