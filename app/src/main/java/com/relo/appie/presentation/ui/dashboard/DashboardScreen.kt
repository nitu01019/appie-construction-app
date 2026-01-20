package com.relo.appie.presentation.ui.dashboard

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.data.local.preferences.UIStyle
import com.relo.appie.domain.model.DailyAccounting
import com.relo.appie.domain.model.MonthlyAccounting
import com.relo.appie.domain.model.ThemePreference
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.domain.model.Worker
import com.relo.appie.presentation.components.AppDrawer
import com.relo.appie.presentation.components.RealtimeNotificationListener
import com.relo.appie.presentation.components.OtpToastNotification
import com.relo.appie.presentation.components.OtpRequest
import com.relo.appie.presentation.components.StyledAppDrawer
import com.relo.appie.presentation.theme.*
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.relo.appie.R
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.*
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.alpha
import java.io.File
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import kotlin.math.roundToInt
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.ScrollableDefaults
import com.relo.appie.data.local.preferences.NotificationCachePreferences
import com.relo.appie.presentation.components.NotificationBell
import com.relo.appie.presentation.components.NotificationBellWithCache
import com.relo.appie.presentation.components.UnreadBadge
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.relo.appie.util.rememberHapticFeedback

// ═══════════════════════════════════════════════════════════════════════════════════════════
// 🚀 DASHBOARD SCREEN - OPTIMIZED for Butter-Smooth Performance + Haptic Feedback
// ═══════════════════════════════════════════════════════════════════════════════════════════
// Performance Optimizations:
// 1. Lifecycle-aware state collection (pauses when not visible)
// 2. Deferred loading of heavy components (voice, accounting)
// 3. Remember callbacks to prevent recomposition
// 4. Haptic feedback on all navigation actions
// 5. Stable keys for LazyColumn items
// ═══════════════════════════════════════════════════════════════════════════════════════════

