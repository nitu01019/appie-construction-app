package com.relo.appie.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Glassmorphism Card Component
 * Creates a frosted glass effect with blur and transparency
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.15f)
        )
    ) {
        Box(
            modifier = Modifier
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.25f),
                            Color.White.copy(alpha = 0.10f)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                content = content
            )
        }
    }
}

/**
 * Glassmorphism Surface with border glow
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = Color.White.copy(alpha = 0.12f),
        shadowElevation = 8.dp,
        tonalElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.2f),
                            Color.White.copy(alpha = 0.05f)
                        )
                    )
                ),
            content = content
        )
    }
}

/**
 * Animated gradient background with floating orbs
 */
@Composable
fun AnimatedGradientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bg_animation")
    
    // Animate gradient colors
    val animatedOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gradient_offset"
    )
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1a237e),  // Deep indigo
                        Color(0xFF0d47a1),  // Deep blue
                        Color(0xFF006064),  // Teal
                        Color(0xFF004d40)   // Dark teal
                    ),
                    start = Offset(animatedOffset, 0f),
                    end = Offset(animatedOffset + 500f, 1000f)
                )
            )
    ) {
        // Floating orbs
        FloatingOrbs()
        content()
    }
}

/**
 * Floating animated orbs for background decoration
 */
@Composable
private fun FloatingOrbs() {
    val orbs = remember {
        List(6) {
            FloatingOrb(
                initialX = Random.nextFloat(),
                initialY = Random.nextFloat(),
                size = Random.nextFloat() * 100 + 50,
                color = listOf(
                    Color(0xFF7C4DFF).copy(alpha = 0.15f),
                    Color(0xFF448AFF).copy(alpha = 0.12f),
                    Color(0xFF00E5FF).copy(alpha = 0.10f),
                    Color(0xFF69F0AE).copy(alpha = 0.12f),
                    Color(0xFFFF80AB).copy(alpha = 0.10f),
                    Color(0xFFFFD740).copy(alpha = 0.08f)
                )[it % 6],
                speed = Random.nextFloat() * 0.5f + 0.2f
            )
        }
    }
    
    val infiniteTransition = rememberInfiniteTransition(label = "orbs")
    
    orbs.forEachIndexed { index, orb ->
        val animatedX by infiniteTransition.animateFloat(
            initialValue = orb.initialX,
            targetValue = orb.initialX + 0.1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = (5000 / orb.speed).toInt(),
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_x_$index"
        )
        
        val animatedY by infiniteTransition.animateFloat(
            initialValue = orb.initialY,
            targetValue = orb.initialY + 0.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = (7000 / orb.speed).toInt(),
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_y_$index"
        )
        
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = orb.color,
                radius = orb.size,
                center = Offset(
                    x = (animatedX * size.width) % size.width,
                    y = (animatedY * size.height) % size.height
                )
            )
        }
    }
}

private data class FloatingOrb(
    val initialX: Float,
    val initialY: Float,
    val size: Float,
    val color: Color,
    val speed: Float
)

/**
 * Premium gradient card with animated border
 */
@Composable
fun PremiumGlassCard(
    modifier: Modifier = Modifier,
    gradientColors: List<Color> = listOf(
        Color(0xFF667eea),
        Color(0xFF764ba2)
    ),
    content: @Composable ColumnScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "card_glow")
    
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )
    
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = gradientColors.map { it.copy(alpha = glowAlpha) }
                )
            )
            .padding(1.dp)
    ) {
        Card(
            shape = RoundedCornerShape(19.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF1E1E2E).copy(alpha = 0.85f)
            )
        ) {
            Box(
                modifier = Modifier
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    content = content
                )
            }
        }
    }
}

/**
 * Pulsing glow effect for icons/buttons
 */
@Composable
fun PulsingGlow(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    
    Box(modifier = modifier) {
        // Glow behind
        Box(
            modifier = Modifier
                .matchParentSize()
                .blur(20.dp)
                .background(color.copy(alpha = alpha), CircleShape)
        )
        content()
    }
}

/**
 * Wave animation at bottom of screen
 */
@Composable
fun AnimatedWaves(
    modifier: Modifier = Modifier,
    waveColor: Color = Color.White.copy(alpha = 0.1f)
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waves")
    
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(100.dp)
    ) {
        val width = size.width
        val height = size.height
        
        for (i in 0..3) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, height)
                
                for (x in 0..width.toInt() step 10) {
                    val angle = Math.toRadians((x + phase + i * 30).toDouble())
                    val y = height - 30 - (sin(angle) * 20 * (i + 1)).toFloat()
                    lineTo(x.toFloat(), y)
                }
                
                lineTo(width, height)
                close()
            }
            
            drawPath(
                path = path,
                color = waveColor.copy(alpha = 0.05f * (4 - i))
            )
        }
    }
}
