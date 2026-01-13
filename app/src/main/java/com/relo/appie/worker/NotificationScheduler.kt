package com.relo.appie.worker

import android.content.Context
import androidx.work.*
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Scheduler for background notification workers
 */
object NotificationScheduler {

    /**
     * Schedule 24-hour project reminder check
     * Runs every 24 hours to check if user has created a project
     */
    fun scheduleProjectReminder(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<ProjectReminderWorker>(
            repeatInterval = 24,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .setInitialDelay(1, TimeUnit.HOURS) // Start checking after 1 hour
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            ProjectReminderWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /**
     * Schedule daily attendance reminder at 9:00 AM
     */
    fun scheduleAttendanceReminder(context: Context) {
        val currentTime = Calendar.getInstance()
        val targetTime = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
        
        // If 9 AM has passed today, schedule for tomorrow
        if (currentTime.after(targetTime)) {
            targetTime.add(Calendar.DAY_OF_MONTH, 1)
        }
        
        val initialDelay = targetTime.timeInMillis - currentTime.timeInMillis

        val request = PeriodicWorkRequestBuilder<AttendanceReminderWorker>(
            repeatInterval = 24,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            AttendanceReminderWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /**
     * Schedule end-of-day absent marking at 11:59 PM
     * Marks workers who didn't check in as ABSENT
     */
    fun scheduleAbsentMarking(context: Context) {
        val currentTime = Calendar.getInstance()
        val targetTime = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 0)
        }
        
        // If 11:59 PM has passed today, schedule for tomorrow
        if (currentTime.after(targetTime)) {
            targetTime.add(Calendar.DAY_OF_MONTH, 1)
        }
        
        val initialDelay = targetTime.timeInMillis - currentTime.timeInMillis

        val request = PeriodicWorkRequestBuilder<AbsentMarkingWorker>(
            repeatInterval = 24,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            AbsentMarkingWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /**
     * Cancel all scheduled notifications
     */
    fun cancelAllReminders(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(ProjectReminderWorker.WORK_NAME)
        WorkManager.getInstance(context).cancelUniqueWork(AttendanceReminderWorker.WORK_NAME)
        WorkManager.getInstance(context).cancelUniqueWork(AbsentMarkingWorker.WORK_NAME)
    }
    
    /**
     * Schedule all reminders - call this on app start
     */
    fun scheduleAllReminders(context: Context) {
        scheduleProjectReminder(context)
        scheduleAttendanceReminder(context)
        scheduleAbsentMarking(context)
    }
}
