package com.relo.appie.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.relo.appie.data.local.database.AppDatabase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * VoiceReminderBootReceiver - Reschedules all pending voice reminders after device restart
 * 
 * Uses manual Hilt EntryPoint to avoid build issues with @AndroidEntryPoint on BroadcastReceivers
 */
class VoiceReminderBootReceiver : BroadcastReceiver() {
    
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface VoiceReminderReceiverEntryPoint {
        fun getAppDatabase(): AppDatabase
    }
    
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        
        android.util.Log.d("VoiceReminderBootReceiver", "Device booted - rescheduling voice reminders")
        
        // Manual dependency injection using EntryPoint
        val appContext = context.applicationContext
        val entryPoint = EntryPointAccessors.fromApplication(
            appContext,
            VoiceReminderReceiverEntryPoint::class.java
        )
        val database = entryPoint.getAppDatabase()
        
        // Go async to access database
        val pendingResult = goAsync()
        
        CoroutineScope(Dispatchers.IO).launch {
            try {
                rescheduleReminders(appContext, database)
            } catch (e: Exception) {
                android.util.Log.e("VoiceReminderBootReceiver", "Error rescheduling reminders", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
    
    @Suppress("UNUSED_PARAMETER")
    private suspend fun rescheduleReminders(context: Context, database: AppDatabase) {
        val currentTime = System.currentTimeMillis()
        
        android.util.Log.d("VoiceReminderBootReceiver", 
            "Boot completed. Reminder rescheduling would happen here at time: $currentTime")
        
        // TODO: Implement full reminder rescheduling
        // Full implementation would require:
        // 1. Add a DAO method to get all pending reminders across all users:
        //    @Query("SELECT * FROM voice_reminders WHERE isCompleted = 0 AND reminderTimeMillis > :currentTime")
        //    suspend fun getAllPendingReminders(currentTime: Long): List<VoiceReminderEntity>
        // 
        // 2. Query and reschedule each reminder:
        //    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        //    val pendingReminders = database.voiceReminderDao().getAllPendingReminders(currentTime)
        //    pendingReminders.forEach { reminder ->
        //        scheduleAlarm(context, alarmManager, reminder.id, reminder.reminderTimeMillis, reminder.displayMessage)
        //    }
    }
    
    private fun scheduleAlarm(
        context: Context,
        alarmManager: AlarmManager,
        reminderId: String,
        timeMillis: Long,
        message: String
    ) {
        val intent = Intent(context, VoiceReminderReceiver::class.java).apply {
            putExtra("reminder_id", reminderId)
            putExtra("message", message)
        }
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    timeMillis,
                    pendingIntent
                )
            } else {
                android.util.Log.w("VoiceReminderBootReceiver", 
                    "Cannot schedule exact alarms. Permission not granted.")
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                timeMillis,
                pendingIntent
            )
        }
    }
}
