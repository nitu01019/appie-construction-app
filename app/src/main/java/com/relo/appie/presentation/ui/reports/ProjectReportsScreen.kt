package com.relo.appie.presentation.ui.reports

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.presentation.components.AnimatedCard
import com.relo.appie.presentation.components.ShimmerEffect
import com.relo.appie.presentation.components.rememberSmoothFlingBehavior
import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.model.ExpenseCategory
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.displayName
import com.relo.appie.domain.model.icon
import com.relo.appie.presentation.theme.Success
import com.relo.appie.presentation.theme.Error
import com.relo.appie.presentation.theme.Warning
import com.relo.appie.presentation.theme.Category1
import com.relo.appie.presentation.theme.Category2
import com.relo.appie.presentation.theme.Category3
import com.relo.appie.presentation.theme.Category4
import com.relo.appie.presentation.theme.Category5
import com.relo.appie.presentation.theme.Category6

/**
 * ProjectReportsScreen - Financial reports per project with graphs
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectReportsScreen(
    onNavigateBack: () -> Unit,
    viewModel: ReportsViewModel = hiltViewModel()
) {
    val projectsState by viewModel.projectsWithExpensesState.collectAsStateWithLifecycle()
    
    LaunchedEffect(Unit) {
        viewModel.loadAllProjectsWithExpenses()
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Project Reports") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadAllProjectsWithExpenses() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { paddingValues ->
        when (projectsState) {
            is UiState.Loading -> {
                // 🚀 Skeleton loading for better perceived performance
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Skeleton for summary card
                    item {
                        ShimmerEffect(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                        )
                    }
                    // Skeleton for project cards
                    items(3) {
                        ShimmerEffect(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                        )
                    }
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text((projectsState as UiState.Error).message)
                        Button(onClick = { viewModel.loadAllProjectsWithExpenses() }) {
                            Text("Retry")
                        }
                    }
                }
            }
            is UiState.Empty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            Icons.Default.Assessment,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("No projects yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Create projects to see reports",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            is UiState.Success -> {
                val projectsData = (projectsState as UiState.Success<List<ProjectWithExpenses>>).data
                val listState = rememberLazyListState()
                
                // 🚀 ULTRA-OPTIMIZED LazyColumn for smooth scrolling
                // - Stable keys for efficient recomposition
                // - No heavy animations during scroll
                // - Lightweight card rendering
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    flingBehavior = rememberSmoothFlingBehavior()
                ) {
                    // Summary Card - stable key
                    item(key = "summary_card") {
                        OverallSummaryCard(projectsData)
                    }
                    
                    // Per-Project Reports - stable keys for smooth scroll
                    items(
                        items = projectsData,
                        key = { it.project.projectId }
                    ) { projectData ->
                        ProjectReportCard(projectData)
                    }
                    
                    // Bottom spacing
                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun OverallSummaryCard(projectsData: List<ProjectWithExpenses>) {
    // Stable calculations with remember
    val totalBudget = remember(projectsData) { projectsData.sumOf { it.project.estimatedBudget } }
    val totalExpenses = remember(projectsData) { projectsData.sumOf { it.totalExpenses } }
    val totalMaterialExpenses = remember(projectsData) { projectsData.sumOf { it.totalMaterialExpenses } }
    val totalWorkerWages = remember(projectsData) { projectsData.sumOf { it.totalWorkerWages } }
    val totalIncome = remember(projectsData) { projectsData.sumOf { it.totalIncome } }
    val cashBalance = remember(projectsData) { totalIncome - totalExpenses }
    val overallSavings = remember(projectsData) { totalBudget - totalExpenses }
    val isProfit = remember(projectsData) { overallSavings >= 0 }
    val isCashPositive = remember(projectsData) { cashBalance >= 0 }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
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
                    Icons.Default.Assessment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Overall Summary",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            
            // First Row: Projects, Budget, Spent
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryItem(
                    label = "Projects",
                    value = "${projectsData.size}",
                    icon = Icons.Default.Folder
                )
                SummaryItem(
                    label = "Total Budget",
                    value = "₹${formatLargeAmount(totalBudget)}",
                    icon = Icons.Default.AccountBalance
                )
                SummaryItem(
                    label = "Total Spent",
                    value = "₹${formatLargeAmount(totalExpenses)}",
                    icon = Icons.Default.Payments
                )
            }
            
            // Expense Breakdown: Materials + Worker Wages
            if (totalMaterialExpenses > 0 || totalWorkerWages > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Materials
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Construction,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "₹${formatLargeAmount(totalMaterialExpenses)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Materials",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }
                    
                    // Divider
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .width(1.dp)
                            .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.3f))
                    )
                    
                    // Worker Wages
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Groups,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "₹${formatLargeAmount(totalWorkerWages)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Worker Wages",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }
                }
            }
            
            // Cash Received Row
            if (totalIncome > 0) {
                Divider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                
                // Cash Received Card (Green)
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFE8F5E9)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color(0xFF2E7D32)
                            )
                            Column {
                                Text(
                                    text = "Total Cash Received",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E7D32)
                                )
                                Text(
                                    text = "${projectsData.sumOf { it.incomes.size }} payments",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF558B2F)
                                )
                            }
                        }
                        Text(
                            text = "+₹${formatLargeAmount(totalIncome)}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32)
                        )
                    }
                }
                
                // Cash Balance Card
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCashPositive) Color(0xFFE3F2FD) else Color(0xFFFFEBEE)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                if (isCashPositive) Icons.Default.Wallet else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (isCashPositive) Color(0xFF1976D2) else Error
                            )
                            Text(
                                text = if (isCashPositive) "Cash Balance" else "Cash Shortage",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isCashPositive) Color(0xFF1976D2) else Error
                            )
                        }
                        Text(
                            text = "₹${formatLargeAmount(kotlin.math.abs(cashBalance))}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isCashPositive) Color(0xFF1976D2) else Error
                        )
                    }
                }
            }
            
            Divider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
            
            // Budget Profit/Loss Indicator
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isProfit) Success.copy(alpha = 0.15f) else Error.copy(alpha = 0.15f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (isProfit) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                            contentDescription = null,
                            tint = if (isProfit) Success else Error
                        )
                        Text(
                            text = if (isProfit) "Budget Savings" else "Budget Overrun",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isProfit) Success else Error
                        )
                    }
                    Text(
                        text = "₹${formatLargeAmount(kotlin.math.abs(overallSavings))}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isProfit) Success else Error
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryItem(label: String, value: String, icon: ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProjectReportCard(projectData: ProjectWithExpenses) {
    var expanded by remember { mutableStateOf(false) }
    var showDateWise by remember { mutableStateOf(false) }
    var showWorkerWages by remember { mutableStateOf(false) }
    
    // Stable calculations - only recalculate when projectData changes
    val budget = remember(projectData) { projectData.project.estimatedBudget }
    val spent = remember(projectData) { projectData.totalExpenses }
    val materialExpenses = remember(projectData) { projectData.totalMaterialExpenses }
    val workerWages = remember(projectData) { projectData.totalWorkerWages }
    val income = remember(projectData) { projectData.totalIncome }
    val cashBalance = remember(projectData) { projectData.cashBalance }
    val remaining = remember(projectData) { budget - spent }
    val isUnderBudget = remember(projectData) { remaining >= 0 }
    val isCashPositive = remember(projectData) { cashBalance >= 0 }
    val percentageUsed = remember(projectData) { if (budget > 0) (spent / budget * 100).coerceIn(0.0, 150.0) else 0.0 }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = projectData.project.projectName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${projectData.expenses.size} expenses",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (projectData.incomes.isNotEmpty()) {
                            Text(
                                text = "• ${projectData.incomes.size} payments",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF2E7D32)
                            )
                        }
                        if (projectData.attendances.isNotEmpty()) {
                            Text(
                                text = "• ${projectData.attendances.size} attendance",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF1976D2)
                            )
                        }
                    }
                }
                
                // Status Badge
                Surface(
                    color = if (isUnderBudget) Success.copy(alpha = 0.15f) else Error.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isUnderBudget) "Under Budget" else "Over Budget",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isUnderBudget) Success else Error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            // Budget Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Budget: ₹${formatLargeAmount(budget)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "${percentageUsed.toInt()}% used",
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            percentageUsed > 100 -> Error
                            percentageUsed > 80 -> Warning
                            else -> Success
                        }
                    )
                }
                
                // Progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((percentageUsed / 100f).toFloat().coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    percentageUsed > 100 -> Error
                                    percentageUsed > 80 -> Warning
                                    else -> Success
                                }
                            )
                    )
                }
            }
            
            // Cash Received & Balance Row (if has income)
            if (income > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFE8F5E9))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Cash Received",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF2E7D32)
                        )
                    }
                    Text(
                        text = "+₹${formatLargeAmount(income)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E7D32)
                    )
                }
                
                // Cash Balance
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isCashPositive) Color(0xFFE3F2FD) else Color(0xFFFFEBEE))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (isCashPositive) Icons.Default.Wallet else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (isCashPositive) Color(0xFF1976D2) else Error,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isCashPositive) "Cash Balance" else "Cash Shortage",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (isCashPositive) Color(0xFF1976D2) else Error
                        )
                    }
                    Text(
                        text = "₹${formatLargeAmount(kotlin.math.abs(cashBalance))}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isCashPositive) Color(0xFF1976D2) else Error
                    )
                }
            }
            
            // ═══════════════════════════════════════════════════════════════
            // EXPENSE BREAKDOWN: Material vs Worker Wages
            // ═══════════════════════════════════════════════════════════════
            if (materialExpenses > 0 || workerWages > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFFAFAFA))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Material Expenses
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Construction,
                            contentDescription = null,
                            tint = Color(0xFF6D4C41),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "₹${formatLargeAmount(materialExpenses)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF6D4C41)
                        )
                        Text(
                            text = "Materials",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF888888)
                        )
                    }
                    
                    Divider(
                        modifier = Modifier
                            .height(50.dp)
                            .width(1.dp)
                    )
                    
                    // Worker Wages
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Groups,
                            contentDescription = null,
                            tint = Color(0xFF1976D2),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "₹${formatLargeAmount(workerWages)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1976D2)
                        )
                        Text(
                            text = "Worker Wages",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF888888)
                        )
                    }
                }
            }
            
            // Spent vs Remaining
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "₹${formatLargeAmount(spent)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Spent", style = MaterialTheme.typography.bodySmall)
                }
                
                Divider(
                    modifier = Modifier
                        .height(40.dp)
                        .width(1.dp)
                )
                
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "₹${formatLargeAmount(kotlin.math.abs(remaining))}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isUnderBudget) Success else Error
                    )
                    Text(
                        text = if (isUnderBudget) "Saved" else "Over",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            
            // Expand for Category Breakdown
            if (expanded && projectData.expenses.isNotEmpty()) {
                Divider()
                
                Text(
                    text = "Expense Breakdown",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                
                // Pie Chart
                ExpensePieChart(projectData.categoryBreakdown)
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Category List
                projectData.categoryBreakdown.forEach { (category, amount) ->
                    ExpenseCategoryRow(
                        category = category,
                        amount = amount,
                        percentage = if (spent > 0) (amount / spent * 100) else 0.0
                    )
                }
                
                // ═══════════════════════════════════════════════════════════════
                // DATE-WISE BREAKDOWN SECTION
                // ═══════════════════════════════════════════════════════════════
                if (projectData.expensesByDate.isNotEmpty() || projectData.incomeByDate.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDateWise = !showDateWise },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📅 Date-wise Breakdown",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = if (showDateWise) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    
                    if (showDateWise) {
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Date-wise Expenses
                        if (projectData.expensesByDate.isNotEmpty()) {
                            Text(
                                text = "Expenses by Date",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE53935),
                                fontWeight = FontWeight.Medium
                            )
                            projectData.expensesByDate.entries.take(10).forEach { (date, amount) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = date,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF666666)
                                    )
                                    Text(
                                        text = "₹${formatLargeAmount(amount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFE53935)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        
                        // Date-wise Income
                        if (projectData.incomeByDate.isNotEmpty()) {
                            Text(
                                text = "Income by Date",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF2E7D32),
                                fontWeight = FontWeight.Medium
                            )
                            projectData.incomeByDate.entries.take(10).forEach { (date, amount) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = date,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF666666)
                                    )
                                    Text(
                                        text = "+₹${formatLargeAmount(amount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF2E7D32)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        
                        // Date-wise Worker Wages
                        if (projectData.wagesByDate.isNotEmpty()) {
                            Text(
                                text = "Worker Wages by Date",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF1976D2),
                                fontWeight = FontWeight.Medium
                            )
                            projectData.wagesByDate.entries.take(10).forEach { (date, amount) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = date,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF666666)
                                    )
                                    Text(
                                        text = "₹${formatLargeAmount(amount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF1976D2)
                                    )
                                }
                            }
                        }
                    }
                }
                
                // ═══════════════════════════════════════════════════════════════
                // WORKER-WISE WAGES SECTION
                // ═══════════════════════════════════════════════════════════════
                if (projectData.workerWageBreakdown.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showWorkerWages = !showWorkerWages },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "👷 Worker Wages (${projectData.workerWageBreakdown.size} workers)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = if (showWorkerWages) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    
                    if (showWorkerWages) {
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Worker-wise breakdown
                        projectData.workerWageBreakdown.entries.forEach { (workerName, summary) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFF5F5F5))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = workerName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${summary.daysWorked} days × ₹${formatLargeAmount(summary.dailyWage)}/day",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF666666)
                                    )
                                }
                                Text(
                                    text = "₹${formatLargeAmount(summary.totalWage)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1976D2)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }
            
            // Expand/Collapse indicator
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                modifier = Modifier.align(Alignment.CenterHorizontally),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExpensePieChart(categoryBreakdown: Map<ExpenseCategory, Double>) {
    val total = categoryBreakdown.values.sum()
    if (total == 0.0) return
    
    val colors = listOf(Category1, Category2, Category3, Category4, Category5, Category6)
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Pie Chart
        Box(
            modifier = Modifier.size(120.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(100.dp)) {
                var startAngle = -90f
                categoryBreakdown.entries.forEachIndexed { index, (_, amount) ->
                    val sweepAngle = (amount / total * 360).toFloat()
                    drawArc(
                        color = colors[index % colors.size],
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = true,
                        size = Size(size.width, size.height)
                    )
                    startAngle += sweepAngle
                }
            }
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        // Legend
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            categoryBreakdown.entries.forEachIndexed { index, (category, _) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(colors[index % colors.size], RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = category.displayName(),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpenseCategoryRow(
    category: ExpenseCategory,
    amount: Double,
    percentage: Double
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                category.icon(),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = category.displayName(),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "₹${formatLargeAmount(amount)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${percentage.toInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatLargeAmount(amount: Double): String {
    return when {
        amount >= 10000000 -> "%.2fCr".format(amount / 10000000)
        amount >= 100000 -> "%.2fL".format(amount / 100000)
        amount >= 1000 -> "%.1fK".format(amount / 1000)
        else -> "%.0f".format(amount)
    }
}

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * Data class to hold project with expenses, income, AND worker wages for reporting
 * 
 * SCALABLE FOR MILLIONS:
 * - Lazy calculated totals
 * - Date-wise breakdowns for detailed reports
 * - Worker-wise wage tracking
 * ═══════════════════════════════════════════════════════════════════════════════
 */
data class ProjectWithExpenses(
    val project: Project,
    val expenses: List<Expense>,
    val incomes: List<com.relo.appie.domain.model.Income> = emptyList(),
    val attendances: List<com.relo.appie.domain.model.Attendance> = emptyList(),
    val totalExpenses: Double,                    // Materials + Worker Wages
    val totalMaterialExpenses: Double = 0.0,      // Only material/misc expenses
    val totalWorkerWages: Double = 0.0,           // Only worker wages from attendance
    val totalIncome: Double = 0.0,                // Cash received
    val cashBalance: Double = 0.0,                // totalIncome - totalExpenses
    val categoryBreakdown: Map<ExpenseCategory, Double>,
    val expensesByDate: Map<String, Double> = emptyMap(),   // Date -> Total expense
    val incomeByDate: Map<String, Double> = emptyMap(),     // Date -> Total income
    val wagesByDate: Map<String, Double> = emptyMap(),      // Date -> Total wages
    val workerWageBreakdown: Map<String, WorkerWageSummary> = emptyMap()  // Worker -> Summary
)
