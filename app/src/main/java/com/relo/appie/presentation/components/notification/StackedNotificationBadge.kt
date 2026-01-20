package com.relo.appie.presentation.components.notification

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.relo.appie.domain.model.notification.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * STACKED NOTIFICATION BADGE - Visual Stacking with Count
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Displays notification badges with visual stacking effect:
 * - Multiple cards stacked behind each other
 * - Count badge with animation
 * - Tap to expand
 * ═══════════════════════════════════════════════════════════════════════════════
 */

private val BadgeRed = Color(0xFFEF4444)
private val PrimaryGreen = Color(0xFF075E54)
private val AccentGreen = Color(0xFF25D366)

@Composable
fun StackedNotificationBadge(
    stackedInfo: StackedNotificationInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasNotifications = stackedInfo.count > 0
    
    // Pulse animation for new notifications
    val infiniteTransition = rememberInfiniteTransition(label = "badge_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (hasNotifications) 1.05f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    
    Box(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        if (hasNotifications) {
            // Stacked cards effect (back to front)
            if (stackedInfo.count >= 3) {
                StackedCard(
                    offsetX = 6.dp.value,
                    offsetY = 6.dp.value,
                    scale = 0.85f,
                    alpha = 0.3f,
                    groupType = stackedInfo.groupType
                )
            }
            
            if (stackedInfo.count >= 2) {
                StackedCard(
                    offsetX = 3.dp.value,
                    offsetY = 3.dp.value,
                    scale = 0.92f,
                    alpha = 0.6f,
                    groupType = stackedInfo.groupType
                )
            }
            
            // Main card
            MainBadgeCard(
                stackedInfo = stackedInfo,
                scale = pulseScale,
                onClick = onClick
            )
            
            // Count badge
            if (stackedInfo.count > 1) {
                CountBadge(
                    count = stackedInfo.count,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-8).dp)
                        .zIndex(10f)
                )
            }
        } else {
            // Empty state
            EmptyBadgeCard(groupType = stackedInfo.groupType)
        }
    }
}

@Composable
private fun StackedCard(
    offsetX: Float,
    offsetY: Float,
    scale: Float,
    alpha: Float,
    groupType: NotificationGroupType
) {
    val (_, color, _) = getGroupColors(groupType)
    
    Card(
        modifier = Modifier
            .size(56.dp)
            .graphicsLayer {
                translationX = offsetX
                translationY = offsetY
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.3f))
    ) {}
}

@Composable
private fun MainBadgeCard(
    stackedInfo: StackedNotificationInfo,
    scale: Float,
    onClick: () -> Unit
) {
    val (icon, iconColor, bgColor) = getGroupColors(stackedInfo.groupType)
    // Note: latestNotification available for future preview text feature
    @Suppress("UNUSED_VARIABLE") val latestNotification = stackedInfo.previewNotifications.firstOrNull()
    
    Card(
        modifier = Modifier
            .size(56.dp)
            .scale(scale)
            .shadow(4.dp, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stackedInfo.groupType.displayName,
                tint = iconColor,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun EmptyBadgeCard(groupType: NotificationGroupType) {
    val (icon, iconColor, _) = getGroupColors(groupType)
    
    Card(
        modifier = Modifier.size(56.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Gray.copy(alpha = 0.1f))
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = groupType.displayName,
                tint = iconColor.copy(alpha = 0.4f),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun CountBadge(
    count: Int,
    modifier: Modifier = Modifier
) {
    AnimatedBadgeCount(count = count) { animatedCount ->
        Box(
            modifier = modifier
                .size(if (animatedCount > 9) 24.dp else 20.dp)
                .clip(CircleShape)
                .background(BadgeRed),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (animatedCount > 99) "99+" else animatedCount.toString(),
                color = Color.White,
                fontSize = if (animatedCount > 9) 9.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun NotificationBadgeRow(
    stackedInfoList: List<StackedNotificationInfo>,
    onGroupClick: (NotificationGroupType) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        stackedInfoList.forEach { stackedInfo ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StackedNotificationBadge(
                    stackedInfo = stackedInfo,
                    onClick = { onGroupClick(stackedInfo.groupType) }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stackedInfo.groupType.displayName,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
fun CompactNotificationBadges(
    totalUnread: Int,
    groupsWithUnread: List<NotificationGroupType>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(PrimaryGreen.copy(alpha = 0.1f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Show icons for groups with unread
        groupsWithUnread.take(3).forEach { groupType ->
            val (icon, color, _) = getGroupColors(groupType)
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
        }
        
        if (groupsWithUnread.size > 3) {
            Text(
                text = "+${groupsWithUnread.size - 3}",
                fontSize = 10.sp,
                color = Color.Gray
            )
        }
        
        Spacer(modifier = Modifier.width(4.dp))
        
        // Total count badge
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(BadgeRed)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (totalUnread > 99) "99+" else totalUnread.toString(),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun getGroupColors(groupType: NotificationGroupType): Triple<ImageVector, Color, Color> {
    return when (groupType) {
        NotificationGroupType.ATTENDANCE -> Triple(
            Icons.Default.Login, Color(0xFF1E8E3E), Color(0xFFE8F5E9)
        )
        NotificationGroupType.CHAT -> Triple(
            Icons.Default.Chat, Color(0xFF25D366), Color(0xFFE8F5E9)
        )
        NotificationGroupType.OTP -> Triple(
            Icons.Default.Key, Color(0xFFF57C00), Color(0xFFFFF3E0)
        )
        NotificationGroupType.PROJECT -> Triple(
            Icons.Default.Business, Color(0xFF7B1FA2), Color(0xFFF3E5F5)
        )
        NotificationGroupType.WORKER -> Triple(
            Icons.Default.People, Color(0xFF1E88E5), Color(0xFFE3F2FD)
        )
        NotificationGroupType.SYSTEM -> Triple(
            Icons.Default.Notifications, Color(0xFF5F6368), Color(0xFFF5F5F5)
        )
    }
}
