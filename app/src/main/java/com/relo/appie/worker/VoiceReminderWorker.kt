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
import com.relo.appie.presentation.MainActivity
import com.relo.appie.R
import com.relo.appie.data.local.database.AppDatabase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Worker for Voice Reminder Notifications
 * Triggered by AlarmManager at scheduled time
 */
@HiltWorker
class VoiceReminderWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted private val params: WorkerParameters,
    private val database: AppDatabase
) : CoroutineWorker(context, params) {

    companion object {
        const val REMINDER_ID_KEY = "reminder_id"
        const val CHANNEL_ID = "voice_reminders"
        const val CHANNEL_NAME = "Voice Reminders"
    }

    override suspend fun doWork(): Result {
        val reminderId = inputData.getString(REMINDER_ID_KEY) ?: return Result.failure()
        
        // Get reminder from database
        val reminder = database.voiceReminderDao().getById(reminderId) ?: return Result.failure()
        
        if (reminder.isCompleted || reminder.isNotified) {
            return Result.success()
        }
        
        // Show notification
        showNotification(reminder.id, reminder.displayMessage)
        
        // Mark as notified
        database.voiceReminderDao().markNotified(reminderId)
        
        return Result.success()
    }

    private fun showNotification(reminderId: String, message: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        // Create channel for Android O+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders from voice commands"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 250, 250)
            }
            notificationManager.createNotificationChannel(channel)
        }
        
        // Create intent to open app when notification is tapped
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("reminder_id", reminderId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // Build notification
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle("💰 पैसे याद करो")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 250, 250, 250))
            .build()
        
        notificationManager.notify(reminderId.hashCode(), notification)
    }
}
