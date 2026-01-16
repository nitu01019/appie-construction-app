package com.relo.appie.presentation.ui.manager

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.DailyWorkerCount
import com.relo.appie.domain.model.MonthlyWorkerSummary
import com.relo.appie.domain.repository.DailyWorkerCountRepository
import com.relo.appie.presentation.components.CategoryPaymentSkeleton
import com.relo.appie.presentation.components.WorkerSummarySkeleton
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * WORKER COUNT SUMMARY SCREEN - Manager Dashboard for Worker Tracking
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * PERFORMANCE OPTIMIZATIONS:
 * - Lifecycle-aware state collection (collectAsStateWithLifecycle)
 * - Lazy list with keys for efficient recomposition
 * - Skeleton loading for instant feedback
 * - Background thread data processing
 * - Stable keys to prevent unnecessary recomposition
 * 
 * Shows manager:
 * - Daily worker counts per project
 * - Monthly aggregates
 * - Worker breakdown (Male/Female/Mason)
 * - Total wages paid
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

// Colors - defined as stable constants to prevent recomposition
private val PrimaryGreen = Color(0xFF075E54)
private val LightGreen = Color(0xFF25D366)
private val CardBackground = Color(0xFFF8F9FA)
private val MaleWorkerColor = Color(0xFF2196F3)
private val FemaleWorkerColor = Color(0xFFE91E63)
private val MasonColor = Color(0xFFFF9800)
private val SkeletonColor = Color(0xFFE0E0E0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerCountSummaryScreen(
    projectId: String,
    projectName: String,
    onNavigateBack: () -> Unit,
    viewModel: WorkerCountSummaryViewModel = hiltViewModel()
) {
    // OPTIMIZATION: Use lifecycle-aware collection to pause when screen is not visible
    val dailyCounts by viewModel.dailyCounts.collectAsStateWithLifecycle()
    val monthlySummary by viewModel.monthlySummary.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedDateRange by viewModel.selectedDateRange.collectAsStateWithLifecycle()
    val categoryTotals by viewModel.categoryTotals.collectAsStateWithLifecycle()
    
    // OPTIMIZATION: Remember lazy list state for scroll position preservation
    val lazyListState = rememberLazyListState()
    
    // Date picker state
    var showDatePicker by remember { mutableStateOf(false) }
    
    // OPTIMIZATION: Animate content alpha for smooth transitions
    val contentAlpha by animateFloatAsState(
        targetValue = if (isLoading && dailyCounts.isEmpty()) 0f else 1f,
        animationSpec = tween(300),
        label = "content_alpha"
    )
    
    // Load data on launch
    LaunchedEffect(projectId) {
        viewModel.loadData(projectId)
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Worker Summary",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = projectName,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = Color.White)
                    }
                },
                actions = {
                    // Date filter button
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(
                            Icons.Default.DateRange,
                            contentDescription = "Filter by Date",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PrimaryGreen,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Tab Row
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = PrimaryGreen,
                contentColor = Color.White
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text("Daily") },
                    icon = { Icon(Icons.Default.Today, null) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text("Monthly") },
                    icon = { Icon(Icons.Default.CalendarMonth, null) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { viewModel.selectTab(2) },
                    text = { Text("Payments") },
                    icon = { Icon(Icons.Default.Payment, null) }
                )
            }
            
            // Date range filter chip
            selectedDateRange?.let { range ->
                Surface(
                    color = LightGreen.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.DateRange,
                                contentDescription = null,
                                tint = PrimaryGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = range.displayText,
                                fontSize = 13.sp,
                                color = PrimaryGreen
                            )
                        }
                        IconButton(
                            onClick = { viewModel.clearDateFilter() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear filter",
                                tint = Color.Gray,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            
            // Loading indicator
            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = LightGreen
                )
            }
            
            // OPTIMIZATION: Show skeleton loading for instant perceived performance
            when (selectedTab) {
                0 -> {
                    if (isLoading && dailyCounts.isEmpty()) {
                        WorkerSummarySkeleton()
                    } else {
                        DailyView(dailyCounts = dailyCounts)
                    }
                }
                1 -> {
                    if (isLoading && monthlySummary == null) {
                        WorkerSummarySkeleton()
                    } else {
                        MonthlyView(summary = monthlySummary)
                    }
                }
                2 -> {
                    if (isLoading && dailyCounts.isEmpty()) {
                        CategoryPaymentSkeleton()
                    } else {
                        PaymentsView(categoryTotals = categoryTotals, dailyCounts = dailyCounts)
                    }
                }
            }
        }
    }
}

