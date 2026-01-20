@file:OptIn(ExperimentalMaterial3Api::class)

package com.relo.appie.presentation.components.notification

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.domain.model.notification.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION GROUP COMPONENT - Grouped Notification Display
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Displays notifications in collapsible groups with:
 * - Expandable group headers
 * - Stacked notification preview
 * - Count badges
 * - Group-level actions
 * ═══════════════════════════════════════════════════════════════════════════════
 */

private val PrimaryGreen = Color(0xFF075E54)
private val AccentGreen = Color(0xFF25D366)
private val TextPrimary = Color(0xFF202124)
private val TextSecondary = Color(0xFF5F6368)
private val UnreadBadge = Color(0xFF25D366)

@Composable
fun NotificationGroupHeader(
    group: NotificationGroup,
    onToggleExpand: () -> Unit,
    onMarkAllRead: () -> Unit,
    onDismissAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotationAngle by animateFloatAsState(
        targetValue = if (group.isExpanded) 180f else 0f,
        animationSpec = tween(300),
        label = "rotation"
    )
    
    val (icon, iconColor, bgColor) = remember(group.groupType) {
        getGroupVisuals(group.groupType)
    }
    
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (group.hasUnread) bgColor.copy(alpha = 0.3f) else Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (group.hasUnread) 4.dp else 2.dp
        )
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Group icon
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(bgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                
                Spacer(modifier = Modifier.width(12.dp))
                
                // Group info
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = group.groupType.displayName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        
                        if (group.hasUnread) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Badge(
                                containerColor = UnreadBadge
                            ) {
                                Text(
                                    text = group.unreadCount.toString(),
                                    fontSize = 10.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    
                    Text(
                        text = group.groupType.displayNameHindi,
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    
                    Text(
                        text = group.previewText,
                        fontSize = 13.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                
                // Actions dropdown
                var showMenu by remember { mutableStateOf(false) }
                
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More options",
                            tint = TextSecondary
                        )
                    }
                    
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Mark all as read") },
                            onClick = {
                                showMenu = false
                                onMarkAllRead()
                            },
                            leadingIcon = {
                                Icon(Icons.Default.DoneAll, null)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Dismiss all") },
                            onClick = {
                                showMenu = false
                                onDismissAll()
                            },
                            leadingIcon = {
                                Icon(Icons.Default.ClearAll, null)
                            }
                        )
                    }
                }
                
                // Expand/collapse icon
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (group.isExpanded) "Collapse" else "Expand",
                    tint = TextSecondary,
                    modifier = Modifier.rotate(rotationAngle)
                )
            }
            
            // Stacked preview when collapsed
            if (!group.isExpanded && group.totalCount > 1) {
                StackedNotificationPreview(
                    notifications = group.notifications.take(3),
                    totalCount = group.totalCount,
                    modifier = Modifier.padding(start = 76.dp, end = 16.dp, bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
fun StackedNotificationPreview(
    notifications: List<EnhancedNotification>,
    totalCount: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        notifications.forEachIndexed { index, notification ->
            val alpha = 1f - (index * 0.2f)
            val offsetX = (index * 4).dp
            
            Box(
                modifier = Modifier
                    .offset(x = offsetX)
                    .fillMaxWidth()
                    .background(
                        color = Color.Gray.copy(alpha = 0.1f * alpha),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = notification.title,
                    fontSize = 12.sp,
                    color = TextSecondary.copy(alpha = alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        
        if (totalCount > 3) {
            Text(
                text = "+${totalCount - 3} more",
                fontSize = 11.sp,
                color = AccentGreen,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

@Composable
fun ExpandableNotificationGroup(
    group: NotificationGroup,
    onToggleExpand: () -> Unit,
    onMarkAllRead: () -> Unit,
    onDismissAll: () -> Unit,
    onNotificationClick: (EnhancedNotification) -> Unit,
    onNotificationAction: (EnhancedNotification, NotificationActionType) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        NotificationGroupHeader(
            group = group,
            onToggleExpand = onToggleExpand,
            onMarkAllRead = onMarkAllRead,
            onDismissAll = onDismissAll
        )
        
        ExpandCollapseAnimation(expanded = group.isExpanded) {
            Column(
                modifier = Modifier.padding(start = 24.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                group.sortedNotifications.forEachIndexed { index, notification ->
                    StaggeredListItem(
                        index = index,
                        visible = true
                    ) {
                        CompactNotificationItem(
                            notification = notification,
                            onClick = { onNotificationClick(notification) },
                            onAction = { action -> onNotificationAction(notification, action) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompactNotificationItem(
    notification: EnhancedNotification,
    onClick: () -> Unit,
    onAction: (NotificationActionType) -> Unit,
    modifier: Modifier = Modifier
) {
    var showActions by remember { mutableStateOf(false) }
    
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (notification.isRead) Color.White else Color(0xFFE7F5EC)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Unread indicator
                if (!notification.isRead) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(AccentGreen)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = notification.title,
                        fontSize = 14.sp,
                        fontWeight = if (notification.isRead) FontWeight.Normal else FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    
                    Text(
                        text = notification.message,
                        fontSize = 13.sp,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                
                // Time
                Text(
                    text = formatRelativeTime(notification.timestamp),
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
            
            // Quick actions toggle
            TextButton(
                onClick = { showActions = !showActions },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = if (showActions) "Hide actions" else "Quick actions",
                    fontSize = 12.sp,
                    color = AccentGreen
                )
            }
            
            // Inline actions
            AnimatedVisibility(visible = showActions) {
                InlineActionChips(
                    notification = notification,
                    onAction = onAction
                )
            }
        }
    }
}

@Composable
fun GroupFilterChips(
    selectedGroups: Set<NotificationGroupType>,
    onToggleGroup: (NotificationGroupType) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NotificationGroupType.entries.forEach { groupType ->
            val isSelected = selectedGroups.contains(groupType)
            val (_, color, _) = getGroupVisuals(groupType)
            
            FilterChip(
                selected = isSelected,
                onClick = { onToggleGroup(groupType) },
                label = {
                    Text(
                        text = groupType.displayName,
                        fontSize = 12.sp
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = color.copy(alpha = 0.2f),
                    selectedLabelColor = color
                )
            )
        }
    }
}

private fun getGroupVisuals(groupType: NotificationGroupType): Triple<ImageVector, Color, Color> {
    return when (groupType) {
        NotificationGroupType.ATTENDANCE -> Triple(
            Icons.Default.Login,
            Color(0xFF1E8E3E),
            Color(0xFFE8F5E9)
        )
        NotificationGroupType.CHAT -> Triple(
            Icons.Default.Chat,
            Color(0xFF25D366),
            Color(0xFFE8F5E9)
        )
        NotificationGroupType.OTP -> Triple(
            Icons.Default.Key,
            Color(0xFFF57C00),
            Color(0xFFFFF3E0)
        )
        NotificationGroupType.PROJECT -> Triple(
            Icons.Default.Business,
            Color(0xFF7B1FA2),
            Color(0xFFF3E5F5)
        )
        NotificationGroupType.WORKER -> Triple(
            Icons.Default.People,
            Color(0xFF1E88E5),
            Color(0xFFE3F2FD)
        )
        NotificationGroupType.SYSTEM -> Triple(
            Icons.Default.Notifications,
            Color(0xFF5F6368),
            Color(0xFFF5F5F5)
        )
    }
}

private fun formatRelativeTime(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    return when {
        diff < 60_000 -> "now"
        diff < 3600_000 -> "${diff / 60_000}m"
        diff < 86400_000 -> "${diff / 3600_000}h"
        else -> "${diff / 86400_000}d"
    }
}