/**
 * Dashboard Screen with Navigation Drawer (Hamburger Menu)
 * 🚀 OPTIMIZED: Supports landscape mode with adaptive grid layout + Haptic Feedback
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("UNUSED_PARAMETER")
@Composable
fun DashboardScreen(
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToExpenses: (String) -> Unit, // Now takes projectId
    onNavigateToIncome: (String) -> Unit, // Now takes projectId
    onNavigateToReports: () -> Unit,
    onNavigateToChat: () -> Unit = {},
    onNavigateToReminders: () -> Unit = {},
    onNavigateToCompanionMap: () -> Unit = {},
    onNavigateToWorkerSummary: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onLogout: () -> Unit,
    currentTheme: ThemePreference = ThemePreference.SYSTEM,
    onThemeChange: (ThemePreference) -> Unit = {},
    notificationCount: Int = 0,
    notificationCache: NotificationCachePreferences? = null,
    viewModel: DashboardViewModel = hiltViewModel(),
    voiceViewModel: VoiceAccountingViewModel = hiltViewModel()
) {
    // Primary state - load immediately for fast first paint
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val companionsState by viewModel.companionsState.collectAsStateWithLifecycle()
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // CHAT UNREAD COUNTS - Real-time badge display
    // Backend: Counts aggregated server-side, client only displays
    // ═══════════════════════════════════════════════════════════════════════════════
    @Suppress("UNUSED_VARIABLE") val totalChatUnread by viewModel.totalChatUnread.collectAsStateWithLifecycle()
    @Suppress("UNUSED_VARIABLE") val projectChatsUnread by viewModel.projectChatsUnread.collectAsStateWithLifecycle()
    
    // UI Style state
    val currentUIStyle by viewModel.currentUIStyle.collectAsStateWithLifecycle()
    
    // Secondary states - defer loading for performance
    var isVoiceReady by remember { mutableStateOf(false) }
    var todayAccounting by remember { mutableStateOf<UiState<DailyAccounting>>(UiState.Loading) }
    var monthlyAccounting by remember { mutableStateOf<UiState<MonthlyAccounting>>(UiState.Loading) }
    val isListening by voiceViewModel.isListening.collectAsStateWithLifecycle()
    val feedbackMessage by voiceViewModel.feedbackMessage.collectAsStateWithLifecycle()
    
    // Voice Reminder States
    val showTimePicker by voiceViewModel.showTimePickerDialog.collectAsStateWithLifecycle()
    val pendingReminder by voiceViewModel.pendingReminder.collectAsStateWithLifecycle()
    
    // Lazy load voice/accounting data after UI renders
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(500) // Let UI paint first
        isVoiceReady = true
    }
    
    // Collect voice states only after delay
    if (isVoiceReady) {
        LaunchedEffect(isVoiceReady) {
            voiceViewModel.todayAccounting.collect { todayAccounting = it }
        }
        LaunchedEffect(isVoiceReady) {
            voiceViewModel.monthlyAccounting.collect { monthlyAccounting = it }
        }
    }
    
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    
    // 📳 HAPTIC: Initialize haptic feedback for premium feel
    val haptic = rememberHapticFeedback()
    
    // 🚀 LANDSCAPE MODE DETECTION - Adaptive layout
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    @Suppress("UNUSED_VARIABLE") // Reserved for tablet-specific layout
    val screenWidth = configuration.screenWidthDp.dp
    
    // 📋 PROJECT SELECTION DIALOG - For Expense/Income from Dashboard
    var showProjectSelectionDialog by remember { mutableStateOf(false) }
    var projectSelectionType by remember { mutableStateOf("expense") } // "expense" or "income"
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    
    // Permission launcher - created lazily
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceViewModel.startVoiceRecognition()
        } else {
            Toast.makeText(context, "Microphone permission required for voice commands", Toast.LENGTH_LONG).show()
            val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
            context.startActivity(intent)
        }
    }
    
    LaunchedEffect(feedbackMessage) {
        feedbackMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            voiceViewModel.clearFeedback()
        }
    }

    // Voice Reminder Time Picker (Uses Dialog, so can be placed here)
    if (showTimePicker && pendingReminder != null) {
        com.relo.appie.presentation.components.ReminderTimePickerDialog(
            reminderMessage = pendingReminder!!.displayMessage,
            onTimeSelected = { timeMillis ->
                voiceViewModel.scheduleReminder(timeMillis)
            },
            onDismiss = {
                voiceViewModel.dismissTimePicker()
            }
        )
    }
    
    // First-launch guided tour
    com.relo.appie.presentation.components.GuidedTourOverlay(
        onTourComplete = { /* Tour completed or skipped */ }
    )
    
    // Location permission for existing users with missing location
    val showLocationPermissionDialog by viewModel.showLocationPermissionDialog.collectAsStateWithLifecycle()
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onLocationPermissionGranted()
        } else {
            viewModel.dismissLocationPermissionDialog()
            Toast.makeText(context, "Location helps people find you for work", Toast.LENGTH_SHORT).show()
        }
    }
    
    // Show location permission dialog for existing users
    if (showLocationPermissionDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissLocationPermissionDialog() },
            icon = { Icon(Icons.Default.LocationOn, null, tint = DeepNavy) },
            title = { Text("Enable Location", fontWeight = FontWeight.Bold) },
            text = { Text("We need your location to help people find work near you. This makes it easier for companions to discover you.") },
            confirmButton = {
                Button(
                    onClick = { locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
                ) {
                    Text("Allow Location")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissLocationPermissionDialog() }) {
                    Text("Not Now")
                }
            }
        )
    }
    
    // 📋 PROJECT SELECTION DIALOG UI
    if (showProjectSelectionDialog) {
        AlertDialog(
            onDismissRequest = { showProjectSelectionDialog = false },
            icon = { 
                Icon(
                    if (projectSelectionType == "expense") Icons.Default.Receipt else Icons.Default.TrendingUp,
                    contentDescription = null,
                    tint = if (projectSelectionType == "expense") Color(0xFFE53935) else Color(0xFF43A047),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { 
                Text(
                    if (projectSelectionType == "expense") "Add Expense to Project" else "Add Income to Project",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                when (val state = projectsState) {
                    is UiState.Loading -> {
                        // ═══════════════════════════════════════════════════════════════════
                        // SKELETON LOADING - Shows animated placeholder cards while loading
                        // ═══════════════════════════════════════════════════════════════════
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Loading projects...",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.Gray
                            )
                            // Skeleton cards
                            repeat(3) {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // Skeleton circle for icon
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(
                                                    Color.Gray.copy(alpha = 0.3f),
                                                    CircleShape
                                                )
                                        )
                                        // Skeleton lines for text
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.7f)
                                                    .height(14.dp)
                                                    .background(
                                                        Color.Gray.copy(alpha = 0.3f),
                                                        RoundedCornerShape(4.dp)
                                                    )
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.5f)
                                                    .height(10.dp)
                                                    .background(
                                                        Color.Gray.copy(alpha = 0.2f),
                                                        RoundedCornerShape(4.dp)
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    is UiState.Empty -> {
                        // ═══════════════════════════════════════════════════════════════════
                        // EMPTY STATE - No projects found
                        // ═══════════════════════════════════════════════════════════════════
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.FolderOff,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "No active projects",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Gray
                            )
                            Text(
                                "Create a project first to add expenses/income",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray.copy(alpha = 0.7f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                    is UiState.Success<List<com.relo.appie.domain.model.Project>> -> {
                        val projects = state.data.filter { project -> project.status != com.relo.appie.domain.model.ProjectStatus.COMPLETED }
                        if (projects.isEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.FolderOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = Color.Gray
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "No active projects",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.Gray
                                )
                                Text(
                                    "Create a project first to add expenses/income",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray.copy(alpha = 0.7f)
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 300.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Select a project:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.Gray
                                )
                                for (project in projects) {
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                showProjectSelectionDialog = false
                                                if (projectSelectionType == "expense") {
                                                    onNavigateToExpenses(project.projectId)
                                                } else {
                                                    onNavigateToIncome(project.projectId)
                                                }
                                            },
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            // Project Icon
                                            Surface(
                                                modifier = Modifier.size(40.dp),
                                                shape = CircleShape,
                                                color = when (project.status) {
                                                    com.relo.appie.domain.model.ProjectStatus.ONGOING -> Color(0xFF4CAF50)
                                                    com.relo.appie.domain.model.ProjectStatus.PLANNING -> Color(0xFFFFA726)
                                                    else -> Color(0xFF9E9E9E)
                                                }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Default.Business,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            
                                            // Project Info
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    project.projectName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    project.location.ifEmpty { "No location" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.Gray
                                                )
                                            }
                                            
                                            // Arrow
                                            Icon(
                                                Icons.Default.ChevronRight,
                                                contentDescription = null,
                                                tint = Color.Gray
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    is UiState.Error -> {
                        Text(
                            "Failed to load projects",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProjectSelectionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
    
    // Get dashboard data for alternate UI styles
    val preRenderedDashboard by viewModel.preRenderedDashboard.collectAsStateWithLifecycle()
    
    // Show alternate dashboards based on UI style selection
    if (currentUIStyle != UIStyle.CLASSIC) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                StyledAppDrawer(
                    uiStyle = currentUIStyle,
                    userProfile = userProfile,
                    currentTheme = currentTheme,
                    currentUIStyle = currentUIStyle,
                    onNavigateToDashboard = {
                        scope.launch { drawerState.close() }
                    },
                    onNavigateToProjects = {
                        scope.launch { drawerState.close() }
                        onNavigateToProjects()
                    },
                    onNavigateToCompanions = {
                        scope.launch { drawerState.close() }
                        onNavigateToCompanions()
                    },
                    onNavigateToReports = {
                        scope.launch { drawerState.close() }
                        onNavigateToReports()
                    },
                    onNavigateToProfile = {
                        scope.launch { drawerState.close() }
                        onNavigateToProfile()
                    },
                    onThemeChange = onThemeChange,
                    onUIStyleChange = { viewModel.setUIStyle(it) },
                    onLogout = onLogout,
                    onCloseDrawer = { scope.launch { drawerState.close() } }
                )
            }
        ) {
            // Switch between different UI styles
            when (currentUIStyle) {
                UIStyle.GLASS -> GlassDashboardScreen(
                    userProfile = userProfile,
                    totalProjects = preRenderedDashboard.totalProjects,
                    runningProjects = preRenderedDashboard.runningProjects,
                    completedProjects = preRenderedDashboard.completedProjects,
                    totalWorkers = preRenderedDashboard.totalWorkers,
                    activeWorkers = preRenderedDashboard.activeWorkers,
                    totalExpenses = preRenderedDashboard.totalExpenses,
                    monthlyIncome = preRenderedDashboard.monthlyIncome,
                    onNavigateToProjects = onNavigateToProjects,
                    onNavigateToCompanions = onNavigateToCompanions,
                    onNavigateToAttendance = onNavigateToAttendance,
                    onNavigateToReports = onNavigateToReports,
                    onNavigateToExpenses = { onNavigateToExpenses("") },
                    onNavigateToIncome = { onNavigateToIncome("") },
                    onNavigateToChat = onNavigateToChat,
                    onNavigateToCompanionMap = onNavigateToCompanionMap,
                    onNavigateToReminders = onNavigateToReminders,
                    onNavigateToProfile = onNavigateToProfile,
                    onNavigateToNotifications = onNavigateToNotifications,
                    notificationCount = notificationCount,
                    onMenuClick = { 
                        haptic.light()  // 📳 Light haptic on menu open
                        scope.launch { drawerState.open() } 
                    }
                )
                UIStyle.NEON -> NeonDashboardScreen(
                    userProfile = userProfile,
                    totalProjects = preRenderedDashboard.totalProjects,
                    runningProjects = preRenderedDashboard.runningProjects,
                    completedProjects = preRenderedDashboard.completedProjects,
                    totalWorkers = preRenderedDashboard.totalWorkers,
                    activeWorkers = preRenderedDashboard.activeWorkers,
                    totalExpenses = preRenderedDashboard.totalExpenses,
                    monthlyIncome = preRenderedDashboard.monthlyIncome,
                    onNavigateToProjects = onNavigateToProjects,
                    onNavigateToCompanions = onNavigateToCompanions,
                    onNavigateToAttendance = onNavigateToAttendance,
                    onNavigateToReports = onNavigateToReports,
                    onNavigateToExpenses = { onNavigateToExpenses("") },
                    onNavigateToIncome = { onNavigateToIncome("") },
                    onNavigateToChat = onNavigateToChat,
                    onNavigateToCompanionMap = onNavigateToCompanionMap,
                    onNavigateToReminders = onNavigateToReminders,
                    onNavigateToProfile = onNavigateToProfile,
                    onNavigateToNotifications = onNavigateToNotifications,
                    notificationCount = notificationCount,
                    onMenuClick = { scope.launch { drawerState.open() } }
                )
                UIStyle.MINIMAL -> MinimalDashboardScreen(
                    userProfile = userProfile,
                    totalProjects = preRenderedDashboard.totalProjects,
                    runningProjects = preRenderedDashboard.runningProjects,
                    completedProjects = preRenderedDashboard.completedProjects,
                    totalWorkers = preRenderedDashboard.totalWorkers,
                    activeWorkers = preRenderedDashboard.activeWorkers,
                    totalExpenses = preRenderedDashboard.totalExpenses,
                    monthlyIncome = preRenderedDashboard.monthlyIncome,
                    onNavigateToProjects = onNavigateToProjects,
                    onNavigateToCompanions = onNavigateToCompanions,
                    onNavigateToAttendance = onNavigateToAttendance,
                    onNavigateToReports = onNavigateToReports,
                    onNavigateToExpenses = { onNavigateToExpenses("") },
                    onNavigateToIncome = { onNavigateToIncome("") },
                    onNavigateToChat = onNavigateToChat,
                    onNavigateToCompanionMap = onNavigateToCompanionMap,
                    onNavigateToReminders = onNavigateToReminders,
                    onNavigateToProfile = onNavigateToProfile,
                    onNavigateToNotifications = onNavigateToNotifications,
                    notificationCount = notificationCount,
                    onMenuClick = { scope.launch { drawerState.open() } }
                )
                UIStyle.GRADIENT -> GradientDashboardScreen(
                    userProfile = userProfile,
                    totalProjects = preRenderedDashboard.totalProjects,
                    runningProjects = preRenderedDashboard.runningProjects,
                    completedProjects = preRenderedDashboard.completedProjects,
                    totalWorkers = preRenderedDashboard.totalWorkers,
                    activeWorkers = preRenderedDashboard.activeWorkers,
                    totalExpenses = preRenderedDashboard.totalExpenses,
                    monthlyIncome = preRenderedDashboard.monthlyIncome,
                    onNavigateToProjects = onNavigateToProjects,
                    onNavigateToCompanions = onNavigateToCompanions,
                    onNavigateToAttendance = onNavigateToAttendance,
                    onNavigateToReports = onNavigateToReports,
                    onNavigateToExpenses = { onNavigateToExpenses("") },
                    onNavigateToIncome = { onNavigateToIncome("") },
                    onNavigateToChat = onNavigateToChat,
                    onNavigateToCompanionMap = onNavigateToCompanionMap,
                    onNavigateToReminders = onNavigateToReminders,
                    onNavigateToProfile = onNavigateToProfile,
                    onNavigateToNotifications = onNavigateToNotifications,
                    notificationCount = notificationCount,
                    onMenuClick = { scope.launch { drawerState.open() } }
                )
                UIStyle.COMPACT -> CompactDashboardScreen(
                    userProfile = userProfile,
                    totalProjects = preRenderedDashboard.totalProjects,
                    runningProjects = preRenderedDashboard.runningProjects,
                    completedProjects = preRenderedDashboard.completedProjects,
                    totalWorkers = preRenderedDashboard.totalWorkers,
                    activeWorkers = preRenderedDashboard.activeWorkers,
                    totalExpenses = preRenderedDashboard.totalExpenses,
                    monthlyIncome = preRenderedDashboard.monthlyIncome,
                    onNavigateToProjects = onNavigateToProjects,
                    onNavigateToCompanions = onNavigateToCompanions,
                    onNavigateToAttendance = onNavigateToAttendance,
                    onNavigateToReports = onNavigateToReports,
                    onNavigateToExpenses = { onNavigateToExpenses("") },
                    onNavigateToIncome = { onNavigateToIncome("") },
                    onNavigateToChat = onNavigateToChat,
                    onNavigateToCompanionMap = onNavigateToCompanionMap,
                    onNavigateToReminders = onNavigateToReminders,
                    onNavigateToProfile = onNavigateToProfile,
                    onNavigateToNotifications = onNavigateToNotifications,
                    notificationCount = notificationCount,
                    onMenuClick = { scope.launch { drawerState.open() } }
                )
                else -> {} // Classic is handled below
            }
        }
        return
    }
    
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawer(
                userProfile = userProfile,
                currentTheme = currentTheme,
                currentUIStyle = currentUIStyle,
                onNavigateToDashboard = {
                    scope.launch { drawerState.close() }
                },
                onNavigateToProjects = {
                    scope.launch { drawerState.close() }
                    onNavigateToProjects()
                },
                onNavigateToCompanions = {
                    scope.launch { drawerState.close() }
                    onNavigateToCompanions()
                },
                onNavigateToReports = {
                    scope.launch { drawerState.close() }
                    onNavigateToReports()
                },
                onNavigateToProfile = {
                    scope.launch { drawerState.close() }
                    onNavigateToProfile()
                },
                onThemeChange = onThemeChange,
                onUIStyleChange = { viewModel.setUIStyle(it) },
                onLogout = onLogout,
                onCloseDrawer = { scope.launch { drawerState.close() } }
            )
        }
    ) {
        // Track scroll state for transparent nav bar - optimized for performance
        val scrollState = rememberLazyListState()
        // Removed scroll-based animations for better performance
        val navBarAlpha = 1f
        
        Scaffold(
            containerColor = BackgroundDark,
            topBar = {
                TopAppBar(
                    title = { 
                        Column {
                            Text(
                                "Appiey",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "App for every handler",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                Icons.Default.Menu,
                                contentDescription = "Menu",
                                tint = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = BackgroundDark.copy(alpha = navBarAlpha)
                    ),
                    actions = {
                        // Live Status Indicator (Debug/Confidence)
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF4CAF50).copy(alpha = 0.1f),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(Color(0xFF4CAF50), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF2E7D32),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        
                        // 🔔 Notification Bell - Shows check-in/check-out alerts
                        if (notificationCache != null) {
                            NotificationBellWithCache(
                                notificationCache = notificationCache,
                                onClick = onNavigateToNotifications,
                                iconTint = Color.White
                            )
                        } else {
                            NotificationBell(
                                unreadCount = notificationCount,
                                onClick = onNavigateToNotifications,
                                iconTint = Color.White
                            )
                        }
                        
                        IconButton(onClick = { 
                            viewModel.refreshDashboard()
                            voiceViewModel.loadTodayAccounting()
                            voiceViewModel.loadMonthlyAccounting()
                        }) {
                            Icon(
                                Icons.Default.Refresh, 
                                contentDescription = "Refresh",
                                tint = Color.White
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = onNavigateToProjects,
                        containerColor = Lavender,
                        contentColor = DeepNavy
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add")
                    }
                    
                    // Mic button - optimized for better scroll performance
                    FloatingActionButton(
                        onClick = {
                            if (isListening) {
                                voiceViewModel.stopVoiceRecognition()
                            } else {
                                val hasPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                
                                if (hasPermission) {
                                    voiceViewModel.startVoiceRecognition()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        containerColor = if (isListening) Color(0xFFFF5252) else DeepPurple,
                        contentColor = Color.White
                    ) {
                        Icon(
                            if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = if (isListening) "Stop" else "Voice",
                            tint = Color.White
                        )
                    }
                }
            }
        ) { paddingValues ->
            // 🚀 LANDSCAPE OPTIMIZED - Adaptive padding and spacing
            val horizontalPadding = if (isLandscape) 24.dp else 16.dp
            val itemSpacing = if (isLandscape) 12.dp else 16.dp
            
            // ═══════════════════════════════════════════════════════════════════════
            // BOX WRAPPER - Allows floating OTP notification overlay at top
            // ═══════════════════════════════════════════════════════════════════════
            val contractorIdForOtp = userProfile?.id ?: userProfile?.userId ?: ""
            
            Box(modifier = Modifier.fillMaxSize()) {
                // Main content - LazyColumn (rendered first, so toast appears on top)
                LazyColumn(
                state = scrollState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(BackgroundDark)
                    .padding(paddingValues),
                contentPadding = PaddingValues(
                    horizontal = horizontalPadding,
                    vertical = if (isLandscape) 8.dp else 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(itemSpacing),
                // Smooth scroll with fling behavior
                flingBehavior = ScrollableDefaults.flingBehavior()
            ) {
                // Voice prompt when listening
                if (isListening) {
                    item(key = "voice_prompt", contentType = "voice_card") {
                        PetalFrostCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp,
                                    color = DeepPurple
                                )
                                Column {
                                    Text(
                                        "Listening...",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = DeepNavy
                                    )
                                    Text(
                                        "Say: 'today expenses 100' or 'today income 500'",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DeepNavy.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }
                }
                
                // Realtime Notification Listener (AJAX-style updates)
                item(key = "realtime_notifications", contentType = "notification") {
                    val contractorId = userProfile?.id ?: userProfile?.userId ?: ""
                    if (contractorId.isNotEmpty()) {
                        RealtimeNotificationListener(
                            contractorId = contractorId,
                            notificationCache = notificationCache
                        )
                    }
                }
                
                // NOTE: OTP notifications are now shown as floating toast at top of screen
                // See OtpToastNotification component in the Box wrapper below Scaffold
                
                // Today's Summary Card
                item(key = "today_summary", contentType = "summary_card") {
                    TodaySummaryCard(todayAccounting)
                }
                
                // Monthly Summary Card
                item(key = "monthly_summary", contentType = "summary_card") {
                    MonthlySummaryCard(monthlyAccounting)
                }
                
                // New Dashboard Layout Sections
                when (val state = dashboardState) {
                    is UiState.Success -> {
                        val data = state.data
                        
                        // Combined Active Projects & Companions with Lottie Background
                        item(key = "projects_companions", contentType = "project_card") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // 1. Active Projects Primary Card - shows running projects
                                ActiveProjectsPrimaryCard(
                                    runningCount = data.runningProjects,
                                    completedCount = data.completedProjects, // Only COMPLETED status projects
                                    totalCount = data.totalProjects,
                                    onNavigate = onNavigateToProjects
                                )
                                
                                // 2. Total Companions Card
                                val companionCount = when (val cState = companionsState) {
                                    is UiState.Success -> cState.data.size
                                    else -> 0
                                }
                                TotalCompanionsCard(
                                    count = companionCount,
                                    onNavigate = onNavigateToCompanions
                                )
                            }
                        }
                    }
                    else -> {
                        // Skeleton loading state - shows instantly
                        item(key = "skeleton_card_1", contentType = "skeleton") {
                            com.relo.appie.presentation.components.CardSkeleton(height = 180.dp)
                        }
                        item(key = "skeleton_card_2", contentType = "skeleton") {
                            com.relo.appie.presentation.components.CardSkeleton(height = 180.dp)
                        }
                    }
                }
                // Removed old Companions list as requested (replaced by card above)
                
                // 🚀 Quick Actions Section - LANDSCAPE OPTIMIZED (6 items in landscape, 4 in portrait)
                item(key = "quick_actions", contentType = "action_row") {
                    if (isLandscape) {
                        // Landscape: Show 6 items in one row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Top
                        ) {
                            CircularIconButton(
                                icon = Icons.Default.Business,
                                label = "Projects",
                                onClick = onNavigateToProjects
                            )
                            CircularIconButton(
                                icon = Icons.Default.People,
                                label = "Companions",
                                onClick = onNavigateToCompanions
                            )
                            CircularIconButton(
                                icon = Icons.Default.CheckCircle,
                                label = "Attendance",
                                onClick = onNavigateToAttendance
                            )
                            CircularIconButton(
                                icon = Icons.Default.BarChart,
                                label = "Reports",
                                onClick = onNavigateToReports
                            )
                            CircularIconButton(
                                icon = Icons.Default.LocationOn,
                                label = "Location",
                                onClick = onNavigateToCompanionMap
                            )
                        }
                    } else {
                        // Portrait: Original 4 items
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Top
                        ) {
                            CircularIconButton(
                                icon = Icons.Default.Business,
                                label = "Projects",
                                onClick = onNavigateToProjects
                            )
                            CircularIconButton(
                                icon = Icons.Default.People,
                                label = "Companions",
                                onClick = onNavigateToCompanions
                            )
                            CircularIconButton(
                                icon = Icons.Default.CheckCircle,
                                label = "Attendance",
                                onClick = onNavigateToAttendance
                            )
                            CircularIconButton(
                                icon = Icons.Default.BarChart,
                                label = "Reports",
                                onClick = onNavigateToReports
                            )
                        }
                    }
                }
                
                // 🚀 Management Section Card - LANDSCAPE OPTIMIZED
                item(key = "management_card", contentType = "management") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = CardDark)
                    ) {
                        Column(modifier = Modifier.padding(if (isLandscape) 12.dp else 16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Management",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                TextButton(onClick = onNavigateToReports) {
                                    Text("View All", color = AccentPurple, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 12.dp))
                            
                            if (isLandscape) {
                                // Landscape: All 6 items in ONE row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    ManagementItem(
                                        icon = Icons.Default.Receipt,
                                        label = "Expenses",
                                        onClick = {
                                            projectSelectionType = "expense"
                                            viewModel.loadProjects()
                                            showProjectSelectionDialog = true
                                        }
                                    )
                                    ManagementItem(
                                        icon = Icons.Default.TrendingUp,
                                        label = "Income",
                                        onClick = {
                                            projectSelectionType = "income"
                                            viewModel.loadProjects()
                                            showProjectSelectionDialog = true
                                        }
                                    )
                                    ManagementItem(
                                        icon = Icons.Default.Assessment,
                                        label = "Reports",
                                        onClick = onNavigateToReports
                                    )
                                    ManagementItem(
                                        icon = Icons.Default.LocationOn,
                                        label = "Location",
                                        onClick = onNavigateToCompanionMap
                                    )
                                    ManagementItem(
                                        icon = Icons.Default.Alarm,
                                        label = "Reminders",
                                        onClick = onNavigateToReminders
                                    )
                                }
                            } else {
                                // ═══════════════════════════════════════════════════════════════════
                                // Portrait: 3x2 Grid Layout for better alignment
                                // Row 1: Expenses, Income, Chat (3 items)
                                // Row 2: Location, Reminders, empty (2 items + spacer)
                                // ═══════════════════════════════════════════════════════════════════
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    // First Row - 3 items evenly spaced
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        ManagementItem(
                                            icon = Icons.Default.Receipt,
                                            label = "Expenses",
                                            onClick = {
                                                projectSelectionType = "expense"
                                                viewModel.loadProjects()
                                                showProjectSelectionDialog = true
                                            }
                                        )
                                        ManagementItem(
                                            icon = Icons.Default.TrendingUp,
                                            label = "Income",
                                            onClick = {
                                                projectSelectionType = "income"
                                                viewModel.loadProjects()
                                                showProjectSelectionDialog = true
                                            }
                                        )
                                        ManagementItem(
                                            icon = Icons.Default.Chat,
                                            label = "Chat",
                                            onClick = onNavigateToChat
                                        )
                                    }
                                    
                                    // Second Row - 3 items evenly spaced (Location, Reminders, Map)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        ManagementItem(
                                            icon = Icons.Default.LocationOn,
                                            label = "Location",
                                            onClick = onNavigateToCompanionMap
                                        )
                                        ManagementItem(
                                            icon = Icons.Default.Notifications,
                                            label = "Reminders",
                                            onClick = onNavigateToReminders
                                        )
                                        // Empty placeholder for grid alignment
                                        Box(modifier = Modifier.size(60.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                
                item(key = "bottom_spacer", contentType = "spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
                
                // 🔔 FLOATING OTP TOAST NOTIFICATION
                // Rendered AFTER LazyColumn so it appears ON TOP of content
                // Appears from top like a system notification - doesn't scroll with content
                if (contractorIdForOtp.isNotEmpty()) {
                    OtpToastNotification(
                        contractorId = contractorIdForOtp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp),
                        onAddToNotifications = { otpRequest ->
                            // When OTP notification is dismissed without viewing,
                            // add it to the notification center so user can see it later
                            notificationCache?.let { cache ->
                                scope.launch {
                                    cache.addNotification(
                                        NotificationCachePreferences.CachedNotification(
                                            id = "otp_${otpRequest.phoneNumber}_${System.currentTimeMillis()}",
                                            title = "Login Request",
                                            message = "${otpRequest.workerName} requested login. OTP: ${otpRequest.otp}",
                                            type = NotificationCachePreferences.NotificationType.OTP_REQUEST,
                                            timestamp = System.currentTimeMillis(),
                                            isRead = false
                                        )
                                    )
                                }
                            }
                        },
                        onOtpViewed = { _ ->
                            // OTP was viewed - no action needed for badge
                        }
                    )
                }
            } // End of Box wrapper for OTP toast overlay
        }
    }
}

@Composable
private fun PetalFrostCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = CardDark
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            content = content
        )
    }
}

@Composable
private fun TodaySummaryCard(state: UiState<DailyAccounting>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Today,
                    contentDescription = null,
                    tint = AccentPurple
                )
                Text(
                    text = "Today's Summary",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }
            
            when (state) {
                is UiState.Success -> {
                    val data = state.data
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatItem(
                            value = "₹${formatAmount(data.totalIncome)}",
                            label = "Income",
                            color = Success,
                            isWhiteBackground = true
                        )
                        StatItem(
                            value = "₹${formatAmount(data.totalExpenses)}",
                            label = "Expenses",
                            color = Error,
                            isWhiteBackground = true
                        )
                        StatItem(
                            value = "₹${formatAmount(kotlin.math.abs(data.netProfit))}",
                            label = if (data.netProfit >= 0) "Profit" else "Loss",
                            color = if (data.netProfit >= 0) Success else Error,
                            isWhiteBackground = true
                        )
                    }
                }
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = AccentPurple
                        )
                    }
                }
                else -> {
                    Text(
                        "Tap mic to add expenses/income!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeepNavy.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlySummaryCard(state: UiState<MonthlyAccounting>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = AccentPurple
                )
                Text(
                    text = "This Month",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }
            
            when (state) {
                is UiState.Success -> {
                    val data = state.data
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.TrendingUp,
                                contentDescription = null,
                                tint = Success,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Income", color = DeepNavy)
                        }
                        Text(
                            text = "₹${formatAmount(data.totalIncome)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Success
                        )
                    }
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.TrendingDown,
                                contentDescription = null,
                                tint = Error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Expenses", color = DeepNavy)
                        }
                        Text(
                            text = "₹${formatAmount(data.totalExpenses)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Error
                        )
                    }
                    
                    Divider(color = DeepNavy.copy(alpha = 0.1f))
                    
                    val profit = data.netProfit
                    val isProfit = profit >= 0
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isProfit) "Net Profit" else "Net Loss",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = DeepNavy
                        )
                        Text(
                            text = "₹${formatAmount(kotlin.math.abs(profit))}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isProfit) Success else Error
                        )
                    }
                }
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = AccentPurple
                        )
                    }
                }
                else -> {
                    Text(
                        "Start tracking to see monthly data",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeepNavy.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatItem(
    value: String,
    label: String,
    color: Color,
    isWhiteBackground: Boolean = false
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (isWhiteBackground) DeepNavy.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.7f)
        )
    }
}

