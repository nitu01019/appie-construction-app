package com.relo.appie.presentation.ui.dashboard

import androidx.compose.foundation.background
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
import com.relo.appie.util.rememberHapticFeedback

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * GRADIENT UI DASHBOARD SCREEN
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Beautiful gradient-based dashboard with colorful cards,
 * smooth transitions, and vibrant color schemes.
 */

// Gradient Color Palettes
private val SunsetGradient = Brush.linearGradient(listOf(Color(0xFFFF512F), Color(0xFFDD2476)))
private val OceanGradient = Brush.linearGradient(listOf(Color(0xFF2193B0), Color(0xFF6DD5ED)))
private val ForestGradient = Brush.linearGradient(listOf(Color(0xFF11998E), Color(0xFF38EF7D)))
private val PurpleGradient = Brush.linearGradient(listOf(Color(0xFF667EEA), Color(0xFF764BA2)))
private val GoldGradient = Brush.linearGradient(listOf(Color(0xFFF7971E), Color(0xFFFFD200)))
private val PinkGradient = Brush.linearGradient(listOf(Color(0xFFEC008C), Color(0xFFFC6767)))
private val SkyGradient = Brush.linearGradient(listOf(Color(0xFF00C6FF), Color(0xFF0072FF)))
private val DarkGradient = Brush.verticalGradient(listOf(Color(0xFF1A1A2E), Color(0xFF16213E), Color(0xFF0F3460)))

// Colors
private val GradientBackground = Color(0xFF0F0F1A)
private val GradientCard = Color(0xFF1A1A2E)
private val GradientTextPrimary = Color.White
private val GradientTextSecondary = Color(0xFFB0B0C0)

/**
 * 🚀 GRADIENT UI DASHBOARD - V2.0 SMOOTH & OPTIMIZED
 * - Smooth 120fps scrolling
 * - Haptic feedback on all interactions
 * - GPU-accelerated graphics layers
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradientDashboardScreen(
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
    val safeClick = rememberSafeClickHandler()
    val haptic = rememberHapticFeedback()
    val listState = rememberLazyListState()
    
    Scaffold(
        topBar = {
            GradientTopBar(
                userProfile = userProfile,
                onMenuClick = { haptic.light(); onMenuClick() },
                onProfileClick = { haptic.light(); onNavigateToProfile() },
                onNotificationsClick = { haptic.light(); onNavigateToNotifications() },
                notificationCount = notificationCount
            )
        },
        containerColor = Color.Transparent
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkGradient)
                .padding(paddingValues)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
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
                
                // Hero Welcome Card
                item(key = "hero") {
                    GradientHeroCard(
                        userName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "Manager",
                        totalProjects = totalProjects,
                        activeWorkers = activeWorkers
                    )
                }
                
                // Quick Actions Grid
                item(key = "actions_header") {
                    GradientSectionHeader(title = "Quick Actions")
                }
                
                item(key = "quick_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        GradientActionButton(
                            icon = Icons.Default.Business,
                            label = "Projects",
                            gradient = OceanGradient,
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToProjects() } }
                        )
                        GradientActionButton(
                            icon = Icons.Default.People,
                            label = "Workers",
                            gradient = PurpleGradient,
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToCompanions() } }
                        )
                        GradientActionButton(
                            icon = Icons.Default.CheckCircle,
                            label = "Attendance",
                            gradient = ForestGradient,
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToAttendance() } }
                        )
                        GradientActionButton(
                            icon = Icons.Default.BarChart,
                            label = "Reports",
                            gradient = GoldGradient,
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToReports() } }
                        )
                    }
                }
                
                // Stats Section
                item(key = "stats_header") {
                    GradientSectionHeader(title = "Overview")
                }
                
                // Stats Row 1
                item(key = "stats_row1") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GradientStatCard(
                            icon = Icons.Default.Business,
                            title = "Projects",
                            value = totalProjects.toString(),
                            subtitle = "$runningProjects running",
                            gradient = OceanGradient,
                            modifier = Modifier.weight(1f),
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToProjects() } }
                        )
                        GradientStatCard(
                            icon = Icons.Default.People,
                            title = "Workers",
                            value = totalWorkers.toString(),
                            subtitle = "$activeWorkers active",
                            gradient = PurpleGradient,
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
                        GradientStatCard(
                            icon = Icons.Default.Receipt,
                            title = "Expenses",
                            value = formatGradientAmount(totalExpenses),
                            subtitle = "This month",
                            gradient = SunsetGradient,
                            modifier = Modifier.weight(1f),
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToExpenses() } }
                        )
                        GradientStatCard(
                            icon = Icons.Default.TrendingUp,
                            title = "Income",
                            value = formatGradientAmount(monthlyIncome),
                            subtitle = "This month",
                            gradient = ForestGradient,
                            modifier = Modifier.weight(1f),
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToIncome() } }
                        )
                    }
                }
                
                // Progress Section
                item(key = "progress") {
                    GradientProgressCard(
                        completed = completedProjects,
                        running = runningProjects,
                        total = totalProjects
                    )
                }
                
                // Management Section
                item(key = "management_header") {
                    GradientSectionHeader(title = "Management")
                }
                
                item(key = "management") {
                    GradientManagementCard(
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
}

/**
 * Gradient Top Bar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradientTopBar(
    userProfile: UserProfile?,
    onMenuClick: () -> Unit,
    onProfileClick: () -> Unit,
    onNotificationsClick: () -> Unit = {},
    notificationCount: Int = 0
) {
    TopAppBar(
        title = {
            Text(
                text = "Dashboard",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = GradientTextPrimary
            )
        },
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PurpleGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Menu,
                        contentDescription = "Menu",
                        tint = Color.White
                    )
                }
            }
        },
        actions = {
            // Notification Bell with gradient colors
            NotificationBell(
                unreadCount = notificationCount,
                onClick = onNotificationsClick,
                iconTint = GradientTextPrimary,
                badgeColor = Color(0xFFFF6B6B) // Coral red for gradient theme
            )
            
            // Profile
            IconButton(onClick = onProfileClick) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SunsetGradient),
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
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xFF1A1A2E),
            titleContentColor = GradientTextPrimary
        )
    )
}

/**
 * Gradient Hero Card
 */
