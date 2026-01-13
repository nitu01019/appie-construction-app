package com.relo.appie.presentation.ui.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// Splash Colors
private val DimBackground = Color(0xFFE8E8E8) // Dim/faded background
private val BrightWhite = Color(0xFFFFFFFF) // Bright circle
private val GlowPrimary = Color(0xFF6C63FF) // Purple glow for backlight
private val GlowSecondary = Color(0xFF00D9FF) // Cyan accent
private val TextDark = Color(0xFF1A1A2E)

/**
 * Premium Splash Screen for Appiey
 * 
 * Design:
 * - Dim/faded background everywhere
 * - Highlighted bright circle in center with backlit glow
 * - "Appiey" text BOLD inside the circle
 * - NO icon - just text
 * - Circle feels backlit from behind
 */
@Composable
fun SplashScreen(
    onSplashComplete: () -> Unit
) {
    var splashCompleted by remember { mutableStateOf(false) }
    
    // Animations
    val infiniteTransition = rememberInfiniteTransition(label = "splash")
    
    // Pulsing backlight glow
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )
    
    // Border shimmer effect
    val borderAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "borderAlpha"
    )
    
    // Content animations
    var showContent by remember { mutableStateOf(false) }
    val contentAlpha by animateFloatAsState(
        targetValue = if (showContent) 1f else 0f,
        animationSpec = tween(600, easing = EaseOutCubic),
        label = "contentAlpha"
    )
    
    val logoScale by animateFloatAsState(
        targetValue = if (showContent) 1f else 0.7f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "logoScale"
    )
    
    // Splash duration - 1.5 seconds
    LaunchedEffect(Unit) {
        showContent = true
        delay(1500)
        if (!splashCompleted) {
            splashCompleted = true
            onSplashComplete()
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DimBackground), // DIM background everywhere
        contentAlignment = Alignment.Center
    ) {
        // LAYER 1: Backlight glow BEHIND the circle (makes it feel backlit)
        Box(
            modifier = Modifier
                .size(300.dp)
                .scale(glowPulse)
                .blur(60.dp)
                .clip(CircleShape)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            GlowPrimary.copy(alpha = 0.5f),
                            GlowSecondary.copy(alpha = 0.3f),
                            Color.Transparent
                        )
                    )
                )
        )
        
        // LAYER 2: Secondary glow ring
        Box(
            modifier = Modifier
                .size(270.dp)
                .blur(40.dp)
                .clip(CircleShape)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            GlowSecondary.copy(alpha = 0.4f),
                            GlowPrimary.copy(alpha = 0.2f),
                            Color.Transparent
                        )
                    )
                )
        )
        
        // LAYER 3: Main HIGHLIGHTED circle - BRIGHT white, sharp
        Box(
            modifier = Modifier
                .size(220.dp)
                .graphicsLayer {
                    alpha = contentAlpha
                    scaleX = logoScale
                    scaleY = logoScale
                }
                .shadow(
                    elevation = 40.dp,
                    shape = CircleShape,
                    ambientColor = GlowPrimary.copy(alpha = 0.4f),
                    spotColor = GlowSecondary.copy(alpha = 0.3f)
                )
                .clip(CircleShape)
                .background(BrightWhite) // BRIGHT white circle
                .border(
                    width = 3.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            GlowPrimary.copy(alpha = borderAlpha),
                            GlowSecondary.copy(alpha = borderAlpha),
                            GlowPrimary.copy(alpha = borderAlpha * 0.6f)
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            // "Appiey" text - BOLD, centered, no icon
            Text(
                text = "Appiey",
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextDark,
                letterSpacing = 2.sp
            )
        }
        
        // Bottom branding (dim)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp)
                .graphicsLayer { alpha = contentAlpha * 0.6f }
        ) {
            Text(
                text = "Narsang Technologies",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextDark.copy(alpha = 0.4f),
                letterSpacing = 1.sp
            )
        }
    }
}
