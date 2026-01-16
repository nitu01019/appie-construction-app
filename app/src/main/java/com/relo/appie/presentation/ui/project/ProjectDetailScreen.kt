@file:Suppress("UNUSED_PARAMETER")
package com.relo.appie.presentation.ui.project

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.model.ExpenseCategory
import com.relo.appie.domain.model.Income
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.model.displayName
import com.relo.appie.domain.model.icon
import com.relo.appie.domain.model.ProjectSummary
import com.relo.appie.domain.model.ProjectStatus
import com.relo.appie.domain.model.IncomeSource
import com.relo.appie.presentation.components.InlineLoading
import com.relo.appie.presentation.components.LoadingAnimation
import com.relo.appie.presentation.components.ProjectDetailSkeleton
import com.relo.appie.presentation.theme.Success
import com.relo.appie.presentation.theme.Error
import com.relo.appie.util.PdfGenerator
import android.content.Intent
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.animation.core.tween
import java.text.SimpleDateFormat
import java.util.*
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration

/**
 * ProjectDetailScreen - Project overview with expenses, income and cost tracking
 * 
 * Shows complete financial picture:
 * - Budget and expenses (money going out)
 * - Cash received from client (money coming in)
 * - Balance tracking
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    projectId: String,
    onNavigateBack: () -> Unit,
    onNavigateToAddExpense: (String) -> Unit,
    onNavigateToVoiceExpense: (String) -> Unit,
    onNavigateToAddIncome: (String) -> Unit = {},
    onNavigateToProjectChat: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onNavigateToWorkerCountSummary: (String, String) -> Unit = { _, _ -> },
    viewModel: ProjectViewModel = hiltViewModel(),
    expenseViewModel: com.relo.appie.presentation.ui.expense.ExpenseViewModel = hiltViewModel(),
    incomeViewModel: com.relo.appie.presentation.ui.income.IncomeViewModel = hiltViewModel()
) {
    val accountingState by viewModel.projectAccountingState.collectAsStateWithLifecycle()
    val deleteExpenseState by expenseViewModel.deleteExpenseState.collectAsStateWithLifecycle()
    val completionState by viewModel.projectCompletionState.collectAsStateWithLifecycle()
    
    var showCompleteConfirmDialog by remember { mutableStateOf(false) }
    var showCompletionSummary by remember { mutableStateOf(false) }
    var completionSummaryData by remember { mutableStateOf<ProjectSummary?>(null) }
    var isGeneratingPdf by remember { mutableStateOf(false) }
    
    // Export dialog states
    var showExportDialog by remember { mutableStateOf(false) }
    var managerName by remember { mutableStateOf("") }
    var selectedExportType by remember { mutableStateOf("pdf") } // "pdf" or "png"
    
    val context = LocalContext.current
    
    // 🚀 LANDSCAPE MODE DETECTION
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    
    // Load project and expenses reactively
    LaunchedEffect(projectId) {
        viewModel.loadProjectDetailWithAccounting(projectId)
    }

    // Handle delete error/success side effects
    LaunchedEffect(deleteExpenseState) {
        if (deleteExpenseState is UiState.Success) {
            expenseViewModel.resetDeleteState()
            // Reload project details to refresh totals
            viewModel.loadProjectDetailWithAccounting(projectId)
        }
    }
    
    // Handle completion success
    LaunchedEffect(completionState) {
        if (completionState is UiState.Success) {
            completionSummaryData = (completionState as UiState.Success<ProjectSummary>).data
            showCompletionSummary = true
            viewModel.resetCompletionState()
        }
    }
    
    // Complete Project Confirmation Dialog
    if (showCompleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showCompleteConfirmDialog = false },
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Success) },
            title = { Text("Complete Project?") },
            text = { Text("Are you sure you want to mark this project as completed? This action will finalize all expenses.") },
            confirmButton = {
                Button(
                    onClick = {
                        showCompleteConfirmDialog = false
                        viewModel.completeProject(projectId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Success)
                ) {
                    Text("Complete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showCompleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
    
    // Completion Summary Dialog
    if (showCompletionSummary && completionSummaryData != null) {
        val currentExpenses = (accountingState as? UiState.Success)?.data?.expenses ?: emptyList()
        ProjectCompletionSummaryDialog(
            summary = completionSummaryData!!,
            expenses = currentExpenses,
            onDismiss = { 
                showCompletionSummary = false
                completionSummaryData = null
            },
            onNavigateBack = onNavigateBack
        )
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // EXPORT REPORT BOTTOM SHEET - Manager Consent Form
    // ═══════════════════════════════════════════════════════════════════════════════
    if (showExportDialog && accountingState is UiState.Success) {
        val data = (accountingState as UiState.Success<ProjectWithAccounting>).data
        val isComplete = data.project.status == ProjectStatus.COMPLETED
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        
        ModalBottomSheet(
            onDismissRequest = { showExportDialog = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = {
                // Custom drag handle
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            "Export Report",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    // Status badge
                    Surface(
                        color = if (isComplete) Color(0xFFE8F5E9) else Color(0xFFE3F2FD),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            if (isComplete) "✓ Completed" else "In Progress",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isComplete) Color(0xFF2E7D32) else Color(0xFF1976D2)
                        )
                    }
                }
                
                Divider(modifier = Modifier.padding(vertical = 4.dp))
                
                // Manager Name Input - Compact
                OutlinedTextField(
                    value = managerName,
                    onValueChange = { managerName = it },
                    label = { Text("Manager Name") },
                    placeholder = { Text("Your name") },
                    leadingIcon = { 
                        Icon(
                            Icons.Default.Person, 
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        ) 
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                
                // Declaration text
                Text(
                    "I certify that all financial records in this report are accurate and verified.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                // Export Format Selection
                Text(
                    "Select Format",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // PDF Option
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedExportType = "pdf" },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedExportType == "pdf") 
                            MaterialTheme.colorScheme.primaryContainer 
                        else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selectedExportType == "pdf") 
                            androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) 
                        else null
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("📄", fontSize = 24.sp)
                            Text(
                                "PDF",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "Full Report",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    
                    // PNG Option
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedExportType = "png" },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedExportType == "png") 
                            MaterialTheme.colorScheme.primaryContainer 
                        else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selectedExportType == "png") 
                            androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) 
                        else null
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("🖼️", fontSize = 24.sp)
                            Text(
                                "Image",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "Quick Share",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Generate Button
                Button(
                    onClick = {
                        showExportDialog = false
                        isGeneratingPdf = true
                        
                        val file = if (selectedExportType == "pdf") {
                            PdfGenerator.generateProjectDetailReport(
                                context = context,
                                project = data.project,
                                incomes = data.incomes,
                                expenses = data.expenses,
                                managerName = managerName,
                                isComplete = isComplete
                            )
                        } else {
                            PdfGenerator.generateProjectSummaryImage(
                                context = context,
                                project = data.project,
                                incomes = data.incomes,
                                expenses = data.expenses,
                                managerName = managerName
                            )
                        }
                        
                        isGeneratingPdf = false
                        
                        if (file != null) {
                            val formatName = if (selectedExportType == "pdf") "PDF" else "Image"
                            Toast.makeText(context, "$formatName saved to Downloads", Toast.LENGTH_SHORT).show()
                            
                            try {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.provider",
                                    file
                                )
                                val mimeType = if (selectedExportType == "pdf") "application/pdf" else "image/png"
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, mimeType)
                                    flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Report: ${file.name}", Toast.LENGTH_LONG).show()
                            }
                        } else {
                            Toast.makeText(context, "Failed to generate report", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = managerName.isNotBlank(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate ${if (selectedExportType == "pdf") "PDF" else "Image"}", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    
    Scaffold(
            containerColor = Color.White,
            topBar = {
                TopAppBar(
                    title = { 
                        Text(
                            "Project Details",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        ) 
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    },
                    actions = {
                        // Download/Export Report Button - Opens consent dialog
                        IconButton(
                            onClick = { showExportDialog = true },
                            enabled = accountingState is UiState.Success && !isGeneratingPdf
                        ) {
                            if (isGeneratingPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = "Export Report",
                                    tint = Color.White
                                )
                            }
                        }
                        
                        // Refresh Button
                        IconButton(onClick = { 
                            viewModel.loadProjectDetailWithAccounting(projectId)
                            viewModel.loadAllWorkers()
                        }) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Refresh",
                                tint = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF4A5BB8)
                    )
                )
            },
        floatingActionButton = {
            // Only 2 FABs: Cash Received (Green) + Add Expense (Purple) - Small like WhatsApp
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Cash Received FAB - Green (small 48dp like WhatsApp)
                FloatingActionButton(
                    onClick = { onNavigateToAddIncome(projectId) },
                    containerColor = Color(0xFF2E7D32),
                    contentColor = Color.White,
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(4.dp, CircleShape)
                ) {
                    Icon(
                        Icons.Default.AccountBalanceWallet,
                        contentDescription = "Cash Received",
                        modifier = Modifier.size(22.dp)
                    )
                }
                
                // Add Expense FAB - Purple (small 48dp like WhatsApp)
                FloatingActionButton(
                    onClick = { onNavigateToAddExpense(projectId) },
                    containerColor = Color(0xFF7B1FA2),
                    contentColor = Color.White,
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(4.dp, CircleShape)
                ) {
                    Icon(
                        Icons.Default.RemoveCircle,
                        contentDescription = "Add Expense",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    ) { paddingValues ->
        when (accountingState) {
            is UiState.Loading -> {
                ProjectDetailSkeleton(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                )
            }
            is UiState.Error -> {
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
                        Text(
                            text = (accountingState as UiState.Error).message,
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(onClick = { viewModel.loadProjectDetailWithAccounting(projectId) }) {
                            Text("Retry")
                        }
                    }
                }
            }
            
            is UiState.Success -> {
                val data = (accountingState as UiState.Success<ProjectWithAccounting>).data
                val project = data.project
                val expenses = data.expenses
                val incomes = data.incomes
                val totalExpenses = data.totalExpenses
                val totalIncome = data.totalIncome
                val remaining = data.remainingBudget
                val cashBalance = data.cashBalance
                val isUnderBudget = remaining >= 0
                
                val assignedWorkersState by viewModel.assignedWorkersState.collectAsStateWithLifecycle()
                val allWorkersState by viewModel.allWorkersState.collectAsStateWithLifecycle()
                val deleteIncomeState by incomeViewModel.deleteIncomeState.collectAsStateWithLifecycle()
                
                var showAssignDialog by remember { mutableStateOf(false) }
                
                // Handle income delete
                LaunchedEffect(deleteIncomeState) {
                    if (deleteIncomeState is UiState.Success) {
                        incomeViewModel.resetDeleteState()
                        viewModel.loadProjectDetailWithAccounting(projectId)
                    }
                }
                
                if (showAssignDialog) {
                    AssignCompanionDialog(
                        allWorkersState = allWorkersState,
                        onDismiss = { showAssignDialog = false },
                        onAssign = { workerId ->
                            viewModel.assignWorkerToProject(project, workerId)
                            showAssignDialog = false
                        }
                    )
                }
                
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Project Overview Card - Updated with income
                    item {
                        ProjectOverviewCardWithIncome(
                            project = project,
                            totalExpenses = totalExpenses,
                            totalIncome = totalIncome,
                            remaining = remaining,
                            cashBalance = cashBalance,
                            isUnderBudget = isUnderBudget
                        )
                    }
                    
                    // Complete Project Button (only for active projects)
                    if (project.status != ProjectStatus.COMPLETED) {
                        item {
                            Button(
                                onClick = { showCompleteConfirmDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Success)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Complete Project")
                            }
                        }
                    }
                    
                    // ═══════════════════════════════════════════════════════════
                    // WORKER COUNT SUMMARY BUTTON - Manager Analytics
                    // ═══════════════════════════════════════════════════════════
                    item {
                        OutlinedButton(
                            onClick = { onNavigateToWorkerCountSummary(projectId, project.projectName) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color(0xFFFF9800)
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                Color(0xFFFF9800)
                            )
                        ) {
                            Icon(
                                Icons.Default.People,
                                contentDescription = null,
                                tint = Color(0xFFFF9800)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Worker Count Summary",
                                color = Color(0xFFFF9800),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    
                    // ═══════════════════════════════════════════════════════════
                    // CASH RECEIVED SECTION (Income from Client)
                    // ═══════════════════════════════════════════════════════════
                    item {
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
                                    Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = Color(0xFF2E7D32),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Cash Received (${incomes.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E7D32)
                                )
                            }
                            
                            // Total amount display
                            if (totalIncome > 0) {
                                Text(
                                    text = "₹${formatAmount(totalIncome)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E7D32)
                                )
                            }
                        }
                    }
                    
                    // Income List
                    if (incomes.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFFE8F5E9)
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.AccountBalanceWallet,
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp),
                                        tint = Color(0xFF81C784)
                                    )
                                    Text(
                                        "No cash received yet",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFF388E3C)
                                    )
                                    Text(
                                        "Record when client gives money",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF66BB6A)
                                    )
                                }
                            }
                        }
                    } else {
                        // OPTIMIZATION: Use key for efficient recomposition
                        items(
                            items = incomes,
                            key = { it.incomeId }
                        ) { income ->
                            IncomeCard(
                                income = income,
                                onDelete = { incomeViewModel.deleteIncome(income.incomeId) }
                            )
                        }
                    }
                    
                    // ═══════════════════════════════════════════════════════════
                    // EXPENSES SECTION
                    // ═══════════════════════════════════════════════════════════
                    item {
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
                                    Icons.Default.Receipt,
                                    contentDescription = null,
                                    tint = Color(0xFF7B1FA2),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Expenses (${expenses.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF7B1FA2)
                                )
                            }
                            
                            // Total expense display
                            if (totalExpenses > 0) {
                                Text(
                                    text = "₹${formatAmount(totalExpenses)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD32F2F)
                                )
                            }
                        }
                    }
                    
                    // Expense List
                    if (expenses.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Receipt,
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "No expenses yet",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Record your project expenses",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        // OPTIMIZATION: Use key for efficient recomposition
                        items(
                            items = expenses,
                            key = { it.expenseId }
                        ) { expense ->
                            ExpenseCard(
                                expense = expense,
                                onDelete = { expenseViewModel.deleteExpense(expense.expenseId) }
                            )
                        }
                    }
                    
                    // Companions Section Header
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Assigned Labour",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            
                            TextButton(onClick = { 
                                viewModel.loadAllWorkers()
                                showAssignDialog = true 
                            }) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Assign")
                            }
                        }
                    }
                    
                    // Assigned Labour List
                    when (assignedWorkersState) {
                        is UiState.Success -> {
                            val workers = (assignedWorkersState as UiState.Success).data
                            // OPTIMIZATION: Use key for efficient recomposition
                            items(
                                items = workers,
                                key = { it.workerId }
                            ) { worker ->
                                AssignedCompanionCard(
                                    worker = worker,
                                    onUnassign = { viewModel.unassignWorkerFromProject(project, worker.workerId) },
                                    onChat = { 
                                        onNavigateToProjectChat(
                                            project.projectId,
                                            project.projectName,
                                            worker.workerId,
                                            worker.name
                                        )
                                    }
                                )
                            }
                        }
                        is UiState.Empty -> {
                            item {
                                OutlinedCard(
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            "No companions assigned",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        is UiState.Loading -> {
                            item {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                        else -> {}
                    }
                    
                    // Spacer at the bottom for FAB
                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
            else -> {
                // Initial/Empty state
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    InlineLoading()
                }
            }
        }
    }
    
    // WhatsApp Chat FAB - Overlay at function level to access accountingState
    if (accountingState is UiState.Success) {
        val projectData = (accountingState as UiState.Success<ProjectWithAccounting>).data
        val project = projectData.project
        val assignedWorkersState by viewModel.assignedWorkersState.collectAsStateWithLifecycle()
        
        if (assignedWorkersState is UiState.Success) {
            val assignedWorkers = (assignedWorkersState as UiState.Success<List<Worker>>).data
            
            if (assignedWorkers.isNotEmpty() && project.status != ProjectStatus.COMPLETED) {
                // Get first assigned worker for chat navigation
                val firstWorker = assignedWorkers.first()
                
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = 16.dp, bottom = 200.dp), // Position above other FABs
                    contentAlignment = Alignment.BottomEnd
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = true,
                        enter = androidx.compose.animation.scaleIn() + androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.scaleOut() + androidx.compose.animation.fadeOut()
                    ) {
                        FloatingActionButton(
                            onClick = { 
                                // Navigate to project chat with first assigned companion
                                onNavigateToProjectChat(
                                    project.projectId,
                                    project.projectName,
                                    firstWorker.workerId,
                                    firstWorker.name
                                )
                            },
                            containerColor = Color(0xFF25D366), // WhatsApp green
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Default.Chat,
                                contentDescription = "Project Chat",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectOverviewCard(
    project: Project,
    totalExpenses: Double,
    remaining: Double,
    isUnderBudget: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF4A5BB8),  // Deep blue
                            Color(0xFF6B5BB8),  // Purple-blue
                            Color(0xFF7f0799)   // Deep purple
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Project Name
                Text(
                    text = project.projectName,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                
                Divider(color = Color.White.copy(alpha = 0.3f))
                
                // Budget Info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Budget",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "₹${formatAmount(project.estimatedBudget)}",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Total Expenses",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "₹${formatAmount(totalExpenses)}",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                
                // Remaining/Extra Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isUnderBudget) 
                            Color(0xFF8B5CF6).copy(alpha = 0.3f) 
                        else 
                            Color(0xFFFF6B6B).copy(alpha = 0.3f)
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
                                if (isUnderBudget) Icons.Default.TrendingDown else Icons.Default.TrendingUp,
                                contentDescription = null,
                                tint = if (isUnderBudget) Color(0xFFFF6B6B) else Color(0xFFFF6B6B)
                            )
                            Text(
                                text = if (isUnderBudget) "Under Budget" else "Over Budget",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isUnderBudget) Color(0xFFFF6B6B) else Color(0xFFFF6B6B)
                            )
                        }
                        
                        Text(
                            text = "₹${formatAmount(kotlin.math.abs(remaining))}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isUnderBudget) Color(0xFFFF6B6B) else Color(0xFFFF6B6B)
                        )
                    }
                }
                
                // Notes if any
                if (project.description.isNotBlank()) {
                    Text(
                        text = "Notes: ${project.description}",
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

/**
 * Enhanced Project Overview Card with Income tracking
 * Shows complete financial picture: Budget, Income, Expenses, Balance
 */
