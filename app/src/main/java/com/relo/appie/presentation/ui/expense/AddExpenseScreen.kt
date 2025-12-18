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
import com.relo.appie.domain.model.ExpenseCategory
import com.relo.appie.domain.model.PaymentMethod
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.displayName
import com.relo.appie.domain.model.icon

/**
 * AddExpenseScreen - Record new expense for a project
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseScreen(
    projectId: String = "",
    onNavigateBack: () -> Unit,
    onExpenseCreated: () -> Unit,
    viewModel: ExpenseViewModel = hiltViewModel()
) {
    val saveState by viewModel.saveExpenseState.collectAsStateWithLifecycle()
    
    var category by remember { mutableStateOf(ExpenseCategory.CEMENT) }
    var amount by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showPaymentMethodMenu by remember { mutableStateOf(false) }
    
    val isLoading = saveState is UiState.Loading
    
    LaunchedEffect(saveState) {
        if (saveState is UiState.Success) {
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
        }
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
            OutlinedTextField(
                value = amount,
                onValueChange = { 
                    // Only allow numbers
                    if (it.isEmpty() || it.all { char -> char.isDigit() || char == '.' }) {
                        amount = it 
                    }
                },
                label = { Text("Amount *") },
                placeholder = { Text("e.g., 5000") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLoading,
                leadingIcon = {
                    Text("₹", style = MaterialTheme.typography.titleMedium)
                }
            )
            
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
            
            // Description (Optional)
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
                        paymentMethod = paymentMethod
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = amount.isNotBlank() && 
                         (amount.toDoubleOrNull() ?: 0.0) > 0 &&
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
