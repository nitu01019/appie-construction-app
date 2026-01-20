package com.relo.appie.presentation.components.notification

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION ANIMATIONS - Smooth UI Transitions
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Industry-level animation utilities for notifications:
 * - Slide-in entrance animations
 * - Fade animations
 * - Staggered list animations
 * - Parallax scroll effects
 * - Pulse animations for new items
 * - Smooth dismiss animations
 * ═══════════════════════════════════════════════════════════════════════════════
 */

/**
 * Animation specs used throughout the notification system
 */
object NotificationAnimationSpecs {
    // Entrance animation duration
    const val ENTRANCE_DURATION = 300
    const val EXIT_DURATION = 250
    const val STAGGER_DELAY = 50
    
    // Spring specs for smooth animations
    val smoothSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow
    )
    
    val quickSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
    
    val bounceSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessLow
    )
    
    // Tween specs
    val smoothTween = tween<Float>(
        durationMillis = ENTRANCE_DURATION,
        easing = FastOutSlowInEasing
    )
    
    val quickTween = tween<Float>(
        durationMillis = 150,
        easing = LinearOutSlowInEasing
    )
}

/**
 * Slide-in animation from right for notification items
 */
@Composable
fun SlideInFromRight(
    visible: Boolean,
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(
            initialOffsetX = { fullWidth -> fullWidth },
            animationSpec = tween(
                durationMillis = NotificationAnimationSpecs.ENTRANCE_DURATION,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing
            )
        ) + fadeIn(
            animationSpec = tween(
                durationMillis = NotificationAnimationSpecs.ENTRANCE_DURATION,
                delayMillis = delayMillis
            )
        ),
        exit = slideOutHorizontally(
            targetOffsetX = { fullWidth -> -fullWidth },
            animationSpec = tween(
                durationMillis = NotificationAnimationSpecs.EXIT_DURATION,
                easing = FastOutLinearInEasing
            )
        ) + fadeOut()
    ) {
        content()
    }
}

/**
 * Slide-in animation from bottom with fade
 */
@Composable
fun SlideInFromBottom(
    visible: Boolean,
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { fullHeight -> fullHeight / 2 },
            animationSpec = tween(
                durationMillis = NotificationAnimationSpecs.ENTRANCE_DURATION,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing
            )
        ) + fadeIn(
            animationSpec = tween(
                durationMillis = NotificationAnimationSpecs.ENTRANCE_DURATION,
                delayMillis = delayMillis
            )
        ),
        exit = slideOutVertically(
            targetOffsetY = { fullHeight -> fullHeight / 2 },
            animationSpec = tween(NotificationAnimationSpecs.EXIT_DURATION)
        ) + fadeOut()
    ) {
        content()
    }
}

/**
 * Staggered entrance animation for list items
 */
@Composable
fun StaggeredListItem(
    index: Int,
    visible: Boolean,
    content: @Composable () -> Unit
) {
    val delay = index * NotificationAnimationSpecs.STAGGER_DELAY
    
    SlideInFromRight(
        visible = visible,
        delayMillis = delay,
        content = content
    )
}

/**
 * Scale and fade animation for new notifications
 */
@Composable
fun ScaleInAnimation(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            initialScale = 0.8f,
            animationSpec = NotificationAnimationSpecs.smoothSpring
        ) + fadeIn(),
        exit = scaleOut(
            targetScale = 0.8f,
            animationSpec = tween(NotificationAnimationSpecs.EXIT_DURATION)
        ) + fadeOut()
    ) {
        content()
    }
}

/**
 * Pulse animation modifier for unread notifications
 */
@Composable
fun Modifier.pulseAnimation(
    enabled: Boolean,
    minScale: Float = 1f,
    maxScale: Float = 1.02f
): Modifier {
    if (!enabled) return this
    
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = minScale,
        targetValue = maxScale,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    
    return this.scale(scale)
}

/**
 * Glow animation modifier for highlighted notifications
 */
