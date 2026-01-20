package com.relo.appie.presentation.components.reactions

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.QuickReactions

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * REACTION COMPONENTS - WhatsApp-style emoji reactions for messages
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Features:
 * - Quick reaction picker (long-press on message)
 * - Animated emoji selection
 * - Reaction display below message bubble
 * - Tap reaction to see who reacted
 * - Double-tap to quick react with ❤️
 * 
 * SCALABILITY:
 * - Efficient rendering with lazy composition
 * - Minimal recomposition with key-based items
 * - Optimized animations
 * ═══════════════════════════════════════════════════════════════════════════════
 */

private val WhatsAppGreen = Color(0xFF075E54)
private val ReactionPickerBg = Color(0xFFF5F5F5)

/**
 * Quick Reaction Picker - Shows on long press
 * Displays 6 quick reactions + more button
 */
@Composable
fun QuickReactionPicker(
    visible: Boolean,
    onReactionSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    onMoreClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            initialScale = 0.8f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
        ) + fadeIn(),
        exit = scaleOut(targetScale = 0.8f) + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier.padding(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickReactions.DEFAULT_REACTIONS.forEach { emoji ->
                    ReactionEmoji(
                        emoji = emoji,
                        onClick = {
                            onReactionSelected(emoji)
                            onDismiss()
                        }
                    )
                }
                
                // More reactions button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ReactionPickerBg)
                        .clickable {
                            onMoreClicked()
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "More reactions",
                        tint = Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Individual reaction emoji button with bounce animation
 */
@Composable
fun ReactionEmoji(
    emoji: String,
    onClick: () -> Unit,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    
    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 1.3f
            isSelected -> 1.1f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "scale"
    )
    
    Box(
        modifier = modifier
            .size(40.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(if (isSelected) WhatsAppGreen.copy(alpha = 0.1f) else Color.Transparent)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        tryAwaitRelease()
                        isPressed = false
                    },
                    onTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClick()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = emoji,
            fontSize = 24.sp
        )
    }
}

/**
 * Extended Reaction Picker - Full emoji grid
 */
@Composable
fun ExtendedReactionPicker(
    visible: Boolean,
    onReactionSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (visible) {
        Popup(
            alignment = Alignment.Center,
            onDismissRequest = onDismiss,
            properties = PopupProperties(focusable = true)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                shadowElevation = 16.dp,
                modifier = modifier.padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Reactions",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    // Grid of extended reactions
                    val chunkedReactions = QuickReactions.EXTENDED_REACTIONS.chunked(5)
                    chunkedReactions.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            row.forEach { emoji ->
                                ReactionEmoji(
                                    emoji = emoji,
                                    onClick = {
                                        onReactionSelected(emoji)
                                        onDismiss()
                                    }
                                )
                            }
                            // Fill empty slots
                            repeat(5 - row.size) {
                                Spacer(modifier = Modifier.size(40.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

/**
 * Reaction Display Bar - Shows reactions below message bubble
 * Displays grouped reactions with counts
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun ReactionDisplayBar(
    reactions: Map<String, Int>,
    userReaction: String?,
    currentUserId: String, // Reserved for showing user-specific reaction styling
    onReactionClick: (String) -> Unit,
    onReactionLongClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (reactions.isEmpty()) return
    
    LazyRow(
        modifier = modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items(
            items = reactions.entries.toList(),
            key = { it.key }
        ) { (emoji, count) ->
            ReactionChip(
                emoji = emoji,
                count = count,
                isSelected = emoji == userReaction,
                onClick = { onReactionClick(emoji) },
                onLongClick = { onReactionLongClick(emoji) }
            )
        }
    }
}

/**
 * Individual reaction chip with count
 */
@Composable
fun ReactionChip(
    emoji: String,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) WhatsAppGreen.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.9f),
        modifier = modifier
            .shadow(1.dp, RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                )
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = emoji,
                fontSize = 14.sp
            )
            if (count > 1) {
                Text(
                    text = if (count > 99) "99+" else count.toString(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isSelected) WhatsAppGreen else Color.Gray
                )
            }
        }
    }
}

/**
 * Reaction Details Bottom Sheet - Shows who reacted
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReactionDetailsSheet(
    visible: Boolean,
    reactions: Map<String, List<ReactionUser>>,
    onDismiss: () -> Unit
) {
    if (visible) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Reactions",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                
                // Tab row for each emoji
                var selectedEmoji by remember { mutableStateOf(reactions.keys.firstOrNull() ?: "") }
                
                if (reactions.isNotEmpty()) {
                    ScrollableTabRow(
                        selectedTabIndex = reactions.keys.indexOf(selectedEmoji).coerceAtLeast(0),
                        containerColor = Color.Transparent,
                        divider = {}
                    ) {
                        reactions.forEach { (emoji, users) ->
                            Tab(
                                selected = emoji == selectedEmoji,
                                onClick = { selectedEmoji = emoji }
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(emoji, fontSize = 20.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        users.size.toString(),
                                        color = Color.Gray,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // User list for selected emoji
                    reactions[selectedEmoji]?.forEach { user ->
                        ReactionUserRow(user = user)
                        Divider(modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

/**
 * User row in reaction details
 */
@Composable
fun ReactionUserRow(
    user: ReactionUser,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar placeholder
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(WhatsAppGreen.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = user.name.firstOrNull()?.uppercase() ?: "?",
                fontWeight = FontWeight.Bold,
                color = WhatsAppGreen
            )
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        Column {
            Text(
                text = user.name,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp
            )
            if (user.isCurrentUser) {
                Text(
                    text = "Tap to remove",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        }
    }
}

/**
 * Data class for reaction user info
 */
data class ReactionUser(
    val userId: String,
    val name: String,
    val photoUrl: String? = null,
    val isCurrentUser: Boolean = false
)

/**
 * Modifier extension for message bubble to support reactions
 * Adds long-press detection for showing reaction picker
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun Modifier.withReactionSupport(
    message: Message,
    currentUserId: String, // Reserved for user-specific gesture handling
    onShowReactionPicker: () -> Unit,
    onDoubleTap: () -> Unit
): Modifier {
    val haptics = LocalHapticFeedback.current
    
    return this.pointerInput(message.messageId) {
        detectTapGestures(
            onLongPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onShowReactionPicker()
            },
            onDoubleTap = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onDoubleTap()
            }
        )
    }
}

/**
 * Animated reaction added indicator
 * Shows floating emoji when someone reacts
 */
@Composable
fun ReactionAddedAnimation(
    emoji: String,
    visible: Boolean,
    onAnimationEnd: () -> Unit
) {
    var animationPlayed by remember { mutableStateOf(false) }
    
    LaunchedEffect(visible) {
        if (visible && !animationPlayed) {
            animationPlayed = true
            kotlinx.coroutines.delay(1000)
            onAnimationEnd()
            animationPlayed = false
        }
    }
    
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(initialScale = 0.5f) + fadeIn(),
        exit = scaleOut(targetScale = 2f) + fadeOut()
    ) {
        Text(
            text = emoji,
            fontSize = 48.sp,
            modifier = Modifier.padding(16.dp)
        )
    }
}
