package com.relo.appie.presentation.ui.income

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.relo.appie.domain.model.IncomeSource
import com.relo.appie.domain.model.PaymentMethod
import com.relo.appie.domain.model.UiState
import java.text.SimpleDateFormat
import java.util.*

/**
 * AddIncomeScreen - Record income/payment
 * As per PRD Feature 6: Income Management
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddIncomeScreen(
    onNavigateBack: () -> Unit,
    onIncomeCreated: () -> Unit,
    viewModel: IncomeViewModel = hiltViewModel()
) {
    val saveState by viewModel.saveIncomeState.collectAsStateWithLifecycle()
    
    var source by remember { mutableStateOf(IncomeSource.PROJECT_PAYMENT) }
    var amount by remember { mutableStateOf("") }
    var clientName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.BANK_TRANSFER) }
    var referenceNumber by remember { mutableStateOf("") }
    var proofUri by remember { mutableStateOf<Uri?>(null) }
    
    var showSourceMenu by remember { mutableStateOf(false) }
    var showPaymentMethodMenu by remember { mutableStateOf(false) }
    
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { proofUri = it } }
    
    LaunchedEffect(saveState) {
        if (saveState is UiState.Success) {
            onIncomeCreated()
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Income") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            viewModel.createIncome(
                                source = source,
                                amount = amount.toDoubleOrNull() ?: 0.0,
                                clientName = clientName,
                                description = description,
                                paymentMethod = paymentMethod,
                                referenceNumber = referenceNumber,
                                proofUri = proofUri
                            )
                        },
                        enabled = amount.isNotBlank() && saveState !is UiState.Loading
                    ) {
                        Text("SAVE")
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
            // Source *
            ExposedDropdownMenuBox(
                expanded = showSourceMenu,
                onExpandedChange = { showSourceMenu = it }
            ) {
                OutlinedTextField(
                    value = getSourceDisplayName(source),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Income Source *") },
                    leadingIcon = { Text("💰") },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    },
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                
                ExposedDropdownMenu(
                    expanded = showSourceMenu,
                    onDismissRequest = { showSourceMenu = false }
                ) {
                    IncomeSource.values().forEach { src ->
                        DropdownMenuItem(
                            text = { Text(getSourceDisplayName(src)) },
                            onClick = {
                                source = src
                                showSourceMenu = false
                            }
                        )
                    }
                }
            }
            
            // Amount *
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount (₹) *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Text("₹", style = MaterialTheme.typography.titleMedium)
                }
            )
            
            // Client Name
            OutlinedTextField(
                value = clientName,
                onValueChange = { clientName = it },
                label = { Text("Client/Source Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null)
                }
            )
            
            // Payment Method
            ExposedDropdownMenuBox(
                expanded = showPaymentMethodMenu,
                onExpandedChange = { showPaymentMethodMenu = it }
            ) {
                OutlinedTextField(
                    value = paymentMethod.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Payment Method") },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    },
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                
                ExposedDropdownMenu(
                    expanded = showPaymentMethodMenu,
                    onDismissRequest = { showPaymentMethodMenu = false }
                ) {
                    PaymentMethod.values().forEach { method ->
                        DropdownMenuItem(
                            text = { Text(method.name) },
                            onClick = {
                                paymentMethod = method
                                showPaymentMethodMenu = false
                            }
                        )
                    }
                }
            }
            
            // Reference Number
            OutlinedTextField(
                value = referenceNumber,
                onValueChange = { referenceNumber = it },
                label = { Text("Transaction ID/Reference") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Receipt, contentDescription = null)
                }
            )
            
            // Description
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description/Notes") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 5
            )
            
            // Date Display
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Date")
                    Text(
                        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                            .format(Date()),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                }
            }
            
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
            
            if (saveState is UiState.Loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Submit Button
            Button(
                onClick = {
                    val amountValue = amount.toDoubleOrNull() ?: 0.0
                    
                    viewModel.createIncome(
                        source = source,
                        amount = amountValue,
                        clientName = "",
                        description = description,
                        paymentMethod = paymentMethod,
                        referenceNumber = "",
                        proofUri = null
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = amount.isNotBlank() && 
                         description.isNotBlank() &&
                         saveState !is UiState.Loading
            ) {
                if (saveState is UiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Income", style = MaterialTheme.typography.titleMedium)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun getSourceDisplayName(source: IncomeSource): String {
    return when (source) {
        IncomeSource.PROJECT_PAYMENT -> "Project Payment"
        IncomeSource.ADVANCE_PAYMENT -> "Advance Payment"
        IncomeSource.LOAN_RECEIVED -> "Loan Received"
        IncomeSource.OTHER_INCOME -> "Other Income"
    }
}
