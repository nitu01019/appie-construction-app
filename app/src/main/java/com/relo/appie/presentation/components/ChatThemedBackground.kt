package com.relo.appie.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.data.local.preferences.ChatTheme
import com.relo.appie.data.local.preferences.ChatThemes
import com.relo.appie.data.local.preferences.WallpaperType
import com.relo.appie.presentation.ui.chat.ChatThemeViewModel

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * CHAT THEMED BACKGROUND
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 
 * A composable that provides themed background for chat screens.
 * Automatically applies wallpaper (solid, gradient, or pattern) based on user's theme selection.
 * 
 * Usage:
 * ```
 * ChatThemedBackground(chatId = projectId) {
 *     // Your chat content here
 * }
 * ```
 * 
 * Or use the stateless version with explicit theme:
 * ```
 * ChatThemedBackgroundStateless(theme = currentTheme) {
 *     // Your chat content here
 * }
 * ```
 * ═══════════════════════════════════════════════════════════════════════════════════════
 */

/**
 * Themed chat background with automatic theme loading
 * 
 * @param chatId Optional chat ID for per-chat themes (null = global theme)
 * @param modifier Modifier for the container
 * @param content Content to display on top of the themed background
 */
@Composable
fun ChatThemedBackground(
    chatId: String? = null,
    modifier: Modifier = Modifier,
    viewModel: ChatThemeViewModel = hiltViewModel(),
    content: @Composable BoxScope.() -> Unit
) {
    val theme by viewModel.currentTheme.collectAsStateWithLifecycle()
    
    // Initialize with chatId if provided
    androidx.compose.runtime.LaunchedEffect(chatId) {
        viewModel.initialize(chatId)
    }
    
    ChatThemedBackgroundStateless(
        theme = theme,
        modifier = modifier,
        content = content
    )
}

/**
 * Stateless themed chat background - use when you already have the theme
 * 
 * @param theme The ChatTheme to apply
 * @param modifier Modifier for the container
 * @param content Content to display on top of the themed background
 */
@Composable
fun ChatThemedBackgroundStateless(
    theme: ChatTheme,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val wallpaper = theme.wallpaper
    val primaryColor = wallpaper.getPrimaryColorValue()
    val secondaryColor = wallpaper.getSecondaryColorValue()
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                when (wallpaper.type) {
                    WallpaperType.GRADIENT -> {
                        Modifier.background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    primaryColor,
                                    secondaryColor ?: primaryColor
                                )
                            )
                        )
                    }
                    WallpaperType.SOLID, WallpaperType.PATTERN, WallpaperType.IMAGE -> {
                        Modifier.background(primaryColor)
                    }
                }
            )
    ) {
        // Pattern overlay if applicable
        if (wallpaper.type == WallpaperType.PATTERN && wallpaper.patternOpacity > 0) {
            ChatPatternOverlay(
                modifier = Modifier.fillMaxSize(),
                opacity = wallpaper.patternOpacity
            )
        }
        
        // Content
        content()
    }
}

/**
 * WhatsApp-style chat pattern overlay (subtle doodle pattern)
 */
@Composable
private fun ChatPatternOverlay(
    modifier: Modifier = Modifier,
    opacity: Float = 0.15f
) {
    // Simplified pattern overlay - gray tint
    // In production, replace with actual drawable pattern
    Box(
        modifier = modifier.background(
            Color.Gray.copy(alpha = opacity * 0.3f)
        )
    )
}

/**
 * Helper object to get theme colors for use in composables
 */
object ChatThemeColors {
    
    /**
     * Get sent bubble color from theme
     */
    fun getSentBubbleColor(theme: ChatTheme): Color {
        return theme.colorScheme.getSentBubbleColorValue()
    }
    
    /**
     * Get received bubble color from theme
     */
    fun getReceivedBubbleColor(theme: ChatTheme): Color {
        return theme.colorScheme.getReceivedBubbleColorValue()
    }
    
    /**
     * Get accent color (header, icons) from theme
     */
    fun getAccentColor(theme: ChatTheme): Color {
        return theme.colorScheme.getAccentColorValue()
    }
    
    /**
     * Get light accent color from theme
     */
    fun getAccentColorLight(theme: ChatTheme): Color {
        return theme.colorScheme.getAccentColorLightValue()
    }
    
    /**
     * Get text color on sent bubble
     */
    fun getTextOnSent(theme: ChatTheme): Color {
        return theme.colorScheme.getTextOnSentValue()
    }
    
    /**
     * Get text color on received bubble
     */
    fun getTextOnReceived(theme: ChatTheme): Color {
        return theme.colorScheme.getTextOnReceivedValue()
    }
    
    /**
     * Get wallpaper background color
     */
    fun getBackgroundColor(theme: ChatTheme): Color {
        return theme.wallpaper.getPrimaryColorValue()
    }
}

/**
 * Remember theme colors - useful for performance in lists
 */
data class RememberedThemeColors(
    val backgroundColor: Color,
    val sentBubbleColor: Color,
    val receivedBubbleColor: Color,
    val accentColor: Color,
    val accentColorLight: Color,
    val textOnSent: Color,
    val textOnReceived: Color
)

/**
 * Create remembered theme colors from a theme
 */
@Composable
fun rememberThemeColors(theme: ChatTheme): RememberedThemeColors {
    return androidx.compose.runtime.remember(theme) {
        RememberedThemeColors(
            backgroundColor = theme.wallpaper.getPrimaryColorValue(),
            sentBubbleColor = theme.colorScheme.getSentBubbleColorValue(),
            receivedBubbleColor = theme.colorScheme.getReceivedBubbleColorValue(),
            accentColor = theme.colorScheme.getAccentColorValue(),
            accentColorLight = theme.colorScheme.getAccentColorLightValue(),
            textOnSent = theme.colorScheme.getTextOnSentValue(),
            textOnReceived = theme.colorScheme.getTextOnReceivedValue()
        )
    }
}
