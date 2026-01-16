package com.relo.appie.presentation.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageType

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * REPLY COMPONENTS - WhatsApp-Style Reply UI
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Components for message reply functionality:
 * 
 * 1. ReplyPreviewBar - Shows above input bar when replying
 * 2. ReplyBubble - Shows quoted message inside message bubble
 * 3. ReplyManager - State management for reply functionality
 * 
 * Features:
 * - Smooth animations
 * - Message type indicators (photo, video, voice, document)
 * - Tap to scroll to original message
 * - Close button to cancel reply
 * 
 * Scalability:
 * - Lightweight state management
 * - Efficient rendering with minimal recomposition
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

// WhatsApp colors
private val WhatsAppGreen = Color(0xFF075E54)
private val WhatsAppLightGreen = Color(0xFF25D366)
private val ReplyBarColor = Color(0xFFE8F5E9)
private val ReplyAccentColor = Color(0xFF25D366)

/**
 * Reply preview bar shown above the input bar when replying to a message
 * 
 * ┌─────────────────────────────────────────────────┐
 * │ ┃ John Doe                                   ✕  │
 * │ ┃ Hello, how are you doing today?              │
 * └─────────────────────────────────────────────────┘
 * 
 * @param replyToMessage The message being replied to
 * @param onClose Callback to cancel the reply
 * @param onTap Callback when tapping the preview (scroll to message)
 */
@Composable
fun ReplyPreviewBar(
    replyToMessage: Message?,
    onClose: () -> Unit,
    onTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = replyToMessage != null,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
    ) {
        replyToMessage?.let { message ->
            Surface(
                color = ReplyBarColor,
                modifier = modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .clickable(onClick = onTap)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Green accent bar
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(40.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(ReplyAccentColor)
                    )
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    // Reply content
                    Column(modifier = Modifier.weight(1f)) {
                        // Sender name
                        Text(
                            text = message.senderName.ifEmpty { "Unknown" },
                            color = ReplyAccentColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        
                        // Message preview with type indicator
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Type indicator icon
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
                                else -> { /* No icon for text */ }
                            }
                            
                            Text(
                                text = getReplyPreviewText(message),
                                color = Color.Gray,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    
                    // Close button
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cancel reply",
                            tint = Color.Gray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reply bubble shown inside a message bubble when it's a reply to another message
 * 
 * ┌─────────────────────────────────┐
 * │ ┃ John Doe                      │  <- ReplyBubble
 * │ ┃ Original message text...      │
 * ├─────────────────────────────────┤
 * │ My reply to that message        │  <- Actual message
 * └─────────────────────────────────┘
 * 
 * @param replyToSenderName Name of the original message sender
 * @param replyToText Preview text of the original message
 * @param replyToType Type of the original message
 * @param isOwnMessage Whether this reply is from current user
 * @param onTap Callback when tapping (scroll to original)
 */
@Composable
fun ReplyBubble(
    replyToSenderName: String,
    replyToText: String?,
    replyToType: MessageType?,
    isOwnMessage: Boolean,
    onTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val backgroundColor = if (isOwnMessage) {
        Color(0xFF075E54).copy(alpha = 0.15f) // Darker green tint
    } else {
        Color.Black.copy(alpha = 0.05f) // Light gray
    }
    
    val accentColor = if (isOwnMessage) {
        Color(0xFF075E54)
    } else {
        ReplyAccentColor
    }
    
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = backgroundColor,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Accent bar
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(36.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(accentColor)
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            Column {
                // Sender name
                Text(
                    text = replyToSenderName.ifEmpty { "Unknown" },
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                // Message preview with type indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Type indicator icon
                    replyToType?.let { type ->
                        when (type) {
                            MessageType.IMAGE -> {
                                Icon(
                                    Icons.Default.Photo,
                                    contentDescription = null,
                                    tint = Color.Gray,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            MessageType.VIDEO -> {
                                Icon(
                                    Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = Color.Gray,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            MessageType.AUDIO -> {
                                Icon(
                                    Icons.Default.Mic,
                                    contentDescription = null,
                                    tint = Color.Gray,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            MessageType.DOCUMENT -> {
                                Icon(
                                    Icons.Default.Description,
                                    contentDescription = null,
                                    tint = Color.Gray,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            else -> { /* No icon for text */ }
                        }
                    }
                    
                    Text(
                        text = replyToText ?: getTypePreviewText(replyToType),
                        color = Color.Gray,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Get preview text for a message in reply context
 */
private fun getReplyPreviewText(message: Message): String {
    return when {
        message.isDeletedForEveryone -> "🚫 This message was deleted"
        !message.text.isNullOrEmpty() -> message.text
        else -> getTypePreviewText(message.type)
    }
}

/**
 * Get preview text based on message type
 */
private fun getTypePreviewText(type: MessageType?): String {
    return when (type) {
        MessageType.IMAGE -> "📷 Photo"
        MessageType.VIDEO -> "🎬 Video"
        MessageType.AUDIO -> "🎙️ Voice message"
        MessageType.DOCUMENT -> "📄 Document"
        else -> "Message"
    }
}

/**
 * State holder for reply functionality
 */
class ReplyState {
    private var _replyingTo: Message? = null
    
    val replyingTo: Message? get() = _replyingTo
    val isReplying: Boolean get() = _replyingTo != null
    
    fun setReplyTo(message: Message) {
        _replyingTo = message
    }
    
    fun clearReply() {
        _replyingTo = null
    }
    
    /**
     * Get reply metadata for sending with new message
     */
    fun getReplyMetadata(): ReplyMetadata? {
        return _replyingTo?.let { msg ->
            ReplyMetadata(
                replyToId = msg.messageId,
                replyToText = msg.text?.take(100) ?: getTypePreviewText(msg.type),
                replyToSenderName = msg.senderName,
                replyToType = msg.type
            )
        }
    }
}

/**
 * Data class for reply metadata to attach to new message
 */
data class ReplyMetadata(
    val replyToId: String,
    val replyToText: String,
    val replyToSenderName: String,
    val replyToType: MessageType
)
