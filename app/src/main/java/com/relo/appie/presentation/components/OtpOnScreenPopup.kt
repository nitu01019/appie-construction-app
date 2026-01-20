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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.data.notification.OtpNotification
import com.relo.appie.data.notification.OtpNotificationQueueManager
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OTP ON-SCREEN POPUP
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Displays OTP notification as an overlay on any screen.
 * 
 * BEHAVIOR:
 * 1. Appears at top of screen when new OTP arrives
 * 2. Shows companion name + OTP prominently
 * 3. Auto-dismisses after 2 SECONDS → moves to notification tray
 * 4. User can:
 *    - TAP to expand and keep on screen
 *    - SWIPE to dismiss immediately
 *    - COPY OTP with one tap
 * 5. Shows countdown timer for expiry
 * 
 * USAGE:
 * Place at root of your app's composable tree (in MainActivity or NavGraph)
 * 
 * @author Appiey Team
 * @since 1.0.0
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Composable
fun OtpOnScreenPopup(
    otp: OtpNotification?,
    onDismiss: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onView: (String) -> Unit, // Reserved for future use
    onKeepOnScreen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    
    // Animation states
    var offsetX by remember { mutableStateOf(0f) }
    var isExpanded by remember { mutableStateOf(false) }
    var showCopiedMessage by remember { mutableStateOf(false) }
    
    // Countdown timer for 2-second auto-dismiss
    var remainingAutoHideSeconds by remember { mutableStateOf(2) }
    var autoHideActive by remember { mutableStateOf(true) }
    
    // OTP expiry countdown
    var remainingExpiryTime by remember { mutableStateOf("5:00") }
    
    // Reset state when OTP changes
    LaunchedEffect(otp?.id) {
        if (otp != null) {
            offsetX = 0f
            isExpanded = false
            showCopiedMessage = false
            autoHideActive = true
            remainingAutoHideSeconds = 2
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    
    // Auto-hide countdown (2 seconds)
    LaunchedEffect(otp?.id, autoHideActive) {
        if (otp != null && autoHideActive) {
            remainingAutoHideSeconds = 2
            while (remainingAutoHideSeconds > 0 && autoHideActive) {
                delay(1000)
                if (autoHideActive) {
                    remainingAutoHideSeconds--
                }
            }
            // Time's up - will move to notification tray automatically via OtpNotificationQueueManager
        }
    }
    
    // OTP expiry countdown
    LaunchedEffect(otp?.id) {
        if (otp != null) {
            while (true) {
                remainingExpiryTime = otp.getFormattedRemainingTime()
                if (otp.isExpired()) break
                delay(1000)
            }
        }
    }
    
    AnimatedVisibility(
        visible = otp != null,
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
        otp?.let { notification ->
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
                                    onDismiss(notification.id)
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
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF1A237E), // Deep blue
                                        Color(0xFF3949AB)  // Lighter blue
                                    )
                                )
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
                                // Lock icon + Title
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = Color(0xFFFFD54F),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Login OTP Request",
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
                                            onDismiss(notification.id)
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
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = notification.companionName.firstOrNull()?.uppercase() ?: "?",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = notification.companionName,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = "wants to login to Appie",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            // OTP Display - Always visible and prominent
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.15f))
                                    .padding(vertical = 12.dp, horizontal = 16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "OTP Code",
                                            color = Color.White.copy(alpha = 0.7f),
                                            fontSize = 12.sp
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = notification.otp,
                                                color = Color(0xFFFFD54F), // Gold color
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 32.sp,
                                                letterSpacing = 4.sp
                                            )
                                        }
                                    }
                                    
                                    // Copy button
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        IconButton(
                                            onClick = {
                                                autoHideActive = false
                                                clipboardManager.setText(AnnotatedString(notification.otp))
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                showCopiedMessage = true
                                            },
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.2f))
                                        ) {
                                            Icon(
                                                imageVector = if (showCopiedMessage) Icons.Default.Check else Icons.Default.ContentCopy,
                                                contentDescription = "Copy OTP",
                                                tint = if (showCopiedMessage) Color(0xFF4CAF50) else Color.White
                                            )
                                        }
                                        if (showCopiedMessage) {
                                            Text(
                                                text = "Copied!",
                                                color = Color(0xFF4CAF50),
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            }
                            
                            // Reset copied message after 2 seconds
                            LaunchedEffect(showCopiedMessage) {
                                if (showCopiedMessage) {
                                    delay(2000)
                                    showCopiedMessage = false
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Expiry timer + Actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Expiry countdown
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Timer,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Expires in $remainingExpiryTime",
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontSize = 12.sp
                                    )
                                }
                                
                                // Keep visible button (stops auto-hide)
                                if (autoHideActive) {
                                    TextButton(
                                        onClick = {
                                            autoHideActive = false
                                            isExpanded = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onKeepOnScreen(notification.id)
                                        }
                                    ) {
                                        Text(
                                            text = "Keep Visible",
                                            color = Color(0xFFFFD54F),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                            
                            // Swipe hint
                            Text(
                                text = "← Swipe to dismiss →",
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 11.sp,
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
 * Wrapper composable that integrates with OtpNotificationQueueManager
 * Place this at the root of your app
 */
@Composable
fun OtpNotificationOverlay(
    queueManager: OtpNotificationQueueManager,
    modifier: Modifier = Modifier
) {
    val currentOtp by queueManager.currentOnScreenOtp.collectAsState()
    
    Box(modifier = modifier.fillMaxSize()) {
        // Your app content goes here (or this wraps around NavHost)
        
        // OTP Popup overlay at the top
        OtpOnScreenPopup(
            otp = currentOtp,
            onDismiss = { otpId ->
                queueManager.dismissOtp(otpId, markAsRead = true)
            },
            onView = { otpId ->
                queueManager.onOtpViewed(otpId)
            },
            onKeepOnScreen = { otpId ->
                queueManager.keepOnScreen(otpId)
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )
    }
}
