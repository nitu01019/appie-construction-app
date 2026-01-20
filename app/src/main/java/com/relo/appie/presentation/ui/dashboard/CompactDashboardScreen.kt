package com.relo.appie.presentation.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.style.TextOverflow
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
 * COMPACT UI DASHBOARD SCREEN
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Information-dense dashboard optimized for quick access.
 * Shows more data in less space with horizontal scrolling lists.
 */

// Compact Colors
private val CompactBackground = Color(0xFF121218)
private val CompactSurface = Color(0xFF1C1C24)
private val CompactCard = Color(0xFF252530)
private val CompactPrimary = Color(0xFF6366F1)     // Indigo
private val CompactSecondary = Color(0xFF8B5CF6)   // Purple
private val CompactSuccess = Color(0xFF22C55E)     // Green
private val CompactWarning = Color(0xFFF59E0B)     // Amber
private val CompactError = Color(0xFFEF4444)       // Red
private val CompactInfo = Color(0xFF0EA5E9)        // Sky
private val CompactTextPrimary = Color.White
private val CompactTextSecondary = Color(0xFF9CA3AF)
private val CompactBorder = Color(0xFF374151)

/**
 * 🚀 COMPACT UI DASHBOARD - V2.0 SMOOTH & OPTIMIZED
 * - Smooth 120fps scrolling
 * - Haptic feedback on all interactions
 * - GPU-accelerated graphics layers
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompactDashboardScreen(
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
            CompactTopBar(
                userProfile = userProfile,
                onMenuClick = { haptic.light(); onMenuClick() },
                onProfileClick = { haptic.light(); onNavigateToProfile() },
                onNotificationsClick = { haptic.light(); onNavigateToNotifications() },
                notificationCount = notificationCount
            )
        },
        containerColor = CompactBackground
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .graphicsLayer { clip = true },
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
            
            // Compact Stats Row (Horizontal Scroll)
            item(key = "stats_scroll") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    item {
                        CompactMiniStat(
                            icon = Icons.Default.Business,
                            value = totalProjects.toString(),
                            label = "Projects",
                            color = CompactPrimary,
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToProjects() } }
                        )
                    }
                    item {
                        CompactMiniStat(
                            icon = Icons.Default.People,
                            value = totalWorkers.toString(),
                            label = "Workers",
                            color = CompactSecondary,
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToCompanions() } }
                        )
                    }
                    item {
                        CompactMiniStat(
                            icon = Icons.Default.PersonPin,
                            value = activeWorkers.toString(),
                            label = "Active",
                            color = CompactSuccess,
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToCompanions() } }
                        )
                    }
                    item {
                        CompactMiniStat(
                            icon = Icons.Default.CheckCircle,
                            value = completedProjects.toString(),
                            label = "Done",
                            color = CompactInfo,
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToProjects() } }
                        )
                    }
                    item {
                        CompactMiniStat(
                            icon = Icons.Default.PlayCircle,
                            value = runningProjects.toString(),
                            label = "Running",
                            color = CompactWarning,
                            onClick = { safeClick.onClick { haptic.light(); onNavigateToProjects() } }
                        )
                    }
                }
            }
            
            // Financial Summary Card
            item(key = "finance") {
                CompactFinanceCard(
                    expenses = totalExpenses,
                    income = monthlyIncome,
                    onExpensesClick = { safeClick.onClick { haptic.light(); onNavigateToExpenses() } },
                    onIncomeClick = { safeClick.onClick { haptic.light(); onNavigateToIncome() } }
                )
            }
            
            // Quick Actions Grid (2x4)
            item(key = "actions") {
                CompactActionsGrid(
                    onNavigateToProjects = { safeClick.onClick { haptic.light(); onNavigateToProjects() } },
                    onNavigateToCompanions = { safeClick.onClick { haptic.light(); onNavigateToCompanions() } },
                    onNavigateToAttendance = { safeClick.onClick { haptic.light(); onNavigateToAttendance() } },
                    onNavigateToReports = { safeClick.onClick { haptic.light(); onNavigateToReports() } },
                    onNavigateToExpenses = { safeClick.onClick { haptic.light(); onNavigateToExpenses() } },
                    onNavigateToIncome = { safeClick.onClick { haptic.light(); onNavigateToIncome() } },
                    onNavigateToChat = { safeClick.onClick { haptic.light(); onNavigateToChat() } },
                    onNavigateToCompanionMap = { safeClick.onClick { haptic.light(); onNavigateToCompanionMap() } }
                )
            }
            
            // Progress Overview
            item(key = "progress") {
                CompactProgressCard(
                    completed = completedProjects,
                    running = runningProjects,
                    total = totalProjects
                )
            }
            
            // Secondary Actions Row
            item(key = "secondary_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactSecondaryAction(
                        icon = Icons.Default.LocationOn,
                        label = "Locations",
                        color = CompactInfo,
                        modifier = Modifier.weight(1f),
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToCompanionMap() } }
                    )
                    CompactSecondaryAction(
                        icon = Icons.Default.Alarm,
                        label = "Reminders",
                        color = CompactWarning,
                        modifier = Modifier.weight(1f),
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToReminders() } }
                    )
                    CompactSecondaryAction(
                        icon = Icons.Default.Chat,
                        label = "Messages",
                        color = CompactSecondary,
                        modifier = Modifier.weight(1f),
                        onClick = { safeClick.onClick { haptic.light(); onNavigateToChat() } }
                    )
                }
            }
            
            // Bottom spacing
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

/**
 * Compact Top Bar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactTopBar(
    userProfile: UserProfile?,
    onMenuClick: () -> Unit,
    onProfileClick: () -> Unit,
    onNotificationsClick: () -> Unit = {},
    notificationCount: Int = 0
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = "Dashboard",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CompactTextPrimary
                )
                Text(
                    text = userProfile?.name?.takeIf { it.isNotBlank() } ?: "Manager",
                    fontSize = 12.sp,
                    color = CompactTextSecondary
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Icon(
                    Icons.Default.Menu,
                    contentDescription = "Menu",
                    tint = CompactTextPrimary
                )
            }
        },
        actions = {
            // Notification Bell with badge
            NotificationBell(
                unreadCount = notificationCount,
                onClick = onNotificationsClick,
                iconTint = CompactTextPrimary,
                badgeColor = CompactError
            )
            
            // Profile
            IconButton(onClick = onProfileClick) {
                if (userProfile?.profilePhoto?.isNotBlank() == true) {
                    AsyncImage(
                        model = userProfile.profilePhoto,
                        contentDescription = "Profile",
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(CompactPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = CompactSurface,
            titleContentColor = CompactTextPrimary
        )
    )
}

/**
 * Compact Mini Stat - Small horizontal scrolling stat
 */