@Composable
private fun GradientHeroCard(
    userName: String,
    totalProjects: Int,
    activeWorkers: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF667EEA),
                        Color(0xFF764BA2),
                        Color(0xFFf093fb)
                    )
                )
            )
            .padding(24.dp)
    ) {
        Column {
            Text(
                text = "Welcome back,",
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.8f)
            )
            Text(
                text = userName,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(20.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GradientHeroStat(value = "$totalProjects", label = "Projects")
                GradientHeroStat(value = "$activeWorkers", label = "Active Workers")
            }
        }
    }
}

/**
 * Gradient Hero Stat
 */
@Composable
private fun GradientHeroStat(value: String, label: String) {
    Column {
        Text(
            text = value,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.8f)
        )
    }
}

/**
 * Gradient Section Header
 */
@Composable
private fun GradientSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = GradientTextPrimary,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

/**
 * Gradient Action Button
 */
@Composable
private fun GradientActionButton(
    icon: ImageVector,
    label: String,
    gradient: Brush,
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
                .clip(RoundedCornerShape(16.dp))
                .background(gradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = GradientTextSecondary
        )
    }
}

/**
 * Gradient Stat Card
 */
@Composable
private fun GradientStatCard(
    icon: ImageVector,
    title: String,
    value: String,
    subtitle: String,
    gradient: Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = GradientCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 12.sp,
                        color = GradientTextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = value,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = GradientTextPrimary
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = GradientTextSecondary
                    )
                }
                
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(gradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Gradient Progress Card
 */
@Composable
private fun GradientProgressCard(
    completed: Int,
    running: Int,
    total: Int
) {
    val progress = if (total > 0) completed.toFloat() / total else 0f
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = GradientCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Project Completion",
                    fontSize = 14.sp,
                    color = GradientTextSecondary
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF38EF7D)
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Gradient Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF2A2A3E))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(5.dp))
                        .background(ForestGradient)
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$completed completed",
                    fontSize = 12.sp,
                    color = Color(0xFF38EF7D)
                )
                Text(
                    text = "$running ongoing",
                    fontSize = 12.sp,
                    color = Color(0xFFF7971E)
                )
            }
        }
    }
}

/**
 * Gradient Management Card
 */
@Composable
private fun GradientManagementCard(
    onNavigateToExpenses: () -> Unit,
    onNavigateToIncome: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToCompanionMap: () -> Unit,
    onNavigateToReminders: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = GradientCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Row 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                GradientManagementItem(Icons.Default.Receipt, "Expenses", SunsetGradient, onNavigateToExpenses)
                GradientManagementItem(Icons.Default.TrendingUp, "Income", ForestGradient, onNavigateToIncome)
                GradientManagementItem(Icons.Default.Assessment, "Reports", SkyGradient, onNavigateToReports)
                GradientManagementItem(Icons.Default.Chat, "Chat", PinkGradient, onNavigateToChat)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Row 2 - Center aligned with 2 items
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                GradientManagementItem(Icons.Default.LocationOn, "Location", OceanGradient, onNavigateToCompanionMap)
                Spacer(modifier = Modifier.width(32.dp))
                GradientManagementItem(Icons.Default.Alarm, "Reminders", GoldGradient, onNavigateToReminders)
            }
        }
    }
}

/**
 * Gradient Management Item
 */
@Composable
private fun GradientManagementItem(
    icon: ImageVector,
    label: String,
    gradient: Brush,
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
                .clip(RoundedCornerShape(12.dp))
                .background(gradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = GradientTextSecondary
        )
    }
}

/**
 * Format amount for gradient display
 */
private fun formatGradientAmount(amount: Double): String {
    return when {
        amount >= 10000000 -> "₹${String.format("%.1f", amount / 10000000)}Cr"
        amount >= 100000 -> "₹${String.format("%.1f", amount / 100000)}L"
        amount >= 1000 -> "₹${String.format("%.1f", amount / 1000)}K"
        else -> "₹${amount.toInt()}"
    }
}
