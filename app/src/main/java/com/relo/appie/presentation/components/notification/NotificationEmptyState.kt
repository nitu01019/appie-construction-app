package com.relo.appie.presentation.components.notification

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.domain.model.notification.NotificationGroupType

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION EMPTY STATE - Illustrated Empty States
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Beautiful empty states with:
 * - Animated illustrations
 * - Contextual messaging
 * - Bilingual support (English/Hindi)
 * ═══════════════════════════════════════════════════════════════════════════════
 */

private val PrimaryGreen = Color(0xFF075E54)
private val AccentGreen = Color(0xFF25D366)
private val TextSecondary = Color(0xFF5F6368)

@Composable
fun NotificationEmptyState(
    modifier: Modifier = Modifier,
    filterType: NotificationGroupType? = null
) {
    val (title, titleHindi, subtitle) = remember(filterType) {
        getEmptyStateContent(filterType)
    }
    
    // Floating animation
    val infiniteTransition = rememberInfiniteTransition(label = "empty_float")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float"
    )
    
    // Fade in animation
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { isVisible = true }
    
    val alpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(500),
        label = "alpha"
    )
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .alpha(alpha)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Animated illustration
        Box(
            modifier = Modifier
                .size(160.dp)
                .offset(y = floatOffset.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateIllustration(filterType = filterType)
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        // Title
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = PrimaryGreen,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(4.dp))
        
        // Hindi title
        Text(
            text = titleHindi,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = AccentGreen,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // Subtitle
        Text(
            text = subtitle,
            fontSize = 14.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Helpful tips
        EmptyStateTips(filterType = filterType)
    }
}

@Composable
private fun EmptyStateIllustration(filterType: NotificationGroupType?) {
    val infiniteTransition = rememberInfiniteTransition(label = "illustration")
    
    val ringScale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring"
    )
    
    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringAlpha"
    )
    
    Box(contentAlignment = Alignment.Center) {
        // Animated rings
        Canvas(
            modifier = Modifier
                .size(160.dp)
                .scale(ringScale)
                .alpha(ringAlpha)
        ) {
            drawCircle(
                color = AccentGreen,
                radius = size.minDimension / 2,
                style = Stroke(width = 2.dp.toPx())
            )
        }
        
        Canvas(
            modifier = Modifier
                .size(120.dp)
                .scale(ringScale * 0.9f)
                .alpha(ringAlpha * 1.5f)
        ) {
            drawCircle(
                color = AccentGreen,
                radius = size.minDimension / 2,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        
        // Main icon
        Surface(
            modifier = Modifier.size(80.dp),
            shape = androidx.compose.foundation.shape.CircleShape,
            color = AccentGreen.copy(alpha = 0.1f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when (filterType) {
                        NotificationGroupType.CHAT -> Icons.Default.Chat
                        NotificationGroupType.ATTENDANCE -> Icons.Default.Login
                        NotificationGroupType.OTP -> Icons.Default.Key
                        NotificationGroupType.PROJECT -> Icons.Default.Business
                        NotificationGroupType.WORKER -> Icons.Default.People
                        NotificationGroupType.SYSTEM -> Icons.Default.Info
                        null -> Icons.Outlined.Notifications
                    },
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = PrimaryGreen.copy(alpha = 0.7f)
                )
            }
        }
        
        // ZZZ animation for sleeping state
        if (filterType == null) {
            SleepingZAnimation(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 10.dp, y = (-10).dp)
            )
        }
    }
}

@Composable
private fun SleepingZAnimation(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "zzz")
    
    val alpha1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Restart
        ),
        label = "z1"
    )
    
    val offset1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -20f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Restart
        ),
        label = "zOffset1"
    )
    
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = "z",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AccentGreen.copy(alpha = alpha1),
            modifier = Modifier.offset(y = offset1.dp)
        )
        Text(
            text = "z",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AccentGreen.copy(alpha = alpha1 * 0.7f),
            modifier = Modifier.offset(y = (offset1 * 0.5f).dp)
        )
        Text(
            text = "z",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = AccentGreen.copy(alpha = alpha1 * 0.4f)
        )
    }
}

@Composable
private fun EmptyStateTips(filterType: NotificationGroupType?) {
    val tips = remember(filterType) {
        when (filterType) {
            NotificationGroupType.CHAT -> listOf(
                "Send a message in global chat to start conversations",
                "ग्लोबल चैट में संदेश भेजें"
            )
            NotificationGroupType.ATTENDANCE -> listOf(
                "Worker check-ins and check-outs will appear here",
                "श्रमिकों की उपस्थिति यहाँ दिखेगी"
            )
            NotificationGroupType.OTP -> listOf(
                "OTP requests from workers will appear here",
                "OTP अनुरोध यहाँ दिखेंगे"
            )
            NotificationGroupType.PROJECT -> listOf(
                "Project updates and milestones will appear here",
                "प्रोजेक्ट अपडेट यहाँ दिखेंगे"
            )
            NotificationGroupType.WORKER -> listOf(
                "Worker assignments and requests will appear here",
                "श्रमिक असाइनमेंट यहाँ दिखेंगे"
            )
            NotificationGroupType.SYSTEM -> listOf(
                "System alerts and reminders will appear here",
                "सिस्टम अलर्ट यहाँ दिखेंगे"
            )
            null -> listOf(
                "Worker check-ins, chat messages, and updates will appear here",
                "उपस्थिति और संदेश यहाँ दिखेंगे"
            )
        }
    }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = AccentGreen.copy(alpha = 0.05f)
        ),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tips.forEach { tip ->
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Default.LightbulbCircle,
                        contentDescription = null,
                        tint = AccentGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tip,
                        fontSize = 13.sp,
                        color = TextSecondary,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

private fun getEmptyStateContent(filterType: NotificationGroupType?): Triple<String, String, String> {
    return when (filterType) {
        NotificationGroupType.CHAT -> Triple(
            "No Chat Notifications",
            "कोई चैट सूचना नहीं",
            "New messages from global and project chats will appear here"
        )
        NotificationGroupType.ATTENDANCE -> Triple(
            "No Attendance Updates",
            "कोई उपस्थिति अपडेट नहीं",
            "Worker check-ins and check-outs will be shown here"
        )
        NotificationGroupType.OTP -> Triple(
            "No OTP Requests",
            "कोई OTP अनुरोध नहीं",
            "OTP verification requests from workers will appear here"
        )
        NotificationGroupType.PROJECT -> Triple(
            "No Project Updates",
            "कोई प्रोजेक्ट अपडेट नहीं",
            "Project milestones and updates will be shown here"
        )
        NotificationGroupType.WORKER -> Triple(
            "No Worker Notifications",
            "कोई श्रमिक सूचना नहीं",
            "Worker assignments and requests will appear here"
        )
        NotificationGroupType.SYSTEM -> Triple(
            "No System Notifications",
            "कोई सिस्टम सूचना नहीं",
            "System alerts and reminders will appear here"
        )
        null -> Triple(
            "All Caught Up!",
            "सब पढ़ लिया!",
            "You have no new notifications. Check back later for updates from your team."
        )
    }
}
