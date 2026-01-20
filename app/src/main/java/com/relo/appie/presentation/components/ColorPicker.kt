package com.relo.appie.presentation.components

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * COLOR PICKER COMPONENTS - Beautiful, Smooth, Scalable
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 
 * A collection of color picker components for chat theme customization.
 * 
 * Features:
 * - Preset color palette with beautiful gradients
 * - Animated selection indicators
 * - Preview of selected colors
 * - Easy to extend with more colors
 * 
 * Scalability:
 * - Color palettes can be loaded from backend
 * - Hex colors stored as strings for easy serialization
 * - Optimized for smooth scrolling with many colors
 * ═══════════════════════════════════════════════════════════════════════════════════════
 */

// ═══════════════════════════════════════════════════════════════════════════════════════
// PRESET COLOR PALETTES
// ═══════════════════════════════════════════════════════════════════════════════════════

/**
 * Preset colors for sent message bubbles
 */
object BubbleColorPalette {
    
    val SENT_COLORS = listOf(
        "#DCF8C6" to "WhatsApp Green",
        "#E8F5E9" to "Light Green",
        "#C8E6C9" to "Soft Green",
        "#A5D6A7" to "Medium Green",
        "#81C784" to "Green",
        "#DDD6FE" to "Lavender",
        "#C4B5FD" to "Purple",
        "#A78BFA" to "Violet",
        "#FBCFE8" to "Pink",
        "#F9A8D4" to "Hot Pink",
        "#FDE68A" to "Yellow",
        "#FCD34D" to "Gold",
        "#FDBA74" to "Orange",
        "#FDA4AF" to "Coral",
        "#93C5FD" to "Sky Blue",
        "#60A5FA" to "Blue",
        "#22D3EE" to "Cyan",
        "#6EE7B7" to "Mint",
        "#F5F5F5" to "Light Gray",
        "#E2E8F0" to "Slate"
    )
    
    val RECEIVED_COLORS = listOf(
        "#FFFFFF" to "White",
        "#F9FAFB" to "Off White",
        "#F3F4F6" to "Light Gray",
        "#E5E7EB" to "Gray",
        "#FEF3C7" to "Cream",
        "#FFF7ED" to "Peach",
        "#FDF2F8" to "Blush",
        "#EDE9FE" to "Lavender",
        "#DBEAFE" to "Ice Blue",
        "#DCFCE7" to "Mint",
        "#334155" to "Dark Slate",
        "#1F2937" to "Charcoal"
    )
    
    val ACCENT_COLORS = listOf(
        "#075E54" to "WhatsApp Teal",
        "#128C7E" to "Teal",
        "#25D366" to "WhatsApp Green",
        "#10B981" to "Emerald",
        "#059669" to "Green",
        "#166534" to "Forest",
        "#7C3AED" to "Purple",
        "#6D28D9" to "Violet",
        "#DB2777" to "Pink",
        "#E11D48" to "Rose",
        "#D97706" to "Amber",
        "#EA580C" to "Orange",
        "#1D4ED8" to "Blue",
        "#0369A1" to "Sky Blue",
        "#0891B2" to "Cyan",
        "#374151" to "Gray"
    )
}

/**
 * Color picker dialog for selecting a single color
 */
@Composable
fun ColorPickerDialog(
    title: String,
    colors: List<Pair<String, String>>,
    selectedColor: String,
    onColorSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                // Title
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Color grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 300.dp)
                ) {
                    items(colors) { (colorHex, colorName) ->
                        ColorCircle(
                            colorHex = colorHex,
                            colorName = colorName,
                            isSelected = selectedColor.equals(colorHex, ignoreCase = true),
                            onClick = { onColorSelected(colorHex) }
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(20.dp))
                
                // Preview section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preview",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    // Preview bubble
                    Box(
                        modifier = Modifier
                            .size(width = 80.dp, height = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(parseColor(selectedColor))
                            .border(
                                width = 1.dp,
                                color = Color.Gray.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp)
                            )
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(onClick = { onDismiss() }) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

/**
 * Single color circle with selection indicator
 */
@Composable
private fun ColorCircle(
    colorHex: String,
    colorName: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val color = parseColor(colorHex)
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(200),
        label = "border_color"
    )
    
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .then(
                if (isSelected) {
                    Modifier
                        .border(3.dp, borderColor, CircleShape)
                        .padding(3.dp)
                } else Modifier
            )
            .shadow(if (isSelected) 4.dp else 1.dp, CircleShape)
            .background(color, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = colorName },
        contentAlignment = Alignment.Center
    ) {
        // Checkmark for selected
        if (isSelected) {
            Icon(
                Icons.Default.Check,
                contentDescription = "Selected $colorName",
                tint = if (isColorDark(color)) Color.White else Color.Black,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Inline color picker row for settings
 */
@Composable
fun ColorPickerRow(
    label: String,
    selectedColorHex: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge
        )
        
        // Color preview circle
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(parseColor(selectedColorHex))
                .border(1.dp, Color.Gray.copy(alpha = 0.3f), CircleShape)
        )
    }
}

/**
 * Parse hex color string to Compose Color
 */
private fun parseColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        Color.Gray
    }
}

/**
 * Check if a color is dark (for contrast)
 */
private fun isColorDark(color: Color): Boolean {
    val luminance = 0.299 * color.red + 0.587 * color.green + 0.114 * color.blue
    return luminance < 0.5
}
