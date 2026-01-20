package com.relo.appie.presentation.ui.dashboard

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
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
 * MINIMAL UI DASHBOARD SCREEN
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Clean, modern, and minimal design with lots of white space,
 * subtle shadows, and elegant typography.
 */

// Minimal Colors
private val MinimalBackground = Color(0xFFF8F9FA)
private val MinimalSurface = Color.White
private val MinimalCard = Color.White
private val MinimalPrimary = Color(0xFF2563EB)      // Blue
private val MinimalSecondary = Color(0xFF7C3AED)    // Purple
private val MinimalSuccess = Color(0xFF10B981)      // Green
private val MinimalWarning = Color(0xFFF59E0B)      // Amber
private val MinimalError = Color(0xFFEF4444)        // Red
private val MinimalTextPrimary = Color(0xFF1F2937)
private val MinimalTextSecondary = Color(0xFF6B7280)
private val MinimalBorder = Color(0xFFE5E7EB)
private val MinimalDivider = Color(0xFFF3F4F6)

/**
 * 🚀 MINIMAL UI DASHBOARD - V2.0 SMOOTH & OPTIMIZED
 * - Smooth 120fps scrolling
 * - Haptic feedback on all interactions
 * - GPU-accelerated graphics layers
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MinimalDashboardScreen(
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
            MinimalTopBar(
                userProfile = userProfile,
                onMenuClick = { haptic.light(); onMenuClick() },
                onProfileClick = { haptic.light(); onNavigateToProfile() },
                onNotificationsClick = { haptic.light(); onNavigateToNotifications() },
                notificationCount = notificationCount
            )
        },
        containerColor = MinimalBackground
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .graphicsLayer { clip = true },
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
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
            
            // Greeting Card
            item(key = "greeting") {
                MinimalGreetingCard(
                    userName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "Manager"
                )
            }
            
            // Quick Stats Row
            item(key = "quick_stats") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MinimalQuickStat(
                        value = totalProjects.toString(),
                        label = "Projects",
                        color = MinimalPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MinimalQuickStat(
                        value = totalWorkers.toString(),
                        label = "Workers",
                        color = MinimalSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    MinimalQuickStat(
                        value = activeWorkers.toString(),
                        label = "Active",
                        color = MinimalSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            
            // Quick Actions
            item(key = "actions_header") {
                MinimalSectionHeader(title = "Quick Actions")
            }
            
            item(key = "quick_actions") {
                MinimalActionsCard(
                    onNavigateToProjects = { safeClick.onClick { haptic.light(); onNavigateToProjects() } },
                    onNavigateToCompanions = { safeClick.onClick { haptic.light(); onNavigateToCompanions() } },
                    onNavigateToAttendance = { safeClick.onClick { haptic.light(); onNavigateToAttendance() } },
                    onNavigateToReports = { safeClick.onClick { haptic.light(); onNavigateToReports() } }
                )
            }
            
            // Financial Overview
            item(key = "finance_header") {
                MinimalSectionHeader(title = "Financial Overview")
            }
            
            item(key = "finance_cards") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MinimalFinanceCard(
                        icon = Icons.Outlined.ArrowDownward,
                        title = "Expenses",
                        amount = formatMinimalAmount(totalExpenses),
                        color = MinimalError,
                        modifier = Modifier.weight(1f),
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToExpenses() } }
                    )
                    MinimalFinanceCard(
                        icon = Icons.Outlined.ArrowUpward,
                        title = "Income",
                        amount = formatMinimalAmount(monthlyIncome),
                        color = MinimalSuccess,
                        modifier = Modifier.weight(1f),
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToIncome() } }
                    )
                }
            }
            
            // Project Progress
            item(key = "progress_header") {
                MinimalSectionHeader(title = "Project Progress")
            }
            
            item(key = "progress") {
                MinimalProgressCard(
                    completed = completedProjects,
                    running = runningProjects,
                    total = totalProjects
                )
            }
            
            // More Options
            item(key = "more_header") {
                MinimalSectionHeader(title = "More")
            }
            
            item(key = "more_options") {
                MinimalOptionsCard(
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
 * Minimal Top Bar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MinimalTopBar(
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
                fontWeight = FontWeight.SemiBold,
                color = MinimalTextPrimary
            )
        },
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Icon(
                    Icons.Default.Menu,
                    contentDescription = "Menu",
                    tint = MinimalTextPrimary
                )
            }
        },
        actions = {
            // Notification Bell
            NotificationBell(
                unreadCount = notificationCount,
                onClick = onNotificationsClick,
                iconTint = MinimalTextPrimary,
                badgeColor = MinimalPrimary
            )
            
            // Profile
            IconButton(onClick = onProfileClick) {
                if (userProfile?.profilePhoto?.isNotBlank() == true) {
                    AsyncImage(
                        model = userProfile.profilePhoto,
                        contentDescription = "Profile",
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .border(2.dp, MinimalPrimary, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MinimalPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MinimalSurface,
            titleContentColor = MinimalTextPrimary
        )
    )
}

/**
 * Minimal Greeting Card
 */
