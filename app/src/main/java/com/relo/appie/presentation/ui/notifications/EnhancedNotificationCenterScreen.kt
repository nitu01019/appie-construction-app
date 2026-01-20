@file:OptIn(ExperimentalMaterial3Api::class)

package com.relo.appie.presentation.ui.notifications

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.notification.*
import com.relo.appie.presentation.components.notification.*
import kotlinx.coroutines.launch

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ENHANCED NOTIFICATION CENTER SCREEN - Manager Section
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Industry-level notification center with:
 * ✓ Notification grouping by type (Chat, Attendance, OTP, etc.)
 * ✓ Snooze functionality (1hr, 4hr, tomorrow)
 * ✓ Quick action buttons (Mark done, Reply, Navigate)
 * ✓ Notification stacking with count badges
 * ✓ Entrance animations (slide in, fade in)
 * ✓ Parallax effects on scroll
 * ✓ Beautiful empty states with illustrations
 * ═══════════════════════════════════════════════════════════════════════════════
 */

// Theme colors
private val PrimaryGreen = Color(0xFF075E54)
private val AccentGreen = Color(0xFF25D366)
private val BackgroundColor = Color(0xFFF0F2F5)
private val SurfaceColor = Color.White
private val TextPrimary = Color(0xFF202124)
private val TextSecondary = Color(0xFF5F6368)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnhancedNotificationCenterScreen(
    onNavigateBack: () -> Unit,
    onNavigateToGlobalChat: () -> Unit = {},
    onNavigateToProjectChat: (String, String) -> Unit = { _, _ -> },
    onNavigateToWorkerDetail: (String) -> Unit = {},
    onNavigateToProjectDetail: (String) -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    viewModel: EnhancedNotificationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val groupedNotifications by viewModel.groupedNotifications.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    
    // Snooze bottom sheet state
    var showSnoozeSheet by remember { mutableStateOf(false) }
    var notificationToSnooze by remember { mutableStateOf<EnhancedNotification?>(null) }
    
    // Clear all dialog state
    var showClearAllDialog by remember { mutableStateOf(false) }
    
    // Calculate parallax offset
    val parallaxOffset by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                0f
            }
        }
    }
    
    // Mark all as read when screen opens
    LaunchedEffect(Unit) {
        viewModel.markAllAsRead()
    }
    
    Scaffold(
        topBar = {
            EnhancedTopBar(
                totalUnread = uiState.totalUnreadCount,
                onNavigateBack = onNavigateBack,
                onClearAll = { showClearAllDialog = true },
                onSettings = onNavigateToSettings,
                parallaxOffset = parallaxOffset
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = BackgroundColor
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Filter chips
            FilterChipsRow(
                selectedFilter = selectedFilter,
                groupsWithUnread = uiState.groupsWithUnread,
                onFilterSelected = { viewModel.setFilter(it) }
            )
            
            // Main content
            if (groupedNotifications.isEmpty) {
                NotificationEmptyState(
                    filterType = selectedFilter,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Stacked badges header (when no filter)
                    if (selectedFilter == null && uiState.stackedInfoList.isNotEmpty()) {
                        item(key = "stacked_badges") {
                            SlideInFromBottom(visible = true) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = SurfaceColor)
                                ) {
                                    NotificationBadgeRow(
                                        stackedInfoList = uiState.stackedInfoList,
                                        onGroupClick = { groupType ->
                                            viewModel.setFilter(groupType)
                                        },
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    
                    // Group headers and notifications
                    val filteredGroups = if (selectedFilter != null) {
                        groupedNotifications.groups.filter { it.groupType == selectedFilter }
                    } else {
                        groupedNotifications.sortedGroups.filter { it.totalCount > 0 }
                    }
                    
                    filteredGroups.forEachIndexed { groupIndex, group ->
                        item(key = "group_${group.groupType.name}") {
                            StaggeredListItem(
                                index = groupIndex,
                                visible = true
                            ) {
                                ExpandableNotificationGroup(
                                    group = group,
                                    onToggleExpand = { viewModel.toggleGroupExpansion(group.groupType) },
                                    onMarkAllRead = { viewModel.markGroupAsRead(group.groupType) },
                                    onDismissAll = { viewModel.dismissGroup(group.groupType) },
                                    onNotificationClick = { notification ->
                                        handleNotificationClick(
                                            notification = notification,
                                            onNavigateToGlobalChat = onNavigateToGlobalChat,
                                            onNavigateToProjectChat = onNavigateToProjectChat,
                                            onNavigateToWorkerDetail = onNavigateToWorkerDetail,
                                            onNavigateToProjectDetail = onNavigateToProjectDetail
                                        )
                                        viewModel.markAsRead(notification.id)
                                    },
                                    onNotificationAction = { notification, action ->
                                        handleNotificationAction(
                                            notification = notification,
                                            action = action,
                                            viewModel = viewModel,
                                            onShowSnoozeSheet = {
                                                notificationToSnooze = notification
                                                showSnoozeSheet = true
                                            },
                                            onNavigateToGlobalChat = onNavigateToGlobalChat,
                                            onNavigateToProjectChat = onNavigateToProjectChat,
                                            onShowSnackbar = { message ->
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(message)
                                                }
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }
                    
                    // Bottom spacing
                    item { Spacer(modifier = Modifier.height(32.dp)) }
                }
            }
        }
    }
    
    // Snooze bottom sheet
    if (showSnoozeSheet && notificationToSnooze != null) {
        SnoozeBottomSheet(
            onDismiss = {
                showSnoozeSheet = false
                notificationToSnooze = null
            },
            onSnoozeSelected = { duration ->
                notificationToSnooze?.let { notification ->
                    viewModel.snoozeNotification(notification, duration)
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            "Snoozed for ${duration.displayName}"
                        )
                    }
                }
                showSnoozeSheet = false
                notificationToSnooze = null
            },
            onCustomTimeSelected = { timestamp ->
                notificationToSnooze?.let { notification ->
                    viewModel.snoozeNotificationUntil(notification, timestamp)
                }
                showSnoozeSheet = false
                notificationToSnooze = null
            },
            notificationTitle = notificationToSnooze?.title ?: ""
        )
    }
    
    // Clear all confirmation dialog
    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            icon = {
                Icon(
                    Icons.Default.DeleteSweep,
                    contentDescription = null,
                    tint = Color(0xFFEF4444)
                )
            },
            title = {
                Text("Clear all notifications?")
            },
            text = {
                Text("This will delete all notifications. This action cannot be undone.")
            },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EnhancedTopBar(
    totalUnread: Int,
    onNavigateBack: () -> Unit,
    onClearAll: () -> Unit,
    onSettings: () -> Unit,
    parallaxOffset: Float
) {
    val parallaxAlpha = (1f - (parallaxOffset / 200f)).coerceIn(0.7f, 1f)
    
    TopAppBar(
        title = {
            Column(
                modifier = Modifier.graphicsLayer { alpha = parallaxAlpha }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Notifications",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (totalUnread > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Badge(containerColor = AccentGreen) {
                            Text(
                                text = totalUnread.toString(),
                                fontSize = 10.sp,
                                color = Color.White
                            )
                        }
                    }
                }
                Text(
                    text = "सूचनाएं",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
        },
        actions = {
            IconButton(onClick = onSettings) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = Color.White
                )
            }
            IconButton(onClick = onClearAll) {
                Icon(
                    Icons.Default.DeleteSweep,
                    contentDescription = "Clear all",
                    tint = Color.White
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = PrimaryGreen,
            titleContentColor = Color.White
        )
    )
}

@Composable
private fun FilterChipsRow(
    selectedFilter: NotificationGroupType?,
    groupsWithUnread: List<NotificationGroupType>,
    onFilterSelected: (NotificationGroupType?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(PrimaryGreen.copy(alpha = 0.1f), Color.Transparent)
                )
            )
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // All filter
        FilterChip(
            selected = selectedFilter == null,
            onClick = { onFilterSelected(null) },
            label = { Text("All") },
            leadingIcon = if (selectedFilter == null) {
                { Icon(Icons.Default.Done, null, modifier = Modifier.size(16.dp)) }
            } else null,
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = PrimaryGreen,
                selectedLabelColor = Color.White
            )
        )
        
        // Group type filters
        NotificationGroupType.entries.forEach { groupType ->
            val hasUnread = groupsWithUnread.contains(groupType)
            
            FilterChip(
                selected = selectedFilter == groupType,
                onClick = { onFilterSelected(groupType) },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(groupType.displayName)
                        if (hasUnread) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AccentGreen)
                            )
                        }
                    }
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = PrimaryGreen,
                    selectedLabelColor = Color.White
                )
            )
        }
    }
}

