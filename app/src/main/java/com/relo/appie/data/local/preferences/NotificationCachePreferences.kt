package com.relo.appie.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION CACHE PREFERENCES - Local storage for manager notifications
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Stores notifications locally on device memory for:
 * - Instant display without network calls
 * - Offline access to notification history
 * - Badge count management
 * 
 * Notifications include:
 * - Worker check-in/check-out
 * - Daily worker count submissions
 * - OTP requests
 * - Project updates
 * ═══════════════════════════════════════════════════════════════════════════════
 */

private val Context.notificationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notification_cache"
)

@Singleton
class NotificationCachePreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val gson = Gson()
    
    companion object {
        private val NOTIFICATIONS_JSON = stringPreferencesKey("notifications_json")
        private val UNREAD_COUNT = intPreferencesKey("unread_count")
        private val LAST_READ_TIMESTAMP = longPreferencesKey("last_read_timestamp")
        
        // Maximum notifications to keep in cache
        const val MAX_CACHED_NOTIFICATIONS = 100
    }
    
    /**
     * Data class representing a cached notification
     */
    data class CachedNotification(
        val id: String,
        val type: NotificationType,
        val title: String,
        val message: String,
        val timestamp: Long,
        val isRead: Boolean = false,
        val data: Map<String, String> = emptyMap() // Extra data like workerId, projectId
    )
    
    enum class NotificationType {
        CHECK_IN,
        CHECK_OUT,
        WORKER_COUNT,
        OTP_REQUEST,
        PROJECT_UPDATE,
        GENERAL,
        // Chat notification types
        GLOBAL_CHAT_MESSAGE,
        PROJECT_CHAT_MESSAGE,
        DIRECT_MESSAGE
    }
    
    /**
     * Get all cached notifications as Flow
     */
    val notifications: Flow<List<CachedNotification>> = context.notificationDataStore.data
        .map { preferences ->
            val json = preferences[NOTIFICATIONS_JSON] ?: "[]"
            try {
                val type = object : TypeToken<List<CachedNotification>>() {}.type
                gson.fromJson<List<CachedNotification>>(json, type) ?: emptyList()
            } catch (e: Exception) {
                android.util.Log.e("NotificationCache", "Error parsing notifications: ${e.message}")
                emptyList()
            }
        }
    
    /**
     * Get unread notification count as Flow
     */
    val unreadCount: Flow<Int> = context.notificationDataStore.data
        .map { preferences ->
            preferences[UNREAD_COUNT] ?: 0
        }
    
    /**
     * Add a new notification to cache
     */
    suspend fun addNotification(notification: CachedNotification) {
        context.notificationDataStore.edit { preferences ->
            val json = preferences[NOTIFICATIONS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<CachedNotification>>() {}.type
            val list: MutableList<CachedNotification> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            // Check if notification with same ID already exists
            if (list.none { it.id == notification.id }) {
                // Add at beginning (newest first)
                list.add(0, notification)
                
                // Trim to max size
                while (list.size > MAX_CACHED_NOTIFICATIONS) {
                    list.removeAt(list.size - 1)
                }
                
                preferences[NOTIFICATIONS_JSON] = gson.toJson(list)
                
                // Increment unread count
                val currentUnread = preferences[UNREAD_COUNT] ?: 0
                preferences[UNREAD_COUNT] = currentUnread + 1
                
                android.util.Log.d("NotificationCache", "Added notification: ${notification.title}")
            }
        }
    }
    
    /**
     * Mark all notifications as read
     */
    suspend fun markAllAsRead() {
        context.notificationDataStore.edit { preferences ->
            val json = preferences[NOTIFICATIONS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<CachedNotification>>() {}.type
            val list: MutableList<CachedNotification> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            // Mark all as read
            val updatedList = list.map { it.copy(isRead = true) }
            preferences[NOTIFICATIONS_JSON] = gson.toJson(updatedList)
            preferences[UNREAD_COUNT] = 0
            preferences[LAST_READ_TIMESTAMP] = System.currentTimeMillis()
            
            android.util.Log.d("NotificationCache", "Marked all notifications as read")
        }
    }
    
    /**
     * Mark a specific notification as read
     */
    suspend fun markAsRead(notificationId: String) {
        context.notificationDataStore.edit { preferences ->
            val json = preferences[NOTIFICATIONS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<CachedNotification>>() {}.type
            val list: MutableList<CachedNotification> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            val index = list.indexOfFirst { it.id == notificationId }
            if (index != -1 && !list[index].isRead) {
                list[index] = list[index].copy(isRead = true)
                preferences[NOTIFICATIONS_JSON] = gson.toJson(list)
                
                // Decrement unread count
                val currentUnread = preferences[UNREAD_COUNT] ?: 0
                if (currentUnread > 0) {
                    preferences[UNREAD_COUNT] = currentUnread - 1
                }
            }
        }
    }
    
    /**
     * Delete a notification
     */
    suspend fun deleteNotification(notificationId: String) {
        context.notificationDataStore.edit { preferences ->
            val json = preferences[NOTIFICATIONS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<CachedNotification>>() {}.type
            val list: MutableList<CachedNotification> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            val notification = list.find { it.id == notificationId }
            list.removeAll { it.id == notificationId }
            preferences[NOTIFICATIONS_JSON] = gson.toJson(list)
            
            // Adjust unread count if deleted notification was unread
            if (notification != null && !notification.isRead) {
                val currentUnread = preferences[UNREAD_COUNT] ?: 0
                if (currentUnread > 0) {
                    preferences[UNREAD_COUNT] = currentUnread - 1
                }
            }
        }
    }
    
    /**
     * Clear all notifications and reset counts (on logout)
     */
    suspend fun clearAll() {
        context.notificationDataStore.edit { preferences ->
            preferences.clear()
        }
        android.util.Log.d("NotificationCache", "🧹 Cleared ALL notification cache preferences")
    }
    
    /**
     * Get notifications synchronously (for non-flow usage)
     */
    suspend fun getNotificationsSync(): List<CachedNotification> {
        var result = emptyList<CachedNotification>()
        context.notificationDataStore.edit { preferences ->
            val json = preferences[NOTIFICATIONS_JSON] ?: "[]"
            val type = object : TypeToken<List<CachedNotification>>() {}.type
            result = try {
                gson.fromJson(json, type) ?: emptyList()
            } catch (e: Exception) {
                emptyList()
            }
        }
        return result
    }
}
