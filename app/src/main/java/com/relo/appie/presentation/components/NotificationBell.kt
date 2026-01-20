package com.relo.appie.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.data.local.preferences.NotificationCachePreferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION BELL COMPONENT - Bell icon with badge count
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * A reusable notification bell icon that:
 * - Shows unread notification count as badge
 * - Animates when new notifications arrive
 * - Can be used in any top bar across the app
 * 
 * Usage:
 * NotificationBell(
 *     unreadCount = 5,
 *     onClick = { /* Navigate to notification center */ }
 * )
 * ═══════════════════════════════════════════════════════════════════════════════
 */

@Composable
fun NotificationBell(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = Color.White,
    badgeColor: Color = Color(0xFFEF4444), // Red
    badgeTextColor: Color = Color.White
) {
    // Animation for new notifications
    val hasUnread = unreadCount > 0
    
    // Subtle pulse animation when there are unread notifications
    val infiniteTransition = rememberInfiniteTransition(label = "bell_pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (hasUnread) 1.1f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        // Bell Icon
        Icon(
            imageVector = if (hasUnread) Icons.Filled.Notifications else Icons.Outlined.Notifications,
            contentDescription = "Notifications",
            tint = iconTint,
            modifier = Modifier
                .size(26.dp)
                .scale(if (hasUnread) scale else 1f)
        )
        
        // Badge with count
        if (hasUnread) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(if (unreadCount > 9) 20.dp else 18.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                    color = badgeTextColor,
                    fontSize = if (unreadCount > 9) 9.sp else 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Notification Bell with automatic state from NotificationCachePreferences
 * This version automatically observes the unread count from the cache
 */
@Composable
fun NotificationBellWithCache(
    notificationCache: NotificationCachePreferences,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = Color.White,
    badgeColor: Color = Color(0xFFEF4444),
    badgeTextColor: Color = Color.White
) {
    val unreadCount by notificationCache.unreadCount.collectAsStateWithLifecycle(initialValue = 0)
    
    NotificationBell(
        unreadCount = unreadCount,
        onClick = onClick,
        modifier = modifier,
        iconTint = iconTint,
        badgeColor = badgeColor,
        badgeTextColor = badgeTextColor
    )
}

/**
 * Preview-friendly notification bell with static count
 */
@Composable
fun NotificationBellPreview() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .background(Color(0xFF1C1C24))
            .padding(16.dp)
    ) {
        // No notifications
        NotificationBell(
            unreadCount = 0,
            onClick = {}
        )
        
        // Few notifications
        NotificationBell(
            unreadCount = 3,
            onClick = {}
        )
        
        // Many notifications
        NotificationBell(
            unreadCount = 25,
            onClick = {}
        )
        
        // Too many
        NotificationBell(
            unreadCount = 150,
            onClick = {}
        )
    }
}
