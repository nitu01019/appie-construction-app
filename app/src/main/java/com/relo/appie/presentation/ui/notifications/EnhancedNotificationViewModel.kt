package com.relo.appie.presentation.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.local.preferences.NotificationCachePreferences
import com.relo.appie.data.notification.NotificationGroupManager
import com.relo.appie.data.notification.NotificationSnoozeManager
import com.relo.appie.data.notification.NotificationSoundManager
import com.relo.appie.domain.model.notification.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ENHANCED NOTIFICATION VIEW MODEL - Manager Section
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * ViewModel supporting:
 * - Notification grouping by type
 * - Snooze functionality
 * - Sound/vibration settings
 * - Quick actions
 * - Filter and sort options
 * ═══════════════════════════════════════════════════════════════════════════════
 */

@HiltViewModel
class EnhancedNotificationViewModel @Inject constructor(
    private val notificationCache: NotificationCachePreferences,
    private val groupManager: NotificationGroupManager,
    private val snoozeManager: NotificationSnoozeManager,
    private val soundManager: NotificationSoundManager
) : ViewModel() {
    
    // UI State
    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()
    
    // Grouped notifications
    private val _groupedNotifications = MutableStateFlow(GroupedNotifications(emptyList()))
    val groupedNotifications: StateFlow<GroupedNotifications> = _groupedNotifications.asStateFlow()
    
    // Selected filter
    private val _selectedFilter = MutableStateFlow<NotificationGroupType?>(null)
    val selectedFilter: StateFlow<NotificationGroupType?> = _selectedFilter.asStateFlow()
    
    // Raw notifications from cache (converted to enhanced)
    private val rawNotifications: Flow<List<EnhancedNotification>> = notificationCache.notifications
        .map { cachedList ->
            cachedList.map { cached ->
                convertToEnhanced(cached)
            }
        }
    
    init {
        // Observe notifications and update grouped state
        viewModelScope.launch {
            rawNotifications.collect { notifications ->
                val grouped = groupManager.groupNotifications(notifications)
                _groupedNotifications.value = grouped
                
                // Update UI state
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        totalUnreadCount = grouped.totalUnreadCount,
                        groupsWithUnread = grouped.groups
                            .filter { it.hasUnread }
                            .map { it.groupType },
                        stackedInfoList = groupManager.getAllStackedInfo()
                    )
                }
            }
        }
        
        // Observe group expansion changes
        viewModelScope.launch {
            groupManager.groupedNotifications.collect { grouped ->
                _groupedNotifications.value = grouped
            }
        }
    }
    
    /**
     * Convert cached notification to enhanced notification
     */
    private fun convertToEnhanced(cached: NotificationCachePreferences.CachedNotification): EnhancedNotification {
        val category = mapCachedTypeToCategory(cached.type)
        return EnhancedNotification(
            id = cached.id,
            type = category,
            title = cached.title,
            message = cached.message,
            timestamp = cached.timestamp,
            isRead = cached.isRead,
            priority = NotificationPriority.NORMAL,
            snoozeState = SnoozeState.None,
            data = cached.data,
            actions = NotificationActionConfig.getActionsForCategory(category),
            soundPattern = SoundPattern.forCategory(category),
            vibrationPattern = VibrationPattern.forCategory(category)
        )
    }
    
    /**
     * Map cached notification type to enhanced category
     */
    private fun mapCachedTypeToCategory(cachedType: NotificationCachePreferences.NotificationType): NotificationCategory {
        return when (cachedType) {
            NotificationCachePreferences.NotificationType.CHECK_IN -> NotificationCategory.ATTENDANCE_CHECK_IN
            NotificationCachePreferences.NotificationType.CHECK_OUT -> NotificationCategory.ATTENDANCE_CHECK_OUT
            NotificationCachePreferences.NotificationType.WORKER_COUNT -> NotificationCategory.WORKER_COUNT
            NotificationCachePreferences.NotificationType.OTP_REQUEST -> NotificationCategory.OTP_REQUEST
            NotificationCachePreferences.NotificationType.PROJECT_UPDATE -> NotificationCategory.PROJECT_UPDATE
            NotificationCachePreferences.NotificationType.GLOBAL_CHAT_MESSAGE -> NotificationCategory.CHAT_GLOBAL
            NotificationCachePreferences.NotificationType.PROJECT_CHAT_MESSAGE -> NotificationCategory.CHAT_PROJECT
            NotificationCachePreferences.NotificationType.DIRECT_MESSAGE -> NotificationCategory.CHAT_DIRECT
            NotificationCachePreferences.NotificationType.GENERAL -> NotificationCategory.SYSTEM_INFO
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // GROUP MANAGEMENT
    // ═══════════════════════════════════════════════════════════════════════════
    
    fun toggleGroupExpansion(groupType: NotificationGroupType) {
        groupManager.toggleGroupExpansion(groupType)
    }
    
    fun expandAllGroups() {
        groupManager.expandAllGroups()
    }
    
    fun collapseAllGroups() {
        groupManager.collapseAllGroups()
    }
    
    fun setFilter(groupType: NotificationGroupType?) {
        _selectedFilter.value = groupType
        
        // Auto-expand filtered group
        if (groupType != null) {
            if (!groupManager.expandedGroups.value.contains(groupType)) {
                groupManager.toggleGroupExpansion(groupType)
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // NOTIFICATION ACTIONS
    // ═══════════════════════════════════════════════════════════════════════════
    
    fun markAllAsRead() {
        viewModelScope.launch {
            notificationCache.markAllAsRead()
        }
    }
    
    fun markAsRead(notificationId: String) {
        viewModelScope.launch {
            notificationCache.markAsRead(notificationId)
        }
    }
    
    fun markGroupAsRead(groupType: NotificationGroupType) {
        viewModelScope.launch {
            val group = _groupedNotifications.value.getGroup(groupType)
            group?.notifications?.forEach { notification ->
                notificationCache.markAsRead(notification.id)
            }
        }
    }
    
    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            notificationCache.deleteNotification(notificationId)
        }
    }
    
    fun dismissGroup(groupType: NotificationGroupType) {
        viewModelScope.launch {
            val group = _groupedNotifications.value.getGroup(groupType)
            group?.notifications?.forEach { notification ->
                notificationCache.deleteNotification(notification.id)
            }
        }
    }
    
    fun clearAll() {
        viewModelScope.launch {
            notificationCache.clearAll()
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // SNOOZE FUNCTIONALITY
    // ═══════════════════════════════════════════════════════════════════════════
    
    fun snoozeNotification(notification: EnhancedNotification, duration: SnoozeDuration) {
        viewModelScope.launch {
            snoozeManager.snoozeNotification(notification, duration)
            // Remove from visible list (will reappear when snooze expires)
            notificationCache.deleteNotification(notification.id)
        }
    }
    
    fun snoozeNotificationUntil(notification: EnhancedNotification, timestamp: Long) {
        viewModelScope.launch {
            snoozeManager.snoozeNotificationUntil(notification, timestamp)
            notificationCache.deleteNotification(notification.id)
        }
    }
    
    fun snoozeGroup(groupType: NotificationGroupType, duration: SnoozeDuration) {
        viewModelScope.launch {
            val group = _groupedNotifications.value.getGroup(groupType)
            group?.notifications?.forEach { notification ->
                snoozeManager.snoozeNotification(notification, duration)
                notificationCache.deleteNotification(notification.id)
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // SOUND SETTINGS
    // ═══════════════════════════════════════════════════════════════════════════
    
    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            soundManager.setSoundEnabled(enabled)
        }
    }
    
    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            soundManager.setVibrationEnabled(enabled)
        }
    }
    
    fun muteCategory(category: NotificationCategory) {
        viewModelScope.launch {
            soundManager.muteCategory(category)
        }
    }
    
    fun unmuteCategory(category: NotificationCategory) {
        viewModelScope.launch {
            soundManager.unmuteCategory(category)
        }
    }
}

/**
 * UI State for notification screen
 */
data class NotificationUiState(
    val isLoading: Boolean = true,
    val totalUnreadCount: Int = 0,
    val groupsWithUnread: List<NotificationGroupType> = emptyList(),
    val stackedInfoList: List<StackedNotificationInfo> = emptyList(),
    val error: String? = null
)