/**
 * Payments view showing category-wise breakdown of total payments
 */
@Composable
private fun PaymentsView(
    categoryTotals: CategoryPaymentTotals,
    dailyCounts: List<DailyWorkerCount>
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Grand total card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = PrimaryGreen,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Total Payments",
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "₹${categoryTotals.grandTotalPaid.toLong()}",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${categoryTotals.grandTotalDays} worker days",
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }
        
        // Category breakdown
        item {
            Text(
                text = "Category-wise Breakdown",
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        
        // Male workers
        item {
            CategoryPaymentCard(
                icon = { Icon(Icons.Default.Person, contentDescription = "Male Worker", tint = MaleWorkerColor, modifier = Modifier.size(24.dp)) },
                title = "Male Workers",
                color = MaleWorkerColor,
                totalDays = categoryTotals.maleWorkerDays,
                totalPaid = categoryTotals.maleWorkerTotalPaid,
                avgDailyWage = categoryTotals.maleWorkerAvgDailyWage
            )
        }
        
        // Female workers
        item {
            CategoryPaymentCard(
                icon = { Icon(Icons.Default.Face, contentDescription = "Female Worker", tint = FemaleWorkerColor, modifier = Modifier.size(24.dp)) },
                title = "Female Workers",
                color = FemaleWorkerColor,
                totalDays = categoryTotals.femaleWorkerDays,
                totalPaid = categoryTotals.femaleWorkerTotalPaid,
                avgDailyWage = categoryTotals.femaleWorkerAvgDailyWage
            )
        }
        
        // Masons
        item {
            CategoryPaymentCard(
                icon = { Icon(Icons.Default.Construction, contentDescription = "Mason", tint = MasonColor, modifier = Modifier.size(24.dp)) },
                title = "Masons",
                color = MasonColor,
                totalDays = categoryTotals.masonDays,
                totalPaid = categoryTotals.masonTotalPaid,
                avgDailyWage = categoryTotals.masonAvgDailyWage
            )
        }
        
        // Info note
        item {
            Surface(
                color = Color(0xFFFFF8E1),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = Color(0xFFFF8F00),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "These totals are calculated from ${dailyCounts.size} daily records. Use the date filter to view specific periods.",
                        fontSize = 12.sp,
                        color = Color(0xFF5D4037)
                    )
                }
            }
        }
    }
}

/**
 * Card showing payment details for a single category
 */
@Composable
private fun CategoryPaymentCard(
    icon: @Composable () -> Unit,
    title: String,
    color: Color,
    totalDays: Int,
    totalPaid: Double,
    avgDailyWage: Double
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }
            Spacer(modifier = Modifier.width(16.dp))
            
            // Details
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = color
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$totalDays worker days",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
                if (avgDailyWage > 0) {
                    Text(
                        text = "Avg: ₹${avgDailyWage.toLong()}/day",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }
            
            // Total paid
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "₹${totalPaid.toLong()}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                Text(
                    text = "Total Paid",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
private fun DailyView(dailyCounts: List<DailyWorkerCount>) {
    if (dailyCounts.isEmpty()) {
        EmptyState(message = "No worker counts recorded yet")
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(dailyCounts, key = { it.id }) { count ->
                DailyCountCard(count = count)
            }
        }
    }
}

