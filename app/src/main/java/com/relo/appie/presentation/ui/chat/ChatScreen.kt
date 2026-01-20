package com.relo.appie.presentation.ui.chat

import android.Manifest
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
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
import com.relo.appie.presentation.theme.DeepNavy
import com.relo.appie.presentation.components.rememberSmoothFlingBehavior
import com.relo.appie.util.rememberHapticFeedback
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.relo.appie.presentation.components.MessageStatusIcon

// 🚀 Premium easing for smooth message animations
private val MessageEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

// WhatsApp Colors
private val WhatsAppGreen = Color(0xFF075E54)
private val WhatsAppLightGreen = Color(0xFF25D366)
private val WhatsAppChatBg = Color(0xFFECE5DD)
private val WhatsAppSentBubble = Color(0xFFDCF8C6)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun ChatScreen(
    onNavigateBack: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    // OPTIMIZATION: Lifecycle-aware state collection - pauses when not visible
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    
    // OPTIMIZATION: Remember list state with initial position at bottom
    val listState = rememberLazyListState()
    val context = LocalContext.current
    
    // State for attachment menu
    var showAttachmentMenu by remember { mutableStateOf(false) }
    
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
            // TODO: Send image message with cameraUri
            Toast.makeText(context, "Photo captured!", Toast.LENGTH_SHORT).show()
        }
    }
    
    // Gallery launcher for images
    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            // TODO: Send image message with uri
            Toast.makeText(context, "Image selected!", Toast.LENGTH_SHORT).show()
        }
    }
    
    // Document launcher
    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            // TODO: Send document message with uri
            Toast.makeText(context, "Document selected!", Toast.LENGTH_SHORT).show()
        }
    }

    // Auto-scroll to bottom when new messages arrive
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    // Use Scaffold for proper keyboard handling
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(), // KEY: imePadding on Scaffold for proper keyboard handling
        containerColor = WhatsAppChatBg,
        topBar = {
            // Top App Bar
            Surface(
                color = Color.White,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = DeepNavy)
                    }
                    
                    // Avatar
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(WhatsAppGreen.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            uiState.chatName.take(2).uppercase(),
                            fontWeight = FontWeight.Bold,
                            color = WhatsAppGreen,
                            fontSize = 14.sp
                        )
                    }
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    // Name and Status
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            uiState.chatName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = DeepNavy
                        )
                        val statusText = when {
                            uiState.isTyping -> "typing..."
                            uiState.isOnline -> "online"
                            else -> "offline"
                        }
                        Text(
                            statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.isOnline || uiState.isTyping) WhatsAppLightGreen else Color.Gray
                        )
                    }
                    
                    IconButton(onClick = { /* Video Call */ }) {
                        Icon(Icons.Default.VideoCall, "Video Call", tint = DeepNavy)
                    }
                    IconButton(onClick = { /* Voice Call */ }) {
                        Icon(Icons.Default.Call, "Call", tint = DeepNavy)
                    }
                }
            }
        },
        bottomBar = {
            // Input Bar with proper keyboard handling
            Column {
                // Attachment Menu
                if (showAttachmentMenu) {
                    Surface(
                        color = Color.White,
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            AttachmentOption(
                                icon = Icons.Default.Description,
                                label = "Document",
                                color = Color(0xFF5157AE),
                                onClick = {
                                    showAttachmentMenu = false
                                    documentLauncher.launch(arrayOf("*/*"))
                                }
                            )
                            AttachmentOption(
                                icon = Icons.Default.CameraAlt,
                                label = "Camera",
                                color = Color(0xFFD3396D),
                                onClick = {
                                    showAttachmentMenu = false
                                    if (cameraPermission.status.isGranted) {
                                        val file = File(context.cacheDir, "photo_${System.currentTimeMillis()}.jpg")
                                        cameraUri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.provider",
                                            file
                                        )
                                        cameraUri?.let { cameraLauncher.launch(it) }
                                    } else {
                                        cameraPermission.launchPermissionRequest()
                                    }
                                }
                            )
                            AttachmentOption(
                                icon = Icons.Default.Image,
                                label = "Gallery",
                                color = Color(0xFF6739B6),
                                onClick = {
                                    showAttachmentMenu = false
                                    imageLauncher.launch("image/*")
                                }
                            )
                            AttachmentOption(
                                icon = Icons.Default.Headphones,
                                label = "Audio",
                                color = Color(0xFFF66236),
                                onClick = {
                                    showAttachmentMenu = false
                                    Toast.makeText(context, "Audio picker coming soon", Toast.LENGTH_SHORT).show()
                                }
                            )
                            AttachmentOption(
                                icon = Icons.Default.LocationOn,
                                label = "Location",
                                color = Color(0xFF1FA855),
                                onClick = {
                                    showAttachmentMenu = false
                                    Toast.makeText(context, "Location sharing coming soon", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
                
                // Input Bar
                WhatsAppInputBar(
                    inputText = uiState.inputText,
                    onValueChange = viewModel::onMessageChange,
                    onSend = viewModel::onSendMessage,
                    onAttach = { showAttachmentMenu = !showAttachmentMenu },
                    onCamera = {
                        if (cameraPermission.status.isGranted) {
                            val file = File(context.cacheDir, "photo_${System.currentTimeMillis()}.jpg")
                            cameraUri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.provider",
                                file
                            )
                            cameraUri?.let { cameraLauncher.launch(it) }
                        } else {
                            cameraPermission.launchPermissionRequest()
                        }
                    },
                    onVoice = {
                        if (audioPermission.status.isGranted) {
                            Toast.makeText(context, "Hold to record voice note", Toast.LENGTH_SHORT).show()
                        } else {
                            audioPermission.launchPermissionRequest()
                        }
                    },
                    onEmoji = {
                        Toast.makeText(context, "Emoji picker coming soon", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    ) { paddingValues ->
        // 📳 Haptic feedback for interactions
        val haptic = rememberHapticFeedback()
        
        // 🚀 Messages List with BUTTER-SMOOTH scrolling
        LazyColumn(
            state = listState,
            reverseLayout = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 8.dp)
                .graphicsLayer { clip = true }, // 🚀 GPU acceleration
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom),
            flingBehavior = rememberSmoothFlingBehavior() // 🚀 Premium smooth scrolling
        ) {
            // Filter: Hide messages deleted for current user (DELETE_FOR_ME)
            // Show messages deleted for everyone (with placeholder)
            val visibleMessages = uiState.messages
                .filter { it.isVisibleTo(uiState.currentUserId) }
                .reversed()
            
            // 🚀 SMOOTH MESSAGE ANIMATIONS - Each message slides in
            itemsIndexed(visibleMessages, key = { _, msg -> msg.messageId }) { index, message ->
                // Staggered entry animation for new messages
                var isVisible by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(index.coerceAtMost(5) * 30L) // Max 5 items stagger
                    isVisible = true
                }
                
                val isMe = message.senderId == uiState.currentUserId
                
                AnimatedVisibility(
                    visible = isVisible,
                    enter = fadeIn(
                        animationSpec = tween(250, easing = FastOutSlowInEasing)
                    ) + slideInHorizontally(
                        initialOffsetX = { if (isMe) 80 else -80 }, // Slide from sender's side
                        animationSpec = tween(300, easing = MessageEasing)
                    ) + scaleIn(
                        initialScale = 0.92f,
                        animationSpec = tween(280, easing = FastOutSlowInEasing)
                    )
                ) {
                    MessageBubble(message, uiState.currentUserId)
                }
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

@Composable
fun MessageBubble(message: Message, currentUserId: String) {
    val isMe = message.senderId == currentUserId
    
    // Check if message is deleted for everyone - show placeholder
    val isDeletedForEveryone = message.shouldShowDeletedPlaceholder()
    
    // Deleted message styling
    val bubbleColor = if (isDeletedForEveryone) {
        Color.Gray.copy(alpha = 0.1f)
    } else if (isMe) {
        WhatsAppSentBubble
    } else {
        Color.White
    }
    val textColor = if (isDeletedForEveryone) Color.Gray else DeepNavy
    
    // Message status is now handled by MessageStatusIcon component
    // which properly renders single tick, double gray ticks, and double BLUE ticks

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
                // ═══════════════════════════════════════════════════════════════════
                // DELETED MESSAGE - Show placeholder instead of content
                // ═══════════════════════════════════════════════════════════════════
                if (isDeletedForEveryone) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.Default.Block,
                            contentDescription = "Deleted",
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "This message was deleted",
                            color = Color.Gray,
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        )
                    }
                } else when (message.type) {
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
                                tint = WhatsAppGreen,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .background(WhatsAppGreen.copy(alpha = 0.3f), RoundedCornerShape(2.dp))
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
                            Icon(Icons.Default.Description, null, tint = WhatsAppGreen, modifier = Modifier.size(32.dp))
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
                        text = formatTime(message.timestamp),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppInputBar(
    inputText: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    onVoice: () -> Unit,
    onEmoji: () -> Unit
) {
    // Voice recording state
    var isRecording by remember { mutableStateOf(false) }
    
    Surface(
        color = WhatsAppChatBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // Input field with buttons
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Emoji button
                    IconButton(onClick = onEmoji, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.EmojiEmotions, "Emoji", tint = Color.Gray, modifier = Modifier.size(24.dp))
                    }
                    
                    // Text Input
                    TextField(
                        value = inputText,
                        onValueChange = onValueChange,
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Message", color = Color.Gray) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = WhatsAppGreen
                        ),
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodyMedium
                    )
                    
                    // Attach button
                    IconButton(onClick = onAttach, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.AttachFile, "Attach", tint = Color.Gray, modifier = Modifier.size(24.dp))
                    }
                    
                    // Camera button (only when no text)
                    if (inputText.isBlank()) {
                        IconButton(onClick = onCamera, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.CameraAlt, "Camera", tint = Color.Gray, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.width(6.dp))
            
            // Send or Voice button with long press for recording
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isRecording) Color.Red else WhatsAppGreen)
                    .align(Alignment.Bottom) // Align to bottom of Row
                    .pointerInput(inputText.isBlank()) {
                        detectTapGestures(
                            onTap = {
                                if (inputText.isBlank()) {
                                    onVoice()
                                } else {
                                    onSend()
                                }
                            },
                            onLongPress = {
                                if (inputText.isBlank()) {
                                    isRecording = true
                                    // Start recording here
                                }
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (isRecording) {
                                    isRecording = false
                                    // Stop recording and send here
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    when {
                        isRecording -> Icons.Default.Mic
                        inputText.isBlank() -> Icons.Default.Mic
                        else -> Icons.Default.Send
                    },
                    contentDescription = if (inputText.isBlank()) "Voice" else "Send",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

private fun formatTime(timestamp: Long): String {
    if (timestamp == 0L) return ""
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
