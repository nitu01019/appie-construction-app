package com.relo.appie.presentation.ui.companion

import android.Manifest
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.components.selection.DeleteConfirmationDialog
import com.relo.appie.presentation.components.selection.rememberMessageSelectionManager
import com.relo.appie.presentation.components.selection.SelectableMessageWrapper
import com.relo.appie.presentation.components.selection.SelectionActionBar
import com.relo.appie.presentation.components.selection.SelectionActionCallbacks
import com.relo.appie.presentation.theme.DeepNavy
import com.relo.appie.presentation.theme.DeepPurple
import com.relo.appie.presentation.ui.chat.GlobalChatViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import com.relo.appie.presentation.components.ChatMessagesSkeleton
import com.relo.appie.presentation.components.MessageStatusIcon
import com.relo.appie.presentation.components.rememberThemeColors
import com.relo.appie.data.local.preferences.ChatThemePreferences
import com.relo.appie.data.local.preferences.ChatMutePreferences
import kotlinx.coroutines.launch
import com.relo.appie.data.local.preferences.ChatThemes
import com.relo.appie.presentation.components.TypingIndicator

// WhatsApp Colors
private val WhatsAppGreen = Color(0xFF075E54)
private val WhatsAppLightGreen = Color(0xFF25D366)
private val WhatsAppChatBg = Color(0xFFECE5DD)
private val WhatsAppSentBubble = Color(0xFFDCF8C6)