private fun handleNotificationClick(
    notification: EnhancedNotification,
    onNavigateToGlobalChat: () -> Unit,
    onNavigateToProjectChat: (String, String) -> Unit,
    onNavigateToWorkerDetail: (String) -> Unit,
    onNavigateToProjectDetail: (String) -> Unit
) {
    when (notification.type) {
        NotificationCategory.CHAT_GLOBAL -> onNavigateToGlobalChat()
        NotificationCategory.CHAT_PROJECT,
        NotificationCategory.CHAT_DIRECT -> {
            val projectId = notification.data["projectId"] ?: ""
            val projectName = notification.data["projectName"] ?: "Project"
            if (projectId.isNotEmpty()) {
                onNavigateToProjectChat(projectId, projectName)
            }
        }
        NotificationCategory.ATTENDANCE_CHECK_IN,
        NotificationCategory.ATTENDANCE_CHECK_OUT,
        NotificationCategory.ATTENDANCE_ABSENT,
        NotificationCategory.WORKER_COUNT,
        NotificationCategory.WORKER_REQUEST,
        NotificationCategory.WORKER_ASSIGNMENT -> {
            val workerId = notification.data["workerId"] ?: ""
            if (workerId.isNotEmpty()) {
                onNavigateToWorkerDetail(workerId)
            }
        }
        NotificationCategory.PROJECT_UPDATE,
        NotificationCategory.PROJECT_DEADLINE,
        NotificationCategory.PROJECT_MILESTONE -> {
            val projectId = notification.data["projectId"] ?: ""
            if (projectId.isNotEmpty()) {
                onNavigateToProjectDetail(projectId)
            }
        }
        else -> { /* No navigation */ }
    }
}

