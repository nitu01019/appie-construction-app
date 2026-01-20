package com.relo.appie.presentation.ui.dashboard

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.presentation.components.rememberSafeClickHandler
import com.relo.appie.presentation.components.rememberSmoothFlingBehavior
import com.relo.appie.presentation.components.RealtimeNotificationListener
import com.relo.appie.presentation.components.OtpNotificationCard
import com.relo.appie.presentation.components.NotificationBell
import com.relo.appie.presentation.theme.*
import com.relo.appie.util.rememberHapticFeedback

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NEON UI DASHBOARD SCREEN
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Cyberpunk-inspired neon glow dashboard with animated borders,
 * glowing icons, and electric color accents.
 */

// Neon Colors
private val NeonPink = Color(0xFFFF00FF)
private val NeonCyan = Color(0xFF00FFFF)
private val NeonPurple = Color(0xFF8B5CF6)
private val NeonGreen = Color(0xFF39FF14)
private val NeonOrange = Color(0xFFFF6B00)
private val NeonYellow = Color(0xFFFFFF00)
private val NeonBlue = Color(0xFF00BFFF)
private val NeonRed = Color(0xFFFF073A)

private val NeonBackground = Color(0xFF0A0A0F)
private val NeonSurface = Color(0xFF12121A)
private val NeonCard = Color(0xFF1A1A25)
private val NeonTextPrimary = Color.White
private val NeonTextSecondary = Color(0xFFB0B0B0)

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NEON UI DASHBOARD SCREEN - V2.0 SMOOTH & OPTIMIZED
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * 🚀 OPTIMIZATIONS:
 * - Smooth 120fps scrolling with optimized fling behavior
 * - Haptic feedback on all interactions
 * - GPU-accelerated graphics layers
 * - Efficient recomposition with stable keys
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeonDashboardScreen(
    userProfile: UserProfile?,
    totalProjects: Int,
    runningProjects: Int,
    completedProjects: Int,
    totalWorkers: Int,
    activeWorkers: Int,
    totalExpenses: Double,
    monthlyIncome: Double,
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToExpenses: () -> Unit,
    onNavigateToIncome: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToCompanionMap: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToNotifications: () -> Unit = {},
    notificationCount: Int = 0,
    onMenuClick: () -> Unit
) {
    // 🚀 Safe click handler to prevent multiple rapid clicks
    val safeClick = rememberSafeClickHandler()
    
    // 📳 Haptic feedback for premium feel
    val haptic = rememberHapticFeedback()
    
    // 🚀 Smooth scroll state with position retention
    val listState = rememberLazyListState()
    
    Scaffold(
        topBar = {
            NeonTopBar(
                userProfile = userProfile,
                onMenuClick = { haptic.light(); onMenuClick() },
                onProfileClick = { haptic.light(); onNavigateToProfile() },
                onNotificationsClick = { haptic.light(); onNavigateToNotifications() },
                notificationCount = notificationCount
            )
        },
        containerColor = NeonBackground
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(NeonBackground)
                .padding(paddingValues)
                .graphicsLayer { clip = true },
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            flingBehavior = rememberSmoothFlingBehavior()
        ) {
            // ═══════════════════════════════════════════════════════════════════════════════
            // REALTIME NOTIFICATIONS - Manager receives check-in/out notifications instantly
            // ═══════════════════════════════════════════════════════════════════════════════
            item(key = "realtime_notifications") {
                val contractorId = userProfile?.id ?: userProfile?.userId ?: ""
                if (contractorId.isNotEmpty()) {
                    RealtimeNotificationListener(contractorId = contractorId)
                }
            }
            
            // OTP Notification Card (for worker login requests)
            item(key = "otp_notifications") {
                val contractorId = userProfile?.id ?: userProfile?.userId ?: ""
                if (contractorId.isNotEmpty()) {
                    OtpNotificationCard(contractorId = contractorId)
                }
            }
            
            // Neon Welcome Banner
            item(key = "welcome") {
                NeonWelcomeBanner(
                    userName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "Manager",
                    totalProjects = totalProjects,
                    activeWorkers = activeWorkers
                )
            }
            
            // Quick Actions with neon glow
            item(key = "quick_actions_header") {
                NeonSectionHeader(title = "⚡ QUICK ACCESS")
            }
            
            item(key = "quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    NeonIconButton(
                        icon = Icons.Default.Business,
                        label = "Projects",
                        glowColor = NeonCyan,
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToProjects() } }
                    )
                    NeonIconButton(
                        icon = Icons.Default.People,
                        label = "Workers",
                        glowColor = NeonPink,
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToCompanions() } }
                    )
                    NeonIconButton(
                        icon = Icons.Default.CheckCircle,
                        label = "Attendance",
                        glowColor = NeonGreen,
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToAttendance() } }
                    )
                    NeonIconButton(
                        icon = Icons.Default.BarChart,
                        label = "Reports",
                        glowColor = NeonOrange,
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToReports() } }
                    )
                }
            }
            
            // Stats Section
            item(key = "stats_header") {
                NeonSectionHeader(title = "📊 SYSTEM STATUS")
            }
            
            // Stats Row 1
            item(key = "stats_row1") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NeonStatCard(
                        icon = Icons.Default.Business,
                        title = "PROJECTS",
                        value = totalProjects.toString(),
                        subtitle = "$runningProjects active",
                        glowColor = NeonCyan,
                        modifier = Modifier.weight(1f),
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToProjects() } }
                    )
                    NeonStatCard(
                        icon = Icons.Default.People,
                        title = "WORKERS",
                        value = totalWorkers.toString(),
                        subtitle = "$activeWorkers online",
                        glowColor = NeonPink,
                        modifier = Modifier.weight(1f),
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToCompanions() } }
                    )
                }
            }
            
            // Stats Row 2
            item(key = "stats_row2") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NeonStatCard(
                        icon = Icons.Default.Receipt,
                        title = "EXPENSES",
                        value = formatNeonAmount(totalExpenses),
                        subtitle = "This month",
                        glowColor = NeonRed,
                        modifier = Modifier.weight(1f),
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToExpenses() } }
                    )
                    NeonStatCard(
                        icon = Icons.Default.TrendingUp,
                        title = "INCOME",
                        value = formatNeonAmount(monthlyIncome),
                        subtitle = "This month",
                        glowColor = NeonGreen,
                        modifier = Modifier.weight(1f),
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToIncome() } }
                    )
                }
            }
            
            // Progress Section
            item(key = "progress") {
                NeonProgressCard(
                    completed = completedProjects,
                    running = runningProjects,
                    total = totalProjects
                )
            }
            
            // Management Grid
            item(key = "management_header") {
                NeonSectionHeader(title = "🔧 CONTROL PANEL")
            }
            
            item(key = "management") {
                NeonManagementCard(
                    onNavigateToExpenses = { safeClick.onClick { haptic.light(); onNavigateToExpenses() } },
                    onNavigateToIncome = { safeClick.onClick { haptic.light(); onNavigateToIncome() } },
                    onNavigateToReports = { safeClick.onClick { haptic.light(); onNavigateToReports() } },
                    onNavigateToChat = { safeClick.onClick { haptic.light(); onNavigateToChat() } },
                    onNavigateToCompanionMap = { safeClick.onClick { haptic.light(); onNavigateToCompanionMap() } },
                    onNavigateToReminders = { safeClick.onClick { haptic.light(); onNavigateToReminders() } }
                )
            }
            
            // Bottom spacing
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