@Composable
private fun MinimalGreetingCard(userName: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MinimalPrimary),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = "Good ${getTimeOfDay()} 👋",
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.8f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = userName,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

/**
 * Minimal Quick Stat
 */
@Composable
private fun MinimalQuickStat(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MinimalCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                color = MinimalTextSecondary
            )
        }
    }
}

/**
 * Minimal Section Header
 */
@Composable
private fun MinimalSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = MinimalTextPrimary
    )
}

/**
 * Minimal Actions Card
 */
@Composable
private fun MinimalActionsCard(
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToReports: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MinimalCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            MinimalActionItem(
                icon = Icons.Outlined.Business,
                label = "Projects",
                color = MinimalPrimary,
                onClick = onNavigateToProjects
            )
            MinimalActionItem(
                icon = Icons.Outlined.People,
                label = "Workers",
                color = MinimalSecondary,
                onClick = onNavigateToCompanions
            )
            MinimalActionItem(
                icon = Icons.Outlined.CheckCircle,
                label = "Attendance",
                color = MinimalSuccess,
                onClick = onNavigateToAttendance
            )
            MinimalActionItem(
                icon = Icons.Outlined.BarChart,
                label = "Reports",
                color = MinimalWarning,
                onClick = onNavigateToReports
            )
        }
    }
}

/**
 * Minimal Action Item
 */
@Composable
private fun MinimalActionItem(
    icon: ImageVector,
    label: String,
    color: Color,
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
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(color.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = MinimalTextSecondary
        )
    }
}

/**
 * Minimal Finance Card
 */
@Composable
private fun MinimalFinanceCard(
    icon: ImageVector,
    title: String,
    amount: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MinimalCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    color = MinimalTextSecondary
                )
                Text(
                    text = amount,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinimalTextPrimary
                )
            }
        }
    }
}

/**
 * Minimal Progress Card
 */
@Composable
private fun MinimalProgressCard(
    completed: Int,
    running: Int,
    total: Int
) {
    val progress = if (total > 0) completed.toFloat() / total else 0f
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MinimalCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Completion Rate",
                    fontSize = 14.sp,
                    color = MinimalTextSecondary
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinimalSuccess
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MinimalSuccess,
                trackColor = MinimalDivider,
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MinimalSuccess)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$completed Completed",
                        fontSize = 12.sp,
                        color = MinimalTextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MinimalWarning)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$running Ongoing",
                        fontSize = 12.sp,
                        color = MinimalTextSecondary
                    )
                }
            }
        }
    }
}

/**
 * Minimal Options Card
 */
@Composable
private fun MinimalOptionsCard(
    onNavigateToChat: () -> Unit,
    onNavigateToCompanionMap: () -> Unit,
    onNavigateToReminders: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MinimalCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            MinimalOptionRow(
                icon = Icons.Outlined.Chat,
                title = "Messages",
                subtitle = "Team communication",
                onClick = onNavigateToChat
            )
            Divider(color = MinimalDivider)
            MinimalOptionRow(
                icon = Icons.Outlined.LocationOn,
                title = "Location",
                subtitle = "Track worker locations",
                onClick = onNavigateToCompanionMap
            )
            Divider(color = MinimalDivider)
            MinimalOptionRow(
                icon = Icons.Outlined.Alarm,
                title = "Reminders",
                subtitle = "Manage notifications",
                onClick = onNavigateToReminders
            )
        }
    }
}

/**
 * Minimal Option Row
 */
@Composable
private fun MinimalOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MinimalPrimary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MinimalTextPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MinimalTextSecondary
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MinimalTextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Get time of day for greeting
 */
private fun getTimeOfDay(): String {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Morning"
        hour < 17 -> "Afternoon"
        else -> "Evening"
    }
}

/**
 * Format amount for minimal display
 */
private fun formatMinimalAmount(amount: Double): String {
    return when {
        amount >= 10000000 -> "₹${String.format("%.1f", amount / 10000000)} Cr"
        amount >= 100000 -> "₹${String.format("%.1f", amount / 100000)} L"
        amount >= 1000 -> "₹${String.format("%.1f", amount / 1000)} K"
        else -> "₹${amount.toInt()}"
    }
}
