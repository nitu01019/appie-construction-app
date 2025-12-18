package com.relo.appie.presentation.ui.dashboard

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import com.relo.appie.domain.model.DailyAccounting
import com.relo.appie.domain.model.MonthlyAccounting
import com.relo.appie.domain.model.ThemePreference
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.presentation.components.AppDrawer
import com.relo.appie.presentation.theme.*
import kotlinx.coroutines.launch

/**
 * Dashboard Screen with Navigation Drawer (Hamburger Menu)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToExpenses: () -> Unit,
    onNavigateToIncome: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onLogout: () -> Unit,
    userProfile: UserProfile? = null,
    currentTheme: ThemePreference = ThemePreference.SYSTEM,
    onThemeChange: (ThemePreference) -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
    voiceViewModel: VoiceAccountingViewModel = hiltViewModel()
) {
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val todayAccounting by voiceViewModel.todayAccounting.collectAsStateWithLifecycle()
    val monthlyAccounting by voiceViewModel.monthlyAccounting.collectAsStateWithLifecycle()
    val isListening by voiceViewModel.isListening.collectAsStateWithLifecycle()
    val feedbackMessage by voiceViewModel.feedbackMessage.collectAsStateWithLifecycle()
    
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceViewModel.startVoiceRecognition()
        } else {
            Toast.makeText(context, "Microphone permission required", Toast.LENGTH_SHORT).show()
        }
    }
    
    LaunchedEffect(feedbackMessage) {
        feedbackMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            voiceViewModel.clearFeedback()
        }
    }
    
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawer(
                userProfile = userProfile,
                currentTheme = currentTheme,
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
                onLogout = onLogout,
                onCloseDrawer = { scope.launch { drawerState.close() } }
            )
        }
    ) {
        Scaffold(
            containerColor = Color.White,
            topBar = {
                TopAppBar(
                    title = { 
                        Column {
                            Text(
                                "Appiey",
                                color = DeepNavy,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "App for every handler",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepNavy.copy(alpha = 0.6f)
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                Icons.Default.Menu,
                                contentDescription = "Menu",
                                tint = DeepPurple
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.White
                    ),
                    actions = {
                        IconButton(onClick = { 
                            viewModel.refreshDashboard()
                            voiceViewModel.loadTodayAccounting()
                            voiceViewModel.loadMonthlyAccounting()
                        }) {
                            Icon(
                                Icons.Default.Refresh, 
                                contentDescription = "Refresh",
                                tint = DeepPurple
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
                    
                    // Mic button with pulse animation
                    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
                    val scale by infiniteTransition.animateFloat(
                        initialValue = 1f,
                        targetValue = if (isListening) 1.1f else 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(800),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "scale"
                    )
                    
                    FloatingActionButton(
                        onClick = {
                            if (isListening) {
                                voiceViewModel.stopVoiceRecognition()
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        containerColor = if (isListening) Error else DeepPurple,
                        contentColor = Color.White,
                        modifier = Modifier.size((56 * scale).dp)
                    ) {
                        AnimatedVisibility(
                            visible = isListening,
                            enter = scaleIn(),
                            exit = scaleOut()
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop")
                        }
                        AnimatedVisibility(
                            visible = !isListening,
                            enter = scaleIn(),
                            exit = scaleOut()
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = "Voice")
                        }
                    }
                }
            }
        ) { paddingValues ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Voice prompt when listening
                if (isListening) {
                    item {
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
                
                // Today's Summary Card
                item {
                    TodaySummaryCard(todayAccounting)
                }
                
                // Monthly Summary Card
                item {
                    MonthlySummaryCard(monthlyAccounting)
                }
                
                // Stats Row
                when (dashboardState) {
                    is UiState.Success -> {
                        val data = (dashboardState as UiState.Success).data
                        
                        item {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    StatCard(
                                        title = "Active Projects",
                                        value = data.totalProjects.toString(),
                                        icon = Icons.Default.Business,
                                        backgroundColor = DeepPurple,
                                        onClick = onNavigateToProjects
                                    )
                                }
                                item {
                                    StatCard(
                                        title = "Companions",
                                        value = data.totalWorkers.toString(),
                                        icon = Icons.Default.People,
                                        backgroundColor = DeepNavy,
                                        onClick = onNavigateToCompanions
                                    )
                                }
                            }
                        }
                    }
                    else -> {}
                }
                
                // Quick Actions
                item {
                    Text(
                        text = "Quick Actions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavy
                    )
                }
                
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickActionCard(
                            title = "Projects",
                            icon = Icons.Default.Business,
                            backgroundColor = Lavender,
                            onClick = onNavigateToProjects,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionCard(
                            title = "Companions",
                            icon = Icons.Default.People,
                            backgroundColor = PetalFrost,
                            onClick = onNavigateToCompanions,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickActionCard(
                            title = "Attendance",
                            icon = Icons.Default.CheckCircle,
                            backgroundColor = Parchment,
                            onClick = onNavigateToAttendance,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionCard(
                            title = "Reports",
                            icon = Icons.Default.BarChart,
                            backgroundColor = Lavender,
                            onClick = onNavigateToReports,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                
                // View Reports Button
                item {
                    Button(
                        onClick = onNavigateToReports,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DeepPurple,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Assessment, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("View Detailed Reports")
                    }
                }
                
                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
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
            containerColor = PetalFrost.copy(alpha = 0.5f)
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
            containerColor = Lavender.copy(alpha = 0.5f)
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
                    tint = DeepPurple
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
                            color = Success
                        )
                        StatItem(
                            value = "₹${formatAmount(data.totalExpenses)}",
                            label = "Expenses",
                            color = Error
                        )
                        StatItem(
                            value = "₹${formatAmount(kotlin.math.abs(data.netProfit))}",
                            label = if (data.netProfit >= 0) "Profit" else "Loss",
                            color = if (data.netProfit >= 0) Success else Error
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
                            color = DeepPurple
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
            containerColor = Parchment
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
                    tint = DeepPurple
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
                            color = DeepPurple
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
    color: Color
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
            color = DeepNavy.copy(alpha = 0.7f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    backgroundColor: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .width(160.dp)
            .height(120.dp)
            .shadow(8.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = backgroundColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }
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
    Card(
        onClick = onClick,
        modifier = modifier
            .height(80.dp)
            .shadow(4.dp, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = backgroundColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = DeepPurple
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = DeepNavy
            )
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