@Composable
fun Modifier.glowAnimation(
    enabled: Boolean,
    minAlpha: Float = 0.7f,
    maxAlpha: Float = 1f
): Modifier {
    if (!enabled) return this
    
    val infiniteTransition = rememberInfiniteTransition(label = "glow")
    val alpha by infiniteTransition.animateFloat(
        initialValue = minAlpha,
        targetValue = maxAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )
    
    return this.alpha(alpha)
}

/**
 * Parallax scroll effect modifier
 */
@Composable
fun Modifier.parallaxEffect(
    scrollOffset: Float,
    parallaxFactor: Float = 0.5f
): Modifier {
    return this.graphicsLayer {
        translationY = scrollOffset * parallaxFactor
    }
}

/**
 * Swipe to dismiss animation wrapper
 * Supports both left and right swipe directions
 */
@Composable
fun SwipeToDismissAnimation(
    onDismiss: () -> Unit,
    dismissThreshold: Float = 0.25f,
    content: @Composable () -> Unit
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var isDismissed by remember { mutableStateOf(false) }
    
    val animatedOffsetX by animateFloatAsState(
        targetValue = if (isDismissed) -1000f else offsetX,
        animationSpec = if (isDismissed) {
            tween(NotificationAnimationSpecs.EXIT_DURATION)
        } else {
            spring(stiffness = Spring.StiffnessMedium)
        },
        finishedListener = {
            if (isDismissed) onDismiss()
        },
        label = "swipe_offset"
    )
    
    val alpha by animateFloatAsState(
        targetValue = if (isDismissed) 0f else 1f - (kotlin.math.abs(offsetX) / 500f).coerceIn(0f, 0.5f),
        label = "swipe_alpha"
    )
    
    Box(
        modifier = Modifier
            .offset { IntOffset(animatedOffsetX.roundToInt(), 0) }
            .alpha(alpha)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (kotlin.math.abs(offsetX) > size.width * dismissThreshold) {
                            isDismissed = true
                        } else {
                            offsetX = 0f
                        }
                    },
                    onDragCancel = { offsetX = 0f },
                    onVerticalDrag = { _, _ ->
                        // Only handle horizontal swipes here if needed
                    }
                )
            }
    ) {
        content()
    }
}

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * SWIPEABLE NOTIFICATION ITEM - Industry-grade swipe-to-dismiss
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Features:
 * - Swipe left to delete (red background)
 * - Swipe right to snooze (orange background) - optional
 * - Smooth spring animations
 * - Haptic feedback ready
 * - Background reveal with icons
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Composable
fun SwipeableNotificationItem(
    onDismiss: () -> Unit,
    onSnooze: (() -> Unit)? = null,
    enableSnooze: Boolean = true,
    dismissThresholdFraction: Float = 0.4f,
    content: @Composable () -> Unit
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    var isSnoozed by remember { mutableStateOf(false) }
    var cardWidth by remember { mutableFloatStateOf(1f) }
    
    // Calculate swipe progress for background reveal
    val swipeProgress = (offsetX / cardWidth).coerceIn(-1f, 1f)
    val isSwipingLeft = offsetX < 0
    val isSwipingRight = offsetX > 0
    
    // Animate the offset
    val animatedOffsetX by animateFloatAsState(
        targetValue = when {
            isDismissing -> -cardWidth * 1.5f
            isSnoozed -> cardWidth * 1.5f
            else -> offsetX
        },
        animationSpec = if (isDismissing || isSnoozed) {
            tween(250, easing = FastOutSlowInEasing)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        },
        finishedListener = {
            if (isDismissing) onDismiss()
            if (isSnoozed) onSnooze?.invoke()
        },
        label = "swipe_offset"
    )
    
    // Background alpha based on swipe distance
    val backgroundAlpha by animateFloatAsState(
        targetValue = kotlin.math.abs(swipeProgress).coerceIn(0f, 1f),
        animationSpec = tween(100),
        label = "bg_alpha"
    )
    
    // Scale down slightly when swiping
    val scale by animateFloatAsState(
        targetValue = if (isDismissing || isSnoozed) 0.9f else 1f - (kotlin.math.abs(swipeProgress) * 0.05f),
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "scale"
    )
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.scaleX = scale
                this.scaleY = scale
            }
    ) {
        // Background with delete/snooze indicators
        SwipeBackground(
            isSwipingLeft = isSwipingLeft,
            isSwipingRight = isSwipingRight && enableSnooze,
            alpha = backgroundAlpha,
            modifier = Modifier.matchParentSize()
        )
        
        // Foreground content
        Box(
            modifier = Modifier
                .offset { IntOffset(animatedOffsetX.roundToInt(), 0) }
                .pointerInput(Unit) {
                    cardWidth = size.width.toFloat()
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                // Swipe left past threshold = delete
                                offsetX < -cardWidth * dismissThresholdFraction -> {
                                    isDismissing = true
                                }
                                // Swipe right past threshold = snooze (if enabled)
                                offsetX > cardWidth * dismissThresholdFraction && enableSnooze && onSnooze != null -> {
                                    isSnoozed = true
                                }
                                else -> {
                                    offsetX = 0f
                                }
                            }
                        },
                        onDragCancel = { offsetX = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            // Allow right swipe only if snooze is enabled
                            val newOffset = offsetX + dragAmount
                            offsetX = if (enableSnooze && onSnooze != null) {
                                newOffset
                            } else {
                                newOffset.coerceAtMost(0f) // Only allow left swipe
                            }
                        }
                    )
                }
        ) {
            content()
        }
    }
}

