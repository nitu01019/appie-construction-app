package com.relo.appie.presentation.ui.expense

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.domain.model.Worker
import com.relo.appie.presentation.ui.project.ProjectViewModel
import com.relo.appie.domain.model.ExpenseCategory
import com.relo.appie.domain.model.PaymentMethod
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.displayName
import com.relo.appie.domain.model.icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import com.relo.appie.util.IndianNumberParser
import java.util.Locale
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

/**
 * AddExpenseScreen - Record new expense for a project
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseScreen(
    projectId: String = "",
    onNavigateBack: () -> Unit,
    onExpenseCreated: () -> Unit,
    viewModel: ExpenseViewModel = hiltViewModel(),
    projectViewModel: ProjectViewModel = hiltViewModel()
) {
    val saveState by viewModel.saveExpenseState.collectAsStateWithLifecycle()
    val projectAccountingState by projectViewModel.projectAccountingState.collectAsStateWithLifecycle()
    val assignedWorkersState by projectViewModel.assignedWorkersState.collectAsStateWithLifecycle()
    
    var category by remember { mutableStateOf(ExpenseCategory.CEMENT) }
    var amount by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var vendorName by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var selectedCompanionId by remember { mutableStateOf("") }
    var selectedCompanionName by remember { mutableStateOf("") }
    
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showPaymentMethodMenu by remember { mutableStateOf(false) }
    var showCompanionMenu by remember { mutableStateOf(false) }
    
    val snackbarHostState = remember { SnackbarHostState() }
    val isLoading = saveState is UiState.Loading
    
    LaunchedEffect(projectId) {
        if (projectId.isNotEmpty()) {
            projectViewModel.loadProjectDetailWithAccounting(projectId)
        }
    }
    
    LaunchedEffect(saveState) {
        if (saveState is UiState.Success) {
            snackbarHostState.showSnackbar(
                message = "Expense added successfully ✅",
                duration = SnackbarDuration.Short
            )
            kotlinx.coroutines.delay(500)
            onExpenseCreated()
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Expense") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Text(
                text = "New Expense",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            
            Text(
                text = "Select category and enter amount",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Project Link Indicator
            if (projectId.isNotEmpty()) {
                val projectName = when(val state = projectAccountingState) {
                    is UiState.Success -> state.data.project.projectName
                    else -> "Loading project..."
                }
                
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Linked to: $projectName",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Error Display
            if (saveState is UiState.Error) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = (saveState as UiState.Error).message,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            
            // Category Selector *
            ExposedDropdownMenuBox(
                expanded = showCategoryMenu,
                onExpandedChange = { showCategoryMenu = it }
            ) {
                OutlinedTextField(
                    value = category.displayName(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Expense Type *") },
                    leadingIcon = {
                        Icon(category.icon(), contentDescription = null)
                    },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    enabled = !isLoading
                )
                
                ExposedDropdownMenu(
                    expanded = showCategoryMenu,
                    onDismissRequest = { showCategoryMenu = false }
                ) {
                    ExpenseCategory.values().forEach { cat ->
                        DropdownMenuItem(
                            text = { 
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        cat.icon(), 
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(cat.displayName())
                                }
                            },
                            onClick = {
                                category = cat
                                showCategoryMenu = false
                            }
                        )
                    }
                }
            }
            
            // Amount *
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = {
                        // Allow numbers and dot
                        if (it.isEmpty() || it.all { ch -> ch.isDigit() || ch == '.' }) {
                            amount = it
                        }
                    },
                    label = { Text("Amount *") },
                    placeholder = { Text("e.g., 10 lakh or 5000") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !isLoading,
                    leadingIcon = {
                        Text("₹", style = MaterialTheme.typography.titleMedium)
                    }
                )
                // Press-and-hold mic UX
                // Voice buttons removed
            }
            
            // Payment Method
            ExposedDropdownMenuBox(
                expanded = showPaymentMethodMenu,
                onExpandedChange = { showPaymentMethodMenu = it }
            ) {
                OutlinedTextField(
                    value = paymentMethod.name.replace("_", " "),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Payment Method") },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    enabled = !isLoading
                )
                
                ExposedDropdownMenu(
                    expanded = showPaymentMethodMenu,
                    onDismissRequest = { showPaymentMethodMenu = false }
                ) {
                    PaymentMethod.values().forEach { method ->
                        DropdownMenuItem(
                            text = { Text(method.name.replace("_", " ")) },
                            onClick = {
                                paymentMethod = method
                                showPaymentMethodMenu = false
                            }
                        )
                    }
                }
            }
            
            // Companion Selection (Only for Wages)
            if (category == ExpenseCategory.WORKER_WAGES) {
                val assignedWorkers = (assignedWorkersState as? UiState.Success<List<Worker>>)?.data ?: emptyList()
                
                ExposedDropdownMenuBox(
                    expanded = showCompanionMenu,
                    onExpandedChange = { if (assignedWorkers.isNotEmpty()) showCompanionMenu = it }
                ) {
                    OutlinedTextField(
                        value = selectedCompanionName.ifEmpty { 
                            if (assignedWorkers.isEmpty()) "No companions assigned" else "Select Companion *" 
                        },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Assign to Companion") },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null)
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = showCompanionMenu)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        enabled = !isLoading && assignedWorkers.isNotEmpty(),
                        isError = category == ExpenseCategory.WORKER_WAGES && selectedCompanionId.isEmpty()
                    )
                    
                    if (assignedWorkers.isNotEmpty()) {
                        ExposedDropdownMenu(
                            expanded = showCompanionMenu,
                            onDismissRequest = { showCompanionMenu = false }
                        ) {
                            assignedWorkers.forEach { worker ->
                                DropdownMenuItem(
                                    text = { Text(worker.name) },
                                    onClick = {
                                        selectedCompanionId = worker.workerId
                                        selectedCompanionName = worker.name
                                        showCompanionMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
                
                if (assignedWorkers.isEmpty()) {
                    Text(
                        text = "Note: Please assign companions to this project first to record wages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
            
            // Voice guide removed

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (Optional)") },
                placeholder = { Text("e.g., 50 bags cement from Vendor X") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                minLines = 2,
                maxLines = 4,
                leadingIcon = {
                    Icon(Icons.Default.Edit, contentDescription = null)
                }
            )
            
            // Vendor/Person Field
            OutlinedTextField(
                value = vendorName,
                onValueChange = { vendorName = it },
                label = { Text("Vendor/Person (Optional)") },
                placeholder = { Text("e.g., Sharma Hardware") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null)
                }
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Loading indicator
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            
            // Add Expense Button
            Button(
                onClick = {
                    val amountValue = amount.toDoubleOrNull() ?: 0.0
                    
                    viewModel.createExpenseForProject(
                        projectId = projectId,
                        category = category,
                        amount = amountValue,
                        description = description,
                        paymentMethod = paymentMethod,
                        companionId = selectedCompanionId,
                        companionName = selectedCompanionName
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = amount.isNotBlank() && 
                         (amount.toDoubleOrNull() ?: 0.0) > 0 &&
                         (category != ExpenseCategory.WORKER_WAGES || selectedCompanionId.isNotEmpty()) &&
                         !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Expense", style = MaterialTheme.typography.titleMedium)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
