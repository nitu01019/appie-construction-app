package com.relo.appie.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * FORWARDED MESSAGE INDICATOR - WhatsApp-Style Forward Label
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Shows when a message has been forwarded.
 * 
 * UI:
 * ┌─────────────────────────────────────────┐
 * │ ↪ Forwarded                             │  <- forwardCount <= 4
 * │ Hello, this is the message...           │
 * └─────────────────────────────────────────┘
 * 
 * ┌─────────────────────────────────────────┐
 * │ ↪↪ Forwarded many times                 │  <- forwardCount > 4
 * │ Hello, this is the message...           │
 * └─────────────────────────────────────────┘
 * 
 * WhatsApp Rules:
 * - forwardCount 1-4: Shows "Forwarded"
 * - forwardCount > 4: Shows "Forwarded many times" with double arrow
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

private val ForwardedGray = Color(0xFF8E8E93)

/**
 * Forwarded message indicator shown at top of message bubble
 * 
 * @param forwardCount Number of times this message has been forwarded
 */
@Composable
fun ForwardedMessageIndicator(
    forwardCount: Int = 1,
    modifier: Modifier = Modifier
) {
    val isForwardedManyTimes = forwardCount > 4
    
    Row(
        modifier = modifier.padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Forward arrow(s) - rotated Reply icon looks like forward arrow
        Icon(
            imageVector = Icons.Default.Reply,
            contentDescription = null,
            tint = ForwardedGray,
            modifier = Modifier
                .size(14.dp)
                .rotate(180f) // Flip to make it point right (forward)
        )
        
        // Double arrow for "many times"
        if (isForwardedManyTimes) {
            Icon(
                imageVector = Icons.Default.Reply,
                contentDescription = null,
                tint = ForwardedGray,
                modifier = Modifier
                    .size(14.dp)
                    .rotate(180f)
                    .offset(x = (-8).dp) // Overlap slightly
            )
        }
        
        // Text
        Text(
            text = if (isForwardedManyTimes) "Forwarded many times" else "Forwarded",
            color = ForwardedGray,
            fontSize = 11.sp,
            fontStyle = FontStyle.Italic
        )
    }
}

/**
 * Compact forwarded indicator for message previews
 */
@Composable
fun ForwardedIndicatorCompact(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Reply,
            contentDescription = null,
            tint = ForwardedGray,
            modifier = Modifier
                .size(12.dp)
                .rotate(180f)
        )
        Text(
            text = "Forwarded",
            color = ForwardedGray,
            fontSize = 11.sp,
            fontStyle = FontStyle.Italic
        )
    }
}

/**
 * Get preview text for forwarded message in chat list
 */
fun getForwardedPreviewText(originalText: String?, forwardCount: Int): String {
    val prefix = if (forwardCount > 4) "↪↪" else "↪"
    return "$prefix ${originalText ?: "Message"}"
}