/**
 * Neon Top Bar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NeonTopBar(
    userProfile: UserProfile?,
    onMenuClick: () -> Unit,
    onProfileClick: () -> Unit,
    onNotificationsClick: () -> Unit = {},
    notificationCount: Int = 0
) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "⚡",
                    fontSize = 22.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "DASHBOARD",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeonCyan,
                    letterSpacing = 2.sp
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .border(1.dp, NeonCyan, CircleShape)
                        .background(NeonSurface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Menu,
                        contentDescription = "Menu",
                        tint = NeonCyan
                    )
                }
            }
        },
        actions = {
            // Notification Bell with neon styling
            NotificationBell(
                unreadCount = notificationCount,
                onClick = onNotificationsClick,
                iconTint = NeonCyan,
                badgeColor = NeonPink
            )
            
            // Profile
            IconButton(onClick = onProfileClick) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .border(2.dp, NeonPink, CircleShape)
                        .background(NeonSurface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (userProfile?.profilePhoto?.isNotBlank() == true) {
                        AsyncImage(
                            model = userProfile.profilePhoto,
                            contentDescription = "Profile",
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = NeonPink,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = NeonBackground,
            titleContentColor = NeonCyan
        )
    )
}

/**
 * Neon Welcome Banner
 */
@Composable
private fun NeonWelcomeBanner(
    userName: String,
    totalProjects: Int,
    activeWorkers: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = 2.dp,
                brush = Brush.linearGradient(listOf(NeonCyan, NeonPink)),
                shape = RoundedCornerShape(16.dp)
            )
            .background(NeonCard)
            .padding(20.dp)
    ) {
        Column {
            Text(
                text = "WELCOME BACK",
                fontSize = 12.sp,
                color = NeonCyan,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = userName.uppercase(),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = NeonTextPrimary
            )
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "$totalProjects",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan
                    )
                    Text(
                        text = "PROJECTS",
                        fontSize = 11.sp,
                        color = NeonTextSecondary,
                        letterSpacing = 1.sp
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$activeWorkers",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonGreen
                    )
                    Text(
                        text = "ONLINE",
                        fontSize = 11.sp,
                        color = NeonTextSecondary,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

/**
 * Neon Section Header
 */
@Composable
private fun NeonSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = NeonTextSecondary,
        letterSpacing = 2.sp,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

/**
 * Neon Icon Button
 */
@Composable
private fun NeonIconButton(
    icon: ImageVector,
    label: String,
    glowColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .border(2.dp, glowColor, CircleShape)
                .background(NeonCard, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = glowColor,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label.uppercase(),
            fontSize = 10.sp,
            color = glowColor,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp
        )
    }
}

/**
 * Neon Stat Card
 */
@Composable
private fun NeonStatCard(
    icon: ImageVector,
    title: String,
    value: String,
    subtitle: String,
    glowColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, glowColor.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .background(NeonCard)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 10.sp,
                        color = NeonTextSecondary,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = value,
                        fontSize = 28.sp,
                        color = glowColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = NeonTextSecondary
                    )
                }
                
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .border(1.dp, glowColor, RoundedCornerShape(10.dp))
                        .background(glowColor.copy(alpha = 0.1f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = glowColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Neon Progress Card
 */
@Composable
private fun NeonProgressCard(
    completed: Int,
    running: Int,
    total: Int
) {
    val progress = if (total > 0) completed.toFloat() / total else 0f
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, NeonPurple.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .background(NeonCard)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "COMPLETION RATE",
                    fontSize = 10.sp,
                    color = NeonTextSecondary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                
                // Neon Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF2A2A35))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(NeonCyan, NeonGreen)
                                )
                            )
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$completed completed",
                        fontSize = 11.sp,
                        color = NeonGreen
                    )
                    Text(
                        text = "$running ongoing",
                        fontSize = 11.sp,
                        color = NeonOrange
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Percentage Display
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .border(2.dp, NeonGreen, CircleShape)
                    .background(NeonGreen.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${(progress * 100).toInt()}%",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeonGreen
                )
            }
        }
    }
}

