package com.relo.appie.presentation.ui.chat

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.data.local.preferences.ChatTheme
import com.relo.appie.data.local.preferences.ChatThemes
import com.relo.appie.data.local.preferences.WallpaperType
import com.relo.appie.presentation.components.ColorPickerDialog
import com.relo.appie.presentation.components.BubbleColorPalette

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * CHAT THEME SELECTION SCREEN - WhatsApp Style
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 
 * Features:
 * - Grid of theme previews showing wallpaper + bubble colors
 * - Animated selection indicator
 * - Smooth color transitions when applying theme
 * - "Chat color" and "Wallpaper" customization options
 * 
 * Architecture:
 * - Uses ChatThemeViewModel for state management
 * - Persists selection via ChatThemePreferences
 * - Can apply to global or per-chat basis
 * ═══════════════════════════════════════════════════════════════════════════════════════
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThemeScreen(
    chatId: String? = null,  // null = global theme, else per-chat theme
    onNavigateBack: () -> Unit,
    viewModel: ChatThemeViewModel = hiltViewModel()
) {
    val currentTheme by viewModel.currentTheme.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    
    // State for color picker dialogs
    var showSentColorPicker by remember { mutableStateOf(false) }
    var showReceivedColorPicker by remember { mutableStateOf(false) }
    var customSentColor by remember { mutableStateOf("#DCF8C6") }
    var customReceivedColor by remember { mutableStateOf("#FFFFFF") }
    
    // Initialize with chatId and current theme colors
    LaunchedEffect(chatId) {
        viewModel.initialize(chatId)
    }
    
    // Update custom colors when theme changes
    LaunchedEffect(currentTheme) {
        customSentColor = currentTheme.colorScheme.sentBubbleColor
        customReceivedColor = currentTheme.colorScheme.receivedBubbleColor
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "Chat theme",
                        fontWeight = FontWeight.SemiBold
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Section: Themes
            Text(
                text = "Themes",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
            
            // Theme Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(ChatThemes.ALL_THEMES) { theme ->
                    ThemePreviewCard(
                        theme = theme,
                        isSelected = currentTheme.id == theme.id,
                        onClick = {
                            viewModel.selectTheme(theme.id, chatId)
                        }
                    )
                }
            }
            
            // Description text
            Text(
                text = "The chat color and wallpaper will both change.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
            )
            
            Divider(color = MaterialTheme.colorScheme.outlineVariant)
            
            // Section: Customize
            Text(
                text = "Customize",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
            
            // Chat color option - Sent bubble
            CustomizeOption(
                icon = Icons.Default.ChatBubble,
                title = "Sent message color",
                colorPreview = customSentColor,
                onClick = { showSentColorPicker = true }
            )
            
            // Chat color option - Received bubble
            CustomizeOption(
                icon = Icons.Default.Chat,
                title = "Received message color",
                colorPreview = customReceivedColor,
                onClick = { showReceivedColorPicker = true }
            )
            
            // Wallpaper option
            CustomizeOption(
                icon = Icons.Default.Wallpaper,
                title = "Wallpaper",
                onClick = {
                    // Future: Open wallpaper picker
                }
            )
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // COLOR PICKER DIALOGS
    // ═══════════════════════════════════════════════════════════════════════════════
    
    // Sent bubble color picker
    if (showSentColorPicker) {
        ColorPickerDialog(
            title = "Sent Message Color",
            colors = BubbleColorPalette.SENT_COLORS,
            selectedColor = customSentColor,
            onColorSelected = { color ->
                customSentColor = color
                // Note: Custom color changes would need a custom theme system
                // For now, just update the preview
            },
            onDismiss = { showSentColorPicker = false }
        )
    }
    
    // Received bubble color picker
    if (showReceivedColorPicker) {
        ColorPickerDialog(
            title = "Received Message Color",
            colors = BubbleColorPalette.RECEIVED_COLORS,
            selectedColor = customReceivedColor,
            onColorSelected = { color ->
                customReceivedColor = color
                // Note: Custom color changes would need a custom theme system
                // For now, just update the preview
            },
            onDismiss = { showReceivedColorPicker = false }
        )
    }
    
    // Loading overlay
    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.3f)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    }
}

/**
 * Theme Preview Card - Shows mini chat preview with theme applied
 */
@Composable
private fun ThemePreviewCard(
    theme: ChatTheme,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val wallpaperColor = theme.wallpaper.getPrimaryColorValue()
    val secondaryColor = theme.wallpaper.getSecondaryColorValue()
    val sentBubbleColor = theme.colorScheme.getSentBubbleColorValue()
    val receivedBubbleColor = theme.colorScheme.getReceivedBubbleColorValue()
    
    // Animated border for selection
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) theme.colorScheme.getAccentColorValue() else Color.Transparent,
        animationSpec = tween(300),
        label = "border_color"
    )
    
    val borderWidth by animateColorAsState(
        targetValue = if (isSelected) Color.White else Color.Transparent,
        animationSpec = tween(300),
        label = "border_width"
    )
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(0.65f)
                .clip(RoundedCornerShape(12.dp))
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 3.dp,
                            color = theme.colorScheme.getAccentColorValue(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    } else Modifier
                )
                .shadow(
                    elevation = if (isSelected) 4.dp else 1.dp,
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable(onClick = onClick)
        ) {
            // Wallpaper background
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        when (theme.wallpaper.type) {
                            WallpaperType.GRADIENT -> {
                                Modifier.background(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            wallpaperColor,
                                            secondaryColor ?: wallpaperColor
                                        )
                                    )
                                )
                            }
                            else -> {
                                Modifier.background(wallpaperColor)
                            }
                        }
                    )
            ) {
                // WhatsApp-style pattern overlay (subtle doodles)
                if (theme.wallpaper.type == WallpaperType.PATTERN && theme.wallpaper.patternOpacity > 0) {
                    ChatPatternOverlay(
                        modifier = Modifier.fillMaxSize(),
                        opacity = theme.wallpaper.patternOpacity
                    )
                }
                
                // Mini chat bubbles preview
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    // Received bubble (left)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(18.dp)
                            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                            .background(receivedBubbleColor)
                    )
                    
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    // Sent bubble (right)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(18.dp)
                            .align(Alignment.End)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 2.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                            .background(sentBubbleColor)
                    )
                }
            }
            
            // Selection checkmark
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(theme.colorScheme.getAccentColorValue()),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/**
 * WhatsApp-style pattern overlay (simplified doodle pattern)
 */
@Composable
private fun ChatPatternOverlay(
    modifier: Modifier = Modifier,
    opacity: Float = 0.15f
) {
    // This is a simplified version - you can replace with actual pattern drawable
    Box(
        modifier = modifier
            .background(
                Color.Gray.copy(alpha = opacity * 0.3f)
            )
    )
}

/**
 * Customize option row (Chat color / Wallpaper)
 */
@Composable
private fun CustomizeOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    colorPreview: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        
        // Color preview circle
        if (colorPreview != null) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(
                        try {
                            Color(android.graphics.Color.parseColor(colorPreview))
                        } catch (e: Exception) {
                            Color.Gray
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = Color.Gray.copy(alpha = 0.3f),
                        shape = androidx.compose.foundation.shape.CircleShape
                    )
            )
        }
    }
}
