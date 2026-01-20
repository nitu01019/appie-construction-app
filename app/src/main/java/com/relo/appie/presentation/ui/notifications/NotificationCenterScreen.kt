package com.relo.appie.presentation.ui.notifications

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.local.preferences.NotificationCachePreferences
import com.relo.appie.data.local.preferences.NotificationCachePreferences.CachedNotification
import com.relo.appie.data.local.preferences.NotificationCachePreferences.NotificationType
import com.relo.appie.presentation.components.notification.SwipeableNotificationItem
import com.relo.appie.presentation.components.rememberSmoothFlingBehavior
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION CENTER SCREEN - All notifications in one place
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Displays all cached notifications for the manager including:
 * - Worker check-in/check-out notifications
 * - Daily worker count submissions
 * - OTP requests
 * - Project updates
 * 
 * Features:
 * - Mark all as read
 * - Delete individual notifications
 * - Clear all notifications
 * - Auto-mark as read when opened
 * ═══════════════════════════════════════════════════════════════════════════════
 */

// Colors
private val NotificationBackground = Color(0xFFF8F9FA)
private val NotificationSurface = Color.White
private val NotificationPrimary = Color(0xFF075E54)
private val NotificationAccent = Color(0xFF25D366)
private val TextPrimary = Color(0xFF202124)
private val TextSecondary = Color(0xFF5F6368)
private val UnreadIndicator = Color(0xFF1E88E5)