/**
 * Neon Management Card
 */
@Composable
private fun NeonManagementCard(
    onNavigateToExpenses: () -> Unit,
    onNavigateToIncome: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToCompanionMap: () -> Unit,
    onNavigateToReminders: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, NeonPurple.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .background(NeonCard)
            .padding(16.dp)
    ) {
        Column {
            // Row 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                NeonManagementItem(Icons.Default.Receipt, "Expenses", NeonRed, onNavigateToExpenses)
                NeonManagementItem(Icons.Default.TrendingUp, "Income", NeonGreen, onNavigateToIncome)
                NeonManagementItem(Icons.Default.Assessment, "Reports", NeonBlue, onNavigateToReports)
                NeonManagementItem(Icons.Default.Chat, "Chat", NeonPink, onNavigateToChat)
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Divider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, NeonPurple.copy(alpha = 0.5f), Color.Transparent)
                        )
                    )
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Row 2 - Center aligned with 2 items
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                NeonManagementItem(Icons.Default.LocationOn, "Location", NeonCyan, onNavigateToCompanionMap)
                Spacer(modifier = Modifier.width(32.dp))
                NeonManagementItem(Icons.Default.Alarm, "Reminders", NeonOrange, onNavigateToReminders)
            }
        }
    }
}

/**
 * Neon Management Item
 */
@Composable
private fun NeonManagementItem(
    icon: ImageVector,
    label: String,
    glowColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .border(1.dp, glowColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .background(glowColor.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = glowColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = NeonTextSecondary,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Format amount for neon display
 */
private fun formatNeonAmount(amount: Double): String {
    return when {
        amount >= 10000000 -> "₹${String.format("%.1f", amount / 10000000)}Cr"
        amount >= 100000 -> "₹${String.format("%.1f", amount / 100000)}L"
        amount >= 1000 -> "₹${String.format("%.1f", amount / 1000)}K"
        else -> "₹${amount.toInt()}"
    }
}