@Composable
private fun MonthlyView(summary: MonthlyWorkerSummary?) {
    if (summary == null) {
        EmptyState(message = "No monthly data available")
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Summary card
            item {
                MonthlySummaryCard(summary = summary)
            }
            
            // Daily breakdown
            item {
                Text(
                    text = "Daily Breakdown",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            
            items(summary.dailyBreakdown, key = { it.id }) { count ->
                DailyCountCard(count = count, compact = true)
            }
        }
    }
}

@Composable
private fun MonthlySummaryCard(summary: MonthlyWorkerSummary) {
    val monthName = remember(summary.month) {
        SimpleDateFormat("MMMM", Locale.getDefault()).format(
            Calendar.getInstance().apply { set(Calendar.MONTH, summary.month - 1) }.time
        )
    }
    
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PrimaryGreen,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$monthName ${summary.year}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Icon(
                    Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f)
                )
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // Worker breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                WorkerStatColumn(
                    icon = { Icon(Icons.Default.Person, contentDescription = "Male", tint = Color.White, modifier = Modifier.size(22.dp)) },
                    label = "Male",
                    count = summary.totalMaleWorkerDays,
                    wage = summary.totalMaleWages,
                    color = MaleWorkerColor
                )
                WorkerStatColumn(
                    icon = { Icon(Icons.Default.Face, contentDescription = "Female", tint = Color.White, modifier = Modifier.size(22.dp)) },
                    label = "Female",
                    count = summary.totalFemaleWorkerDays,
                    wage = summary.totalFemaleWages,
                    color = FemaleWorkerColor
                )
                WorkerStatColumn(
                    icon = { Icon(Icons.Default.Construction, contentDescription = "Mason", tint = Color.White, modifier = Modifier.size(22.dp)) },
                    label = "Mason",
                    count = summary.totalMasonDays,
                    wage = summary.totalMasonWages,
                    color = MasonColor
                )
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Divider(color = Color.White.copy(alpha = 0.3f))
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Grand totals
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Total Worker Days",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Text(
                        text = "${summary.grandTotalWorkerDays}",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Total Wages",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Text(
                        text = "₹${summary.grandTotalWages.toLong()}",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkerStatColumn(
    icon: @Composable () -> Unit,
    label: String,
    count: Int,
    wage: Double,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "$count",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.7f)
        )
        Text(
            text = "₹${wage.toLong()}",
            fontSize = 12.sp,
            color = LightGreen
        )
    }
}

