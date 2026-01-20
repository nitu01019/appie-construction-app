package com.relo.appie.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.presentation.theme.ThemeViewModel

@Composable
fun ThemeToggle(
    modifier: Modifier = Modifier,
    viewModel: ThemeViewModel = hiltViewModel()
) {
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    
    val rotation by animateFloatAsState(
        targetValue = if (isDarkMode) 180f else 0f,
        label = "Theme Rotation"
    )

    IconButton(
        onClick = { viewModel.toggleTheme() },
        modifier = modifier
    ) {
        if (isDarkMode) {
            Icon(
                imageVector = Icons.Default.DarkMode,
                contentDescription = "Switch to Light Mode",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.rotate(rotation)
            )
        } else {
            Icon(
                imageVector = Icons.Default.LightMode,
                contentDescription = "Switch to Dark Mode",
                tint = MaterialTheme.colorScheme.primary, // Sun usually yellow/primary
                modifier = Modifier.rotate(rotation)
            )
        }
    }
}
