package com.relo.appie.data.notification

import com.relo.appie.domain.model.notification.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION GROUP MANAGER - Grouping & Stacking Logic
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Manages notification grouping with:
 * - Automatic grouping by notification category
 * - Expand/collapse group states
 * - Group-level operations (mark all read, dismiss group)
 * - Stacking similar notifications
 * - Filter and sort capabilities
 * ═══════════════════════════════════════════════════════════════════════════════
 */

@Singleton
class NotificationGroupManager @Inject constructor() {
    
    // Internal state for grouped notifications
    private val _groupedNotifications = MutableStateFlow(GroupedNotifications(emptyList()))
    val groupedNotifications: StateFlow<GroupedNotifications> = _groupedNotifications.asStateFlow()
    
    // Expanded state for each group
    private val _expandedGroups = MutableStateFlow<Set<NotificationGroupType>>(emptySet())
    val expandedGroups: StateFlow<Set<NotificationGroupType>> = _expandedGroups.asStateFlow()
    
    // Current filter
    private val _currentFilter = MutableStateFlow(NotificationFilter())
    val currentFilter: StateFlow<NotificationFilter> = _currentFilter.asStateFlow()
    
    // Current sort order
    private val _sortOrder = MutableStateFlow(NotificationSortOrder.NEWEST_FIRST)
    val sortOrder: StateFlow<NotificationSortOrder> = _sortOrder.asStateFlow()
    
    /**
     * Group a list of notifications by their category
     */
    fun groupNotifications(notifications: List<EnhancedNotification>): GroupedNotifications {
        val groupedMap = notifications.groupBy { notification ->
            NotificationGroupType.fromCategory(notification.type)
        }
        
        val groups = NotificationGroupType.entries.map { groupType ->
            val groupNotifications = groupedMap[groupType] ?: emptyList()
            val isExpanded = _expandedGroups.value.contains(groupType)
            
            NotificationGroup(
                groupType = groupType,
                notifications = applySorting(applyFilter(groupNotifications)),
                isExpanded = isExpanded,
                lastUpdated = groupNotifications.maxOfOrNull { it.timestamp } ?: 0L
            )
        }
        
        val result = GroupedNotifications(
            groups = groups,
            lastUpdated = System.currentTimeMillis()
        )
        
        _groupedNotifications.value = result
        return result
    }
    
    /**
     * Update notifications and regroup
     */
    fun updateNotifications(notifications: List<EnhancedNotification>) {
        groupNotifications(notifications)
    }
    
    /**
     * Toggle expansion state of a group
     */
    fun toggleGroupExpansion(groupType: NotificationGroupType) {
        _expandedGroups.update { currentSet ->
            if (currentSet.contains(groupType)) {
                currentSet - groupType
            } else {
                currentSet + groupType
            }
        }
        // Re-apply grouping to update expansion states
        _groupedNotifications.update { current ->
            current.copy(
                groups = current.groups.map { group ->
                    if (group.groupType == groupType) {
                        group.copy(isExpanded = _expandedGroups.value.contains(groupType))
                    } else {
                        group
                    }
                }
            )
        }
    }
    
    /**
     * Expand all groups
     */
    fun expandAllGroups() {
        _expandedGroups.value = NotificationGroupType.entries.toSet()
        _groupedNotifications.update { current ->
            current.copy(
                groups = current.groups.map { it.copy(isExpanded = true) }
            )
        }
    }
    
    /**
     * Collapse all groups
     */
    fun collapseAllGroups() {
        _expandedGroups.value = emptySet()
        _groupedNotifications.update { current ->
            current.copy(
                groups = current.groups.map { it.copy(isExpanded = false) }
            )
        }
    }
    
    /**
     * Set filter for notifications
     */
    fun setFilter(filter: NotificationFilter) {
        _currentFilter.value = filter
        // Re-apply grouping with new filter
        val allNotifications = _groupedNotifications.value.allNotifications
        groupNotifications(allNotifications)
    }
    