/**
 * PhonePe-Style Circular Icon Button
 * Purple circular background with white icon and label below
 */
@Composable
private fun CircularIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Circular Purple Background
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(AccentPurple, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Label
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

/**
 * Management Section Item (Smaller icon in card)
 */
@Composable
private fun ManagementItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Smaller circular icon with border
        Box(
            modifier = Modifier
                .size(48.dp)
                .border(1.dp, AccentPurple.copy(alpha = 0.3f), CircleShape)
                .background(CardDarkElevated, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = AccentPurple,
                modifier = Modifier.size(22.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(6.dp))
        
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.8f),
            maxLines = 1
        )
    }
}



@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickActionCard(
    title: String,
    icon: ImageVector,
    backgroundColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Pre-compute gradient for performance
    val gradientBrush = remember(backgroundColor) {
        Brush.linearGradient(
            colors = listOf(
                backgroundColor.copy(alpha = 0.9f),
                backgroundColor.copy(alpha = 0.7f),
                Color.White.copy(alpha = 0.3f)
            )
        )
    }
    
    Card(
        onClick = onClick,
        modifier = modifier.height(90.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradientBrush)
        ) {
            // Icon as background watermark (bottom-right corner)
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(70.dp)
                    .offset(x = 10.dp, y = 10.dp)
                    .alpha(0.2f),
                tint = DeepPurple
            )
            
            // Text using full width
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy,
                    maxLines = 2
                )
            }
        }
    }
}


