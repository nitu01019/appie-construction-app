package com.relo.appie.presentation.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * GLASS UI THEME - Glassmorphism Design System
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Inspired by iOS glassmorphism and modern UI trends
 * Features: Frosted glass effects, blur backgrounds, subtle gradients
 */

// ═══════════════════════════════════════════════════════════════════════════════
// GLASS UI COLORS
// ═══════════════════════════════════════════════════════════════════════════════

// Glass Background Colors
val GlassBackground = Color(0xFF0F0F23)           // Deep dark blue-black
val GlassBackgroundLight = Color(0xFF1A1A2E)      // Slightly lighter
val GlassSurface = Color(0x40FFFFFF)              // 25% white - frosted effect
val GlassSurfaceLight = Color(0x20FFFFFF)         // 12% white - subtle frost
val GlassSurfaceDark = Color(0x60000000)          // 38% black - dark glass

// Glass Card Colors (with transparency)
val GlassCard = Color(0x30FFFFFF)                 // 19% white
val GlassCardHover = Color(0x40FFFFFF)            // 25% white on hover
val GlassCardBorder = Color(0x40FFFFFF)           // Border with glow

// Glass Accent Colors
val GlassAccentBlue = Color(0xFF60A5FA)           // Bright blue
val GlassAccentPurple = Color(0xFFA78BFA)         // Soft purple
val GlassAccentPink = Color(0xFFF472B6)           // Soft pink
val GlassAccentCyan = Color(0xFF22D3EE)           // Cyan/Teal
val GlassAccentGreen = Color(0xFF34D399)          // Emerald green
val GlassAccentOrange = Color(0xFFFB923C)         // Warm orange
val GlassAccentYellow = Color(0xFFFBBF24)         // Golden yellow

// Glass Text Colors
val GlassTextPrimary = Color(0xFFFFFFFF)          // Pure white
val GlassTextSecondary = Color(0xB3FFFFFF)        // 70% white
val GlassTextMuted = Color(0x80FFFFFF)            // 50% white
val GlassTextAccent = GlassAccentCyan             // Accent text

// Glass Status Colors
val GlassSuccess = Color(0xFF10B981)              // Emerald
val GlassWarning = Color(0xFFF59E0B)              // Amber
val GlassError = Color(0xFFEF4444)                // Red
val GlassInfo = Color(0xFF3B82F6)                 // Blue

// ═══════════════════════════════════════════════════════════════════════════════
// NEON UI COLORS
// ═══════════════════════════════════════════════════════════════════════════════

val NeonBackground = Color(0xFF0A0A0F)            // Almost black
val NeonSurface = Color(0xFF12121A)               // Dark surface
val NeonCard = Color(0xFF1A1A25)                  // Card background

// Neon Glow Colors
val NeonPink = Color(0xFFFF00FF)                  // Magenta
val NeonBlue = Color(0xFF00FFFF)                  // Cyan
val NeonPurple = Color(0xFF8B5CF6)                // Electric purple
val NeonGreen = Color(0xFF00FF00)                 // Lime green
val NeonOrange = Color(0xFFFF6B00)                // Electric orange

// ═══════════════════════════════════════════════════════════════════════════════
// MINIMAL UI COLORS
// ═══════════════════════════════════════════════════════════════════════════════

val MinimalBackground = Color(0xFFFAFAFA)         // Off-white
val MinimalSurface = Color(0xFFFFFFFF)            // Pure white
val MinimalCard = Color(0xFFFFFFFF)               // White cards
val MinimalCardShadow = Color(0x1A000000)         // Subtle shadow

val MinimalTextPrimary = Color(0xFF1A1A1A)        // Almost black
val MinimalTextSecondary = Color(0xFF6B7280)      // Gray
val MinimalAccent = Color(0xFF6366F1)             // Indigo accent
val MinimalBorder = Color(0xFFE5E7EB)             // Light gray border

// ═══════════════════════════════════════════════════════════════════════════════
// GRADIENT DEFINITIONS
// ═══════════════════════════════════════════════════════════════════════════════

// Glass Gradients
val GlassGradientPrimary = Brush.linearGradient(
    colors = listOf(
        Color(0xFF667EEA),
        Color(0xFF764BA2)
    )
)

val GlassGradientHeader = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF1A1A2E),
        Color(0xFF16213E),
        Color(0xFF0F0F23)
    )
)

val GlassGradientCard = Brush.linearGradient(
    colors = listOf(
        Color(0x30FFFFFF),
        Color(0x10FFFFFF)
    )
)

val GlassGradientAccent = Brush.linearGradient(
    colors = listOf(
        GlassAccentBlue,
        GlassAccentPurple,
        GlassAccentPink
    )
)

// Neon Gradients
val NeonGradientPink = Brush.linearGradient(
    colors = listOf(
        Color(0xFFFF00FF),
        Color(0xFF00FFFF)
    )
)

val NeonGradientPurple = Brush.linearGradient(
    colors = listOf(
        Color(0xFF8B5CF6),
        Color(0xFFEC4899)
    )
)

// ═══════════════════════════════════════════════════════════════════════════════
// GLASS EFFECT PARAMETERS
// ═══════════════════════════════════════════════════════════════════════════════

object GlassParams {
    const val BLUR_RADIUS = 20f
    const val CARD_ALPHA = 0.15f
    const val BORDER_WIDTH = 1f
    const val CORNER_RADIUS = 24
    const val CARD_ELEVATION = 0 // Glass cards don't use elevation
}