@Composable
private fun DailyCountCard(
    count: DailyWorkerCount,
    compact: Boolean = false
) {
    val displayDate = remember(count.dateString) {
        try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val outputFormat = SimpleDateFormat("EEE, dd MMM", Locale.getDefault())
            outputFormat.format(inputFormat.parse(count.dateString) ?: Date())
        } catch (e: Exception) {
            count.dateString
        }
    }
    
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 12.dp else 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = PrimaryGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = displayDate,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 13.sp else 14.sp
                    )
                }
                
                if (!compact) {
                    Text(
                        text = "by ${count.companionName}",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(if (compact) 8.dp else 12.dp))
            
            // Worker counts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                WorkerCountChip(
                    icon = { Icon(Icons.Default.Person, contentDescription = "Male", tint = MaleWorkerColor, modifier = Modifier.size(if (compact) 16.dp else 20.dp)) },
                    count = count.maleWorkerCount,
                    wage = count.maleWorkerDailyWage,
                    color = MaleWorkerColor,
                    compact = compact
                )
                WorkerCountChip(
                    icon = { Icon(Icons.Default.Face, contentDescription = "Female", tint = FemaleWorkerColor, modifier = Modifier.size(if (compact) 16.dp else 20.dp)) },
                    count = count.femaleWorkerCount,
                    wage = count.femaleWorkerDailyWage,
                    color = FemaleWorkerColor,
                    compact = compact
                )
                WorkerCountChip(
                    icon = { Icon(Icons.Default.Construction, contentDescription = "Mason", tint = MasonColor, modifier = Modifier.size(if (compact) 16.dp else 20.dp)) },
                    count = count.masonCount,
                    wage = count.masonDailyWage,
                    color = MasonColor,
                    compact = compact
                )
            }
            
            if (!compact) {
                Spacer(modifier = Modifier.height(12.dp))
                
                Divider(color = Color.LightGray.copy(alpha = 0.5f))
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Total
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Total: ${count.totalWorkers} workers",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "₹${count.totalWageForDay.toLong()}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkerCountChip(
    icon: @Composable () -> Unit,
    count: Int,
    wage: Double,
    color: Color,
    compact: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 28.dp else 36.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "$count",
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 14.sp else 16.sp,
            color = color
        )
        if (!compact && wage > 0) {
            Text(
                text = "₹${wage.toLong()}/day",
                fontSize = 10.sp,
                color = Color.Gray
            )
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                Icons.Default.People,
                contentDescription = null,
                tint = Color.LightGray,
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                fontSize = 16.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

/**
 * Category-wise payment totals for display
 */
data class CategoryPaymentTotals(
    val maleWorkerDays: Int = 0,
    val maleWorkerTotalPaid: Double = 0.0,
    val maleWorkerAvgDailyWage: Double = 0.0,
    
    val femaleWorkerDays: Int = 0,
    val femaleWorkerTotalPaid: Double = 0.0,
    val femaleWorkerAvgDailyWage: Double = 0.0,
    
    val masonDays: Int = 0,
    val masonTotalPaid: Double = 0.0,
    val masonAvgDailyWage: Double = 0.0,
    
    val grandTotalDays: Int = 0,
    val grandTotalPaid: Double = 0.0
)

/**
 * Date range for filtering
 */
data class DateRange(
    val startDate: String, // yyyy-MM-dd
    val endDate: String,   // yyyy-MM-dd
    val displayText: String
)

@HiltViewModel
class WorkerCountSummaryViewModel @Inject constructor(
    private val dailyWorkerCountRepository: DailyWorkerCountRepository
) : ViewModel() {
    
    private val _dailyCounts = MutableStateFlow<List<DailyWorkerCount>>(emptyList())
    val dailyCounts = _dailyCounts.asStateFlow()
    
    private val _monthlySummary = MutableStateFlow<MonthlyWorkerSummary?>(null)
    val monthlySummary = _monthlySummary.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()
    
    private val _selectedTab = MutableStateFlow(0)
    val selectedTab = _selectedTab.asStateFlow()
    
    private val _selectedDateRange = MutableStateFlow<DateRange?>(null)
    val selectedDateRange = _selectedDateRange.asStateFlow()
    
    private val _categoryTotals = MutableStateFlow(CategoryPaymentTotals())
    val categoryTotals = _categoryTotals.asStateFlow()
    
    private var currentProjectId: String? = null
    
    fun loadData(projectId: String) {
        currentProjectId = projectId
        loadDailyCounts(projectId)
        loadMonthlySummary(projectId)
    }
    
    fun selectTab(index: Int) {
        _selectedTab.value = index
    }
    
    /**
     * Filter data by date range
     */
    fun setDateRange(startDate: String, endDate: String, displayText: String) {
        _selectedDateRange.value = DateRange(startDate, endDate, displayText)
        currentProjectId?.let { projectId ->
            loadFilteredData(projectId, startDate, endDate)
        }
    }
    
    /**
     * Clear date filter
     */
    fun clearDateFilter() {
        _selectedDateRange.value = null
        currentProjectId?.let { loadData(it) }
    }
    
    /**
     * Load data filtered by date range
     */
    private fun loadFilteredData(projectId: String, startDate: String, endDate: String) {
        viewModelScope.launch {
            _isLoading.value = true
            dailyWorkerCountRepository.getDailyCountsByDateRange(projectId, startDate, endDate).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val counts = resource.data ?: emptyList()
                        _dailyCounts.value = counts
                        calculateCategoryTotals(counts)
                        _isLoading.value = false
                    }
                    is Resource.Error -> {
                        _isLoading.value = false
                    }
                    is Resource.Loading -> {
                        _isLoading.value = true
                    }
                }
            }
        }
    }
    
    /**
     * Calculate category-wise payment totals from list of daily counts
     * OPTIMIZATION: Run on Default dispatcher for CPU-intensive calculations
     */
    private fun calculateCategoryTotals(counts: List<DailyWorkerCount>) {
        viewModelScope.launch {
            val totals = withContext(Dispatchers.Default) {
                var maleDays = 0
                var malePaid = 0.0
                var maleWageSum = 0.0
                var maleWageCount = 0
                
                var femaleDays = 0
                var femalePaid = 0.0
                var femaleWageSum = 0.0
                var femaleWageCount = 0
                
                var masonDays = 0
                var masonPaid = 0.0
                var masonWageSum = 0.0
                var masonWageCount = 0
                
                counts.forEach { count ->
                    // Male workers
                    maleDays += count.maleWorkerCount
                    malePaid += count.maleWorkerTotalWage
                    if (count.maleWorkerDailyWage > 0) {
                        maleWageSum += count.maleWorkerDailyWage
                        maleWageCount++
                    }
                    
                    // Female workers
                    femaleDays += count.femaleWorkerCount
                    femalePaid += count.femaleWorkerTotalWage
                    if (count.femaleWorkerDailyWage > 0) {
                        femaleWageSum += count.femaleWorkerDailyWage
                        femaleWageCount++
                    }
                    
                    // Masons
                    masonDays += count.masonCount
                    masonPaid += count.masonTotalWage
                    if (count.masonDailyWage > 0) {
                        masonWageSum += count.masonDailyWage
                        masonWageCount++
                    }
                }
                
                CategoryPaymentTotals(
                    maleWorkerDays = maleDays,
                    maleWorkerTotalPaid = malePaid,
                    maleWorkerAvgDailyWage = if (maleWageCount > 0) maleWageSum / maleWageCount else 0.0,
                    
                    femaleWorkerDays = femaleDays,
                    femaleWorkerTotalPaid = femalePaid,
                    femaleWorkerAvgDailyWage = if (femaleWageCount > 0) femaleWageSum / femaleWageCount else 0.0,
                    
                    masonDays = masonDays,
                    masonTotalPaid = masonPaid,
                    masonAvgDailyWage = if (masonWageCount > 0) masonWageSum / masonWageCount else 0.0,
                    
                    grandTotalDays = maleDays + femaleDays + masonDays,
                    grandTotalPaid = malePaid + femalePaid + masonPaid
                )
            }
            _categoryTotals.value = totals
        }
    }
    
    private fun loadDailyCounts(projectId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            dailyWorkerCountRepository.getDailyCountsForProject(projectId).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val counts = resource.data ?: emptyList()
                        _dailyCounts.value = counts
                        calculateCategoryTotals(counts)
                        _isLoading.value = false
                    }
                    is Resource.Error -> {
                        _isLoading.value = false
                    }
                    is Resource.Loading -> {
                        _isLoading.value = true
                    }
                }
            }
        }
    }
    
    private fun loadMonthlySummary(projectId: String) {
        viewModelScope.launch {
            val calendar = Calendar.getInstance()
            val month = calendar.get(Calendar.MONTH) + 1
            val year = calendar.get(Calendar.YEAR)
            
            dailyWorkerCountRepository.getMonthlyAggregates(projectId, month, year).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _monthlySummary.value = resource.data
                    }
                    else -> {}
                }
            }
        }
    }
}
