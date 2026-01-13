package com.relo.appie.presentation.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.relo.appie.domain.model.MessageStatus

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * MESSAGE STATUS ICON - WhatsApp Style Tick Marks
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Visual representation:
 * - PENDING:   (nothing shown - message being sent)
 * - SENDING:   (nothing shown - uploading media)
 * - SENT:      ✓  (single gray tick)
 * - DELIVERED: ✓✓ (double gray ticks)
 * - READ:      ✓✓ (double BLUE ticks)
 * - FAILED:    ❌ (red error icon)
 * ═══════════════════════════════════════════════════════════════════════════════
 */

// Colors matching WhatsApp
private val GrayTickColor = Color(0xFF8696A0)  // Gray for sent/delivered
private val BlueTickColor = Color(0xFF53BDEB)  // Blue for read
private val ErrorColor = Color(0xFFE53935)     // Red for failed

/**
 * Message status icon component
 * 
 * @param status Current message status
 * @param size Icon size (default 16.dp)
 * @param modifier Optional modifier
 */
@Composable
fun MessageStatusIcon(
    status: MessageStatus,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp
) {
    when (status) {
        MessageStatus.PENDING, MessageStatus.SENDING -> {
            // No icon for pending/sending - message is being processed
            // This keeps UI clean like WhatsApp
        }
        
        MessageStatus.SENT -> {
            // Single gray tick ✓
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Sent",
                tint = GrayTickColor,
                modifier = modifier.size(size)
            )
        }
        
        MessageStatus.DELIVERED -> {
            // Double gray ticks ✓✓
            Icon(
                imageVector = Icons.Default.DoneAll,
                contentDescription = "Delivered",
                tint = GrayTickColor,
                modifier = modifier.size(size)
            )
        }
        
        MessageStatus.READ -> {
            // Double BLUE ticks ✓✓
            Icon(
                imageVector = Icons.Default.DoneAll,
                contentDescription = "Read",
                tint = BlueTickColor,
                modifier = modifier.size(size)
            )
        }
        
        MessageStatus.FAILED -> {
            // Error icon ❌
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = "Failed to send",
                tint = ErrorColor,
                modifier = modifier.size(size)
            )
        }
    }
}

/**
 * Get the color for message status
 */
fun getStatusColor(status: MessageStatus): Color {
    return when (status) {
        MessageStatus.PENDING, MessageStatus.SENDING -> Color.Transparent
        MessageStatus.SENT, MessageStatus.DELIVERED -> GrayTickColor
        MessageStatus.READ -> BlueTickColor
        MessageStatus.FAILED -> ErrorColor
    }
}

/**
 * Check if status icon should be shown
 */
fun shouldShowStatusIcon(status: MessageStatus): Boolean {
    return status != MessageStatus.PENDING && status != MessageStatus.SENDING
}