/**
 * Expand/collapse animation for notification groups
 */
@Composable
fun ExpandCollapseAnimation(
    expanded: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        ) + fadeIn(animationSpec = tween(200)),
        exit = shrinkVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ) + fadeOut(animationSpec = tween(150))
    ) {
        content()
    }
}

/**
 * Badge count animation
 */
@Composable
fun AnimatedBadgeCount(
    count: Int,
    content: @Composable (Int) -> Unit
) {
    var previousCount by remember { mutableIntStateOf(count) }
    val animatedCount by animateIntAsState(
        targetValue = count,
        animationSpec = tween(300),
        label = "badge_count"
    )
    
    val scale by animateFloatAsState(
        targetValue = if (count != previousCount) 1.2f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        finishedListener = { previousCount = count },
        label = "badge_scale"
    )
    
    Box(modifier = Modifier.scale(scale)) {
        content(animatedCount)
    }
}

/**
 * Shake animation for attention-grabbing
 */
@Composable
fun Modifier.shakeAnimation(
    enabled: Boolean,
    intensity: Float = 10f
): Modifier {
    if (!enabled) return this
    
    val infiniteTransition = rememberInfiniteTransition(label = "shake")
    val shakeOffset by infiniteTransition.animateFloat(
        initialValue = -intensity,
        targetValue = intensity,
        animationSpec = infiniteRepeatable(
            animation = tween(100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shake_offset"
    )
    
    return this.offset { IntOffset(shakeOffset.roundToInt(), 0) }
}

/**
 * Background revealed during swipe gestures
 * Shows delete icon (red) for left swipe, snooze icon (orange) for right swipe
 */
@Composable
private fun SwipeBackground(
    isSwipingLeft: Boolean,
    isSwipingRight: Boolean,
    alpha: Float,
    modifier: Modifier = Modifier
) {
    val backgroundColor = when {
        isSwipingLeft -> Color(0xFFEF4444) // Red for delete
        isSwipingRight -> Color(0xFFF59E0B) // Orange for snooze
        else -> Color.Transparent
    }
    
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(backgroundColor.copy(alpha = alpha * 0.9f))
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = if (isSwipingLeft) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSwipingLeft) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = Color.White.copy(alpha = alpha),
                    modifier = Modifier.size(28.dp)
                )
            } else if (isSwipingRight) {
                Icon(
                    imageVector = Icons.Default.Snooze,
                    contentDescription = "Snooze",
                    tint = Color.White.copy(alpha = alpha),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
