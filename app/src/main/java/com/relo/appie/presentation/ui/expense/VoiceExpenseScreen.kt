package com.relo.appie.presentation.ui.expense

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
import com.relo.appie.domain.model.ExpenseCategory
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.ui.expense.ExpenseViewModel
import com.relo.appie.util.SimpleExpenseVoiceParser
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Voice-First Expense Creation Screen
 * 
 * Example: "Amount 5000 category cement description bags for foundation"
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceExpenseScreen(
    projectId: String,
    onNavigateBack: () -> Unit,
    viewModel: ExpenseViewModel = hiltViewModel()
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
    
    // Expense data
    var parsedData by remember { mutableStateOf(SimpleExpenseVoiceParser.ParsedExpenseData(rawInput = "")) }
    var amount by remember { mutableStateOf<Double?>(null) }
    var category by remember { mutableStateOf<ExpenseCategory?>(null) }
    var description by remember { mutableStateOf("") }
    var vendorName by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("CASH") }
    
    // Update UI fields when parsedData changes
    LaunchedEffect(parsedData.rawInput) {
        android.util.Log.d("VoiceExpense", "=== LaunchedEffect TRIGGERED ===")
        android.util.Log.d("VoiceExpense", "parsedData.amount: ${parsedData.amount}")
        android.util.Log.d("VoiceExpense", "parsedData.category: ${parsedData.category?.name}")
        android.util.Log.d("VoiceExpense", "parsedData.description: ${parsedData.description}")
        android.util.Log.d("VoiceExpense", "parsedData.vendor: ${parsedData.vendorName}")
        android.util.Log.d("VoiceExpense", "parsedData.payment: ${parsedData.paymentMethod}")
        
        if (parsedData.amount != null) {
            amount = parsedData.amount!!
            android.util.Log.d("VoiceExpense", "✓ Updated amount to: $amount")
        }
        if (parsedData.category != null) {
            category = parsedData.category!!
            android.util.Log.d("VoiceExpense", "✓ Updated category to: ${category?.name}")
        }
        if (parsedData.description != null) {
            description = parsedData.description!!
            android.util.Log.d("VoiceExpense", "✓ Updated description to: $description")
        }
        if (parsedData.vendorName != null) {
            vendorName = parsedData.vendorName!!
            android.util.Log.d("VoiceExpense", "✓ Updated vendor to: $vendorName")
        }
        if (parsedData.paymentMethod != null) {
            paymentMethod = parsedData.paymentMethod!!
            android.util.Log.d("VoiceExpense", "✓ Updated payment to: $paymentMethod")
        }
    }
    
    val saveState by viewModel.saveExpenseState.collectAsStateWithLifecycle()
    
    // Handle expense creation success
    LaunchedEffect(saveState) {
        when (val state = saveState) {
            is UiState.Success<*> -> {
                scope.launch {
                    snackbarHostState.showSnackbar("✅ Expense added successfully!")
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
    
    // Voice Recognition - Direct raw text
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
                                android.util.Log.d("VoiceExpense", "Raw voice: $rawInput")
                                
                                recognizedText = rawInput
                                
                                val newData = SimpleExpenseVoiceParser.parseExpenseInput(rawInput)
                                
                                android.util.Log.d("VoiceExpense", "Parsed: amount=${newData.amount}, category=${newData.category}, desc=${newData.description}")
                                
                                parsedData = SimpleExpenseVoiceParser.ParsedExpenseData(
                                    amount = newData.amount ?: parsedData.amount,
                                    category = newData.category ?: parsedData.category,
                                    description = newData.description ?: parsedData.description,
                                    vendorName = newData.vendorName ?: parsedData.vendorName,
                                    paymentMethod = newData.paymentMethod ?: parsedData.paymentMethod,
                                    rawInput = rawInput
                                )
                                
                                scope.launch {
                                    val missing = parsedData.getMissingFields()
                                    if (missing.isEmpty()) {
                                        snackbarHostState.showSnackbar("✅ All fields captured!")
                                    } else {
                                        snackbarHostState.showSnackbar("📝 Got it! Still need: ${missing.joinToString(", ")}")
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
                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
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
                            "Voice Expense",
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
                    containerColor = Color(0xFF7f0799)
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // Decorative wave shape behind card
            Canvas(
                modifier = Modifier
                    .size(180.dp)
                    .align(Alignment.TopCenter)
                    .offset(y = 120.dp)
            ) {
                val path = Path().apply {
                    moveTo(size.width * 0.2f, size.height * 0.3f)
                    cubicTo(
                        size.width * 0.4f, size.height * 0.1f,
                        size.width * 0.6f, size.height * 0.5f,
                        size.width * 0.8f, size.height * 0.3f
                    )
                    cubicTo(
                        size.width * 0.9f, size.height * 0.2f,
                        size.width * 0.7f, size.height * 0.7f,
                        size.width * 0.5f, size.height * 0.8f
                    )
                    cubicTo(
                        size.width * 0.3f, size.height * 0.9f,
                        size.width * 0.1f, size.height * 0.5f,
                        size.width * 0.2f, size.height * 0.3f
                    )
                    close()
                }
                drawPath(
                    path = path,
                    color = Color(0xFFFF8A65),
                    style = Stroke(width = 6.dp.toPx())
                )
            }
            
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            
            // Help Dialog
            if (showGuide) {
                Dialog(onDismissRequest = { showGuide = false }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.8f),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = Color(0xFF7f0799))
                            Text("How to Use Voice Input", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        
                        Divider(modifier = Modifier.padding(vertical = 8.dp))
                        
                        Text("📝 REAL EXAMPLES (बोलें):", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        
                        Text(
                            "Sariya (Iron): \"Raju se 50 hazar sariya liya cash mein\"",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        
                        Text(
                            "Ret (Sand): \"Ek trolley ret Mohan se cash\"",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        
                        Text(
                            "Labour: \"Labour ki dhadi 5000 UPI mein\"",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        
                        Text(
                            "Cement: \"50 lakh cement ultratech cash\"",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        
                        Text(
                            "Diesel: \"Diesel ka kharcha 3000 cash\"",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        
                        Text(
                            "Other: \"Thodi aur kharcha 500\"",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        
                        Divider(modifier = Modifier.padding(vertical = 8.dp))
                        
                        Text("🔑 IMPORTANT KEYWORDS:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        
                        Text("🔑 IMPORTANT KEYWORDS:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 4.dp))
                        Text(
                            "• Sariya (Iron): sariya/सरिया/iron/loha/steel\n• Ret (Sand): ret/rait/रेत/trolley/bajri\n• Labour: labour/majduri/dhadi/दिहाड़ी/worker\n• Cement: cement/सीमेंट/ultratech/acc\n• Transport: diesel/petrol/truck/bhada\n• Other: kharcha/खर्चा/thodi aur/extra",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                        
                        Text("AMOUNTS:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 4.dp))
                        Text(
                            "• sau/सौ = 100\n• hazar/हजार = 1,000\n• lakh/लाख = 1,00,000\n• crore/करोड़ = 1,00,00,000",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                        
                        Text("VENDOR:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 4.dp))
                        Text(
                            "• \"Raju se\", \"Mohan se\", \"from Sharma\"",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                        
                        Text("PAYMENT:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 4.dp))
                        Text(
                            "• cash/कैश, UPI, bank/transfer, cheque",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                        }
                    }
                }
            }
            
            // Voice Animation - Smaller
            com.relo.appie.presentation.ui.voice.VoiceAnimationIndicator(listening = listening, size = 100.dp)
            
            // Captured Data - Compact
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Captured Data:", 
                        style = MaterialTheme.typography.titleSmall, 
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2C2C2C)
                    )
                    
                    VoiceExpenseField(
                        label = "Amount",
                        value = amount?.let { "₹${String.format(Locale.US, "%.0f", it)}" } ?: "Not set",
                        isComplete = amount != null && amount!! > 0,
                        icon = Icons.Default.CurrencyRupee
                    )
                    
                    VoiceExpenseField(
                        label = "Category",
                        value = category?.name ?: "Not set",
                        isComplete = category != null,
                        icon = Icons.Default.Category
                    )
                    
                    VoiceExpenseField(
                        label = "Description",
                        value = description.ifBlank { "Optional" },
                        isComplete = description.isNotBlank(),
                        icon = Icons.Default.Description
                    )
                    
                    VoiceExpenseField(
                        label = "Vendor/Person",
                        value = vendorName.ifBlank { "Optional" },
                        isComplete = vendorName.isNotBlank(),
                        icon = Icons.Default.Person
                    )
                    
                    VoiceExpenseField(
                        label = "Payment Method",
                        value = paymentMethod,
                        isComplete = true,
                        icon = Icons.Default.Payment
                    )
                }
            }
            
            // Microphone Button - Compact
            Card(
                modifier = Modifier.size(90.dp),
                shape = CircleShape,
                colors = CardDefaults.cardColors(
                    containerColor = if (listening) Color(0xFFE53935) else Color(0xFF7f0799)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable {
                            if (listening) {
                                voiceHelper.stopListening()
                            } else {
                                hasStartedListening = true
                                voiceHelper.startListening()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (listening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = if (listening) "Tap to Stop" else "Tap to Start",
                        modifier = Modifier.size(40.dp),
                        tint = Color.White
                    )
                }
            }
            
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    if (listening) Icons.Default.Circle else Icons.Default.Mic,
                    contentDescription = null,
                    tint = if (listening) Color(0xFFE53935) else Color(0xFF7f0799),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    if (listening) "Speaking... / टैप करें" else "Tap to speak",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = Color(0xFF2C2C2C)
                )
            }
            
            // Action Buttons - More Prominent
            if (saveState is UiState.Loading) {
                CircularProgressIndicator(color = Color(0xFF7f0799))
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            parsedData = SimpleExpenseVoiceParser.ParsedExpenseData(rawInput = "")
                            amount = null
                            category = null
                            description = ""
                            vendorName = ""
                            paymentMethod = "CASH"
                            recognizedText = ""
                            hasStartedListening = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFF7f0799)
                        ),
                        border = androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF7f0799))
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    
                    Button(
                        onClick = {
                            viewModel.createExpenseForProject(
                                projectId = projectId,
                                category = category ?: ExpenseCategory.MISCELLANEOUS,
                                amount = amount ?: 0.0,
                                description = description.ifBlank { "Added via voice" },
                                paymentMethod = com.relo.appie.domain.model.PaymentMethod.CASH
                            )
                        },
                        enabled = amount != null && amount!! > 0,
                        modifier = Modifier
                            .weight(1.5f)
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF7f0799),
                            disabledContainerColor = Color(0xFFE0E0E0)
                        )
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Expense", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun VoiceExpenseField(
    label: String,
    value: String,
    isComplete: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall)
                Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
        }
        if (isComplete) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = "Complete",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