/**
 * Companion Global Chat Screen
 * 
 * Companions can:
 * - See all messages from manager (broadcasts)
 * - Reply to manager
 * - View who else is online
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun CompanionGlobalChatScreen(
    onNavigateBack: () -> Unit,
    onNavigateToChatTheme: () -> Unit = {},  // Navigate to theme screen (global theme)
    onForwardMessages: (List<Message>) -> Unit = {}, // Callback for forwarding
    viewModel: GlobalChatViewModel = hiltViewModel()
) {
    // OPTIMIZATION: Lifecycle-aware state collection
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val deletionState by viewModel.deletionState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // THEME: Load global chat theme
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    val chatThemePreferences = remember { ChatThemePreferences(context) }
    val currentTheme by chatThemePreferences.globalTheme.collectAsState(initial = ChatThemes.DEFAULT)
    val themeColors = rememberThemeColors(currentTheme)
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MUTE: Load mute preferences for global chat
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    val chatMutePreferences = remember { ChatMutePreferences(context) }
    val isGlobalChatMuted by chatMutePreferences.isGlobalChatMuted().collectAsState(initial = false)
    val coroutineScope = rememberCoroutineScope()
    
    // State for mute duration dialog
    var showMuteDialog by remember { mutableStateOf(false) }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SELECTION MODE - WhatsApp-style message selection
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    val selectionManager = rememberMessageSelectionManager()
    var showDeleteDialog by remember { mutableStateOf(false) }
    
    // State for attachment menu
    var showAttachmentMenu by remember { mutableStateOf(false) }
    
    // State for 3-dots dropdown menu
    var showOptionsMenu by remember { mutableStateOf(false) }
    
    // Camera permission
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)
    val audioPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO)
    
    // Camera capture URI
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    
    // Camera launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && cameraUri != null) {
            Toast.makeText(context, "Photo captured!", Toast.LENGTH_SHORT).show()
        }
    }
    
    // Gallery launcher
    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            Toast.makeText(context, "Image selected!", Toast.LENGTH_SHORT).show()
        }
    }
    
    // Document launcher
    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            Toast.makeText(context, "Document selected!", Toast.LENGTH_SHORT).show()
        }
    }

    // Auto-scroll to bottom when new messages arrive
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(0) // Scroll to first item (which is newest in reversed list)
        }
    }
    
    // Show error toast
    LaunchedEffect(uiState.error) {
        uiState.error?.let { error ->
            Toast.makeText(context, "Failed to send: $error", Toast.LENGTH_LONG).show()
            viewModel.clearError()
        }
    }
    
    // Handle deletion state
    LaunchedEffect(deletionState) {
        when (deletionState) {
            is UiState.Success -> {
                Toast.makeText(context, "Messages deleted", Toast.LENGTH_SHORT).show()
                selectionManager.clearSelection()
                viewModel.resetDeletionState()
            }
            is UiState.Error -> {
                val errorMessage = (deletionState as UiState.Error).message
                Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show()
                viewModel.resetDeletionState()
            }
            else -> { /* Loading or Empty */ }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // DELETE CONFIRMATION DIALOG
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    if (showDeleteDialog) {
        val selectedMessages = selectionManager.selectedMessages
        val canDeleteForEveryone = viewModel.canDeleteForEveryone(selectedMessages)
        
        DeleteConfirmationDialog(
            selectedCount = selectionManager.selectedCount,
            canDeleteForEveryone = canDeleteForEveryone,
            onDismiss = { showDeleteDialog = false },
            onDeleteForMe = {
                showDeleteDialog = false
                viewModel.deleteMessagesForMe(selectionManager.selectedIds.toList())
            },
            onDeleteForEveryone = {
                showDeleteDialog = false
                viewModel.deleteMessagesForEveryone(selectedMessages)
            }
        )
    }

    // WhatsApp-style layout: Column with TopBar, Messages, and InputBar
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.backgroundColor) // THEMED: Use theme background color
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
            .imePadding()
    ) {
        // Top App Bar - Switches between normal and selection mode
        if (selectionManager.isSelectionMode) {
            // ═══════════════════════════════════════════════════════════════════════════════════
            // SELECTION ACTION BAR - Shows when messages are selected
            // ═══════════════════════════════════════════════════════════════════════════════════
            SelectionActionBar(
                selectedCount = selectionManager.selectedCount,
                canReply = selectionManager.selectedCount == 1,
                canDelete = true,
                canCopy = selectionManager.selectedMessages.any { !it.text.isNullOrEmpty() },
                callbacks = SelectionActionCallbacks(
                    onClose = { selectionManager.clearSelection() },
                    onReply = {
                        // TODO: Implement reply to message
                        Toast.makeText(context, "Reply coming soon", Toast.LENGTH_SHORT).show()
                    },
                    onStar = {
                        // TODO: Implement star message
                        Toast.makeText(context, "Star coming soon", Toast.LENGTH_SHORT).show()
                    },
                    onDelete = { showDeleteDialog = true },
                    onForward = {
                        val messagesToForward = selectionManager.selectedMessages
                        selectionManager.clearSelection()
                        onForwardMessages(messagesToForward)
                        Toast.makeText(context, "Select chat to forward ${messagesToForward.size} message(s)", Toast.LENGTH_SHORT).show()
                    },
                    onCopy = {
                        val textToCopy = selectionManager.getSimpleText()
                        clipboardManager.setText(AnnotatedString(textToCopy))
                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                        selectionManager.clearSelection()
                    },
                    onInfo = {
                        // TODO: Show message info
                        Toast.makeText(context, "Info coming soon", Toast.LENGTH_SHORT).show()
                    },
                    onPin = {
                        // TODO: Implement pin message
                        Toast.makeText(context, "Pin coming soon", Toast.LENGTH_SHORT).show()
                    }
                ),
                backgroundColor = themeColors.accentColor, // THEMED
                contentColor = Color.White
            )
        } else {
            // Normal top bar
            Surface(
                color = themeColors.accentColor, // THEMED: Use theme accent color
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    
                    // Manager icon
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(themeColors.accentColorLight), // THEMED
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Manager",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            "Global Chat",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                    
                    IconButton(onClick = { /* Video call */ }) {
                        Icon(Icons.Default.VideoCall, "Video Call", tint = Color.White)
                    }
                    IconButton(onClick = { /* Voice call */ }) {
                        Icon(Icons.Default.Call, "Call", tint = Color.White)
                    }
                    
                    // 3-dots menu with WhatsApp-style options
                    Box {
                        IconButton(onClick = { showOptionsMenu = true }) {
                            Icon(Icons.Default.MoreVert, "More", tint = Color.White)
                        }
                        
                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Group info") },
                                onClick = {
                                    showOptionsMenu = false
                                    // TODO: Navigate to group info
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Search") },
                                onClick = {
                                    showOptionsMenu = false
                                    // TODO: Open search
                                }
                            )
                            DropdownMenuItem(
                                text = { 
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (isGlobalChatMuted) "Unmute notifications" else "Mute notifications")
                                        if (isGlobalChatMuted) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(
                                                Icons.Default.VolumeOff,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = Color.Gray
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    showOptionsMenu = false
                                    if (isGlobalChatMuted) {
                                        coroutineScope.launch {
                                            chatMutePreferences.unmuteGlobalChat()
                                            Toast.makeText(context, "Notifications unmuted", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        showMuteDialog = true
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Disappearing messages") },
                                onClick = {
                                    showOptionsMenu = false
                                    Toast.makeText(context, "Coming soon", Toast.LENGTH_SHORT).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Chat theme") },
                                onClick = {
                                    showOptionsMenu = false
                                    onNavigateToChatTheme()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("More") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                onClick = {
                                    showOptionsMenu = false
                                    // TODO: Show more options
                                }
                            )
                        }
                    }
                }
            }
        }
        
        // Messages List
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (uiState.isLoading && uiState.messages.isEmpty()) {
                // Show skeleton loading for chat messages (cache-first, only shows briefly on first load)
                ChatMessagesSkeleton(messageCount = 8)
            } else if (uiState.messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(80.dp),
                        tint = Color.Gray.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "No messages yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Start the conversation!",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            } else {
                // ═══════════════════════════════════════════════════════════════════════
                // OPTIMIZED: Pre-compute visible messages outside LazyColumn
                // This prevents recomputation on every scroll frame
                // ═══════════════════════════════════════════════════════════════════════
                val visibleMessages = remember(uiState.messages) {
                    uiState.messages.reversed()
                }
                
                // Reversed LazyColumn - newest messages at bottom, anchored to input bar
                LazyColumn(
                    state = listState,
                    reverseLayout = true, // This makes it WhatsApp-style - content anchored to bottom
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = visibleMessages,
                        key = { it.messageId },
                        contentType = { it.type } // Helps with item reuse
                    ) { message ->
                        // ═══════════════════════════════════════════════════════════════════════
                        // SELECTABLE MESSAGE - Long press to select, tap to toggle in selection mode
                        // ═══════════════════════════════════════════════════════════════════════
                        SelectableMessageWrapper(
                            message = message,
                            selectionManager = selectionManager,
                            selectionHighlightColor = themeColors.accentColorLight.copy(alpha = 0.2f) // THEMED
                        ) {
                            CompanionGlobalMessageBubble(
                                message = message,
                                currentUserId = uiState.currentUserId,
                                senderName = message.senderName.ifEmpty { "Companion" },
                                sentBubbleColor = themeColors.sentBubbleColor,
                                receivedBubbleColor = themeColors.receivedBubbleColor,
                                textOnSent = themeColors.textOnSent,
                                textOnReceived = themeColors.textOnReceived,
                                accentColor = themeColors.accentColor
                            )
                        }
                    }
                }
            }
        }
        
        // Attachment menu
        if (showAttachmentMenu) {
            Surface(
                color = Color.White,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AttachmentOption(
                        icon = Icons.Default.CameraAlt,
                        label = "Camera",
                        color = Color(0xFFEC407A)
                    ) {
                        if (cameraPermission.status.isGranted) {
                            val photoFile = File.createTempFile(
                                "IMG_${System.currentTimeMillis()}",
                                ".jpg",
                                context.cacheDir
                            )
                            cameraUri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.provider",
                                photoFile
                            )
                            cameraLauncher.launch(cameraUri!!)
                        } else {
                            cameraPermission.launchPermissionRequest()
                        }
                        showAttachmentMenu = false
                    }
                    
                    AttachmentOption(
                        icon = Icons.Default.PhotoLibrary,
                        label = "Gallery",
                        color = Color(0xFF9C27B0)
                    ) {
                        imageLauncher.launch("image/*")
                        showAttachmentMenu = false
                    }
                    
                    AttachmentOption(
                        icon = Icons.Default.InsertDriveFile,
                        label = "Document",
                        color = Color(0xFF3F51B5)
                    ) {
                        documentLauncher.launch(arrayOf("*/*"))
                        showAttachmentMenu = false
                    }
                    
                    AttachmentOption(
                        icon = Icons.Default.LocationOn,
                        label = "Location",
                        color = Color(0xFF4CAF50)
                    ) {
                        Toast.makeText(context, "Location sharing coming soon", Toast.LENGTH_SHORT).show()
                        showAttachmentMenu = false
                    }
                }
            }
        }
        
        // Typing indicator - shows animated dots + "X is typing..." just above input bar
        // WhatsApp-style: animated bouncing dots with smooth appear/disappear
        androidx.compose.animation.AnimatedVisibility(
            visible = uiState.typingText != null,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically()
        ) {
            TypingIndicator(
                typingText = uiState.typingText ?: "",
                modifier = Modifier.background(WhatsAppChatBg),
                bubbleColor = Color.White,
                dotColor = WhatsAppGreen,
                textColor = WhatsAppGreen
            )
        }
        
        // WhatsApp-style Input Bar
        CompanionGlobalChatInputBar(
            inputText = uiState.inputText,
            onValueChange = { viewModel.onMessageChange(it) },
            onSend = { viewModel.onSendMessage() },
            onAttach = { showAttachmentMenu = !showAttachmentMenu },
            onCamera = {
                if (cameraPermission.status.isGranted) {
                    val photoFile = File.createTempFile(
                        "IMG_${System.currentTimeMillis()}",
                        ".jpg",
                        context.cacheDir
                    )
                    cameraUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.provider",
                        photoFile
                    )
                    cameraLauncher.launch(cameraUri!!)
                } else {
                    cameraPermission.launchPermissionRequest()
                }
            },
            onVoice = {
                if (audioPermission.status.isGranted) {
                    Toast.makeText(context, "Voice recording coming soon", Toast.LENGTH_SHORT).show()
                } else {
                    audioPermission.launchPermissionRequest()
                }
            }
        )
        
        // Navigation bar spacing
        Spacer(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .background(themeColors.backgroundColor) // THEMED
        )
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════
    // MUTE DURATION DIALOG - WhatsApp-style mute options
    // ═══════════════════════════════════════════════════════════════════════════════════
    if (showMuteDialog) {
        AlertDialog(
            onDismissRequest = { showMuteDialog = false },
            icon = {
                Icon(
                    Icons.Default.NotificationsOff,
                    contentDescription = null,
                    tint = WhatsAppGreen
                )
            },
            title = {
                Text(
                    "Mute notifications",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Choose how long to mute notifications for this chat",
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Mute duration options
                    ChatMutePreferences.MuteDuration.values().forEach { duration ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    coroutineScope.launch {
                                        chatMutePreferences.muteGlobalChat(duration)
                                        showMuteDialog = false
                                        Toast.makeText(
                                            context,
                                            "Muted for ${duration.displayName}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                            color = Color(0xFFF5F5F5)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    when (duration) {
                                        ChatMutePreferences.MuteDuration.EIGHT_HOURS -> Icons.Default.Schedule
                                        ChatMutePreferences.MuteDuration.ONE_WEEK -> Icons.Default.DateRange
                                        ChatMutePreferences.MuteDuration.ALWAYS -> Icons.Default.NotificationsOff
                                    },
                                    contentDescription = null,
                                    tint = WhatsAppGreen,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    duration.displayName,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMuteDialog = false }) {
                    Text("Cancel", color = WhatsAppGreen)
                }
            }
        )
    }
}

