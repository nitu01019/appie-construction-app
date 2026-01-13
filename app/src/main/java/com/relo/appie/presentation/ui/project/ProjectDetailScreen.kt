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
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.model.displayName
import com.relo.appie.domain.model.icon
import com.relo.appie.domain.model.ProjectSummary
import com.relo.appie.domain.model.ProjectStatus
import com.relo.appie.presentation.components.InlineLoading
import com.relo.appie.presentation.components.LoadingAnimation
import com.relo.appie.presentation.theme.Success
import com.relo.appie.presentation.theme.Error
import com.relo.appie.util.PdfGenerator
import java.text.SimpleDateFormat
import java.util.*

/**
 * ProjectDetailScreen - Project overview with expenses and cost tracking
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    projectId: String,
    onNavigateBack: () -> Unit,
    onNavigateToAddExpense: (String) -> Unit,
    onNavigateToVoiceExpense: (String) -> Unit,
    onNavigateToProjectChat: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    viewModel: ProjectViewModel = hiltViewModel(),
    expenseViewModel: com.relo.appie.presentation.ui.expense.ExpenseViewModel = hiltViewModel()
) {
    val accountingState by viewModel.projectAccountingState.collectAsStateWithLifecycle()
    val deleteExpenseState by expenseViewModel.deleteExpenseState.collectAsStateWithLifecycle()
    val completionState by viewModel.projectCompletionState.collectAsStateWithLifecycle()
    
    var showCompleteConfirmDialog by remember { mutableStateOf(false) }
    var showCompletionSummary by remember { mutableStateOf(false) }
    var completionSummaryData by remember { mutableStateOf<ProjectSummary?>(null) }
    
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
    
    // Animation for FABs
    val infiniteTransition = rememberInfiniteTransition(label = "fab_glow")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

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
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Voice Expense FAB - smaller size
                Box(contentAlignment = Alignment.Center) {
                    // Outer animated ring 1
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .scale(scale)
                            .border(
                                width = 2.dp,
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color(0xFF7f0799),
                                        Color(0xFF9649cb),
                                        Color(0xFFafbbf2),
                                        Color(0xFF7f0799)
                                    )
                                ),
                                shape = CircleShape
                            )
                    )
                    
                    // Actual FAB - reduced size
                    FloatingActionButton(
                        onClick = { onNavigateToVoiceExpense(projectId) },
                        containerColor = Color(0xFF7f0799),
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(8.dp, CircleShape)
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = "Voice Expense",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                
                // Add Expense FAB - smaller size
                Box(contentAlignment = Alignment.Center) {
                    // Outer animated ring 2
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .scale(scale)
                            .border(
                                width = 2.dp,
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color(0xFF9649cb),
                                        Color(0xFFafbbf2),
                                        Color(0xFFd3fff3),
                                        Color(0xFF9649cb)
                                    )
                                ),
                                shape = CircleShape
                            )
                    )
                    
                    // Actual FAB - reduced size
                    FloatingActionButton(
                        onClick = { onNavigateToAddExpense(projectId) },
                        containerColor = Color(0xFF9649cb),
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(8.dp, CircleShape)
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Add Expense",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        when (accountingState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingAnimation(message = "Fetching...")
                }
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
                val totalExpenses = data.totalExpenses
                val remaining = data.remainingBudget
                val isUnderBudget = remaining >= 0
                
                val assignedWorkersState by viewModel.assignedWorkersState.collectAsStateWithLifecycle()
                val allWorkersState by viewModel.allWorkersState.collectAsStateWithLifecycle()
                
                var showAssignDialog by remember { mutableStateOf(false) }
                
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
                    // Project Overview Card
                    item {
                        ProjectOverviewCard(
                            project = project,
                            totalExpenses = totalExpenses,
                            remaining = remaining,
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
                    
                    // Expenses Section Header
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Expenses (${expenses.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            
                            TextButton(onClick = { onNavigateToAddExpense(projectId) }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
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
                                        .padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Receipt,
                                        contentDescription = null,
                                        modifier = Modifier.size(48.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "No expenses yet",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Tap + to add your first expense",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(expenses) { expense ->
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
                            items(workers) { worker ->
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

@Composable
private fun ExpenseCard(
    expense: Expense,
    onDelete: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Expense") },
            text = { Text("Are you sure you want to delete this expense? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete()
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category Icon
            Surface(
                modifier = Modifier.size(48.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        expense.category.icon(),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            
            // Details
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = expense.category.displayName(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                
                if (expense.description.isNotBlank()) {
                    Text(
                        text = expense.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                if (expense.companionId.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = expense.companionName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                
                expense.date?.let { timestamp ->
                    val date = Date(timestamp.seconds * 1000)
                    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                    Text(
                        text = dateFormat.format(date),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            // Amount
            Text(
                text = "₹${formatAmount(expense.amount)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            
            // Delete Icon
            IconButton(onClick = { showDeleteDialog = true }) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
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
                            items(workers) { worker ->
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
