package com.relo.appie.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * WHATSAPP-STYLE TYPING INDICATOR - Smooth Wavy Dots Animation
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * OPTIMIZED for smooth 60fps animation:
 * - Single rememberInfiniteTransition shared across all dots
 * - Uses graphicsLayer for hardware-accelerated transforms
 * - Sine wave for natural, fluid motion
 */

/**
 * Typing indicator with "X is typing..." text + wavy dots
 * Used in GLOBAL CHAT - shows name above dots
 */
@Composable
fun TypingIndicator(
    typingText: String,
    modifier: Modifier = Modifier,
    bubbleColor: Color = Color.White,
    dotColor: Color = Color(0xFF25D366), // WhatsApp green
    textColor: Color = Color(0xFF25D366)
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        // "X is typing..." text above
        Text(
            text = typingText,
            fontSize = 12.sp,
            color = textColor,
            fontStyle = FontStyle.Italic,
            modifier = Modifier.padding(start = 12.dp, bottom = 2.dp)
        )
        
        // Typing bubble with wavy dots
        Card(
            shape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            ),
            colors = CardDefaults.cardColors(containerColor = bubbleColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.padding(start = 4.dp)
        ) {
            WavyDotsRow(
                dotColor = dotColor,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }
    }
}

/**
 * Dots-only typing indicator (no text, no bubble)
 * Used in PROJECT CHAT - minimal, just the animated dots
 */
@Composable
fun TypingDotsOnly(
    modifier: Modifier = Modifier,
    dotColor: Color = Color(0xFF25D366),
    dotSize: Dp = 8.dp
) {
    WavyDotsRow(
        dotColor = dotColor,
        dotSize = dotSize,
        modifier = modifier
    )
}

/**
 * Typing bubble with wavy dots inside (optional sender name)
 * Used in message lists
 */
@Composable
fun TypingBubble(
    senderName: String? = null,
    modifier: Modifier = Modifier,
    bubbleColor: Color = Color.White,
    dotColor: Color = Color.Gray
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            ),
            colors = CardDefaults.cardColors(containerColor = bubbleColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
            modifier = Modifier.widthIn(max = 80.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Sender name (optional)
                if (senderName != null) {
                    Text(
                        text = senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF128C7E), // WhatsApp teal
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                
                // Wavy dots
                WavyDotsRow(dotColor = dotColor)
            }
        }
    }
}

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CORE WAVY DOTS ROW - Shared animation, hardware accelerated
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Composable
private fun WavyDotsRow(
    dotColor: Color,
    modifier: Modifier = Modifier,
    dotSize: Dp = 8.dp,
    dotSpacing: Dp = 5.dp
) {
    // Single infinite transition for all dots - more efficient
    val infiniteTransition = rememberInfiniteTransition(label = "wavy_dots")
    
    // Single animation value that drives all dots with phase offset
    val animationProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1200,  // Full wave cycle
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_progress"
    )
    
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(dotSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Three dots with phase offset for wave effect
        WavyDot(dotColor, dotSize, animationProgress, phaseOffset = 0f)
        WavyDot(dotColor, dotSize, animationProgress, phaseOffset = 0.7f)
        WavyDot(dotColor, dotSize, animationProgress, phaseOffset = 1.4f)
    }
}

/**
 * Single wavy dot - uses sine wave for smooth natural motion
 * Hardware accelerated via graphicsLayer
 */
@Composable
private fun WavyDot(
    dotColor: Color,
    dotSize: Dp,
    animationProgress: Float,
    phaseOffset: Float
) {
    // Calculate Y offset using sine wave (smooth, natural motion)
    val yOffset = remember(animationProgress, phaseOffset) {
        sin(animationProgress + phaseOffset) * 5f  // 5dp amplitude
    }
    
    // Calculate alpha for subtle pulse effect
    val alpha = remember(animationProgress, phaseOffset) {
        0.5f + (sin(animationProgress + phaseOffset) + 1f) * 0.25f  // Range: 0.5 to 1.0
    }
    
    Box(
        modifier = Modifier
            .size(dotSize)
            .graphicsLayer {
                // Hardware accelerated transforms
                translationY = yOffset
                this.alpha = alpha
            }
            .background(color = dotColor, shape = CircleShape)
    )
}