/**
 * WhatsApp-style input bar for Companion Global Chat
 */
@Composable
private fun CompanionGlobalChatInputBar(
    inputText: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    onVoice: () -> Unit
) {
    Surface(
        color = WhatsAppChatBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { /* Emoji picker */ },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Default.EmojiEmotions,
                            contentDescription = "Emoji",
                            tint = Color.Gray,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp, max = 120.dp)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = inputText,
                            onValueChange = onValueChange,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(
                                color = DeepNavy,
                                fontSize = 16.sp
                            ),
                            cursorBrush = SolidColor(WhatsAppGreen),
                            maxLines = 4,
                            decorationBox = { innerTextField ->
                                Box {
                                    if (inputText.isEmpty()) {
                                        Text(
                                            "Message",
                                            color = Color.Gray,
                                            fontSize = 16.sp
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                    }
                    
                    IconButton(
                        onClick = onAttach,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Default.AttachFile,
                            contentDescription = "Attach",
                            tint = Color.Gray,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    
                    if (inputText.isBlank()) {
                        IconButton(
                            onClick = onCamera,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.CameraAlt,
                                contentDescription = "Camera",
                                tint = Color.Gray,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.width(6.dp))
            
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(WhatsAppGreen)
                    .clickable {
                        if (inputText.isBlank()) {
                            onVoice()
                        } else {
                            onSend()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (inputText.isBlank()) Icons.Default.Mic else Icons.Default.Send,
                    contentDescription = if (inputText.isBlank()) "Voice" else "Send",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun AttachmentOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
    }
}

// Memoized SimpleDateFormat for performance
private val timeFormatter by lazy { 
    SimpleDateFormat("HH:mm", Locale.getDefault()) 
}

@Composable
fun CompanionGlobalMessageBubble(
    message: Message,
    currentUserId: String,
    senderName: String = "",
    sentBubbleColor: Color = WhatsAppSentBubble,
    receivedBubbleColor: Color = Color.White,
    textOnSent: Color = DeepNavy,
    textOnReceived: Color = DeepNavy,
    accentColor: Color = WhatsAppGreen
) {
    // ═══════════════════════════════════════════════════════════════════════
    // OPTIMIZED: Use remember for values that don't change per message
    // This prevents recalculation on every recomposition during scrolling
    // ═══════════════════════════════════════════════════════════════════════
    val isMe = remember(message.senderId, currentUserId) { 
        message.senderId == currentUserId 
    }
    
    val bubbleColor = remember(isMe, sentBubbleColor, receivedBubbleColor) {
        if (isMe) sentBubbleColor else receivedBubbleColor
    }
    val textColor = remember(isMe, textOnSent, textOnReceived) {
        if (isMe) textOnSent else textOnReceived
    }
    
    // Pre-compute formatted time
    val formattedTime = remember(message.timestamp) {
        if (message.timestamp == 0L) "" else timeFormatter.format(Date(message.timestamp))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        contentAlignment = if (isMe) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 8.dp,
                topEnd = 8.dp,
                bottomStart = if (isMe) 8.dp else 0.dp,
                bottomEnd = if (isMe) 0.dp else 8.dp
            ),
            colors = CardDefaults.cardColors(containerColor = bubbleColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                // Show sender name for received messages (actual name from message)
                if (!isMe) {
                    Text(
                        text = senderName.ifEmpty { message.senderName.ifEmpty { "Manager" } },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = DeepPurple,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                
                when (message.type) {
                    MessageType.TEXT -> {
                        Text(
                            text = message.text ?: "",
                            color = textColor,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 20.sp
                        )
                    }
                    MessageType.AUDIO -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Icon(
                                Icons.Default.Mic, 
                                null, 
                                tint = accentColor,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .background(accentColor.copy(alpha = 0.3f), RoundedCornerShape(2.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "${message.durationSec}s",
                                color = Color.Gray,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    MessageType.IMAGE -> {
                        Box(
                            modifier = Modifier
                                .size(200.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.LightGray),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Image, null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                        }
                    }
                    MessageType.VIDEO -> {
                        Box(
                            modifier = Modifier
                                .size(200.dp, 150.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.DarkGray),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlayCircle, null, tint = Color.White, modifier = Modifier.size(48.dp))
                        }
                    }
                    MessageType.DOCUMENT -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Description, null, tint = accentColor, modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Document", color = textColor, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                    if (isMe) {
                        Spacer(modifier = Modifier.width(4.dp))
                        MessageStatusIcon(
                            status = message.status,
                            size = 16.dp
                        )
                    }
                }
            }
        }
    }
}

// Keep for backward compatibility but not used in optimized bubble
private fun formatTime(timestamp: Long): String {
    if (timestamp == 0L) return ""
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