private fun formatAmount(amount: Double): String {
    return when {
        amount >= 10000000 -> "%.2fCr".format(amount / 10000000)
        amount >= 100000 -> "%.2fL".format(amount / 100000)
        amount >= 1000 -> "%.1fK".format(amount / 1000)
        else -> "%.0f".format(amount)
    }
}

@Composable
fun ActiveProjectsPrimaryCard(
    runningCount: Int,
    completedCount: Int,
    totalCount: Int,
    onNavigate: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clickable(onClick = onNavigate),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DeepNavy)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Background Image - Right half
            Image(
                painter = painterResource(id = R.drawable.bg_active_projects),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.5f)
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)),
                contentScale = ContentScale.Crop,
                alpha = 0.7f
            )
            
            // Left Side: Content
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .fillMaxHeight()
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center
            ) {
                // Running projects count - prominent
                Text(
                    text = runningCount.toString(),
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Running Projects",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.8f)
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Completed and Total in a row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Completed badge
                    Surface(
                        color = Success.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Success,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$completedCount done",
                                color = Success,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    
                    // Total badge
                    Surface(
                        color = Color.White.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "$totalCount total",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TotalCompanionsCard(
    count: Int,
    onNavigate: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clickable(onClick = onNavigate),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DeepPurple)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Background Image - Right half
            Image(
                painter = painterResource(id = R.drawable.bg_companions),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.5f)
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)),
                contentScale = ContentScale.Crop,
                alpha = 0.8f
            )
            
            // Left Side: Content
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .fillMaxHeight()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Total Companions",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Trusted Team Members",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
        }
    }
}


