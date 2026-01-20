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
import com.relo.appie.util.rememberHapticFeedback

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 🚀 SELECTABLE MESSAGE BUBBLE - Wrapper for Selection Mode (OPTIMIZED + HAPTIC)
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 
 * A wrapper composable that adds selection functionality to any message bubble.
 * 
 * Features:
 * - Long-press to start selection mode with STRONG haptic feedback
 * - Tap to toggle selection (when in selection mode) with LIGHT haptic
 * - Visual selection highlight with smooth animation
 * - Enhanced haptic feedback using HapticFeedbackUtils
 * - Checkbox indicator when selected
 * 
 * Performance:
 * - Uses derivedStateOf for efficient selection checks (prevents lag)
 * - Fast 150ms animated color transitions for smooth UX
 * - Minimal recomposition with stable keys
 * - Optimized for 120fps scrolling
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
    // 📳 HAPTIC: Enhanced haptic feedback for premium feel
    val haptic = rememberHapticFeedback()
    
    // ═══════════════════════════════════════════════════════════════════════════════════
    // 🚀 OPTIMIZED: Use derivedStateOf to prevent unnecessary recompositions
    // Only recomposes when this specific message's selection state changes
    // ═══════════════════════════════════════════════════════════════════════════════════
    val isSelected by remember(message.messageId) {
        derivedStateOf { selectionManager.isSelected(message.messageId) }
    }
    
    val isSelectionMode by remember {
        derivedStateOf { selectionManager.isSelectionMode }
    }
    
    // 🚀 FAST 150ms animation for smooth selection feedback (reduced from 200ms)
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) selectionHighlightColor else Color.Transparent,
        animationSpec = tween(150),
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
                        // 📳 Light haptic for toggle
                        haptic.light()
                    }
                    // Normal mode: do nothing (or handle message click if needed)
                },
                onLongClick = {
                    if (!isSelectionMode) {
                        // Start selection mode with this message
                        selectionManager.select(message)
                        // 📳 HEAVY haptic for long press (premium feel like WhatsApp)
                        haptic.heavy()
                    } else {
                        // Already in selection mode: toggle this message
                        selectionManager.toggleSelection(message)
                        haptic.light()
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
 * 🚀 Simplified selectable wrapper without checkbox (OPTIMIZED + HAPTIC)
 * Just adds selection highlight and gestures with premium haptic feedback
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
    // 📳 HAPTIC: Enhanced haptic feedback for premium feel
    val haptic = rememberHapticFeedback()
    
    // 🚀 OPTIMIZED: Efficient selection state check with derivedStateOf
    val isSelected by remember(message.messageId) {
        derivedStateOf { selectionManager.isSelected(message.messageId) }
    }
    
    val isSelectionMode by remember {
        derivedStateOf { selectionManager.isSelectionMode }
    }
    
    // 🚀 FAST 150ms animation for smooth feel (reduced from 200ms)
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) selectionHighlightColor else Color.Transparent,
        animationSpec = tween(150),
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
                        // 📳 Light haptic for toggle
                        haptic.light()
                    }
                },
                onLongClick = {
                    if (!isSelectionMode) {
                        selectionManager.select(message)
                        // 📳 HEAVY haptic for long press (WhatsApp-style)
                        haptic.heavy()
                    } else {
                        selectionManager.toggleSelection(message)
                        haptic.light()
                    }
                }
            )
    ) {
        content()
    }
}
