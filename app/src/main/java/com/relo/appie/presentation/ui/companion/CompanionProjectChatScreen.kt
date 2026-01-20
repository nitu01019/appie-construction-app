package com.relo.appie.presentation.ui.companion

import android.Manifest
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import com.relo.appie.presentation.components.selection.DeleteConfirmationDialog
import com.relo.appie.presentation.components.selection.rememberMessageSelectionManager
import com.relo.appie.presentation.components.selection.SelectableMessageWrapper
import com.relo.appie.presentation.components.selection.SelectionActionBar
import com.relo.appie.presentation.components.selection.SelectionActionCallbacks
import com.relo.appie.presentation.theme.DeepNavy
import com.relo.appie.presentation.ui.project.ProjectChatViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import com.relo.appie.presentation.components.ChatMessagesSkeleton
import com.relo.appie.presentation.components.MessageStatusIcon
import com.relo.appie.presentation.components.TypingDotsOnly
import com.relo.appie.presentation.components.rememberThemeColors
import com.relo.appie.data.local.preferences.ChatThemePreferences
import com.relo.appie.data.local.preferences.ChatThemes
import com.relo.appie.data.local.preferences.ChatMutePreferences
import kotlinx.coroutines.launch
import com.relo.appie.util.rememberHapticFeedback
import com.relo.appie.util.HapticType

// ═══════════════════════════════════════════════════════════════════════════════════════════
// 🚀 COMPANION PROJECT CHAT SCREEN - Optimized for Butter-Smooth Performance + Haptic
// ═══════════════════════════════════════════════════════════════════════════════════════════
// Performance Optimizations:
// 1. LazyColumn with stable keys and contentType for efficient diffing
// 2. Pre-computed visible messages with remember
// 3. Lifecycle-aware state collection (pauses when not visible)
// 4. Optimized scroll physics with verticalArrangement.spacedBy
// 5. Extracted empty state composables for better recomposition
// ═══════════════════════════════════════════════════════════════════════════════════════════

// WhatsApp Colors (fallback defaults) - Cached for performance
private val WhatsAppGreen = Color(0xFF075E54)
private val WhatsAppLightGreen = Color(0xFF25D366)
private val WhatsAppChatBg = Color(0xFFECE5DD)
private val WhatsAppSentBubble = Color(0xFFDCF8C6)

