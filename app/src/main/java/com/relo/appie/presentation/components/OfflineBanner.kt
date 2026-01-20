package com.relo.appie.presentation.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.util.ConnectionQuality
import com.relo.appie.util.ConnectionType
import com.relo.appie.util.NetworkStateManager
import kotlinx.coroutines.delay

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OFFLINE BANNER COMPONENT - Real-time network status indicator
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Features:
 * - Animated appearance/disappearance
 * - Shows offline warning with icon
 * - Auto-hides when back online (with brief "Back Online" message)
 * - Connection quality indicator
 * 
 * Usage:
 * ```kotlin
 * @Inject lateinit var networkManager: NetworkStateManager
 * 
 * // In your screen
 * Column {
 *     OfflineBanner(networkManager = networkManager)
 *     // ... rest of content
 * }
 * ```
 */

// Colors
private val OfflineRed = Color(0xFFE53935)
private val OfflineRedDark = Color(0xFFB71C1C)
private val OnlineGreen = Color(0xFF4CAF50)
private val WarningOrange = Color(0xFFFF9800)

/**
 * Offline Banner - Shows when device is offline
 */
@Composable
fun OfflineBanner(
    networkManager: NetworkStateManager,
    modifier: Modifier = Modifier
) {
    val isOnline by networkManager.isOnline.collectAsStateWithLifecycle()
    val connectionType by networkManager.connectionType.collectAsStateWithLifecycle()
    val connectionQuality by networkManager.connectionQuality.collectAsStateWithLifecycle()
    
    // Track previous online state for "Back Online" message
    var wasOffline by remember { mutableStateOf(false) }
    var showBackOnline by remember { mutableStateOf(false) }
    
    // Show "Back Online" briefly when reconnected
    LaunchedEffect(isOnline) {
        if (isOnline && wasOffline) {
            showBackOnline = true
            delay(2000) // Show for 2 seconds
            showBackOnline = false
        }
        wasOffline = !isOnline
    }
    
    AnimatedVisibility(
        visible = !isOnline || showBackOnline,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        if (showBackOnline) {
            BackOnlineBanner()
        } else {
            OfflineWarningBanner(connectionType)
        }
    }
    
    // Show poor connection warning
    AnimatedVisibility(
        visible = isOnline && connectionQuality == ConnectionQuality.POOR && !showBackOnline,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        PoorConnectionBanner()
    }
}

/**
 * Offline warning banner - Red gradient
 */
@Composable
private fun OfflineWarningBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(OfflineRed, OfflineRedDark)
                )
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        // Animated wifi-off icon
        val infiniteTransition = rememberInfiniteTransition(label = "offline_pulse")
        val alpha by infiniteTransition.animateFloat(
            initialValue = 0.6f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(800),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alpha"
        )
        
        Icon(
            imageVector = Icons.Default.WifiOff,
            contentDescription = "Offline",
            tint = Color.White.copy(alpha = alpha),
            modifier = Modifier.size(18.dp)
        )
        
        Spacer(modifier = Modifier.width(8.dp))
        
        Text(
            text = "You're offline • Using cached data",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Offline warning with connection type info
 * @param connectionType Connection type (reserved for future use - show connection details)
 */
@Suppress("UNUSED_PARAMETER")
@Composable
private fun OfflineWarningBanner(connectionType: ConnectionType) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(OfflineRed, OfflineRedDark)
                )
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "offline_pulse")
        val alpha by infiniteTransition.animateFloat(
            initialValue = 0.6f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(800),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alpha"
        )
        
        Icon(
            imageVector = Icons.Default.WifiOff,
            contentDescription = "Offline",
            tint = Color.White.copy(alpha = alpha),
            modifier = Modifier.size(18.dp)
        )
        
        Spacer(modifier = Modifier.width(8.dp))
        
        Text(
            text = "You're offline • Using cached data",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Back online success banner - Green
 */
@Composable
private fun BackOnlineBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(OnlineGreen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Wifi,
            contentDescription = "Online",
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
        
        Spacer(modifier = Modifier.width(8.dp))
        
        Text(
            text = "Back online • Syncing data...",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Poor connection warning banner - Orange
 */
@Composable
private fun PoorConnectionBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(WarningOrange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.SignalWifi4Bar,
            contentDescription = "Poor Connection",
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
        
        Spacer(modifier = Modifier.width(8.dp))
        
        Text(
            text = "Poor connection • Some features may be slow",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Compact offline indicator - Can be placed in TopAppBar
 */
@Composable
fun OfflineIndicator(
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !isOnline,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(OfflineRed.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = "Offline",
                tint = OfflineRed,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Connection quality badge - Shows WiFi/Cellular with quality
 */
@Composable
fun ConnectionQualityBadge(
    connectionType: ConnectionType,
    connectionQuality: ConnectionQuality,
    modifier: Modifier = Modifier
) {
    val (icon, color) = when {
        connectionType == ConnectionType.NONE -> Icons.Default.WifiOff to Color.Gray
        connectionQuality == ConnectionQuality.EXCELLENT -> Icons.Default.SignalWifi4Bar to OnlineGreen
        connectionQuality == ConnectionQuality.GOOD -> Icons.Default.NetworkWifi3Bar to OnlineGreen
        connectionQuality == ConnectionQuality.MODERATE -> Icons.Default.NetworkWifi2Bar to WarningOrange
        connectionQuality == ConnectionQuality.POOR -> Icons.Default.NetworkWifi1Bar to OfflineRed
        else -> Icons.Default.Wifi to Color.Gray
    }
    
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.1f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "Connection",
            tint = color,
            modifier = Modifier.size(14.dp)
        )
        
        if (connectionType != ConnectionType.NONE) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = when (connectionType) {
                    ConnectionType.WIFI -> "WiFi"
                    ConnectionType.CELLULAR -> "Mobile"
                    ConnectionType.ETHERNET -> "Ethernet"
                    else -> ""
                },
                color = color,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