@Composable
private fun ProjectOverviewCardWithIncome(
    project: Project,
    totalExpenses: Double,
    totalIncome: Double,
    remaining: Double,
    cashBalance: Double,
    isUnderBudget: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF4A5BB8),
                            Color(0xFF6B5BB8),
                            Color(0xFF7f0799)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Project Name & Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = project.projectName,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    
                    Surface(
                        color = if (isUnderBudget) Success.copy(alpha = 0.2f) else Error.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isUnderBudget) "On Track" else "Over Budget",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                
                Divider(color = Color.White.copy(alpha = 0.2f))
                
                // Budget Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Budget", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                        Text(
                            "₹${formatAmount(project.estimatedBudget)}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Remaining", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                        Text(
                            "₹${formatAmount(kotlin.math.abs(remaining))}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isUnderBudget) Color(0xFF81C784) else Color(0xFFE57373)
                        )
                    }
                }
                
                Divider(color = Color.White.copy(alpha = 0.2f))
                
                // Cash Flow Row - Income vs Expenses
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Cash Received (Income)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.ArrowDownward,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color(0xFF81C784)
                            )
                            Text("Cash In", fontSize = 10.sp, color = Color(0xFF81C784))
                        }
                        Text(
                            "₹${formatAmount(totalIncome)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF81C784)
                        )
                    }
                    
                    // Divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(40.dp)
                            .background(Color.White.copy(alpha = 0.3f))
                    )
                    
                    // Expenses
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.ArrowUpward,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color(0xFFE57373)
                            )
                            Text("Cash Out", fontSize = 10.sp, color = Color(0xFFE57373))
                        }
                        Text(
                            "₹${formatAmount(totalExpenses)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE57373)
                        )
                    }
                    
                    // Divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(40.dp)
                            .background(Color.White.copy(alpha = 0.3f))
                    )
                    
                    // Balance (In Hand)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color.White
                            )
                            Text("Balance", fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
                        }
                        Text(
                            "₹${formatAmount(kotlin.math.abs(cashBalance))}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (cashBalance >= 0) Color.White else Color(0xFFFFAB91)
                        )
                    }
                }
                
                // Client Info
                if (project.clientName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = Color.White.copy(alpha = 0.7f)
                        )
                        Text(
                            text = project.clientName,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 🎨 PRODUCTION-LEVEL INCOME CARD
 * Professional UI with date, source icon, amount - matching ExpenseCard style
 */
@Composable
private fun IncomeCard(
    income: Income,
    onDelete: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    
    // Get source color
    val sourceColor = when (income.source) {
        IncomeSource.PROJECT_PAYMENT -> Color(0xFF43A047) // Green
        IncomeSource.ADVANCE_PAYMENT -> Color(0xFF1E88E5) // Blue
        IncomeSource.LOAN_RECEIVED -> Color(0xFFFB8C00) // Orange
        IncomeSource.OTHER_INCOME -> Color(0xFF8E24AA) // Purple
    }
    
    // Get source icon
    val sourceIcon = when (income.source) {
        IncomeSource.PROJECT_PAYMENT -> Icons.Default.Payments
        IncomeSource.ADVANCE_PAYMENT -> Icons.Default.AccountBalanceWallet
        IncomeSource.LOAN_RECEIVED -> Icons.Default.Handshake
        IncomeSource.OTHER_INCOME -> Icons.Default.AttachMoney
    }
    
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = {
                Icon(
                    Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = Color(0xFFE53935),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Delete Income Entry", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete this cash received entry? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete()
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(16.dp),
                spotColor = sourceColor.copy(alpha = 0.2f)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            // Main Content Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Source Icon with colored gradient background
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    sourceColor,
                                    sourceColor.copy(alpha = 0.7f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        sourceIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                
                // Details Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Source Type Label
                    Text(
                        text = when (income.source) {
                            IncomeSource.PROJECT_PAYMENT -> "Project Payment"
                            IncomeSource.ADVANCE_PAYMENT -> "Advance Payment"
                            IncomeSource.LOAN_RECEIVED -> "Loan Received"
                            IncomeSource.OTHER_INCOME -> "Other Income"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1A1A)
                    )
                    
                    // Client Name (if any)
                    if (income.clientName.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color(0xFF888888)
                            )
                            Text(
                                text = income.clientName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF666666),
                                maxLines = 1
                            )
                        }
                    }
                    
                    // Description (if any)
                    if (income.description.isNotBlank()) {
                        Text(
                            text = income.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF888888),
                            maxLines = 2
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    // Date Badge
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Date & Time Badge
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF5F5F5)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = Color(0xFF888888)
                                )
                                
                                val dateText = buildString {
                                    if (income.dateFormatted.isNotBlank()) {
                                        append(income.dateFormatted)
                                    } else {
                                        income.date?.let { timestamp ->
                                            val date = Date(timestamp.seconds * 1000)
                                            val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                                            append(dateFormat.format(date))
                                        }
                                    }
                                }
                                
                                Text(
                                    text = dateText.ifEmpty { "Today" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF666666),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        
                        // Day of Week Badge (if available)
                        if (income.dayOfWeek.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = sourceColor.copy(alpha = 0.1f)
                            ) {
                                Text(
                                    text = income.dayOfWeek.take(3),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sourceColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        
                        // Time Badge (if available)
                        if (income.timeFormatted.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF5F5F5)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(10.dp),
                                        tint = Color(0xFF888888)
                                    )
                                    Text(
                                        text = income.timeFormatted,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF666666)
                                    )
                                }
                            }
                        }
                    }
                }
                
                // Amount and Delete Column
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Amount with styled green container
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFE8F5E9)
                    ) {
                        Text(
                            text = "+₹${formatAmount(income.amount)}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Delete Button
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFAFAFA))
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = Color(0xFFBDBDBD),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            
            // Source indicator bar at bottom
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                sourceColor,
                                sourceColor.copy(alpha = 0.3f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

/**
 * 🎨 PRODUCTION-LEVEL EXPENSE CARD
 * Professional UI with date, category icon, amount, and swipe-to-delete
 */
@Composable
private fun ExpenseCard(
    expense: Expense,
    onDelete: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = {
                Icon(
                    Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = Color(0xFFE53935),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Delete Expense", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete this expense? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete()
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Get category color
    val categoryColor = when (expense.category) {
        ExpenseCategory.CEMENT -> Color(0xFF6D4C41)      // Brown
        ExpenseCategory.IRON_RODS -> Color(0xFF546E7A)   // Blue Grey
        ExpenseCategory.STEEL -> Color(0xFF455A64)      // Steel Grey
        ExpenseCategory.SAND -> Color(0xFFFFA726)       // Orange
        ExpenseCategory.WORKER_WAGES -> Color(0xFF1976D2) // Blue
        ExpenseCategory.TRANSPORT -> Color(0xFF7B1FA2)  // Purple
        ExpenseCategory.MISCELLANEOUS -> Color(0xFF78909C) // Grey
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(16.dp),
                spotColor = categoryColor.copy(alpha = 0.2f)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            // Main Content Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Category Icon with colored background
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    categoryColor,
                                    categoryColor.copy(alpha = 0.7f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        expense.category.icon(),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                
                // Details Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Category Name
                    Text(
                        text = expense.category.displayName(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1A1A)
                    )
                    
                    // Description
                    if (expense.description.isNotBlank()) {
                        Text(
                            text = expense.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF666666),
                            maxLines = 2
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    // Date and Companion Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Date Badge
                        expense.date?.let { timestamp ->
                            val date = Date(timestamp.seconds * 1000)
                            val dayFormat = SimpleDateFormat("dd", Locale.getDefault())
                            val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
                            val yearFormat = SimpleDateFormat("yyyy", Locale.getDefault())
                            
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF5F5F5)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = Color(0xFF888888)
                                    )
                                    Text(
                                        text = "${dayFormat.format(date)} ${monthFormat.format(date)} ${yearFormat.format(date)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF666666),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        
                        // Companion Badge (if assigned)
                        if (expense.companionId.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFE3F2FD)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = Color(0xFF1976D2)
                                    )
                                    Text(
                                        text = expense.companionName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF1976D2),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
                
                // Amount and Delete Column
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Amount with styled container
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFFEBEE)
                    ) {
                        Text(
                            text = "₹${formatAmount(expense.amount)}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE53935)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Delete Button
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFAFAFA))
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = Color(0xFFBDBDBD),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            
            // Payment Method indicator (if available)
            expense.paymentMethod?.let { method ->
                Divider(color = Color(0xFFF0F0F0), thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFAFAFA))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        when (method) {
                            com.relo.appie.domain.model.PaymentMethod.CASH -> Icons.Default.Payments
                            com.relo.appie.domain.model.PaymentMethod.UPI -> Icons.Default.QrCode
                            com.relo.appie.domain.model.PaymentMethod.BANK_TRANSFER -> Icons.Default.AccountBalance
                            com.relo.appie.domain.model.PaymentMethod.CHEQUE -> Icons.Default.Description
                        },
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = Color(0xFF888888)
                    )
                    Text(
                        text = "Paid via ${method.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF888888)
                    )
                }
            }
        }
    }
}