/**
 * 🚀 Companion Project Chat Screen - OPTIMIZED
 * 
 * Companions can:
 * - View project-specific messages from manager
 * - Reply about the project
 * - See project context in header
 * 
 * Performance: Butter-smooth scrolling with stable keys, contentType, and optimized layouts
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun CompanionProjectChatScreen(
    projectId: String,
    projectName: String,
    onNavigateBack: () -> Unit,
    onNavigateToChatTheme: (String) -> Unit = {},  // Navigate to theme screen with chatId
    onForwardMessages: (List<Message>) -> Unit = {}, // Callback for forwarding
    viewModel: ProjectChatViewModel = hiltViewModel()
) {
    // 🚀 OPTIMIZATION: Lifecycle-aware state collection
    val messagesState by viewModel.projectMessagesState.collectAsStateWithLifecycle()
    val inputText by viewModel.inputText.collectAsStateWithLifecycle()
    val typingText by viewModel.typingText.collectAsStateWithLifecycle()
    val deletionState by viewModel.deletionState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    
    // 📳 HAPTIC: Initialize haptic feedback for premium feel
    val haptic = rememberHapticFeedback()
    
    // Get companion ID from ViewModel (handles both Firebase Auth and CompanionSession)
    val companionId = viewModel.getCurrentUserId()
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // THEME: Load chat theme for this project (per-chat or global)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    val chatThemePreferences = remember { ChatThemePreferences(context) }
    val currentTheme by chatThemePreferences.getThemeForChat(projectId).collectAsStateWithLifecycle(initialValue = ChatThemes.DEFAULT)
    val themeColors = rememberThemeColors(currentTheme)
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MUTE: Load mute preferences for this project chat
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    val chatMutePreferences = remember { ChatMutePreferences(context) }
    val isChatMuted by chatMutePreferences.isProjectChatMuted(projectId).collectAsStateWithLifecycle(initialValue = false)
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

    // Initialize chat for this project
    LaunchedEffect(projectId, companionId) {
        if (companionId.isNotEmpty()) {
            viewModel.initializeProjectChat(projectId)
        }
    }
    
    // Observe send message state for error toasts
    val sendMessageState by viewModel.sendMessageState.collectAsStateWithLifecycle()
    
    LaunchedEffect(sendMessageState) {
        when (sendMessageState) {
            is com.relo.appie.domain.model.UiState.Error -> {
                val errorMessage = (sendMessageState as com.relo.appie.domain.model.UiState.Error).message
                Toast.makeText(context, "Failed to send: $errorMessage", Toast.LENGTH_LONG).show()
                viewModel.resetSendMessageState()
            }
            is com.relo.appie.domain.model.UiState.Success -> {
                // Message sent successfully - could show a subtle confirmation if needed
                viewModel.resetSendMessageState()
            }
            else -> { /* Loading or Empty - do nothing */ }
        }
    }
    
    // Handle deletion state
    LaunchedEffect(deletionState) {
        when (deletionState) {
            is com.relo.appie.domain.model.UiState.Success -> {
                Toast.makeText(context, "Messages deleted", Toast.LENGTH_SHORT).show()
                selectionManager.clearSelection()
                viewModel.resetDeletionState()
            }
            is com.relo.appie.domain.model.UiState.Error -> {
                val errorMessage = (deletionState as com.relo.appie.domain.model.UiState.Error).message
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
    // imePadding ensures keyboard pushes content up properly
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.backgroundColor) // THEMED: Use theme background color
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
            .imePadding() // This makes keyboard push the input bar up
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
                    onClose = { 
                        haptic.light()  // 📳 Light haptic on close
                        selectionManager.clearSelection() 
                    },
                    onReply = {
                        haptic.medium()  // 📳 Medium haptic on action
                        // TODO: Implement reply to message
                        Toast.makeText(context, "Reply coming soon", Toast.LENGTH_SHORT).show()
                    },
                    onStar = {
                        haptic.success()  // 📳 Success haptic on star
                        // TODO: Implement star message
                        Toast.makeText(context, "Star coming soon", Toast.LENGTH_SHORT).show()
                    },
                    onDelete = { 
                        haptic.warning()  // 📳 Warning haptic on delete
                        showDeleteDialog = true 
                    },
                    onForward = {
                        haptic.medium()  // 📳 Medium haptic on forward
                        val messagesToForward = selectionManager.selectedMessages
                        selectionManager.clearSelection()
                        onForwardMessages(messagesToForward)
                        Toast.makeText(context, "Select chat to forward ${messagesToForward.size} message(s)", Toast.LENGTH_SHORT).show()
                    },
                    onCopy = {
                        haptic.success()  // 📳 Success haptic on copy
                        val textToCopy = selectionManager.getSimpleText()
                        clipboardManager.setText(AnnotatedString(textToCopy))
                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                        selectionManager.clearSelection()
                    },
                    onInfo = {
                        haptic.light()  // 📳 Light haptic on info
                        // TODO: Show message info
                        Toast.makeText(context, "Info coming soon", Toast.LENGTH_SHORT).show()
                    },
                    onPin = {
                        haptic.medium()  // 📳 Medium haptic on pin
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
                    IconButton(onClick = { 
                        haptic.light()  // 📳 Light haptic on back
                        onNavigateBack() 
                    }) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    
                    // Profile picture placeholder
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.3f)),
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
                            projectName,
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
                                text = { Text("View contact") },
                                onClick = {
                                    showOptionsMenu = false
                                    // TODO: Navigate to contact details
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
                                        Text(if (isChatMuted) "Unmute notifications" else "Mute notifications")
                                        if (isChatMuted) {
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
                                    if (isChatMuted) {
                                        coroutineScope.launch {
                                            chatMutePreferences.unmuteChat(projectId)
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
                                    onNavigateToChatTheme(projectId)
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
        
        // Messages List - takes remaining space
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (messagesState) {
                is com.relo.appie.domain.model.UiState.Loading -> {
                    // Show skeleton loading for chat messages (cache-first, only shows briefly on first load)
                    ChatMessagesSkeleton(messageCount = 8)
                }
                is com.relo.appie.domain.model.UiState.Success -> {
                    val messages = (messagesState as com.relo.appie.domain.model.UiState.Success).data
                    
                    if (messages.isEmpty()) {
                        // Empty state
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
                                "Start discussing $projectName",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Chat with manager about this project",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    } else {
                        // 🚀 OPTIMIZATION: Auto-scroll to bottom when new messages arrive
                        // Using animateScrollToItem with a small duration for smooth effect
                        LaunchedEffect(messages.size) {
                            if (messages.isNotEmpty()) {
                                listState.animateScrollToItem(0) // Scroll to first item (newest in reversed list)
                            }
                        }
                        
                        // ═══════════════════════════════════════════════════════════════════════
                        // 🚀 OPTIMIZED: Pre-compute visible messages outside LazyColumn
                        // This prevents recomputation on every scroll frame for 60fps
                        // ═══════════════════════════════════════════════════════════════════════
                        val visibleMessages = remember(messages) {
                            messages.reversed()
                        }
                        val currentUserId = remember { viewModel.getCurrentUserId() }
                        
                        // 🚀 Remember theme colors to prevent recomposition
                        val rememberedSentBubbleColor = remember(themeColors) { themeColors.sentBubbleColor }
                        val rememberedReceivedBubbleColor = remember(themeColors) { themeColors.receivedBubbleColor }
                        val rememberedTextOnSent = remember(themeColors) { themeColors.textOnSent }
                        val rememberedTextOnReceived = remember(themeColors) { themeColors.textOnReceived }
                        val rememberedAccentColor = remember(themeColors) { themeColors.accentColor }
                        val rememberedHighlightColor = remember(themeColors) { themeColors.accentColorLight.copy(alpha = 0.2f) }
                        
                        // 🚀 BUTTER-SMOOTH LazyColumn - optimized for 120fps
                        // Reversed layout anchors content to bottom (WhatsApp-style)
                        LazyColumn(
                            state = listState,
                            reverseLayout = true,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxSize(),
                            // 🚀 SMOOTH SCROLLING: Minimal spacing for fast scroll performance
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(
                                items = visibleMessages,
                                key = { it.messageId }, // 🚀 Stable keys for efficient diffing
                                contentType = { it.type } // 🚀 Same type items share viewholders
                            ) { message ->
                                // ═══════════════════════════════════════════════════════════════════════
                                // 🚀 SELECTABLE MESSAGE - Long press to select
                                // ═══════════════════════════════════════════════════════════════════════
                                SelectableMessageWrapper(
                                    message = message,
                                    selectionManager = selectionManager,
                                    selectionHighlightColor = rememberedHighlightColor
                                ) {
                                    CompanionProjectMessageBubble(
                                        message = message,
                                        currentUserId = currentUserId,
                                        sentBubbleColor = rememberedSentBubbleColor,
                                        receivedBubbleColor = rememberedReceivedBubbleColor,
                                        textOnSent = rememberedTextOnSent,
                                        textOnReceived = rememberedTextOnReceived,
                                        accentColor = rememberedAccentColor
                                    )
                                }
                            }
                        }
                    }
                }
                is com.relo.appie.domain.model.UiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.Error,
                            contentDescription = null,
                            modifier = Modifier.size(80.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            (messagesState as com.relo.appie.domain.model.UiState.Error).message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
                is com.relo.appie.domain.model.UiState.Empty -> {
                    // Empty state - no messages yet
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
                }
                // Note: UiState.Loading is handled implicitly - no UI needed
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
        
        // Typing indicator - shows ONLY animated wavy dots above input bar
        // PROJECT CHAT: Minimal dots only (no name text) - cleaner look
        AnimatedVisibility(
            visible = typingText != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WhatsAppChatBg)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                // Wavy dots in a small bubble
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    TypingDotsOnly(
                        dotColor = WhatsAppGreen,
                        dotSize = 8.dp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
        
        // WhatsApp-style Input Bar - fixed at bottom
        CompanionChatInputBar(
            inputText = inputText,
            onValueChange = { viewModel.onMessageChange(it) },
            onSend = { viewModel.onSendProjectMessage() },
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
                                        chatMutePreferences.muteChat(projectId, projectName, duration)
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
 * 🚀 WhatsApp-style input bar for Companion Project Chat
 * Includes haptic feedback on send/voice button
 */
@Composable
private fun CompanionChatInputBar(
    inputText: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    onVoice: () -> Unit
) {
    // 📳 HAPTIC: Initialize haptic feedback for premium feel
    val haptic = rememberHapticFeedback()
    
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
            // Input field card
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
                    // Emoji button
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
                    
                    // Text input - using BasicTextField for better control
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
                    
                    // Attach button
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
                    
                    // Camera button (only when no text)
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
            
            // Send or Voice button with haptic feedback
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(WhatsAppGreen)
                    .clickable {
                        haptic.medium()  // 📳 Medium haptic on send/voice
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
fun CompanionProjectMessageBubble(
    message: Message,
    currentUserId: String,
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
