@file:Suppress("UNUSED_VARIABLE", "UNUSED_PARAMETER", "RedundantExplicitType")
package com.relo.appie.presentation.ui.expense

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.domain.model.Worker
import com.relo.appie.presentation.ui.project.ProjectViewModel
import com.relo.appie.domain.model.ExpenseCategory
import com.relo.appie.domain.model.PaymentMethod
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.displayName
import com.relo.appie.domain.model.icon
import com.relo.appie.presentation.components.VoiceAmountField
import com.relo.appie.presentation.components.VoiceTextField
import com.relo.appie.presentation.components.VoiceDescriptionField
import com.relo.appie.util.IndianNumberParser
import com.relo.appie.util.SimpleExpenseVoiceParser
import androidx.compose.ui.text.font.FontWeight
import java.util.Locale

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
    
    // Handle save success - navigate instantly for better UX
    LaunchedEffect(saveState) {
        if (saveState is UiState.Success) {
            // Navigate immediately - no delay needed
            onExpenseCreated()
            // Reset state after navigation
            viewModel.resetSaveState()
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
        val context = LocalContext.current
        var isListening by remember { mutableStateOf(false) }
        
        // Voice recognition launcher
        val voiceLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            isListening = false
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                // Parse voice input using SimpleExpenseVoiceParser
                val parsed = SimpleExpenseVoiceParser.parseExpenseInput(spokenText)
                if (parsed.amount != null && parsed.amount > 0) {
                    amount = parsed.amount.toLong().toString()
                }
                if (parsed.category != null) {
                    category = parsed.category
                }
                if (!parsed.description.isNullOrBlank()) {
                    description = parsed.description
                }
                if (!parsed.vendorName.isNullOrBlank()) {
                    vendorName = parsed.vendorName
                }
            }
        }
        
        // Mic button animation
        val pulseAnim by rememberInfiniteTransition(label = "pulse").animateFloat(
            initialValue = 1f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(600),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
        
        // 🚀 Smooth scrolling with optimized scroll state
        val scrollState = rememberScrollState()
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .verticalScroll(scrollState)
                .padding(16.dp)
                .graphicsLayer { 
                    // Subtle parallax effect on scroll
                    alpha = 1f - (scrollState.value / 5000f).coerceIn(0f, 0.1f)
                },
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ═══════════════════════════════════════════════════════════
            // TAP TO SPEAK SECTION - Voice input to auto-fill all fields
            // ═══════════════════════════════════════════════════════════
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFF3E5F5) // Light purple
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "🎤 Tap to Speak",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF7B1FA2)
                    )
                    
                    Text(
                        text = "Say: \"10000 cement\" or \"5 lakh labour wages\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9C27B0),
                        textAlign = TextAlign.Center
                    )
                    
                    // Mic Button
                    Surface(
                        modifier = Modifier
                            .size(64.dp)
                            .scale(if (isListening) pulseAnim else 1f)
                            .clickable {
                                isListening = true
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                                    putExtra(RecognizerIntent.EXTRA_SUPPORTED_LANGUAGES, arrayOf("hi-IN", "en-IN"))
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "बोलिए: \"10000 cement\" या \"5 लाख labour\"")
                                }
                                voiceLauncher.launch(intent)
                            },
                        shape = CircleShape,
                        color = if (isListening) Color(0xFF9C27B0) else Color(0xFF7B1FA2)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = "Speak",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    
                    if (isListening) {
                        Text(
                            text = "Listening...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF9C27B0),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            
            Divider(modifier = Modifier.padding(vertical = 8.dp))
            
            Text(
                text = "Or fill manually:",
                style = MaterialTheme.typography.labelMedium,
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
            
            // Amount * - Voice enabled (say "5 lakh" or "पांच हज़ार")
            VoiceAmountField(
                value = amount,
                onValueChange = { amount = it },
                label = "Amount (₹) *",
                enabled = !isLoading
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
            
            // Description - Voice enabled (Hindi speaks, English writes)
            VoiceDescriptionField(
                value = description,
                onValueChange = { description = it },
                label = "Description (Optional)",
                placeholder = "e.g., 50 bags cement - say or type",
                enabled = !isLoading
            )
            
            // Vendor/Person Field - Voice enabled
            VoiceTextField(
                value = vendorName,
                onValueChange = { vendorName = it },
                label = "Vendor/Person (Optional)",
                placeholder = "e.g., Sharma Hardware",
                enabled = !isLoading,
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
