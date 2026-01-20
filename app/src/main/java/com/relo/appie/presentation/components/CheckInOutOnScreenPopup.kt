package com.relo.appie.presentation.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.data.notification.CheckInOutNotification
import com.relo.appie.data.notification.CheckInOutNotificationQueueManager
import com.relo.appie.data.notification.CheckInOutType
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CHECK-IN/OUT ON-SCREEN POPUP
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Displays check-in/check-out notification as an overlay on any screen.
 * Similar to OtpOnScreenPopup but for attendance notifications.
 * 
 * BEHAVIOR:
 * 1. Appears at top of screen when companion checks in/out
 * 2. Shows companion name + location prominently
 * 3. Auto-dismisses after 2 SECONDS → moves to notification tray
 * 4. User can:
 *    - TAP to expand and keep on screen
 *    - SWIPE to dismiss immediately
 * 5. Shows different colors for check-in (green) vs check-out (orange)
 * 
 * USAGE:
 * Place at root of your app's composable tree (in MainActivity or NavGraph)
 * 
 * @author Appiey Team
 * @since 1.0.0
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Composable
fun CheckInOutOnScreenPopup(
    notification: CheckInOutNotification?,
    onDismiss: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onView: (String) -> Unit,
    onKeepOnScreen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    
    // Animation states
    var offsetX by remember { mutableStateOf(0f) }
    var isExpanded by remember { mutableStateOf(false) }
    
    // Countdown timer for 2-second auto-dismiss
    var remainingAutoHideSeconds by remember { mutableStateOf(2) }
    var autoHideActive by remember { mutableStateOf(true) }
    
    // Reset state when notification changes
    LaunchedEffect(notification?.id) {
        if (notification != null) {
            offsetX = 0f
            isExpanded = false
            autoHideActive = true
            remainingAutoHideSeconds = 2
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    
    // Auto-hide countdown (2 seconds)
    LaunchedEffect(notification?.id, autoHideActive) {
        if (notification != null && autoHideActive) {
            remainingAutoHideSeconds = 2
            while (remainingAutoHideSeconds > 0 && autoHideActive) {
                delay(1000)
                if (autoHideActive) {
                    remainingAutoHideSeconds--
                }
            }
            // Time's up - will move to notification tray automatically via CheckInOutNotificationQueueManager
        }
    }
    
    AnimatedVisibility(
        visible = notification != null,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        ) + fadeIn(),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(200)
        ) + fadeOut()
    ) {
        notification?.let { notif ->
            val isCheckIn = notif.type == CheckInOutType.CHECK_IN
            
            // Colors based on type
            val gradientColors = if (isCheckIn) {
                listOf(Color(0xFF1B5E20), Color(0xFF2E7D32)) // Green for check-in
            } else {
                listOf(Color(0xFFE65100), Color(0xFFF57C00)) // Orange for check-out
            }
            
            val accentColor = if (isCheckIn) Color(0xFF81C784) else Color(0xFFFFB74D)
            val icon = if (isCheckIn) Icons.Default.Login else Icons.Default.Logout
            val typeText = if (isCheckIn) "Check-In" else "Check-Out"
            
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .offset { IntOffset(offsetX.roundToInt(), 0) }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (kotlin.math.abs(offsetX) > 150) {
                                    // Swiped far enough - dismiss
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDismiss(notif.id)
                                } else {
                                    // Snap back
                                    offsetX = 0f
                                }
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                offsetX += dragAmount
                                // Cancel auto-hide when user interacts
                                autoHideActive = false
                            }
                        )
                    }
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.Transparent
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                brush = Brush.linearGradient(colors = gradientColors)
                            )
                            .padding(16.dp)
                    ) {
                        Column {
                            // Header row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Icon + Title
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = typeText,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                                
                                // Auto-hide countdown or Close button
                                if (autoHideActive && !isExpanded) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$remainingAutoHideSeconds",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onDismiss(notif.id)
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dismiss",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Companion info
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Avatar with initial
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = notif.companionName.firstOrNull()?.uppercase() ?: "?",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = notif.companionName,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 18.sp
                                    )
                                    if (notif.timeFormatted.isNotEmpty()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AccessTime,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.8f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = notif.timeFormatted,
                                                color = Color.White.copy(alpha = 0.9f),
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Location Display - Always visible and prominent
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.15f))
                                    .padding(vertical = 12.dp, horizontal = 16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Location",
                                            color = Color.White.copy(alpha = 0.7f),
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            text = notif.address.ifEmpty { "Location captured" },
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 14.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            
                            // Check-out specific info (hours worked, earnings)
                            if (!isCheckIn && (notif.hoursWorked.isNotEmpty() || notif.classification.isNotEmpty())) {
                                Spacer(modifier = Modifier.height(8.dp))
                                
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Classification badge
                                    if (notif.classification.isNotEmpty()) {
                                        val (badgeColor, badgeText) = when(notif.classification) {
                                            "FULL_DAY" -> Color(0xFF4CAF50) to "FULL DAY"
                                            "HALF_DAY" -> Color(0xFFFF9800) to "HALF DAY"
                                            else -> Color.Gray to notif.classification
                                        }
                                        
                                        Surface(
                                            color = badgeColor.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = badgeText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    
                                    // Hours worked
                                    if (notif.hoursWorked.isNotEmpty()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Timer,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.8f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "${notif.hoursWorked} hrs",
                                                color = Color.White.copy(alpha = 0.9f),
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    
                                    // Earnings
                                    if (notif.todayEarnings.isNotEmpty()) {
                                        Text(
                                            text = "₹${notif.todayEarnings}",
                                            color = accentColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Actions row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Time since
                                Text(
                                    text = notif.getTimeSince(),
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.sp
                                )
                                
                                // Keep visible button (stops auto-hide)
                                if (autoHideActive) {
                                    TextButton(
                                        onClick = {
                                            autoHideActive = false
                                            isExpanded = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onKeepOnScreen(notif.id)
                                        }
                                    ) {
                                        Text(
                                            text = "Keep Visible",
                                            color = accentColor,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                            
                            // Swipe hint
                            Text(
                                text = "← Swipe to dismiss →",
                                color = Color.White.copy(alpha = 0.4f),
                                fontSize = 10.sp,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Wrapper composable that integrates with CheckInOutNotificationQueueManager
 * Place this at the root of your app
 */
@Composable
fun CheckInOutNotificationOverlay(
    queueManager: CheckInOutNotificationQueueManager,
    modifier: Modifier = Modifier
) {
    val currentNotification by queueManager.currentOnScreenNotification.collectAsState()
    
    Box(modifier = modifier.fillMaxSize()) {
        // Your app content goes here (or this wraps around NavHost)
        
        // Check-In/Out Popup overlay at the top
        CheckInOutOnScreenPopup(
            notification = currentNotification,
            onDismiss = { notificationId ->
                queueManager.dismissNotification(notificationId, markAsRead = true)
            },
            onView = { notificationId ->
                queueManager.onNotificationViewed(notificationId)
            },
            onKeepOnScreen = { notificationId ->
                queueManager.keepOnScreen(notificationId)
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )
    }
}
