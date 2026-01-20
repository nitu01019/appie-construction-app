@file:Suppress("UNUSED_VARIABLE", "UNUSED_PARAMETER", "RedundantExplicitType")
package com.relo.appie.presentation.ui.income

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.domain.model.IncomeSource
import com.relo.appie.domain.model.PaymentMethod
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.components.VoiceAmountField
import com.relo.appie.presentation.components.VoiceTextField
import com.relo.appie.presentation.components.VoiceDescriptionField
import com.relo.appie.util.IndianNumberParser
import java.text.SimpleDateFormat
import java.util.*
import java.util.Locale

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
        val context = LocalContext.current
        var isListening by remember { mutableStateOf(false) }
        
        // Voice recognition launcher
        val voiceLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            isListening = false
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                // Parse voice input to extract amount and details
                val parsed = parseIncomeVoiceInput(spokenText)
                if (parsed.amount > 0) {
                    amount = parsed.amount.toLong().toString()
                }
                if (parsed.clientName.isNotBlank()) {
                    clientName = parsed.clientName
                }
                if (parsed.description.isNotBlank()) {
                    description = parsed.description
                }
                if (parsed.source != null) {
                    source = parsed.source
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
                    containerColor = Color(0xFFE8F5E9)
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
                        color = Color(0xFF2E7D32)
                    )
                    
                    Text(
                        text = "Say: \"5 lakh received from Sharma ji\" or \"50000 advance payment\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF558B2F),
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
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "बोलिए: \"5 लाख sharma ji से मिला\"")
                                }
                                voiceLauncher.launch(intent)
                            },
                        shape = CircleShape,
                        color = if (isListening) Color(0xFF4CAF50) else Color(0xFF2E7D32)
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
                            color = Color(0xFF4CAF50),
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
            
            // Amount * - Voice enabled (say "5 lakh" or "पांच लाख")
            VoiceAmountField(
                value = amount,
                onValueChange = { amount = it },
                label = "Amount (₹) *"
            )
            
            // Client Name - Voice enabled
            VoiceTextField(
                value = clientName,
                onValueChange = { clientName = it },
                label = "Client/Source Name",
                placeholder = "Say or type client name",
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
            
            // Reference Number - Voice enabled
            VoiceTextField(
                value = referenceNumber,
                onValueChange = { referenceNumber = it },
                label = "Transaction ID/Reference",
                placeholder = "UPI ID, Cheque no., etc.",
                leadingIcon = {
                    Icon(Icons.Default.Receipt, contentDescription = null)
                }
            )
            
            // Description - Voice enabled (Hindi speaks, English writes)
            VoiceDescriptionField(
                value = description,
                onValueChange = { description = it },
                label = "Description/Notes",
                placeholder = "Speak or type details..."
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

/**
 * Parse voice input for income - extracts amount, client name, source type
 * Supports Hindi and English mixed input
 */
private data class ParsedIncomeInput(
    val amount: Double = 0.0,
    val clientName: String = "",
    val description: String = "",
    val source: IncomeSource? = null
)

private fun parseIncomeVoiceInput(input: String): ParsedIncomeInput {
    val lowerInput = input.lowercase()
    var clientName = ""
    val description = input
    
    // Extract amount using IndianNumberParser
    val amount = IndianNumberParser.parseAmount(input) ?: 0.0
    
    // Detect source type from keywords
    val source: IncomeSource? = when {
        lowerInput.contains("advance") || lowerInput.contains("अग्रिम") || lowerInput.contains("एडवांस") -> IncomeSource.ADVANCE_PAYMENT
        lowerInput.contains("loan") || lowerInput.contains("उधार") || lowerInput.contains("लोन") || lowerInput.contains("कर्ज") -> IncomeSource.LOAN_RECEIVED
        lowerInput.contains("payment") || lowerInput.contains("पेमेंट") || lowerInput.contains("भुगतान") -> IncomeSource.PROJECT_PAYMENT
        lowerInput.contains("received") || lowerInput.contains("मिला") || lowerInput.contains("आया") -> IncomeSource.PROJECT_PAYMENT
        else -> null
    }
    
    // Extract client name - look for patterns like "from X", "se X", "X से", "X ji", "X sahab"
    val clientPatterns = listOf(
        Regex("(?:from|से|se)\\s+([\\w\\s]+?)(?:\\s+(?:ji|sahab|sir|साहब|जी)|$)", RegexOption.IGNORE_CASE),
        Regex("([\\w]+)\\s+(?:ji|sahab|sir|साहब|जी)\\s+(?:से|se|from)", RegexOption.IGNORE_CASE),
        Regex("([\\w]+)\\s+(?:ji|sahab|sir|साहब|जी)", RegexOption.IGNORE_CASE)
    )
    
    for (pattern in clientPatterns) {
        val match = pattern.find(input)
        if (match != null) {
            clientName = match.groupValues[1].trim()
            break
        }
    }
    
    return ParsedIncomeInput(
        amount = amount,
        clientName = clientName,
        description = description,
        source = source
    )
}