@Composable
private fun AssignedCompanionCard(
    worker: Worker,
    onUnassign: () -> Unit,
    onChat: () -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Profile image or placeholder
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = worker.name.firstOrNull()?.uppercase() ?: "?",
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
            
            Column(modifier = Modifier.weight(1f)) {
                Text(text = worker.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = worker.specialization.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            IconButton(onClick = onChat) {
                Icon(
                    Icons.Default.Chat,
                    contentDescription = "Chat",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            
            IconButton(onClick = onUnassign) {
                Icon(
                    Icons.Default.PersonRemove,
                    contentDescription = "Unassign",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignCompanionDialog(
    allWorkersState: UiState<List<Worker>>,
    onDismiss: () -> Unit,
    onAssign: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Companion") },
        text = {
            Box(modifier = Modifier.heightIn(max = 400.dp)) {
                when (allWorkersState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            InlineLoading()
                        }
                    }
                    is UiState.Success -> {
                        val workers = allWorkersState.data
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // OPTIMIZATION: Use key for efficient recomposition
                            items(
                                items = workers,
                                key = { it.workerId }
                            ) { worker ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onAssign(worker.workerId) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                worker.name.firstOrNull()?.uppercase() ?: "?",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        Text(worker.name, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                    is UiState.Empty -> {
                        Text("No companions found. Please add a companion first.")
                    }
                    is UiState.Error -> {
                        Text("Error: ${allWorkersState.message}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL")
            }
        }
    )
}

// Project Chat Screen - Full screen using exact ChatScreen UI
@Composable
private fun ProjectChatScreen(
    projectId: String,
    projectName: String,
    assignedWorkers: List<Worker>,
    onDismiss: () -> Unit
) {
    // Use the same chat screen UI
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        // Import and use ChatScreen directly with project context
        ProjectChatScreenContent(
            projectId = projectId,
            projectName = projectName,
            assignedWorkers = assignedWorkers,
            onNavigateBack = onDismiss
        )
    }
}

@Composable
private fun ProjectChatScreenContent(
    projectId: String,
    projectName: String,
    assignedWorkers: List<Worker>,
    onNavigateBack: () -> Unit,
    chatViewModel: ProjectChatViewModel = hiltViewModel()
) {
    // Assume we're chatting with the first assigned worker (or implement selection)
    val worker = assignedWorkers.firstOrNull() ?: return
    
    val messagesState by chatViewModel.projectMessagesState.collectAsStateWithLifecycle()
    var inputText by remember { mutableStateOf("") }
    var chatId by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    
    // WhatsApp colors
    val WhatsAppGreen = Color(0xFF25D366)
    val WhatsAppChatBg = Color(0xFFECE5DD)
    val DeepNavy = Color(0xFF1A237E)
    
    // Initialize project chat on launch
    LaunchedEffect(projectId) {
        chatViewModel.initializeProjectChat(projectId)
    }
    
    // Auto-scroll to bottom when new messages arrive
    LaunchedEffect(messagesState) {
        if (messagesState is UiState.Success) {
            val messages = (messagesState as UiState.Success<List<Message>>).data
            if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.size - 1)
            }
        }
    }
    
    // Dismiss when navigating back
    DisposableEffect(Unit) {
        onDispose {
            // Auto-cleanup when leaving
        }
    }
    
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = WhatsAppChatBg,
        topBar = {
            Surface(
                color = Color.White,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = DeepNavy)
                    }
                    
                    // Avatar
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(WhatsAppGreen.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            worker.name.take(2).uppercase(),
                            fontWeight = FontWeight.Bold,
                            color = WhatsAppGreen,
                            fontSize = 14.sp
                        )
                    }
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    // Name and Status
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            worker.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = DeepNavy
                        )
                        Text(
                            "Project: $projectName",
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Messages List
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (messagesState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = WhatsAppGreen)
                        }
                    }
                    is UiState.Success -> {
                        val messages = (messagesState as UiState.Success<List<Message>>).data
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(messages.size) { index ->
                                val message = messages[index]
                                MessageBubbleWhatsApp(message = message, currentUserId = "contractor")
                            }
                        }
                    }
                    is UiState.Empty -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Chat,
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = Color.Gray.copy(alpha = 0.3f)
                                )
                                Text(
                                    text = "No messages yet",
                                    color = Color.Gray,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "Start the conversation!",
                                    color = Color.Gray,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    is UiState.Error -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Failed to load messages",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = (messagesState as UiState.Error).message,
                                    color = Color.Gray,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
            
            // WhatsApp Input Bar
            Surface(
                color = WhatsAppChatBg,
                modifier = Modifier.navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Input field with buttons
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Emoji button
                            IconButton(onClick = { }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.EmojiEmotions, "Emoji", tint = Color.Gray, modifier = Modifier.size(24.dp))
                            }
                            
                            // Text Input
                            TextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("Message", color = Color.Gray) },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    cursorColor = WhatsAppGreen
                                ),
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                            
                            // Attach button
                            IconButton(onClick = { }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.AttachFile, "Attach", tint = Color.Gray, modifier = Modifier.size(24.dp))
                            }
                            
                            // Camera button (only when no text)
                            if (inputText.isBlank()) {
                                IconButton(onClick = { }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Default.CameraAlt, "Camera", tint = Color.Gray, modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.width(6.dp))
                    
                    // Send or Voice button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(WhatsAppGreen)
                            .clickable {
                                if (inputText.isNotBlank() && chatId != null) {
                                    chatViewModel.onSendProjectMessage()
                                    inputText = ""
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (inputText.isBlank()) Icons.Default.Mic else Icons.Default.Send,
                            contentDescription = if (inputText.isBlank()) "Voice" else "Send",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubbleWhatsApp(message: Message, currentUserId: String) {
    val isMe = message.senderId == currentUserId
    val bubbleColor = if (isMe) Color(0xFFDCF8C6) else Color.White
    val DeepNavy = Color(0xFF1A237E)
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        contentAlignment = if (isMe) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 8.dp,
                topEnd = 8.dp,
                bottomStart = if (isMe) 8.dp else 0.dp,
                bottomEnd = if (isMe) 0.dp else 8.dp
            ),
            colors = CardDefaults.cardColors(containerColor = bubbleColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(
                    text = message.text ?: "",
                    color = DeepNavy,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp)),
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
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

/**
 * Project Completion Summary Dialog
 * Shows detailed summary after project completion
 */
@Composable
fun ProjectCompletionSummaryDialog(
    summary: ProjectSummary,
    expenses: List<Expense> = emptyList(),
    onDismiss: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showPdfSuccess by remember { mutableStateOf(false) }
    var pdfFilePath by remember { mutableStateOf<String?>(null) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Celebration,
                contentDescription = null,
                tint = Success,
                modifier = Modifier.size(48.dp)
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Great Job! 🎉",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Project Completed Successfully",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Project Name
                Text(
                    text = summary.projectName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                
                Divider()
                
                // Duration
                SummaryRow("Duration", summary.duration)
                SummaryRow("Start Date", summary.startDate)
                SummaryRow("End Date", summary.endDate)
                
                Divider()
                
                // Financial Summary
                SummaryRow("Estimated Budget", "₹${formatAmount(summary.estimatedBudget)}")
                SummaryRow("Material Costs", "₹${formatAmount(summary.materialCosts)}")
                SummaryRow("Labour Wages", "₹${formatAmount(summary.companionWages)}")
                SummaryRow("Total Expenses", "₹${formatAmount(summary.totalExpenses)}", isBold = true)
                
                Divider()
                
                // Profit/Loss
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (summary.isProfit) "Profit" else "Loss",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "₹${formatAmount(summary.profitOrLoss)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (summary.isProfit) Success else Error
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // PDF Generation Button
                Button(
                    onClick = {
                        val file = PdfGenerator.generateProjectReport(
                            context = context,
                            summary = summary,
                            expenses = expenses
                        )
                        if (file != null) {
                            pdfFilePath = file.absolutePath
                            showPdfSuccess = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate Expense PDF 📄")
                }
                
                if (showPdfSuccess && pdfFilePath != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Success.copy(alpha = 0.1f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "✅ PDF Generated Successfully!",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Success
                            )
                            Text(
                                text = "Saved to Downloads folder",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = "Have a great day ahead! 🌟",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onNavigateBack()
                }
            ) {
                Text("Done")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Stay Here")
            }
        }
    )
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
        )
    }
}
