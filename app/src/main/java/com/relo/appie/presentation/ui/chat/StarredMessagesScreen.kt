package com.relo.appie.presentation.ui.chat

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.service.StarredMessagesService
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.MessageType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * STARRED MESSAGES SCREEN - View All Starred/Favorite Messages
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * UI:
 * ┌─────────────────────────────────────────┐
 * │  ← Starred Messages                     │
 * ├─────────────────────────────────────────┤
 * │  ┌─────────────────────────────────┐    │
 * │  │ ⭐ John Doe                     │    │
 * │  │ Hello, this is a message...    │    │
 * │  │ Global Chat • 2 days ago       │    │
 * │  └─────────────────────────────────┘    │
 * │                                         │
 * │  ┌─────────────────────────────────┐    │
 * │  │ ⭐ Jane Smith                   │    │
 * │  │ 📷 Photo                        │    │
 * │  │ Project Alpha • Yesterday      │    │
 * │  └─────────────────────────────────┘    │
 * └─────────────────────────────────────────┘
 * 
 * FEATURES:
 * - Shows all starred messages across chats
 * - Tap to navigate to original message
 * - Swipe to unstar
 * - Grouped by date (optional)
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

private val WhatsAppGreen = Color(0xFF075E54)
private val StarYellow = Color(0xFFFFB300)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredMessagesScreen(
    userId: String,
    onNavigateBack: () -> Unit,
    onNavigateToMessage: (ChatFolderType, String, String) -> Unit,
    viewModel: StarredMessagesViewModel = hiltViewModel()
) {
    val starredMessages by viewModel.starredMessages.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    
    // Load starred messages on launch
    LaunchedEffect(userId) {
        viewModel.loadStarredMessages(userId)
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Starred Messages") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = WhatsAppGreen,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = WhatsAppGreen
                    )
                }
                starredMessages.isEmpty() -> {
                    // Empty state
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.StarOutline,
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No starred messages",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap and hold on any message, then tap ⭐ to star it",
                            fontSize = 14.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(
                            items = starredMessages,
                            key = { it.messageId }
                        ) { message ->
                            StarredMessageItem(
                                message = message,
                                onClick = {
                                    onNavigateToMessage(
                                        message.chatType,
                                        message.chatId,
                                        message.messageId
                                    )
                                },
                                onUnstar = {
                                    viewModel.unstarMessage(userId, message.messageId)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StarredMessageItem(
    message: StarredMessagesService.StarredMessage,
    onClick: () -> Unit,
    onUnstar: () -> Unit
) {
    // Calculate relative time
    val relativeTime = remember(message.timestamp) {
        getRelativeTime(message.timestamp)
    }
    
    Surface(
        color = Color.White,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Star icon - tap to unstar
            IconButton(
                onClick = onUnstar,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = "Unstar",
                    tint = StarYellow,
                    modifier = Modifier.size(20.dp)
                )
            }
            
            // Message content
            Column(modifier = Modifier.weight(1f)) {
                // Sender name
                Text(
                    text = message.senderName.ifEmpty { "Unknown" },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Message preview
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Type indicator
                    when (message.type) {
                        MessageType.IMAGE -> {
                            Icon(
                                Icons.Default.Photo,
                                contentDescription = null,
                                tint = Color.Gray,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        MessageType.VIDEO -> {
                            Icon(
                                Icons.Default.Videocam,
                                contentDescription = null,
                                tint = Color.Gray,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        MessageType.AUDIO -> {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = null,
                                tint = Color.Gray,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        MessageType.DOCUMENT -> {
                            Icon(
                                Icons.Default.Description,
                                contentDescription = null,
                                tint = Color.Gray,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        else -> {}
                    }
                    
                    Text(
                        text = message.text ?: getTypePreview(message.type),
                        color = Color.DarkGray,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Chat name and time
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Chat type icon
                    Icon(
                        imageVector = if (message.chatType == ChatFolderType.GLOBAL) {
                            Icons.Default.Public
                        } else {
                            Icons.Default.Construction
                        },
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(12.dp)
                    )
                    
                    Text(
                        text = message.chatName,
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                    
                    Text(
                        text = "•",
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                    
                    Text(
                        text = relativeTime,
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                }
            }
            
            // Navigate arrow
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = "Go to message",
                tint = Color.Gray,
                modifier = Modifier.size(20.dp)
            )
        }
    }
    
    Divider(color = Color.LightGray.copy(alpha = 0.5f))
}

private fun getTypePreview(type: MessageType): String {
    return when (type) {
        MessageType.IMAGE -> "Photo"
        MessageType.VIDEO -> "Video"
        MessageType.AUDIO -> "Voice message"
        MessageType.DOCUMENT -> "Document"
        else -> "Message"
    }
}

private fun getRelativeTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    
    val seconds = diff / 1000
    val minutes = seconds / 60
    val hours = minutes / 60
    val days = hours / 24
    
    return when {
        days > 7 -> SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date(timestamp))
        days > 1 -> "$days days ago"
        days == 1L -> "Yesterday"
        hours > 1 -> "$hours hours ago"
        hours == 1L -> "1 hour ago"
        minutes > 1 -> "$minutes minutes ago"
        else -> "Just now"
    }
}

/**
 * ViewModel for Starred Messages Screen
 */
@HiltViewModel
class StarredMessagesViewModel @Inject constructor(
    private val starredMessagesService: StarredMessagesService
) : ViewModel() {
    
    private val _starredMessages = MutableStateFlow<List<StarredMessagesService.StarredMessage>>(emptyList())
    val starredMessages = _starredMessages.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()
    
    fun loadStarredMessages(userId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _starredMessages.value = starredMessagesService.getStarredMessages(userId)
            _isLoading.value = false
        }
    }
    
    fun unstarMessage(userId: String, messageId: String) {
        viewModelScope.launch {
            val result = starredMessagesService.unstarMessage(userId, messageId)
            if (result.isSuccess) {
                // Remove from local list
                _starredMessages.value = _starredMessages.value.filter { it.messageId != messageId }
            }
        }
    }
}