@HiltViewModel
class NotificationCenterViewModel @Inject constructor(
    private val notificationCache: NotificationCachePreferences
) : ViewModel() {
    
    val notifications: StateFlow<List<CachedNotification>> = notificationCache.notifications
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    
    val unreadCount: StateFlow<Int> = notificationCache.unreadCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )
    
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
    
    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            notificationCache.deleteNotification(notificationId)
        }
    }
    
    fun clearAll() {
        viewModelScope.launch {
            notificationCache.clearAll()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    onNavigateBack: () -> Unit,
    onNavigateToProjectChat: (String, String) -> Unit = { _, _ -> },
    viewModel: NotificationCenterViewModel = hiltViewModel()
) {
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    
    var showClearAllDialog by remember { mutableStateOf(false) }
    
    // Mark all as read when screen opens
    LaunchedEffect(Unit) {
        viewModel.markAllAsRead()
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Notifications",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "सूचनाएं",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (notifications.isNotEmpty()) {
                        IconButton(onClick = { showClearAllDialog = true }) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = "Clear all"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NotificationPrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        },
        containerColor = NotificationBackground
    ) { paddingValues ->
        if (notifications.isEmpty()) {
            // Empty state
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Default.NotificationsOff,
                        contentDescription = null,
                        modifier = Modifier.size(80.dp),
                        tint = TextSecondary.copy(alpha = 0.5f)
                    )
                    Text(
                        text = "No notifications yet",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary
                    )
                    Text(
                        text = "कोई सूचना नहीं",
                        fontSize = 14.sp,
                        color = TextSecondary.copy(alpha = 0.7f)
                    )
                    Text(
                        text = "Worker check-ins, check-outs, and updates will appear here",
                        fontSize = 13.sp,
                        color = TextSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 32.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            // 🚀 Optimized LazyColumn with smooth scrolling
            val listState = rememberLazyListState()
            
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                flingBehavior = rememberSmoothFlingBehavior()
            ) {
                // Today's notifications
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                val todayNotifications = notifications.filter { 
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                        .format(Date(it.timestamp)) == today 
                }
                
                if (todayNotifications.isNotEmpty()) {
                    item(key = "today_header") {
                        Text(
                            text = "Today / आज",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NotificationPrimary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    
                    items(
                        items = todayNotifications,
                        key = { it.id }
                    ) { notification ->
                        // 🚀 Swipe-to-dismiss wrapper - swipe left to delete
                        SwipeableNotificationItem(
                            onDismiss = { viewModel.deleteNotification(notification.id) },
                            onSnooze = null, // No snooze for contractor side
                            enableSnooze = false
                        ) {
                            NotificationItem(
                                notification = notification,
                                onDelete = { viewModel.deleteNotification(notification.id) },
                                onClick = {
                                    viewModel.markAsRead(notification.id)
                                    when (notification.type) {
                                        NotificationType.GLOBAL_CHAT_MESSAGE -> { /* Global chat removed */ }
                                        NotificationType.PROJECT_CHAT_MESSAGE -> {
                                            val projectId = notification.data["projectId"] ?: ""
                                            val projectName = notification.data["projectName"] ?: "Project"
                                            if (projectId.isNotEmpty()) {
                                                onNavigateToProjectChat(projectId, projectName)
                                            }
                                        }
                                        else -> { /* No navigation for other types */ }
                                    }
                                }
                            )
                        }
                    }
                }
                
                // Earlier notifications
                val earlierNotifications = notifications.filter { 
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                        .format(Date(it.timestamp)) != today 
                }
                
                if (earlierNotifications.isNotEmpty()) {
                    item(key = "earlier_header") {
                        Text(
                            text = "Earlier / पहले",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NotificationPrimary,
                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                        )
                    }
                    
                    items(
                        items = earlierNotifications,
                        key = { it.id }
                    ) { notification ->
                        // 🚀 Swipe-to-dismiss wrapper - swipe left to delete
                        SwipeableNotificationItem(
                            onDismiss = { viewModel.deleteNotification(notification.id) },
                            onSnooze = null,
                            enableSnooze = false
                        ) {
                            NotificationItem(
                                notification = notification,
                                onDelete = { viewModel.deleteNotification(notification.id) },
                                onClick = {
                                    viewModel.markAsRead(notification.id)
                                    when (notification.type) {
                                        NotificationType.GLOBAL_CHAT_MESSAGE -> { /* Global chat removed */ }
                                        NotificationType.PROJECT_CHAT_MESSAGE -> {
                                            val projectId = notification.data["projectId"] ?: ""
                                            val projectName = notification.data["projectName"] ?: "Project"
                                            if (projectId.isNotEmpty()) {
                                                onNavigateToProjectChat(projectId, projectName)
                                            }
                                        }
                                        else -> { /* No navigation for other types */ }
                                    }
                                }
                            )
                        }
                    }
                }
                
                // Bottom spacing
                item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(32.dp)) }
            }
        }
    }
    
    // Clear all confirmation dialog
    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            icon = { Icon(Icons.Default.DeleteSweep, null, tint = Color(0xFFEF4444)) },
            title = { Text("Clear all notifications?") },
            text = { Text("This will delete all notifications. This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAll()
                        showClearAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun NotificationItem(
    notification: CachedNotification,
    onDelete: () -> Unit,
    onClick: () -> Unit = {}
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    
    val (icon, iconColor, iconBgColor) = when (notification.type) {
        NotificationType.CHECK_IN -> Triple(
            Icons.Default.Login,
            Color(0xFF1E8E3E),
            Color(0xFFE8F5E9)
        )
        NotificationType.CHECK_OUT -> Triple(
            Icons.Default.Logout,
            Color(0xFFD93025),
            Color(0xFFFFEBEE)
        )
        NotificationType.WORKER_COUNT -> Triple(
            Icons.Default.People,
            Color(0xFF1E88E5),
            Color(0xFFE3F2FD)
        )
        NotificationType.OTP_REQUEST -> Triple(
            Icons.Default.Key,
            Color(0xFFF57C00),
            Color(0xFFFFF3E0)
        )
        NotificationType.PROJECT_UPDATE -> Triple(
            Icons.Default.Business,
            Color(0xFF7B1FA2),
            Color(0xFFF3E5F5)
        )
        NotificationType.GENERAL -> Triple(
            Icons.Default.Notifications,
            NotificationPrimary,
            Color(0xFFE0F2F1)
        )
        // Chat notification types - WhatsApp green
        NotificationType.GLOBAL_CHAT_MESSAGE -> Triple(
            Icons.Default.Campaign,
            Color(0xFF25D366),
            Color(0xFFE8F5E9)
        )
        NotificationType.PROJECT_CHAT_MESSAGE -> Triple(
            Icons.Default.Chat,
            Color(0xFF25D366),
            Color(0xFFE8F5E9)
        )
        NotificationType.DIRECT_MESSAGE -> Triple(
            Icons.Default.Message,
            Color(0xFF25D366),
            Color(0xFFE8F5E9)
        )
    }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (notification.isRead) NotificationSurface else Color(0xFFF0F7FF)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (notification.isRead) 1.dp else 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            // Content
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = notification.title,
                        fontSize = 15.sp,
                        fontWeight = if (notification.isRead) FontWeight.Medium else FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    
                    // Unread indicator
                    if (!notification.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(UnreadIndicator)
                        )
                    }
                }
                
                Text(
                    text = notification.message,
                    fontSize = 13.sp,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
                
                // Timestamp
                Text(
                    text = formatTimestamp(notification.timestamp),
                    fontSize = 11.sp,
                    color = TextSecondary.copy(alpha = 0.7f)
                )
            }
            
            // Delete button
            IconButton(
                onClick = { showDeleteDialog = true },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Delete",
                    tint = TextSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
    
    // Delete confirmation
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete notification?") },
            text = { Text("This notification will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteDialog = false
                }) {
                    Text("Delete", color = Color(0xFFEF4444))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun formatTimestamp(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    
    return when {
        diff < 60 * 1000 -> "Just now / अभी"
        diff < 60 * 60 * 1000 -> "${diff / (60 * 1000)} min ago"
        diff < 24 * 60 * 60 * 1000 -> "${diff / (60 * 60 * 1000)} hours ago"
        diff < 7 * 24 * 60 * 60 * 1000 -> "${diff / (24 * 60 * 60 * 1000)} days ago"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(timestamp))
    }
}
