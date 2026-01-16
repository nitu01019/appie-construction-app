@file:Suppress("UNUSED_VARIABLE", "USELESS_CAST", "UnnecessaryOptInAnnotation")
package com.relo.appie.presentation.ui.income

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.IncomeSource
import com.relo.appie.domain.model.PaymentMethod
import com.relo.appie.domain.model.UiState
import com.relo.appie.util.IndianNumberParser
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Voice-First Project Income/Cash Received Screen
 * 
 * Allows contractor to record cash received from client for a specific project
 * using voice commands or manual input.
 * 
 * Example voice commands:
 * - "Client ne 50000 rupees diye"
 * - "Advance payment 1 lakh"
 * - "Cash received 25000 for cement"
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceProjectIncomeScreen(
    projectId: String,
    onNavigateBack: () -> Unit,
    viewModel: IncomeViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    
    // Check microphone permission
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission required")
            }
        }
    }
    
    LaunchedEffect(Unit) {
        if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) 
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }
    
    // Voice state
    var listening by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    var recognizedText by remember { mutableStateOf("") }
    var hasStartedListening by remember { mutableStateOf(false) }
    
    // Income data
    var amount by remember { mutableStateOf<Double?>(null) }
    var source by remember { mutableStateOf(IncomeSource.PROJECT_PAYMENT) }
    var description by remember { mutableStateOf("") }
    var clientName by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var referenceNumber by remember { mutableStateOf("") }
    
    // Current date/time info
    val now = remember { Date() }
    val calendar = remember { Calendar.getInstance().apply { time = now } }
    val dayFormat = remember { SimpleDateFormat("EEEE", Locale.ENGLISH) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.ENGLISH) }
    
    val currentDay = remember { dayFormat.format(now) }
    val currentDate = remember { dateFormat.format(now) }
    val currentTime = remember { timeFormat.format(now) }
    
    val saveState by viewModel.saveIncomeState.collectAsStateWithLifecycle()
    
    // Handle income creation success
    LaunchedEffect(saveState) {
        when (val state = saveState) {
            is UiState.Success<*> -> {
                scope.launch {
                    snackbarHostState.showSnackbar("✅ Cash received recorded!")
                }
                kotlinx.coroutines.delay(1000)
                onNavigateBack()
            }
            is UiState.Error -> {
                scope.launch {
                    snackbarHostState.showSnackbar("❌ Error: ${state.message}")
                }
            }
            else -> {}
        }
    }
    
    // Voice Recognition Helper
    val voiceHelper = remember {
        object {
            private var speechRecognizer: android.speech.SpeechRecognizer? = null
            
            fun startListening() {
                if (!android.speech.SpeechRecognizer.isRecognitionAvailable(context)) {
                    scope.launch { snackbarHostState.showSnackbar("Speech recognition not available") }
                    return
                }
                
                speechRecognizer = android.speech.SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : android.speech.RecognitionListener {
                        override fun onReadyForSpeech(params: android.os.Bundle?) {
                            listening = true
                        }
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {
                            listening = false
                        }
                        override fun onError(error: Int) {
                            listening = false
                            val message = when (error) {
                                android.speech.SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized"
                                android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard"
                                else -> "Speech error: $error"
                            }
                            scope.launch { snackbarHostState.showSnackbar(message) }
                        }
                        override fun onResults(results: android.os.Bundle?) {
                            listening = false
                            val matches = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                            if (!matches.isNullOrEmpty()) {
                                val rawInput = matches[0]
                                android.util.Log.d("VoiceIncome", "Raw voice: $rawInput")
                                
                                recognizedText = rawInput
                                
                                // Parse the voice input
                                val parsed = parseIncomeVoiceInput(rawInput)
                                
                                if (parsed.amount != null) amount = parsed.amount
                                if (parsed.source != null) source = parsed.source
                                if (parsed.description != null) description = parsed.description
                                if (parsed.clientName != null) clientName = parsed.clientName
                                if (parsed.paymentMethod != null) paymentMethod = parsed.paymentMethod
                                
                                scope.launch {
                                    if (amount != null) {
                                        snackbarHostState.showSnackbar("✅ Got ₹${amount?.toLong()} - Add more details or save!")
                                    } else {
                                        snackbarHostState.showSnackbar("📝 Please mention the amount")
                                    }
                                }
                            }
                        }
                        override fun onPartialResults(partialResults: android.os.Bundle?) {}
                        override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
                    })
                }
                
                val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "hi-IN") // Hindi for Indian users
                    putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                }
                
                speechRecognizer?.startListening(intent)
            }
            
            fun stopListening() {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
                speechRecognizer = null
                listening = false
            }
            
            fun destroy() {
                speechRecognizer?.destroy()
                speechRecognizer = null
            }
        }
    }
    
    DisposableEffect(Unit) {
        onDispose {
            voiceHelper.destroy()
        }
    }
    
    Scaffold(
        containerColor = Color(0xFFF5F5F5),
        topBar = {
            TopAppBar(
                title = { 
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Text(
                            "Cash Received",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { showGuide = !showGuide }) {
                        Icon(
                            Icons.Default.Help,
                            "Toggle Guide",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF2E7D32) // Green for income
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Current Date/Time Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = currentDay,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32)
                        )
                        Text(
                            text = currentDate,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF388E3C)
                        )
                    }
                    Text(
                        text = currentTime,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E7D32)
                    )
                }
            }
            
            // Voice Guide (collapsible)
            AnimatedVisibility(visible = showGuide) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "🎤 Voice Examples:",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF57C00)
                        )
                        Text("• \"Client ne 50000 diye\"", style = MaterialTheme.typography.bodySmall)
                        Text("• \"Advance payment 1 lakh\"", style = MaterialTheme.typography.bodySmall)
                        Text("• \"Cash received 25000\"", style = MaterialTheme.typography.bodySmall)
                        Text("• \"UPI se 30000 aaya\"", style = MaterialTheme.typography.bodySmall)
                        Text("• \"Bank transfer 2 lakh\"", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            
            // Voice Button - Prominent
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (listening) Color(0xFF4CAF50) else Color.White
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (listening) {
                                voiceHelper.stopListening()
                            } else {
                                hasStartedListening = true
                                voiceHelper.startListening()
                            }
                        }
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(if (listening) Color.White else Color(0xFF2E7D32)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = "Voice",
                            modifier = Modifier.size(40.dp),
                            tint = if (listening) Color(0xFF2E7D32) else Color.White
                        )
                    }
                    
                    Text(
                        text = if (listening) "Listening..." else "Tap to Speak",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (listening) Color.White else Color(0xFF2E7D32)
                    )
                    
                    if (recognizedText.isNotBlank()) {
                        Text(
                            text = "\"$recognizedText\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            
            // Amount Field
            OutlinedTextField(
                value = amount?.toLong()?.toString() ?: "",
                onValueChange = { 
                    amount = it.toDoubleOrNull()
                },
                label = { Text("Amount (₹) *") },
                leadingIcon = { 
                    Icon(Icons.Default.CurrencyRupee, contentDescription = null)
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF2E7D32),
                    focusedLabelColor = Color(0xFF2E7D32)
                )
            )
            
            // Income Source Dropdown
            var sourceExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = sourceExpanded,
                onExpandedChange = { sourceExpanded = !sourceExpanded }
            ) {
                OutlinedTextField(
                    value = source.displayName(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Payment Type") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF2E7D32),
                        focusedLabelColor = Color(0xFF2E7D32)
                    )
                )
                
                ExposedDropdownMenu(
                    expanded = sourceExpanded,
                    onDismissRequest = { sourceExpanded = false }
                ) {
                    IncomeSource.values().forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.displayName()) },
                            onClick = {
                                source = s
                                sourceExpanded = false
                            }
                        )
                    }
                }
            }
            
            // Payment Method Dropdown
            var methodExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = methodExpanded,
                onExpandedChange = { methodExpanded = !methodExpanded }
            ) {
                OutlinedTextField(
                    value = paymentMethod.name.replace("_", " "),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Payment Method") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF2E7D32),
                        focusedLabelColor = Color(0xFF2E7D32)
                    )
                )
                
                ExposedDropdownMenu(
                    expanded = methodExpanded,
                    onDismissRequest = { methodExpanded = false }
                ) {
                    PaymentMethod.values().forEach { m ->
                        DropdownMenuItem(
                            text = { Text(m.name.replace("_", " ")) },
                            onClick = {
                                paymentMethod = m
                                methodExpanded = false
                            }
                        )
                    }
                }
            }
            
            // Client Name (optional)
            OutlinedTextField(
                value = clientName,
                onValueChange = { clientName = it },
                label = { Text("Client Name (Optional)") },
                leadingIcon = { 
                    Icon(Icons.Default.Person, contentDescription = null)
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF2E7D32),
                    focusedLabelColor = Color(0xFF2E7D32)
                )
            )
            
            // Description (optional)
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (Optional)") },
                leadingIcon = { 
                    Icon(Icons.Default.Notes, contentDescription = null)
                },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF2E7D32),
                    focusedLabelColor = Color(0xFF2E7D32)
                )
            )
            
            // Reference Number (for UPI/Bank)
            if (paymentMethod != PaymentMethod.CASH) {
                OutlinedTextField(
                    value = referenceNumber,
                    onValueChange = { referenceNumber = it },
                    label = { Text("Reference/Transaction ID") },
                    leadingIcon = { 
                        Icon(Icons.Default.Receipt, contentDescription = null)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF2E7D32),
                        focusedLabelColor = Color(0xFF2E7D32)
                    )
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Save Button
            Button(
                onClick = {
                    if (amount == null || amount!! <= 0) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Please enter a valid amount")
                        }
                        return@Button
                    }
                    
                    viewModel.addProjectIncome(
                        projectId = projectId,
                        amount = amount!!,
                        source = source,
                        clientName = clientName,
                        paymentMethod = paymentMethod,
                        description = description,
                        referenceNumber = referenceNumber
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2E7D32)
                ),
                enabled = amount != null && amount!! > 0 && saveState !is UiState.Loading
            ) {
                if (saveState is UiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White
                    )
                } else {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Save Cash Received",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

/**
 * Parse voice input to extract income details
 */
private fun parseIncomeVoiceInput(input: String): ParsedIncomeData {
    val lowerInput = input.lowercase()
    
    // Parse amount using Indian number parser
    val amount = IndianNumberParser.parseAmount(input)
    
    // Parse income source
    val source = when {
        lowerInput.contains("advance") -> IncomeSource.ADVANCE_PAYMENT
        lowerInput.contains("loan") || lowerInput.contains("udhar") -> IncomeSource.LOAN_RECEIVED
        else -> IncomeSource.PROJECT_PAYMENT
    }
    
    // Parse payment method
    val paymentMethod = when {
        lowerInput.contains("upi") || lowerInput.contains("phone pe") || 
        lowerInput.contains("phonepe") || lowerInput.contains("gpay") ||
        lowerInput.contains("paytm") -> PaymentMethod.UPI
        lowerInput.contains("bank") || lowerInput.contains("transfer") ||
        lowerInput.contains("neft") || lowerInput.contains("rtgs") ||
        lowerInput.contains("imps") -> PaymentMethod.BANK_TRANSFER
        lowerInput.contains("cheque") || lowerInput.contains("check") -> PaymentMethod.CHEQUE
        else -> PaymentMethod.CASH
    }
    
    // Extract description (everything after amount-related words)
    val description = input
        .replace(Regex("\\d+"), "")
        .replace(Regex("(lakh|lac|thousand|hazar|hazaar|rupees|rupaye|rs|₹)", RegexOption.IGNORE_CASE), "")
        .replace(Regex("(client|ne|diye|diya|mila|received|payment|cash|advance|upi|bank|transfer)", RegexOption.IGNORE_CASE), "")
        .trim()
        .takeIf { it.length > 2 }
    
    return ParsedIncomeData(
        amount = amount,
        source = source,
        paymentMethod = paymentMethod,
        description = description,
        clientName = null
    )
}

/**
 * Data class to hold parsed voice input
 */
private data class ParsedIncomeData(
    val amount: Double?,
    val source: IncomeSource?,
    val paymentMethod: PaymentMethod?,
    val description: String?,
    val clientName: String?
)

/**
 * Extension function to get display name for IncomeSource
 */
private fun IncomeSource.displayName(): String {
    return when (this) {
        IncomeSource.PROJECT_PAYMENT -> "Project Payment"
        IncomeSource.ADVANCE_PAYMENT -> "Advance Payment"
        IncomeSource.LOAN_RECEIVED -> "Loan Received"
        IncomeSource.OTHER_INCOME -> "Other Income"
    }
}
