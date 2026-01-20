package com.relo.appie.presentation.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.data.notification.ChatNotification
import com.relo.appie.data.notification.ChatType
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════
 * WHATSAPP-STYLE TABLET CHAT NOTIFICATION POPUP
 * ═══════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * DESIGN: Ultra-compact floating tablet popup (exactly like WhatsApp/Telegram heads-up)
 * 
 * VISUAL STYLE:
 * - Small rounded pill shape with shadow
 * - Slides from top with spring bounce
 * - Shows: Avatar + Sender + Message preview (single line)
 * - Auto-dismiss after 3 seconds
 * - Swipe left/right to dismiss immediately
 * - TAP → Navigates directly to the specific chat
 * 
 * WORKS FOR:
 * - Manager: Receives notifications from companions in project chats
 * - Companion: Receives notifications from manager/other companions
 * 
 * SCALABILITY (Handles Millions of Users):
 * - Lightweight composable with efficient state management
 * - Single notification at a time (queued via ChatNotificationManager)
 * - Offline queue system via NotificationCachePreferences
 * - No heavy operations in UI thread
 * - Batched Firestore listeners for real-time updates
 * 
 * OFFLINE HANDLING:
 * - Notifications queued when app is background/offline
 * - FCM delivers push notification
 * - On app open, queued notifications shown one by one
 * - Badge count persists locally
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════
 */
// 🚀 Premium easing for smooth animations
private val NotificationEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
private val NotificationExitEasing = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)

@Composable
fun ChatNotificationPopup(
    notification: ChatNotification?,
    onDismiss: (String) -> Unit,
    onTap: (String) -> Unit,
    onView: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = notification != null,
        // 🚀 SMOOTH RIGHT-TO-LEFT SLIDE - Premium WhatsApp/iOS style
        enter = slideInHorizontally(
            initialOffsetX = { fullWidth -> fullWidth }, // Slide from RIGHT
            animationSpec = tween(
                durationMillis = 320,
                easing = NotificationEasing
            )
        ) + fadeIn(
            animationSpec = tween(
                durationMillis = 200,
                delayMillis = 50
            )
        ),
        // 🚀 SMOOTH EXIT TO RIGHT - Dismiss animation
        exit = slideOutHorizontally(
            targetOffsetX = { fullWidth -> fullWidth }, // Slide to RIGHT
            animationSpec = tween(
                durationMillis = 250,
                easing = NotificationExitEasing
            )
        ) + fadeOut(
            animationSpec = tween(durationMillis = 150)
        ),
        modifier = modifier
    ) {
        notification?.let { notif ->
            ChatNotificationCard(
                notification = notif,
                onDismiss = { onDismiss(notif.messageId) },
                onTap = { onTap(notif.messageId) },
                onView = { onView(notif.messageId) }
            )
        }
    }
}

@Composable
private fun ChatNotificationCard(
    notification: ChatNotification,
    onDismiss: () -> Unit,
    onTap: () -> Unit,
    onView: () -> Unit
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    val dismissThreshold = 150f
    @Suppress("UNUSED_VARIABLE") val density = LocalDensity.current
    
    // Countdown animation (3 seconds)
    var countdownProgress by remember { mutableFloatStateOf(1f) }
    
    LaunchedEffect(notification.messageId) {
        onView()
        countdownProgress = 1f
        // Animate countdown
        animate(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = tween(3000, easing = LinearEasing)
        ) { value, _ ->
            countdownProgress = value
        }
    }
    
    // Gradient colors based on chat type
    val gradientColors = when (notification.chatType) {
        ChatType.PROJECT -> listOf(Color(0xFF43A047), Color(0xFF2E7D32))
        ChatType.DIRECT -> listOf(Color(0xFF7B1FA2), Color(0xFF6A1B9A))
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════
    // WHATSAPP-STYLE ULTRA-COMPACT TABLET POPUP
    // Floating pill that slides from top - exactly like WhatsApp heads-up notification
    // ═══════════════════════════════════════════════════════════════════════════════════
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .offset { IntOffset(offsetX.roundToInt(), 0) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (offsetX.absoluteValue > dismissThreshold) {
                            onDismiss()
                        } else {
                            offsetX = 0f
                        }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        offsetX += dragAmount
                    }
                )
            }
            .clickable { onTap() }
            .shadow(4.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp), // WhatsApp-style rounded pill
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        // Thin countdown progress bar at top (almost invisible track)
        LinearProgressIndicator(
            progress = countdownProgress,
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
            color = gradientColors[0],
            trackColor = Color.LightGray.copy(alpha = 0.2f)
        )
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 10.dp, vertical = 8.dp), // Ultra-compact padding
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Small circular avatar with gradient
            Box(
                modifier = Modifier
                    .size(36.dp) // Smaller avatar for tablet look
                    .clip(CircleShape)
                    .background(Brush.linearGradient(gradientColors)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = notification.senderName.firstOrNull()?.uppercase() ?: "?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            
            Spacer(modifier = Modifier.width(10.dp))
            
            // Message content - compact tablet style
            Column(modifier = Modifier.weight(1f)) {
                // Line 1: Sender + Project name + Time
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = notification.senderName,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (notification.chatType == ChatType.PROJECT && !notification.chatName.isNullOrEmpty()) {
                            Text(
                                text = " • ${notification.chatName}",
                                fontSize = 12.sp,
                                color = gradientColors[0],
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = notification.getFormattedTime(),
                        fontSize = 10.sp,
                        color = Color.Gray
                    )
                }
                
                // Line 2: Message preview (single line)
                Text(
                    text = when {
                        notification.isImage -> "📷 Photo"
                        notification.isVoice -> "🎤 Voice message"
                        else -> notification.messagePreview
                    },
                    fontSize = 13.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            
            // Chevron icon
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = "Open",
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(16.dp),
                tint = Color.LightGray
            )
        }
    }
}

/**
 * Unread badge composable for navigation icons
 */
@Composable
fun UnreadBadge(
    count: Int,
    modifier: Modifier = Modifier
) {
    if (count > 0) {
        Box(
            modifier = modifier
                .size(if (count > 99) 24.dp else 18.dp)
                .clip(CircleShape)
                .background(Color.Red),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (count > 99) "99+" else count.toString(),
                color = Color.White,
                fontSize = if (count > 99) 9.sp else 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Chat icon with badge for bottom navigation or app bar
 */
@Composable
fun ChatIconWithBadge(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        IconButton(onClick = onClick) {
            Icon(
                Icons.Default.Chat,
                contentDescription = "Chat",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        
        if (unreadCount > 0) {
            UnreadBadge(
                count = unreadCount,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = 4.dp)
            )
        }
    }
}
