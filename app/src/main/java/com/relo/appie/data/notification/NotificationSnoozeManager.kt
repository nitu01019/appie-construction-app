package com.relo.appie.data.notification

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.*
import com.relo.appie.worker.SnoozeReminderWorker
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.relo.appie.domain.model.notification.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION SNOOZE MANAGER - Snooze Functionality
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Manages notification snooze with:
 * - Snooze for 1hr, 4hr, Tomorrow 9 AM
 * - Custom snooze duration support
 * - Persistent snooze state across app restarts
 * - WorkManager integration for re-showing notifications
 * - Batch snooze operations
 * ═══════════════════════════════════════════════════════════════════════════════
 */

private val Context.snoozeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notification_snooze"
)

@Singleton
class NotificationSnoozeManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val gson = Gson()
    
    companion object {
        private val SNOOZED_NOTIFICATIONS_JSON = stringPreferencesKey("snoozed_notifications")
        private val SNOOZE_SETTINGS_JSON = stringPreferencesKey("snooze_settings")
        
        const val SNOOZE_WORKER_TAG = "notification_snooze_worker"
        const val NOTIFICATION_ID_KEY = "notification_id"
        const val SNOOZE_UNTIL_KEY = "snooze_until"
    }
    
    /**
     * Data class for snoozed notification entry
     */
    data class SnoozedNotificationEntry(
        val notificationId: String,
        val originalNotification: String, // JSON serialized EnhancedNotification
        val snoozeUntil: Long,
        val snoozeDuration: String, // SnoozeDuration name
        val snoozedAt: Long = System.currentTimeMillis()
    )
    
    /**
     * User preferences for snooze behavior
     */
    data class SnoozeSettings(
        val defaultDuration: SnoozeDuration = SnoozeDuration.ONE_HOUR,
        val autoSnoozeEnabled: Boolean = false,
        val autoSnoozeDuration: SnoozeDuration = SnoozeDuration.FOUR_HOURS,
        val showSnoozedInList: Boolean = false
    )
    
    /**
     * Get all snoozed notifications
     */
    val snoozedNotifications: Flow<List<SnoozedNotificationEntry>> = 
        context.snoozeDataStore.data.map { preferences ->
            val json = preferences[SNOOZED_NOTIFICATIONS_JSON] ?: "[]"
            try {
                val type = object : TypeToken<List<SnoozedNotificationEntry>>() {}.type
                gson.fromJson<List<SnoozedNotificationEntry>>(json, type) ?: emptyList()
            } catch (e: Exception) {
                android.util.Log.e("SnoozeManager", "Error parsing snoozed notifications: ${e.message}")
                emptyList()
            }
        }
    
    /**
     * Get snooze settings
     */
    val snoozeSettings: Flow<SnoozeSettings> = context.snoozeDataStore.data.map { preferences ->
        val json = preferences[SNOOZE_SETTINGS_JSON] ?: "{}"
        try {
            gson.fromJson(json, SnoozeSettings::class.java) ?: SnoozeSettings()
        } catch (e: Exception) {
            SnoozeSettings()
        }
    }
    
    /**
     * Snooze a notification for a specified duration
     */
    suspend fun snoozeNotification(
        notification: EnhancedNotification,
        duration: SnoozeDuration
    ): EnhancedNotification {
        val snoozeUntil = SnoozeDuration.getSnoozeUntil(duration)
        
        // Create snoozed entry
        val entry = SnoozedNotificationEntry(
            notificationId = notification.id,
            originalNotification = gson.toJson(notification),
            snoozeUntil = snoozeUntil,
            snoozeDuration = duration.name
        )
        
        // Save to DataStore
        context.snoozeDataStore.edit { preferences ->
            val json = preferences[SNOOZED_NOTIFICATIONS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<SnoozedNotificationEntry>>() {}.type
            val list: MutableList<SnoozedNotificationEntry> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            // Remove existing entry if any
            list.removeAll { it.notificationId == notification.id }
            list.add(entry)
            
            preferences[SNOOZED_NOTIFICATIONS_JSON] = gson.toJson(list)
        }
        
        // Schedule WorkManager to re-show notification
        scheduleSnoozeReminder(notification.id, snoozeUntil)
        
        android.util.Log.d("SnoozeManager", "Snoozed notification ${notification.id} until $snoozeUntil")
        
        // Return updated notification with snooze state
        return notification.copy(
            snoozeState = SnoozeState.Snoozed(
                snoozeUntil = snoozeUntil,
                snoozeDuration = duration,
                originalTimestamp = notification.timestamp
            )
        )
    }
    
    /**
     * Snooze notification with custom time
     */
    suspend fun snoozeNotificationUntil(
        notification: EnhancedNotification,
        snoozeUntil: Long
    ): EnhancedNotification {
        val entry = SnoozedNotificationEntry(
            notificationId = notification.id,
            originalNotification = gson.toJson(notification),
            snoozeUntil = snoozeUntil,
            snoozeDuration = SnoozeDuration.CUSTOM.name
        )
        
        context.snoozeDataStore.edit { preferences ->
            val json = preferences[SNOOZED_NOTIFICATIONS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<SnoozedNotificationEntry>>() {}.type
            val list: MutableList<SnoozedNotificationEntry> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            list.removeAll { it.notificationId == notification.id }
            list.add(entry)
            
            preferences[SNOOZED_NOTIFICATIONS_JSON] = gson.toJson(list)
        }
        
        scheduleSnoozeReminder(notification.id, snoozeUntil)
        
        return notification.copy(
            snoozeState = SnoozeState.Snoozed(
                snoozeUntil = snoozeUntil,
                snoozeDuration = SnoozeDuration.CUSTOM,
                originalTimestamp = notification.timestamp
            )
        )
    }
    
    /**
     * Unsnooze a notification (cancel the snooze)
     */
    suspend fun unsnoozeNotification(notificationId: String): EnhancedNotification? {
        var originalNotification: EnhancedNotification? = null
        
        context.snoozeDataStore.edit { preferences ->
            val json = preferences[SNOOZED_NOTIFICATIONS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<SnoozedNotificationEntry>>() {}.type
            val list: MutableList<SnoozedNotificationEntry> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            // Find and remove the snoozed entry
            val entry = list.find { it.notificationId == notificationId }
            if (entry != null) {
                try {
                    originalNotification = gson.fromJson(entry.originalNotification, EnhancedNotification::class.java)
                } catch (e: Exception) {
                    android.util.Log.e("SnoozeManager", "Error parsing original notification: ${e.message}")
                }
                list.remove(entry)
            }
            
            preferences[SNOOZED_NOTIFICATIONS_JSON] = gson.toJson(list)
        }
        
        // Cancel the scheduled reminder
        cancelSnoozeReminder(notificationId)
        
        return originalNotification?.copy(snoozeState = SnoozeState.None)
    }
    
    /**
     * Get all notifications that should be unsnoozed now
     */
    suspend fun getExpiredSnoozes(): List<EnhancedNotification> {
        val currentTime = System.currentTimeMillis()
        val snoozed = snoozedNotifications.first()
        
        return snoozed
            .filter { it.snoozeUntil <= currentTime }
            .mapNotNull { entry ->
                try {
                    gson.fromJson(entry.originalNotification, EnhancedNotification::class.java)
                        ?.copy(snoozeState = SnoozeState.None)
                } catch (e: Exception) {
                    null
                }
            }
    }
    
    /**
     * Process expired snoozes and remove them from storage
     */
    suspend fun processExpiredSnoozes(): List<EnhancedNotification> {
        val currentTime = System.currentTimeMillis()
        val expiredNotifications = mutableListOf<EnhancedNotification>()
        
        context.snoozeDataStore.edit { preferences ->
            val json = preferences[SNOOZED_NOTIFICATIONS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<SnoozedNotificationEntry>>() {}.type
            val list: MutableList<SnoozedNotificationEntry> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            // Find expired entries
            val expired = list.filter { it.snoozeUntil <= currentTime }
            expired.forEach { entry ->
                try {
                    val notification = gson.fromJson(entry.originalNotification, EnhancedNotification::class.java)
                    if (notification != null) {
                        expiredNotifications.add(notification.copy(snoozeState = SnoozeState.None))
                    }
                } catch (e: Exception) {
                    android.util.Log.e("SnoozeManager", "Error parsing expired notification: ${e.message}")
                }
            }
            
            // Remove expired entries
            list.removeAll { it.snoozeUntil <= currentTime }
            preferences[SNOOZED_NOTIFICATIONS_JSON] = gson.toJson(list)
        }
        
        return expiredNotifications
    }
    
    /**
     * Check if a notification is snoozed
     */
    suspend fun isNotificationSnoozed(notificationId: String): Boolean {
        return snoozedNotifications.first().any { it.notificationId == notificationId }
    }
    
    /**
     * Get snooze info for a notification
     */
    suspend fun getSnoozeInfo(notificationId: String): SnoozedNotificationEntry? {
        return snoozedNotifications.first().find { it.notificationId == notificationId }
    }
    
    /**
     * Snooze all notifications in a group
     */
    suspend fun snoozeGroup(
        notifications: List<EnhancedNotification>,
        duration: SnoozeDuration
    ): List<EnhancedNotification> {
        return notifications.map { notification ->
            snoozeNotification(notification, duration)
        }
    }
    
    /**
     * Update snooze settings
     */
    suspend fun updateSettings(settings: SnoozeSettings) {
        context.snoozeDataStore.edit { preferences ->
            preferences[SNOOZE_SETTINGS_JSON] = gson.toJson(settings)
        }
    }
    
    /**
     * Schedule a WorkManager job to re-show the notification
     */
    private fun scheduleSnoozeReminder(notificationId: String, snoozeUntil: Long) {
        val delay = snoozeUntil - System.currentTimeMillis()
        if (delay <= 0) return
        
        val inputData = Data.Builder()
            .putString(NOTIFICATION_ID_KEY, notificationId)
            .putLong(SNOOZE_UNTIL_KEY, snoozeUntil)
            .build()
        
        val snoozeWork = OneTimeWorkRequestBuilder<SnoozeReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .addTag(SNOOZE_WORKER_TAG)
            .addTag("snooze_$notificationId")
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(false) // Run even on low battery
                    .build()
            )
            .build()
        
        WorkManager.getInstance(context).enqueueUniqueWork(
            "snooze_$notificationId",
            ExistingWorkPolicy.REPLACE,
            snoozeWork
        )
        
        android.util.Log.d("SnoozeManager", "Scheduled snooze reminder for $notificationId in ${delay}ms")
    }
    
    /**
     * Cancel a scheduled snooze reminder
     */
    private fun cancelSnoozeReminder(notificationId: String) {
        WorkManager.getInstance(context).cancelUniqueWork("snooze_$notificationId")
        android.util.Log.d("SnoozeManager", "Cancelled snooze reminder for $notificationId")
    }
    
    /**
     * Cancel all snooze reminders
     */
    fun cancelAllSnoozeReminders() {
        WorkManager.getInstance(context).cancelAllWorkByTag(SNOOZE_WORKER_TAG)
    }
    
    /**
     * Clear all snoozed notifications
     */
    suspend fun clearAllSnoozed() {
        context.snoozeDataStore.edit { preferences ->
            preferences[SNOOZED_NOTIFICATIONS_JSON] = "[]"
        }
        cancelAllSnoozeReminders()
    }
}

// SnoozeReminderWorker is implemented in com.relo.appie.worker.SnoozeReminderWorker
