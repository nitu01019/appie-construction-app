package com.relo.appie.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * DELETED MESSAGE BUBBLE - WhatsApp-Style Deleted Message Placeholder
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Shows when a message has been deleted for everyone.
 * 
 * UI:
 * ┌────────────────────────────────────┐
 * │  🚫 This message was deleted       │
 * │                          12:34 PM  │
 * └────────────────────────────────────┘
 * 
 * Features:
 * - Different styling for own vs others' deleted messages
 * - Shows deletion timestamp
 * - Italic text to indicate special status
 * - Block icon for visual clarity
 * 
 * Scalability:
 * - Lightweight composable, no complex state
 * - Reusable across all chat types
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

/**
 * Deleted message bubble showing "This message was deleted"
 * 
 * @param isOwnMessage Whether this was sent by current user
 * @param deletedAt Timestamp when message was deleted (null = use original timestamp)
 * @param originalTimestamp Original message timestamp for display
 * @param deletedByName Name of user who deleted (for debugging, not shown in UI)
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun DeletedMessageBubble(
    isOwnMessage: Boolean,
    deletedAt: Long? = null,
    originalTimestamp: Long,
    deletedByName: String? = null, // Reserved for future use - show who deleted the message
    modifier: Modifier = Modifier
) {
    val timeFormatter = SimpleDateFormat("h:mm a", Locale.getDefault())
    val displayTime = timeFormatter.format(Date(deletedAt ?: originalTimestamp))
    
    // Colors based on sender
    val backgroundColor = if (isOwnMessage) {
        Color(0xFFDCF8C6).copy(alpha = 0.6f) // Light green (faded)
    } else {
        Color.White.copy(alpha = 0.6f) // White (faded)
    }
    
    val textColor = Color.Gray
    
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = if (isOwnMessage) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = if (isOwnMessage) 12.dp else 4.dp,
                topEnd = if (isOwnMessage) 4.dp else 12.dp,
                bottomStart = 12.dp,
                bottomEnd = 12.dp
            ),
            color = backgroundColor,
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Block icon
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = "Deleted",
                    tint = textColor,
                    modifier = Modifier.size(16.dp)
                )
                
                Column {
                    // Deleted message text
                    Text(
                        text = if (isOwnMessage) {
                            "You deleted this message"
                        } else {
                            "This message was deleted"
                        },
                        color = textColor,
                        fontSize = 14.sp,
                        fontStyle = FontStyle.Italic
                    )
                    
                    // Timestamp
                    Text(
                        text = displayTime,
                        color = textColor.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}

/**
 * Compact deleted message indicator for message lists
 * Shows just the icon and short text
 */
@Composable
fun DeletedMessageIndicator(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Block,
            contentDescription = "Deleted",
            tint = Color.Gray,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = "This message was deleted",
            color = Color.Gray,
            fontSize = 13.sp,
            fontStyle = FontStyle.Italic
        )
    }
}

/**
 * Preview text for deleted message in chat list
 */
fun getDeletedMessagePreview(isOwnMessage: Boolean): String {
    return if (isOwnMessage) {
        "🚫 You deleted this message"
    } else {
        "🚫 This message was deleted"
    }
}
