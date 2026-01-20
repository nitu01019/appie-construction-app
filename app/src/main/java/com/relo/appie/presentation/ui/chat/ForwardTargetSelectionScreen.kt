package com.relo.appie.presentation.ui.chat

import android.widget.Toast
import androidx.compose.animation.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.service.MessageForwardingService
import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.SenderRole
import com.relo.appie.domain.model.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * FORWARD TARGET SELECTION SCREEN - WhatsApp-Style Chat Selection for Forwarding
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * UI FLOW:
 * ┌─────────────────────────────────────────┐
 * │  ← Forward to...                   ✓    │  <- Top bar with confirm button
 * ├─────────────────────────────────────────┤
 * │  🔍 Search chats                        │  <- Search bar
 * ├─────────────────────────────────────────┤
 * │  ○ 🌐 Global Chat                       │  <- Selectable items
 * │  ● 🏗️ Project Alpha                     │  <- Selected (filled circle)
 * │  ○ 🏗️ Project Beta                      │
 * │  ● 🏗️ Project Gamma                     │
 * ├─────────────────────────────────────────┤
 * │  [ Forward to 2 chats ]                 │  <- Floating action button
 * └─────────────────────────────────────────┘
 * 
 * FEATURES:
 * - Multi-select for forwarding to multiple chats
 * - Search filter
 * - Shows message preview count
 * - Smooth animations
 * 
 * SCALABILITY:
 * - Lazy loading for large chat lists
 * - Efficient selection state management
 * - Parallel forwarding to multiple targets
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

// WhatsApp colors
private val WhatsAppGreen = Color(0xFF075E54)
private val WhatsAppLightGreen = Color(0xFF25D366)
private val SelectedColor = Color(0xFFE8F5E9)

/**
 * Forward Target Selection Screen
 * 
 * @param messagesToForward List of messages to forward
 * @param availableChats List of available chat targets
 * @param currentChatId ID of current chat (to exclude from targets)
 * @param managerId Manager ID (for global chat forwarding)
 * @param senderId Current user ID
 * @param senderName Current user name
 * @param senderRole Current user role
 * @param onForwardComplete Callback when forwarding is done
 * @param onNavigateBack Callback to go back
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardTargetSelectionScreen(
    messagesToForward: List<Message>,
    availableChats: List<ChatFolder>,
    currentChatId: String,
    managerId: String,
    senderId: String,
    senderName: String,
    senderRole: SenderRole = SenderRole.COMPANION,
    onForwardComplete: (successCount: Int, failCount: Int) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: ForwardTargetViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val forwardState by viewModel.forwardState.collectAsStateWithLifecycle()
    
    // Selected chat IDs
    var selectedChatIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var searchQuery by remember { mutableStateOf("") }
    
    // Filter chats based on search and exclude current chat
    val filteredChats = remember(availableChats, searchQuery, currentChatId) {
        availableChats
            .filter { it.id != currentChatId }
            .filter { 
                searchQuery.isEmpty() || 
                it.name.contains(searchQuery, ignoreCase = true) 
            }
    }
    
    // Handle forward state changes
    LaunchedEffect(forwardState) {
        when (val state = forwardState) {
            is UiState.Success -> {
                val result = state.data
                onForwardComplete(result.successCount, result.failedCount)
                if (result.failedCount > 0) {
                    Toast.makeText(
                        context,
                        "Forwarded to ${result.successCount} chats, ${result.failedCount} failed",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        "Forwarded to ${result.successCount} chat${if (result.successCount > 1) "s" else ""}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                onNavigateBack()
            }
            is UiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.resetState()
            }
            else -> {}
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Forward to...",
                            fontWeight = FontWeight.SemiBold
                        )
                        if (selectedChatIds.isNotEmpty()) {
                            Text(
                                "${selectedChatIds.size} selected",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                    }
                },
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
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = selectedChatIds.isNotEmpty(),
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                ExtendedFloatingActionButton(
                    onClick = {
                        val targets = selectedChatIds.mapNotNull { chatId ->
                            availableChats.find { it.id == chatId }?.let { chat ->
                                MessageForwardingService.ForwardTarget(
                                    chatType = chat.type,
                                    chatId = chat.id,
                                    chatName = chat.name,
                                    managerId = if (chat.type == ChatFolderType.GLOBAL) managerId else null
                                )
                            }
                        }
                        
                        viewModel.forwardMessages(
                            messages = messagesToForward,
                            targets = targets,
                            senderId = senderId,
                            senderName = senderName,
                            senderRole = senderRole
                        )
                    },
                    containerColor = WhatsAppLightGreen,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.Send, "Forward") },
                    text = { 
                        Text(
                            "Forward to ${selectedChatIds.size} chat${if (selectedChatIds.size > 1) "s" else ""}"
                        ) 
                    }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search chats...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, "Clear")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(24.dp)
            )
            
            // Message count info
            Surface(
                color = Color(0xFFFFF8E1),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = Color(0xFFFF8F00),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Forwarding ${messagesToForward.size} message${if (messagesToForward.size > 1) "s" else ""}",
                        fontSize = 13.sp,
                        color = Color(0xFF5D4037)
                    )
                }
            }
            
            // Loading indicator
            if (forwardState is UiState.Loading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = WhatsAppLightGreen
                )
            }
            
            // Chat list
            LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = filteredChats,
                    key = { it.id }
                ) { chat ->
                    val isSelected = chat.id in selectedChatIds
                    
                    ForwardTargetItem(
                        chat = chat,
                        isSelected = isSelected,
                        onClick = {
                            selectedChatIds = if (isSelected) {
                                selectedChatIds - chat.id
                            } else {
                                selectedChatIds + chat.id
                            }
                        }
                    )
                }
                
                // Empty state
                if (filteredChats.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (searchQuery.isEmpty()) {
                                    "No chats available"
                                } else {
                                    "No chats match \"$searchQuery\""
                                },
                                color = Color.Gray
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Single chat item in the forward target list
 */
