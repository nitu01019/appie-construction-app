package com.relo.appie.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf

/**
 * Receiver for AlarmManager triggers
 * Enqueues the Worker to show notification
 */
class VoiceReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra("reminder_id") ?: return
        
        val workData = workDataOf(
            VoiceReminderWorker.REMINDER_ID_KEY to reminderId
        )
        
        val workRequest = OneTimeWorkRequestBuilder<VoiceReminderWorker>()
            .setInputData(workData)
            .build()
            
        WorkManager.getInstance(context).enqueue(workRequest)
    }
}