private fun handleNotificationAction(
    notification: EnhancedNotification,
    action: NotificationActionType,
    viewModel: EnhancedNotificationViewModel,
    onShowSnoozeSheet: () -> Unit,
    onNavigateToGlobalChat: () -> Unit,
    onNavigateToProjectChat: (String, String) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    when (action) {
        is NotificationActionType.MarkDone,
        is NotificationActionType.MarkRead -> {
            viewModel.markAsRead(notification.id)
            onShowSnackbar("Marked as read")
        }
        is NotificationActionType.Dismiss -> {
            viewModel.deleteNotification(notification.id)
            onShowSnackbar("Notification dismissed")
        }
        is NotificationActionType.Snooze -> {
            onShowSnoozeSheet()
        }
        is NotificationActionType.Reply,
        is NotificationActionType.Navigate -> {
            when (notification.type) {
                NotificationCategory.CHAT_GLOBAL -> onNavigateToGlobalChat()
                NotificationCategory.CHAT_PROJECT -> {
                    val projectId = notification.data["projectId"] ?: ""
                    val projectName = notification.data["projectName"] ?: "Project"
                    if (projectId.isNotEmpty()) {
                        onNavigateToProjectChat(projectId, projectName)
                    }
                }
                else -> {}
            }
        }
        is NotificationActionType.ApproveOtp -> {
            // Handle OTP approval
            viewModel.markAsRead(notification.id)
            onShowSnackbar("OTP Approved")
        }
        is NotificationActionType.RejectOtp -> {
            viewModel.deleteNotification(notification.id)
            onShowSnackbar("OTP Rejected")
        }
        else -> {}
    }
}