@Composable
private fun CompactMiniStat(
    icon: ImageVector,
    value: String,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(100.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CompactCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = CompactTextPrimary
            )
            Text(
                text = label,
                fontSize = 10.sp,
                color = CompactTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact Finance Card
 */
@Composable
private fun CompactFinanceCard(
    expenses: Double,
    income: Double,
    onExpensesClick: () -> Unit,
    onIncomeClick: () -> Unit
) {
    val netProfit = income - expenses
    val isProfit = netProfit >= 0
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CompactCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Expenses
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onExpensesClick),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = CompactError,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Expenses",
                        fontSize = 11.sp,
                        color = CompactTextSecondary
                    )
                }
                Text(
                    text = formatCompactAmount(expenses),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CompactError
                )
            }
            
            // Divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(40.dp)
                    .background(CompactBorder)
            )
            
            // Net
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Net",
                    fontSize = 11.sp,
                    color = CompactTextSecondary
                )
                Text(
                    text = formatCompactAmount(kotlin.math.abs(netProfit)),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isProfit) CompactSuccess else CompactError
                )
            }
            
            // Divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(40.dp)
                    .background(CompactBorder)
            )
            
            // Income
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onIncomeClick),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.ArrowUpward,
                        contentDescription = null,
                        tint = CompactSuccess,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Income",
                        fontSize = 11.sp,
                        color = CompactTextSecondary
                    )
                }
                Text(
                    text = formatCompactAmount(income),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CompactSuccess
                )
            }
        }
    }
}

/**
 * Compact Actions Grid - 2 rows x 4 columns
 */
@Composable
private fun CompactActionsGrid(
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToExpenses: () -> Unit,
    onNavigateToIncome: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToCompanionMap: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CompactCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Row 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CompactActionItem(Icons.Default.Business, "Projects", CompactPrimary, onNavigateToProjects)
                CompactActionItem(Icons.Default.People, "Workers", CompactSecondary, onNavigateToCompanions)
                CompactActionItem(Icons.Default.CheckCircle, "Attendance", CompactSuccess, onNavigateToAttendance)
                CompactActionItem(Icons.Default.BarChart, "Reports", CompactWarning, onNavigateToReports)
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Row 2
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CompactActionItem(Icons.Default.Receipt, "Expenses", CompactError, onNavigateToExpenses)
                CompactActionItem(Icons.Default.TrendingUp, "Income", CompactSuccess, onNavigateToIncome)
                CompactActionItem(Icons.Default.Chat, "Chat", CompactInfo, onNavigateToChat)
                CompactActionItem(Icons.Default.LocationOn, "Map", CompactPrimary, onNavigateToCompanionMap)
            }
        }
    }
}

/**
 * Compact Action Item
 */
@Composable
private fun CompactActionItem(
    icon: ImageVector,
    label: String,
    color: Color,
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
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = CompactTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Compact Progress Card
 */
@Composable
private fun CompactProgressCard(
    completed: Int,
    running: Int,
    total: Int
) {
    val progress = if (total > 0) completed.toFloat() / total else 0f
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CompactCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Project Progress",
                    fontSize = 12.sp,
                    color = CompactTextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                
                // Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF374151))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(CompactPrimary, CompactSuccess)
                                )
                            )
                    )
                }
                
                Spacer(modifier = Modifier.height(6.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$completed done",
                        fontSize = 10.sp,
                        color = CompactSuccess
                    )
                    Text(
                        text = "$running active",
                        fontSize = 10.sp,
                        color = CompactWarning
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Percentage
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(CompactPrimary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${(progress * 100).toInt()}%",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = CompactPrimary
                )
            }
        }
    }
}

/**
 * Compact Secondary Action
 */
@Composable
private fun CompactSecondaryAction(
    icon: ImageVector,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CompactCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                color = CompactTextPrimary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Format amount for compact display
 */
private fun formatCompactAmount(amount: Double): String {
    return when {
        amount >= 10000000 -> "₹${String.format("%.1f", amount / 10000000)}Cr"
        amount >= 100000 -> "₹${String.format("%.1f", amount / 100000)}L"
        amount >= 1000 -> "₹${String.format("%.0f", amount / 1000)}K"
        else -> "₹${amount.toInt()}"
    }
}
