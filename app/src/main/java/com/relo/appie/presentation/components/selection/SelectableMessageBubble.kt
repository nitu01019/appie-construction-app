package com.relo.appie.presentation.components.selection

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.relo.appie.domain.model.Message

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * SELECTABLE MESSAGE BUBBLE - Wrapper for Selection Mode
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 
 * A wrapper composable that adds selection functionality to any message bubble.
 * 
 * Features:
 * - Long-press to start selection mode
 * - Tap to toggle selection (when in selection mode)
 * - Visual selection highlight
 * - Haptic feedback
 * - Checkbox indicator when selected
 * 
 * Performance:
 * - Uses derivedStateOf for efficient selection checks
 * - Animated color transitions for smooth UX
 * - Minimal recomposition with stable keys
 * 
 * Usage:
 * ```
 * SelectableMessageBubble(
 *     message = message,
 *     selectionManager = selectionManager,
 *     isMe = message.senderId == currentUserId
 * ) {
 *     // Your message bubble content here
 *     ProjectMessageBubble(message = message, ...)
 * }
 * ```
 * ═══════════════════════════════════════════════════════════════════════════════════════
 */

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SelectableMessageBubble(
    message: Message,
    selectionManager: MessageSelectionManager,
    isMe: Boolean,
    selectionHighlightColor: Color = Color(0xFF25D366).copy(alpha = 0.2f),
    checkmarkColor: Color = Color(0xFF25D366),
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    
    // ═══════════════════════════════════════════════════════════════════════════════════
    // OPTIMIZED: Use derivedStateOf to prevent unnecessary recompositions
    // Only recomposes when this specific message's selection state changes
    // ═══════════════════════════════════════════════════════════════════════════════════
    val isSelected by remember(message.messageId) {
        derivedStateOf { selectionManager.isSelected(message.messageId) }
    }
    
    val isSelectionMode by remember {
        derivedStateOf { selectionManager.isSelectionMode }
    }
    
    // Animated background color for smooth selection feedback
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) selectionHighlightColor else Color.Transparent,
        animationSpec = tween(200),
        label = "selection_bg"
    )
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        // In selection mode: toggle this message
                        selectionManager.toggleSelection(message)
                        // Haptic feedback
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                    // Normal mode: do nothing (or handle message click if needed)
                },
                onLongClick = {
                    if (!isSelectionMode) {
                        // Start selection mode with this message
                        selectionManager.select(message)
                        // Strong haptic feedback for long press
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    } else {
                        // Already in selection mode: toggle this message
                        selectionManager.toggleSelection(message)
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                }
            )
            .padding(vertical = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Selection checkbox (only visible in selection mode)
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp, end = 4.dp)
                        .size(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        // Filled checkbox
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(checkmarkColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        // Empty checkbox
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Gray.copy(alpha = 0.3f))
                        )
                    }
                }
            }
            
            // Message content
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = if (isMe) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                content()
            }
        }
    }
}

/**
 * Simplified selectable wrapper without checkbox
 * Just adds selection highlight and gestures
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SelectableMessageWrapper(
    message: Message,
    selectionManager: MessageSelectionManager,
    selectionHighlightColor: Color = Color(0xFF25D366).copy(alpha = 0.15f),
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    
    val isSelected by remember(message.messageId) {
        derivedStateOf { selectionManager.isSelected(message.messageId) }
    }
    
    val isSelectionMode by remember {
        derivedStateOf { selectionManager.isSelectionMode }
    }
    
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) selectionHighlightColor else Color.Transparent,
        animationSpec = tween(200),
        label = "selection_bg"
    )
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        selectionManager.toggleSelection(message)
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                },
                onLongClick = {
                    if (!isSelectionMode) {
                        selectionManager.select(message)
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    } else {
                        selectionManager.toggleSelection(message)
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                }
            )
    ) {
        content()
    }
}
