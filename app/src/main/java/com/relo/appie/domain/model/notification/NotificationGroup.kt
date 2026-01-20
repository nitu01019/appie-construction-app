package com.relo.appie.domain.model.notification

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION GROUP MODEL - Grouping & Stacking Support
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Data models for notification grouping and stacking:
 * - Groups notifications by type for cleaner UI
 * - Supports expandable/collapsible groups
 * - Badge count management per group
 * - Group-level actions
 * ═══════════════════════════════════════════════════════════════════════════════
 */

/**
 * Represents a group of related notifications
 */
data class NotificationGroup(
    val groupType: NotificationGroupType,
    val notifications: List<EnhancedNotification>,
    val isExpanded: Boolean = false,
    val lastUpdated: Long = System.currentTimeMillis()
) {
    /**
     * Total count of notifications in this group
     */
    val totalCount: Int get() = notifications.size
    
    /**
     * Count of unread notifications in this group
     */
    val unreadCount: Int get() = notifications.count { !it.isRead }
    
    /**
     * Count of snoozed notifications in this group
     */
    val snoozedCount: Int get() = notifications.count { it.snoozeState.isSnoozed() }
    
    /**
     * Most recent notification in the group
     */
    val latestNotification: EnhancedNotification? get() = notifications.maxByOrNull { it.timestamp }
    
    /**
     * Preview text showing summary of notifications
     */
    val previewText: String get() {
        return when {
            totalCount == 0 -> "No notifications"
            totalCount == 1 -> notifications.first().title
            else -> "${notifications.first().title} and ${totalCount - 1} more"
        }
    }
    
    /**
     * Preview text in Hindi
     */
    val previewTextHindi: String get() {
        return when {
            totalCount == 0 -> "कोई सूचना नहीं"
            totalCount == 1 -> notifications.first().title
            else -> "${notifications.first().title} और ${totalCount - 1} अधिक"
        }
    }
    
    /**
     * Check if group has any unread notifications
     */
    val hasUnread: Boolean get() = unreadCount > 0
    
    /**
     * Get highest priority in the group
     */
    val highestPriority: NotificationPriority get() {
        return notifications.maxByOrNull { it.priority.weight }?.priority ?: NotificationPriority.NORMAL
    }
    
    /**
     * Get notifications sorted by priority then timestamp
     */
    val sortedNotifications: List<EnhancedNotification> get() {
        return notifications.sortedWith(
            compareByDescending<EnhancedNotification> { it.priority.weight }
                .thenByDescending { it.timestamp }
        )
    }
}

/**
 * Container for all notification groups
 */
data class GroupedNotifications(
    val groups: List<NotificationGroup>,
    val totalUnreadCount: Int = groups.sumOf { it.unreadCount },
    val lastUpdated: Long = System.currentTimeMillis()
) {
    /**
     * Get a specific group by type
     */
    fun getGroup(type: NotificationGroupType): NotificationGroup? {
        return groups.find { it.groupType == type }
    }
    
    /**
     * Get groups sorted by priority (groups with unread first, then by latest timestamp)
     */
    val sortedGroups: List<NotificationGroup> get() {
        return groups.sortedWith(
            compareByDescending<NotificationGroup> { it.hasUnread }
                .thenByDescending { it.highestPriority.weight }
                .thenByDescending { it.lastUpdated }
        )
    }
    
    /**
     * Get non-empty groups only
     */
    val nonEmptyGroups: List<NotificationGroup> get() {
        return groups.filter { it.totalCount > 0 }
    }
    
    /**
     * Check if there are any notifications
     */
    val isEmpty: Boolean get() = groups.all { it.totalCount == 0 }
    
    /**
     * Get all notifications flattened
     */
    val allNotifications: List<EnhancedNotification> get() {
        return groups.flatMap { it.notifications }
    }
}

/**
 * Stacked notification representation for badge display
 */
data class StackedNotificationInfo(
    val groupType: NotificationGroupType,
    val count: Int,
    val previewNotifications: List<EnhancedNotification>, // Up to 3 for visual stacking
    val hasMore: Boolean = count > 3
) {
    companion object {
        const val MAX_PREVIEW_COUNT = 3
        
        fun fromGroup(group: NotificationGroup): StackedNotificationInfo {
            val previewList = group.sortedNotifications.take(MAX_PREVIEW_COUNT)
            return StackedNotificationInfo(
                groupType = group.groupType,
                count = group.totalCount,
                previewNotifications = previewList,
                hasMore = group.totalCount > MAX_PREVIEW_COUNT
            )
        }
    }
}

/**
 * Filter options for notification display
 */
data class NotificationFilter(
    val groupTypes: Set<NotificationGroupType> = NotificationGroupType.entries.toSet(),
    val showRead: Boolean = true,
    val showSnoozed: Boolean = false,
    val priorityFilter: NotificationPriority? = null,
    val dateRange: DateRange? = null
)

/**
 * Date range for filtering
 */
data class DateRange(
    val startTimestamp: Long,
    val endTimestamp: Long = System.currentTimeMillis()
) {
    companion object {
        fun today(): DateRange {
            val calendar = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            return DateRange(startTimestamp = calendar.timeInMillis)
        }
        
        fun thisWeek(): DateRange {
            val calendar = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.DAY_OF_WEEK, firstDayOfWeek)
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            return DateRange(startTimestamp = calendar.timeInMillis)
        }
        
        fun last7Days(): DateRange {
            val calendar = java.util.Calendar.getInstance().apply {
                add(java.util.Calendar.DAY_OF_MONTH, -7)
            }
            return DateRange(startTimestamp = calendar.timeInMillis)
        }
    }
}

/**
 * Sorting options for notifications
 */
enum class NotificationSortOrder {
    NEWEST_FIRST,
    OLDEST_FIRST,
    PRIORITY_HIGH_FIRST,
    PRIORITY_LOW_FIRST,
    UNREAD_FIRST
}