    /**
     * Update filter to show/hide specific group types
     */
    fun toggleGroupTypeFilter(groupType: NotificationGroupType) {
        _currentFilter.update { current ->
            val newTypes = if (current.groupTypes.contains(groupType)) {
                current.groupTypes - groupType
            } else {
                current.groupTypes + groupType
            }
            current.copy(groupTypes = newTypes)
        }
        // Re-apply grouping
        val allNotifications = _groupedNotifications.value.allNotifications
        groupNotifications(allNotifications)
    }
    
    /**
     * Set sort order
     */
    fun setSortOrder(order: NotificationSortOrder) {
        _sortOrder.value = order
        // Re-apply grouping with new sort
        val allNotifications = _groupedNotifications.value.allNotifications
        groupNotifications(allNotifications)
    }
    
    /**
     * Apply current filter to notifications
     */
    private fun applyFilter(notifications: List<EnhancedNotification>): List<EnhancedNotification> {
        val filter = _currentFilter.value
        
        return notifications.filter { notification ->
            val groupType = NotificationGroupType.fromCategory(notification.type)
            
            // Check group type filter
            val passesGroupFilter = filter.groupTypes.contains(groupType)
            
            // Check read status filter
            val passesReadFilter = filter.showRead || !notification.isRead
            
            // Check snoozed filter
            val passesSnoozedFilter = filter.showSnoozed || !notification.snoozeState.isSnoozed()
            
            // Check priority filter
            val passesPriorityFilter = filter.priorityFilter == null || 
                notification.priority == filter.priorityFilter
            
            // Check date range filter
            val passesDateFilter = filter.dateRange == null ||
                (notification.timestamp >= filter.dateRange.startTimestamp &&
                 notification.timestamp <= filter.dateRange.endTimestamp)
            
            passesGroupFilter && passesReadFilter && passesSnoozedFilter && 
                passesPriorityFilter && passesDateFilter
        }
    }
    
    /**
     * Apply current sort order to notifications
     */
    private fun applySorting(notifications: List<EnhancedNotification>): List<EnhancedNotification> {
        return when (_sortOrder.value) {
            NotificationSortOrder.NEWEST_FIRST -> notifications.sortedByDescending { it.timestamp }
            NotificationSortOrder.OLDEST_FIRST -> notifications.sortedBy { it.timestamp }
            NotificationSortOrder.PRIORITY_HIGH_FIRST -> notifications.sortedByDescending { it.priority.weight }
            NotificationSortOrder.PRIORITY_LOW_FIRST -> notifications.sortedBy { it.priority.weight }
            NotificationSortOrder.UNREAD_FIRST -> notifications.sortedByDescending { !it.isRead }
        }
    }
    
    /**
     * Get stacked notification info for a group (for badge display)
     */
    fun getStackedInfo(groupType: NotificationGroupType): StackedNotificationInfo? {
        val group = _groupedNotifications.value.getGroup(groupType)
        return group?.let { StackedNotificationInfo.fromGroup(it) }
    }
    
    /**
     * Get all stacked info for badge display
     */
    fun getAllStackedInfo(): List<StackedNotificationInfo> {
        return _groupedNotifications.value.nonEmptyGroups.map { group ->
            StackedNotificationInfo.fromGroup(group)
        }
    }
    
    /**
     * Get total unread count across all groups
     */
    fun getTotalUnreadCount(): Int {
        return _groupedNotifications.value.totalUnreadCount
    }
    
    /**
     * Get unread count for a specific group
     */
    fun getUnreadCountForGroup(groupType: NotificationGroupType): Int {
        return _groupedNotifications.value.getGroup(groupType)?.unreadCount ?: 0
    }
    
    /**
     * Check if a group has any unread notifications
     */
    fun hasUnreadInGroup(groupType: NotificationGroupType): Boolean {
        return getUnreadCountForGroup(groupType) > 0
    }
    
    /**
     * Get groups that have unread notifications
     */
    fun getGroupsWithUnread(): List<NotificationGroupType> {
        return _groupedNotifications.value.groups
            .filter { it.hasUnread }
            .map { it.groupType }
    }
    
    /**
     * Reset all state
     */
    fun reset() {
        _groupedNotifications.value = GroupedNotifications(emptyList())
        _expandedGroups.value = emptySet()
        _currentFilter.value = NotificationFilter()
        _sortOrder.value = NotificationSortOrder.NEWEST_FIRST
    }
}