@Composable
private fun ForwardTargetItem(
    chat: ChatFolder,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (isSelected) SelectedColor else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Selection checkbox
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) WhatsAppLightGreen else Color.Transparent
                    )
                    .then(
                        if (!isSelected) {
                            Modifier.background(
                                color = Color.Transparent,
                                shape = CircleShape
                            )
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.LightGray.copy(alpha = 0.3f))
                    )
                }
            }
            
            // Chat icon
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (chat.type == ChatFolderType.GLOBAL) {
                            WhatsAppLightGreen
                        } else {
                            Color(0xFF2196F3)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (chat.type == ChatFolderType.GLOBAL) {
                        Icons.Default.Public
                    } else {
                        Icons.Default.Construction
                    },
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            // Chat info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chat.name,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (chat.type == ChatFolderType.GLOBAL) {
                        "Broadcast to all companions"
                    } else {
                        "Project chat"
                    },
                    fontSize = 13.sp,
                    color = Color.Gray,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * ViewModel for Forward Target Selection
 */
@HiltViewModel
class ForwardTargetViewModel @Inject constructor(
    private val forwardingService: MessageForwardingService
) : ViewModel() {
    
    private val _forwardState = MutableStateFlow<UiState<MessageForwardingService.ForwardResult>>(UiState.Empty)
    val forwardState = _forwardState.asStateFlow()
    
    fun forwardMessages(
        messages: List<Message>,
        targets: List<MessageForwardingService.ForwardTarget>,
        senderId: String,
        senderName: String,
        senderRole: SenderRole
    ) {
        viewModelScope.launch {
            _forwardState.value = UiState.Loading
            
            val result = forwardingService.forwardMessages(
                messages = messages,
                targets = targets,
                senderId = senderId,
                senderName = senderName,
                senderRole = senderRole
            )
            
            _forwardState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.message ?: "Forward failed") }
            )
        }
    }
    
    fun resetState() {
        _forwardState.value = UiState.Empty
    }
}
