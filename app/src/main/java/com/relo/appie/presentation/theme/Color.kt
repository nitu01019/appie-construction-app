package com.relo.appie.presentation.theme

import androidx.compose.ui.graphics.Color

// ================================================================
// Custom Color Palette - Elegant Purple/Lavender Theme
// ================================================================

// Primary Palette
val Parchment = Color(0xFFefe9e7)       // Light cream - backgrounds
val Lavender = Color(0xFFdae0f2)        // Light blue/lavender - cards
val PetalFrost = Color(0xFFf9cff2)      // Light pink - accents
val DeepPurple = Color(0xFF52154e)      // Dark purple - primary actions
val DeepNavy = Color(0xFF111344)        // Very dark blue - text/headers

// Primary - Deep Purple
val Primary = DeepPurple
val PrimaryDark = Color(0xFF3a0f38)
val PrimaryLight = Color(0xFF6b2066)

// Secondary - Deep Navy
val Secondary = DeepNavy
val SecondaryLight = Color(0xFF2a2c5a)

// Accent Colors (using palette variations)
val Success = Color(0xFF4CAF50)
val Warning = Color(0xFFFF9800)
val Error = Color(0xFFF44336)
val Info = Color(0xFF2196F3)

// Neutral Colors
val White = Color(0xFFFFFFFF)
val LightGray = Parchment
val MediumGray = Color(0xFFE0E0E0)
val DarkGray = Color(0xFF757575)
val Black = Color(0xFF212121)

// Category Colors - based on palette
val Category1 = Lavender
val Category2 = PetalFrost
val Category3 = DeepPurple.copy(alpha = 0.7f)
val Category4 = DeepNavy.copy(alpha = 0.8f)
val Category5 = Color(0xFF8E7CC3)  // Medium purple
val Category6 = Color(0xFFB39DDB)  // Light purple

// Legacy category colors for charts
val Category7 = Color(0xFFAB47BC)
val Category8 = Color(0xFF26C6DA)
val Category9 = Color(0xFF8D6E63)

// Light Theme - White/Parchment background
val Background = Color(0xFFFFFFFF)          // Pure white
val Surface = Color(0xFFFFFFFF)             // White cards
val SurfaceVariant = Parchment              // Cream for subtle surfaces
val OnPrimary = Color(0xFFFFFFFF)
val OnSecondary = Color(0xFFFFFFFF)
val OnBackground = DeepNavy
val OnSurface = DeepNavy
val OnError = Color(0xFFFFFFFF)

// Card colors
val CardBackground = Color(0xFFFFFFFF)
val CardBackgroundSecondary = Lavender.copy(alpha = 0.3f)
val CardBackgroundAccent = PetalFrost.copy(alpha = 0.3f)

// Dark Theme
val BackgroundDark = DeepNavy
val SurfaceDark = Color(0xFF1E1E2E)
val OnPrimaryDark = Color(0xFFFFFFFF)
val OnSecondaryDark = Color(0xFFFFFFFF)
val OnBackgroundDark = Parchment
val OnSurfaceDark = Parchment
val OnErrorDark = Color(0xFF000000)

// Gradient Colors for backgrounds
val GradientStart = DeepNavy
val GradientMid = DeepPurple
val GradientEnd = Color(0xFF2a1a4d)  // Dark purple-navy blend
