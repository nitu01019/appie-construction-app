package com.relo.appie.presentation.ui.chat

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Announcement
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.Worker
import com.relo.appie.presentation.theme.DeepNavy
import com.relo.appie.presentation.theme.DeepPurple
import com.relo.appie.presentation.components.WorkerListSkeleton
import com.relo.appie.presentation.components.rememberSmoothFlingBehavior
import java.text.SimpleDateFormat
import java.util.*
import com.relo.appie.util.rememberHapticFeedback
import com.relo.appie.util.HapticType

// 🚀 Premium easing for smooth animations
private val SmoothEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

// ═══════════════════════════════════════════════════════════════════════════════════════════
// 🚀 CHAT LIST SCREEN - Optimized for Million-User Scalability + Haptic Feedback
// ═══════════════════════════════════════════════════════════════════════════════════════════
// Performance Optimizations:
// 1. LazyColumn with stable keys for efficient diffing
// 2. derivedStateOf for computed values
// 3. remember for expensive computations
// 4. Lifecycle-aware state collection (pauses when not visible)
// 5. Efficient recomposition with immutable data
// ═══════════════════════════════════════════════════════════════════════════════════════════

// WhatsApp Colors - Cached for performance
private val WhatsAppGreen = Color(0xFF25D366)
private val WhatsAppDarkGreen = Color(0xFF075E54)
private val WhatsAppChatBg = Color(0xFFF7F8FA)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    onNavigateBack: () -> Unit,
    onNavigateToChat: (String, String) -> Unit, // chatId, companionName
    viewModel: ChatListViewModel = hiltViewModel()
) {
    // 🚀 OPTIMIZATION: Lifecycle-aware state collection - pauses when screen not visible
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    
    // 🚀 OPTIMIZATION: Remember list state for smooth scrolling and position retention
    val listState = rememberLazyListState()
    
    // 📳 HAPTIC: Initialize haptic feedback for premium feel
    val haptic = rememberHapticFeedback()
    
    // 🚀 OPTIMIZATION: Remember navigation callbacks with haptic feedback
    val rememberedOnNavigateBack = remember { 
        { 
            haptic.light()  // 📳 Light haptic on back
            onNavigateBack() 
        } 
    }
    val rememberedOnNavigateToChat = remember { onNavigateToChat }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Messages",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = rememberedOnNavigateBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WhatsAppDarkGreen)
            )
        },
        containerColor = WhatsAppChatBg
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            when (val uiState = state) {
                is ChatListUiState.Loading -> {
                    // Show skeleton loading instead of spinner
                    WorkerListSkeleton(itemCount = 5)
                }
                is ChatListUiState.Error -> {
                    Text(
                        text = uiState.message,
                        color = Color.Red,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                is ChatListUiState.Success -> {
                    // 🚀 OPTIMIZATION: Derive empty state to avoid unnecessary recomposition
                    val isEmpty by remember(uiState.projectChats) {
                        derivedStateOf { uiState.projectChats.isEmpty() }
                    }
                    
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { clip = true }, // 🚀 GPU acceleration
                        // 🚀 OPTIMIZATION: Content padding for better edge-to-edge experience
                        contentPadding = PaddingValues(vertical = 4.dp),
                        flingBehavior = rememberSmoothFlingBehavior() // 🚀 Butter-smooth scrolling
                    ) {
                        // 🚀 Project Chats with STAGGERED ANIMATIONS
                        itemsIndexed(
                            items = uiState.projectChats,
                            key = { _, chat -> chat.projectId } // 🚀 Stable keys for efficient diffing
                        ) { index, projectChat ->
                            // 🚀 Staggered entry animation
                            var isVisible by remember { mutableStateOf(false) }
                            LaunchedEffect(Unit) {
                                kotlinx.coroutines.delay(index * 50L) // 50ms stagger
                                isVisible = true
                            }
                            
                            // 🚀 OPTIMIZATION: Remember click handler per item with haptic
                            val onItemClick = remember(projectChat.projectId, projectChat.projectName) {
                                { 
                                    haptic.medium()  // 📳 Medium haptic on chat item tap
                                    rememberedOnNavigateToChat(projectChat.projectId, projectChat.projectName) 
                                }
                            }
                            
                            AnimatedVisibility(
                                visible = isVisible,
                                enter = fadeIn(
                                    animationSpec = tween(300, easing = FastOutSlowInEasing)
                                ) + slideInHorizontally(
                                    initialOffsetX = { 100 }, // Slide from right
                                    animationSpec = tween(350, easing = SmoothEasing)
                                )
                            ) {
                                Column {
                                    ManagerChatListItem(
                                        title = projectChat.projectName,
                                        subtitle = projectChat.lastMessage ?: "No messages yet",
                                        icon = Icons.Default.Construction,
                                        iconBackgroundColor = DeepPurple,
                                        unreadCount = projectChat.unreadCount,
                                        lastMessageTime = projectChat.lastMessageTime,
                                        onClick = onItemClick
                                    )
                                    Divider(
                                        color = Color.LightGray.copy(alpha = 0.3f),
                                        thickness = 0.5.dp
                                    )
                                }
                            }
                        }
                        
                        // Empty state if no project chats
                        if (isEmpty) {
                            item(key = "empty_state") {
                                ChatEmptyState()
                            }
                        }
                    }
                }
                is ChatListUiState.Empty -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No companions found",
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepNavy.copy(alpha = 0.6f)
                        )
                        Text(
                            text = "Add companions in the Dashboard to chat",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
    }
}

/**
 * 🚀 Extracted empty state for better recomposition performance
 */
@Composable
private fun ChatEmptyState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "No project chats yet",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Assign companions to projects to start chatting",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray.copy(alpha = 0.7f)
            )
        }
    }
}

/**
 * 🚀 WhatsApp-style chat list item for Manager side
 * Shows project/global chat with unread badge
 * Includes haptic feedback on tap for premium feel
 */
@Composable
fun ManagerChatListItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBackgroundColor: Color,
    unreadCount: Int,
    lastMessageTime: Long?,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),  // Haptic is triggered in the remembered onClick
        color = Color.White
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(iconBackgroundColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Text content
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (unreadCount > 0) FontWeight.Bold else FontWeight.Normal,
                        color = DeepNavy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    
                    if (lastMessageTime != null) {
                        Text(
                            text = formatChatTime(lastMessageTime),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unreadCount > 0) WhatsAppGreen else Color.Gray,
                            fontSize = 12.sp
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    
                    // WhatsApp-style green badge
                    if (unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(WhatsAppGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompanionChatItem(
    worker: Worker,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(DeepPurple.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                worker.name.take(2).uppercase(),
                fontWeight = FontWeight.Bold,
                color = DeepPurple
            )
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = worker.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = DeepNavy
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap to chat",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray
            )
        }
    }
}

private fun formatChatTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    
    return when {
        diff < 24 * 60 * 60 * 1000 -> { // Today
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
        }
        diff < 7 * 24 * 60 * 60 * 1000 -> { // This week
            SimpleDateFormat("EEE", Locale.getDefault()).format(Date(timestamp))
        }
        else -> { // Older
            SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(timestamp))
        }
    }
}
