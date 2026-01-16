package com.relo.appie.presentation.ui.companion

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.presentation.theme.DeepNavy
import com.relo.appie.presentation.theme.DeepPurple
import com.relo.appie.presentation.components.WorkerCardSkeleton
import java.text.SimpleDateFormat
import java.util.*

// WhatsApp Colors
private val WhatsAppGreen = Color(0xFF075E54)
private val WhatsAppChatBg = Color(0xFFF7F8FA)

/**
 * Companion Chat List Screen
 * 
 * Shows WhatsApp-style list:
 * 1. Global Chat (always first)
 * 2. Project A Chat
 * 3. Project B Chat
 * ... (auto-added when assigned to projects)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanionChatListScreen(
    onNavigateBack: () -> Unit,
    onNavigateToGlobalChat: () -> Unit,
    onNavigateToProjectChat: (String, String) -> Unit,
    viewModel: CompanionChatListViewModel = hiltViewModel()
) {
    // OPTIMIZATION: Lifecycle-aware state collection
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    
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
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = WhatsAppGreen
                )
            )
        },
        containerColor = WhatsAppChatBg
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (uiState.isLoading) {
                // Show skeleton loading instead of spinner
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(5) { WorkerCardSkeleton() }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Always show Global Chat first
                    item {
                        ChatListItem(
                            title = "Global Chat",
                            subtitle = "Manager announcements",
                            icon = Icons.Default.Announcement,
                            iconBackgroundColor = WhatsAppGreen,
                            unreadCount = uiState.globalChatUnreadCount,
                            lastMessageTime = uiState.globalChatLastMessageTime,
                            onClick = {
                                // Auto-clear badge when opening chat
                                viewModel.markChatAsRead("", isGlobalChat = true)
                                onNavigateToGlobalChat()
                            }
                        )
                        Divider(color = Color.LightGray.copy(alpha = 0.3f), thickness = 0.5.dp)
                    }
                    
                    // Show project chats
                    items(uiState.projectChats, key = { it.projectId }) { projectChat ->
                        ChatListItem(
                            title = projectChat.projectName,
                            subtitle = projectChat.lastMessage ?: "No messages yet",
                            icon = Icons.Default.Construction,
                            iconBackgroundColor = DeepPurple,
                            unreadCount = projectChat.unreadCount,
                            lastMessageTime = projectChat.lastMessageTime,
                            onClick = {
                                // Auto-clear badge when opening chat
                                viewModel.markChatAsRead(projectChat.projectId, isGlobalChat = false)
                                onNavigateToProjectChat(
                                    projectChat.projectId,
                                    projectChat.projectName
                                )
                            }
                        )
                        Divider(color = Color.LightGray.copy(alpha = 0.3f), thickness = 0.5.dp)
                    }
                    
                    // Empty state if no project chats
                    if (uiState.projectChats.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No project chats yet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatListItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBackgroundColor: Color,
    unreadCount: Int,
    lastMessageTime: Long?,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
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
                            text = formatTime(lastMessageTime),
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

private fun formatTime(timestamp: Long): String {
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

data class CompanionChatListUiState(
    val isLoading: Boolean = false,
    val globalChatUnreadCount: Int = 0,
    val globalChatLastMessage: String? = null,
    val globalChatLastMessageTime: Long? = null,
    val projectChats: List<ProjectChatItem> = emptyList()
)

data class ProjectChatItem(
    val projectId: String,
    val projectName: String,
    val lastMessage: String?,
    val lastMessageTime: Long?,
    val unreadCount: Int
)
