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
import android.speech.tts.TextToSpeech
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import com.relo.appie.util.VoiceRecognitionHelper
import com.relo.appie.util.VoiceCommand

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
    
    // Voice: context + TTS default to Hindi/Hinglish, fallback to en-IN
    val context = LocalContext.current
    val tts = remember { mutableStateOf<TextToSpeech?>(null) }
    LaunchedEffect(context) {
        tts.value = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val hi = Locale("hi", "IN")
                val res = tts.value?.isLanguageAvailable(hi)
                if (res == TextToSpeech.LANG_AVAILABLE || res == TextToSpeech.LANG_COUNTRY_AVAILABLE) {
                    tts.value?.language = hi
                } else {
                    tts.value?.language = Locale("en", "IN")
                }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { tts.value?.shutdown() } }

    fun speakIncomeSummary(name: String, amountText: String) {
        val amt = amountText.toDoubleOrNull()
        val pretty = if (amt != null) String.format(Locale.US, "%.2f rupees", amt) else amountText
        val phrase = "Income source: $name. Amount: $pretty."
        tts.value?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "income_summary")
    }

    var listening by remember { mutableStateOf(false) }
    val voiceHelper = remember {
        VoiceRecognitionHelper(
            context = context,
            onResult = { cmd ->
                when (cmd) {
                    is VoiceCommand.AddIncome -> {
                        amount = String.format(Locale.US, "%.0f", cmd.amount)
                        if (!cmd.description.isNullOrBlank()) description = cmd.description
                        speakIncomeSummary(getSourceDisplayName(source), amount)
                    }
                    else -> {}
                }
            },
            onError = { /* TODO show snackbar if needed */ },
            onListening = { listening = it }
        )
    }
    
    // val galleryLauncher = rememberLauncherForActivityResult(...) // Unused
    // val galleryLauncher = rememberLauncherForActivityResult(...) // Unused
    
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (₹) *") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    leadingIcon = {
                        Text("₹", style = MaterialTheme.typography.titleMedium)
                    }
                )
                // Press-and-hold mic for voice
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .pointerInput(listening) {
                            detectTapGestures(
                                onPress = {
                                    try {
                                        voiceHelper.startListening()
                                        tryAwaitRelease()
                                    } finally {
                                        voiceHelper.stopListening()
                                    }
                                }
                            )
                        }
                ) {
                    Icon(
                        if (listening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Hold to Speak",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { speakIncomeSummary(getSourceDisplayName(source), amount) }, enabled = amount.isNotBlank() || description.isNotBlank()) {
                    Icon(Icons.Default.VolumeUp, contentDescription = "Speak Summary")
                }
            }
            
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
            
            // Voice Help
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("You can speak:", style = MaterialTheme.typography.labelLarge)
                    Text("• 'Received 2 lakh from client'", style = MaterialTheme.typography.bodySmall)
                    Text("• 'Aaj 50,000 income'", style = MaterialTheme.typography.bodySmall)
                    Text("• 'Earned 1.5 crores from contract'", style = MaterialTheme.typography.bodySmall)
                    Text("Amounts like crore/lakh are understood.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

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
