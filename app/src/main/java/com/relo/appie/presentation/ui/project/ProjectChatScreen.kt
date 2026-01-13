package com.relo.appie.presentation.ui.project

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
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.presentation.theme.DeepNavy
import com.relo.appie.presentation.theme.DeepPurple
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

// WhatsApp Colors
private val WhatsAppGreen = Color(0xFF075E54)
private val WhatsAppLightGreen = Color(0xFF25D366)
private val WhatsAppChatBg = Color(0xFFECE5DD)
private val WhatsAppSentBubble = Color(0xFFDCF8C6)

/**
 * Project-Specific Chat Screen
 * 
 * This chat is tied to a specific project and companion.
 * When a companion is assigned to a project, this chat is automatically created.
 * It uses the same WhatsApp-like UI as the global chat.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun ProjectChatScreen(
    projectId: String,
    projectName: String,
    companionId: String,
    companionName: String,
    onNavigateBack: () -> Unit,
    viewModel: ProjectChatViewModel = hiltViewModel()
) {
    val messagesState by viewModel.projectMessagesState.collectAsState()
    val inputText by viewModel.inputText.collectAsState()
    val typingText by viewModel.typingText.collectAsState()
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

    // Initialize chat for this project
    LaunchedEffect(projectId, companionId) {
        viewModel.initializeProjectChat(projectId)
    }
    
    // Observe send message state for error toasts
    val sendMessageState by viewModel.sendMessageState.collectAsState()
    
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

    // WhatsApp-style layout: Column with TopBar, Messages, and InputBar
    // imePadding ensures keyboard pushes content up properly
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WhatsAppChatBg)
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
            .imePadding() // This makes keyboard push the input bar up
    ) {
        // Top App Bar
        Surface(
            color = WhatsAppGreen,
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
                
                // Profile picture placeholder
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        companionName.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        companionName,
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
                IconButton(onClick = { /* More options */ }) {
                    Icon(Icons.Default.MoreVert, "More", tint = Color.White)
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
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = WhatsAppGreen
                    )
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
                                "Start chatting about $projectName",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Discuss project details with $companionName",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    } else {
                        // Auto-scroll to bottom when new messages arrive
                        LaunchedEffect(messages.size) {
                            if (messages.isNotEmpty()) {
                                listState.animateScrollToItem(0) // Scroll to first item (which is newest in reversed list)
                            }
                        }
                        
                        // Reversed LazyColumn - newest messages at bottom, anchored to input bar
                        LazyColumn(
                            state = listState,
                            reverseLayout = true, // This makes it WhatsApp-style - content anchored to bottom
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Reverse the list so newest is first (appears at bottom due to reverseLayout)
                            items(messages.reversed(), key = { it.messageId }) { message ->
                                ProjectMessageBubble(
                                    message = message,
                                    currentUserId = viewModel.getCurrentUserId()
                                )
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
                else -> {
                    // Loading fallback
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
        
        // Typing indicator - shows above input bar
        AnimatedVisibility(
            visible = typingText != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WhatsAppChatBg)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = typingText ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                )
            }
        }
        
        // WhatsApp-style Input Bar - fixed at bottom
        ProjectChatInputBar(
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
                .background(WhatsAppChatBg)
        )
    }
}

/**
 * WhatsApp-style input bar for Project Chat
 */
@Composable
private fun ProjectChatInputBar(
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
            
            // Send or Voice button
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

@Composable
fun ProjectMessageBubble(
    message: Message,
    currentUserId: String
) {
    val isMe = message.senderId == currentUserId
    
    val bubbleColor = if (isMe) WhatsAppSentBubble else Color.White
    val textColor = DeepNavy
    
    val statusIcon = when (message.status) {
        MessageStatus.PENDING -> "🕓"
        MessageStatus.SENDING -> "⏳"
        MessageStatus.SENT -> "✓"
        MessageStatus.DELIVERED -> "✓✓"
        MessageStatus.READ -> "✓✓"
        MessageStatus.FAILED -> "❌"
    }
    
    val statusColor = when (message.status) {
        MessageStatus.READ -> Color(0xFF53BDEB)
        else -> Color.Gray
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
                        Text(
                            text = statusIcon,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

private fun formatTime(timestamp: Long): String {
    if (timestamp == 0L) return ""
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
