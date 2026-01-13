package com.relo.appie.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Responsive Utilities for Auto-Adjustment
 * Ensures UI adapts to different screen sizes
 */

/**
 * Screen size categories
 */
enum class ScreenSize {
    COMPACT,  // < 360dp (small phones)
    MEDIUM,   // 360-400dp (normal phones)
    EXPANDED  // > 400dp (large phones/tablets)
}

/**
 * Get current screen size category
 */
@Composable
fun rememberScreenSize(): ScreenSize {
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp
    
    return remember(screenWidth) {
        when {
            screenWidth < 360 -> ScreenSize.COMPACT
            screenWidth < 400 -> ScreenSize.MEDIUM
            else -> ScreenSize.EXPANDED
        }
    }
}

/**
 * Get responsive padding based on screen size
 */
@Composable
fun responsivePadding(): Dp {
    val screenSize = rememberScreenSize()
    return when (screenSize) {
        ScreenSize.COMPACT -> 12.dp
        ScreenSize.MEDIUM -> 16.dp
        ScreenSize.EXPANDED -> 20.dp
    }
}

/**
 * Get responsive spacing between items
 */
@Composable
fun responsiveSpacing(): Dp {
    val screenSize = rememberScreenSize()
    return when (screenSize) {
        ScreenSize.COMPACT -> 8.dp
        ScreenSize.MEDIUM -> 12.dp
        ScreenSize.EXPANDED -> 16.dp
    }
}

/**
 * Get responsive card height
 */
@Composable
fun responsiveCardHeight(): Dp {
    val screenSize = rememberScreenSize()
    return when (screenSize) {
        ScreenSize.COMPACT -> 80.dp
        ScreenSize.MEDIUM -> 90.dp
        ScreenSize.EXPANDED -> 100.dp
    }
}

/**
 * Get responsive button height
 */
@Composable
fun responsiveButtonHeight(): Dp {
    val screenSize = rememberScreenSize()
    return when (screenSize) {
        ScreenSize.COMPACT -> 44.dp
        ScreenSize.MEDIUM -> 48.dp
        ScreenSize.EXPANDED -> 56.dp
    }
}

/**
 * Get responsive icon size
 */
@Composable
fun responsiveIconSize(): Dp {
    val screenSize = rememberScreenSize()
    return when (screenSize) {
        ScreenSize.COMPACT -> 20.dp
        ScreenSize.MEDIUM -> 24.dp
        ScreenSize.EXPANDED -> 28.dp
    }
}

/**
 * Get responsive font size for titles
 */
@Composable
fun responsiveTitleSize(): TextUnit {
    val screenSize = rememberScreenSize()
    return when (screenSize) {
        ScreenSize.COMPACT -> 18.sp
        ScreenSize.MEDIUM -> 20.sp
        ScreenSize.EXPANDED -> 24.sp
    }
}

/**
 * Get responsive font size for body text
 */
@Composable
fun responsiveBodySize(): TextUnit {
    val screenSize = rememberScreenSize()
    return when (screenSize) {
        ScreenSize.COMPACT -> 12.sp
        ScreenSize.MEDIUM -> 14.sp
        ScreenSize.EXPANDED -> 16.sp
    }
}

/**
 * Get screen width in Dp
 */
@Composable
fun screenWidthDp(): Dp {
    return LocalConfiguration.current.screenWidthDp.dp
}

/**
 * Get screen height in Dp
 */
@Composable
fun screenHeightDp(): Dp {
    return LocalConfiguration.current.screenHeightDp.dp
}

/**
 * Check if device is in landscape mode
 */
@Composable
fun isLandscape(): Boolean {
    val configuration = LocalConfiguration.current
    return configuration.screenWidthDp > configuration.screenHeightDp
}

/**
 * Get responsive horizontal card count for grids
 */
@Composable
fun responsiveColumnCount(): Int {
    val screenSize = rememberScreenSize()
    val isLandscape = isLandscape()
    
    return when {
        isLandscape && screenSize == ScreenSize.EXPANDED -> 3
        isLandscape || screenSize == ScreenSize.EXPANDED -> 2
        else -> 1
    }
}

/**
 * Calculate responsive width fraction for cards in a row
 */
@Composable
fun responsiveCardWidthFraction(): Float {
    val screenSize = rememberScreenSize()
    return when (screenSize) {
        ScreenSize.COMPACT -> 1f  // Full width
        ScreenSize.MEDIUM -> 0.48f  // Half width (2 cards)
        ScreenSize.EXPANDED -> 0.48f  // Half width (2 cards)
    }
}

/**
 * Get responsive min touch target size (accessibility)
 */
@Composable
fun minTouchTarget(): Dp = 48.dp  // Material Design minimum

/**
 * Calculate scaled Dp based on screen density
 */
@Composable
fun Dp.scaled(): Dp {
    // val density = LocalDensity.current // Unused
    val configuration = LocalConfiguration.current
    val scaleFactor = configuration.fontScale.coerceIn(0.85f, 1.3f)
    return (this.value * scaleFactor).dp
}
