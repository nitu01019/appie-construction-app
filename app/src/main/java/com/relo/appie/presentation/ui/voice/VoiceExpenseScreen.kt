package com.relo.appie.presentation.ui.voice

import androidx.compose.animation.core.*
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.*
import com.relo.appie.presentation.ui.expense.ExpenseViewModel
import com.relo.appie.presentation.ui.project.ProjectViewModel
import com.relo.appie.util.VoiceCommand
import com.relo.appie.util.VoiceRecognitionHelper
import kotlinx.coroutines.launch
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Voice-First Expense Recording Screen
 * Complete expense recording using voice commands
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceExpenseScreen(
    projectId: String = "",
    onNavigateBack: () -> Unit,
    onExpenseCreated: () -> Unit,
    expenseViewModel: ExpenseViewModel = hiltViewModel(),
    projectViewModel: ProjectViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    
    // Voice state
    var listening by remember { mutableStateOf(false) }
    var currentStep by remember { mutableStateOf(VoiceExpenseStep.WELCOME) }
    
    // Expense data
    var category by remember { mutableStateOf(ExpenseCategory.CEMENT) }
    var amount by remember { mutableStateOf<Double?>(null) }
    var description by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var selectedProject by remember { mutableStateOf<Project?>(null) }
    
    // TTS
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
    
    fun speak(text: String) {
        tts.value?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "voice_expense")
    }
    
    fun speakStep(step: VoiceExpenseStep) {
        val message = when (step) {
            VoiceExpenseStep.WELCOME -> "Welcome! Let's record an expense using your voice. Press and hold the microphone to start."
            VoiceExpenseStep.AMOUNT_AND_CATEGORY -> "Tell me the expense. For example: 'spent 10 lakh on cement' or '50000 labour wages'"
            VoiceExpenseStep.PAYMENT_METHOD -> "How did you pay? Say 'cash', 'UPI', 'bank transfer', or 'cheque'"
            VoiceExpenseStep.CONFIRM -> "Expense recorded! Category: ${category.displayName()}, Amount: ${formatIndianCurrency(amount ?: 0.0)}"
        }
        speak(message)
    }
    
    // Load project if provided
    LaunchedEffect(projectId) {
        if (projectId.isNotEmpty()) {
            projectViewModel.loadProjectDetailWithAccounting(projectId)
        }
    }
    
    val projectAccountingState by projectViewModel.projectAccountingState.collectAsStateWithLifecycle()
    
    LaunchedEffect(projectAccountingState) {
        if (projectAccountingState is UiState.Success) {
            selectedProject = (projectAccountingState as UiState.Success<com.relo.appie.presentation.ui.project.ProjectWithAccounting>).data.project
        }
    }
    
    // Voice Recognition Helper
    val voiceHelper = remember {
        VoiceRecognitionHelper(
            context = context,
            onResult = { cmd ->
                when (currentStep) {
                    VoiceExpenseStep.WELCOME -> {
                        currentStep = VoiceExpenseStep.AMOUNT_AND_CATEGORY
                        speakStep(currentStep)
                    }
                    VoiceExpenseStep.AMOUNT_AND_CATEGORY -> {
                        when (cmd) {
                            is VoiceCommand.AddExpense -> {
                                amount = cmd.amount
                                
                                // Auto-detect category from description using our improved parser
                                if (!cmd.description.isNullOrBlank()) {
                                    description = cmd.description
                                    
                                    // Use SimpleExpenseVoiceParser for comprehensive category detection
                                    val parsedData = com.relo.appie.util.SimpleExpenseVoiceParser.parseExpenseInput(
                                        rawInput = cmd.description
                                    )
                                    
                                    // Use detected category or default to MISCELLANEOUS
                                    category = parsedData.category ?: ExpenseCategory.MISCELLANEOUS
                                    
                                    android.util.Log.d("VoiceExpenseScreen", "✓ Category: ${category.name} from '${cmd.description}'")
                                }
                                
                                speak("Got it! ${formatIndianCurrency(cmd.amount)} for ${category.displayName()}")
                                currentStep = VoiceExpenseStep.PAYMENT_METHOD
                                scope.launch {
                                    kotlinx.coroutines.delay(2000)
                                    speakStep(currentStep)
                                }
                            }
                            is VoiceCommand.Unclear -> {
                                scope.launch { snackbarHostState.showSnackbar(cmd.message) }
                            }
                            is VoiceCommand.Unknown -> {
                                scope.launch { 
                                    snackbarHostState.showSnackbar("Try saying: 'spent 5000 on cement'") 
                                }
                            }
                            else -> {}
                        }
                    }
                    VoiceExpenseStep.PAYMENT_METHOD -> {
                        when (cmd) {
                            is VoiceCommand.Unknown -> {
                                val input = cmd.rawInput.lowercase()
                                paymentMethod = when {
                                    input.contains("cash") || input.contains("nakad") -> PaymentMethod.CASH
                                    input.contains("upi") || input.contains("online") || input.contains("paytm") || input.contains("phonepe") || input.contains("gpay") -> PaymentMethod.UPI
                                    input.contains("bank") || input.contains("transfer") || input.contains("neft") || input.contains("imps") -> PaymentMethod.BANK_TRANSFER
                                    input.contains("cheque") || input.contains("check") -> PaymentMethod.CHEQUE
                                    else -> PaymentMethod.CASH
                                }
                                
                                speak("Payment method: ${paymentMethod.name.replace("_", " ")}")
                                
                                // Create expense
                                expenseViewModel.createExpenseForProject(
                                    projectId = projectId,
                                    category = category,
                                    amount = amount ?: 0.0,
                                    description = description,
                                    paymentMethod = paymentMethod,
                                    companionId = "",
                                    companionName = ""
                                )
                                currentStep = VoiceExpenseStep.CONFIRM
                            }
                            else -> {
                                // Default to cash
                                paymentMethod = PaymentMethod.CASH
                                expenseViewModel.createExpenseForProject(
                                    projectId = projectId,
                                    category = category,
                                    amount = amount ?: 0.0,
                                    description = description,
                                    paymentMethod = paymentMethod,
                                    companionId = "",
                                    companionName = ""
                                )
                                currentStep = VoiceExpenseStep.CONFIRM
                            }
                        }
                    }
                    VoiceExpenseStep.CONFIRM -> {
                        // Done
                    }
                }
            },
            onError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onListening = { listening = it }
        )
    }
    
    val saveState by expenseViewModel.saveExpenseState.collectAsStateWithLifecycle()
    
    // Handle save success - navigate quickly
    LaunchedEffect(saveState) {
        if (saveState is UiState.Success) {
            speakStep(VoiceExpenseStep.CONFIRM)
            // Reduced delay - navigate faster while voice plays in background
            kotlinx.coroutines.delay(800)
            onExpenseCreated()
        }
    }
    
    // Auto-speak on step change
    LaunchedEffect(currentStep) {
        if (currentStep == VoiceExpenseStep.WELCOME) {
            kotlinx.coroutines.delay(200) // Reduced from 500ms
            speakStep(currentStep)
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1a237e),
                        Color(0xFF283593),
                        Color(0xFF3949ab)
                    )
                )
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { 
                        Text(
                            "Voice Expense",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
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
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            
            // Voice Animation
            VoiceAnimationIndicator(listening = listening)
            
            // Step Indicator
            Text(
                text = currentStep.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            
            Text(
                text = currentStep.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            
            // Project indicator
            if (selectedProject != null) {
                Card(
                    modifier = Modifier.shadow(4.dp, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White.copy(alpha = 0.12f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Link,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Project: ${selectedProject!!.projectName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Progress Cards
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(6.dp, RoundedCornerShape(20.dp)),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.12f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VoiceExpenseField(
                        label = "Category",
                        value = category.displayName(),
                        isComplete = amount != null,
                        icon = category.icon()
                    )
                    
                    VoiceExpenseField(
                        label = "Amount",
                        value = if (amount != null) formatIndianCurrency(amount!!) else "Not set",
                        isComplete = amount != null,
                        icon = Icons.Default.CurrencyRupee
                    )
                    
                    VoiceExpenseField(
                        label = "Description",
                        value = description.ifEmpty { "None" },
                        isComplete = true,
                        icon = Icons.Default.Description
                    )
                    
                    VoiceExpenseField(
                        label = "Payment Method",
                        value = paymentMethod.name.replace("_", " "),
                        isComplete = currentStep == VoiceExpenseStep.CONFIRM,
                        icon = Icons.Default.Payment
                    )
                }
            }
            
            // Voice Commands Guide
            if (currentStep == VoiceExpenseStep.AMOUNT_AND_CATEGORY) {
                Card(
                    modifier = Modifier.shadow(4.dp, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White.copy(alpha = 0.10f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Example Voice Commands:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text("• 'Spent 10 lakh on cement'", style = MaterialTheme.typography.bodySmall)
                        Text("• '50000 labour wages'", style = MaterialTheme.typography.bodySmall)
                        Text("• '2.5 crore iron and steel'", style = MaterialTheme.typography.bodySmall)
                        Text("• '75000 transport charges'", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            // Microphone Button - TAP TO START/STOP
            if (currentStep != VoiceExpenseStep.CONFIRM) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(
                            if (listening) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                        .clickable {
                            if (listening) {
                                voiceHelper.stopListening()
                            } else {
                                voiceHelper.startListening()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (listening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = if (listening) "Tap to Stop" else "Tap to Start",
                        modifier = Modifier.size(60.dp),
                        tint = Color.White
                    )
                }
                
                Text(
                    text = if (listening) "बोलें... / Speaking... (Tap to stop)" else "टैप करें और बोलें / Tap to speak",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            
            // Loading
            if (saveState is UiState.Loading) {
                CircularProgressIndicator()
            }
            
            // Skip payment method button
            if (currentStep == VoiceExpenseStep.PAYMENT_METHOD) {
                OutlinedButton(
                    onClick = {
                        paymentMethod = PaymentMethod.CASH
                        expenseViewModel.createExpenseForProject(
                            projectId = projectId,
                            category = category,
                            amount = amount ?: 0.0,
                            description = description,
                            paymentMethod = paymentMethod,
                            companionId = "",
                            companionName = ""
                        )
                        currentStep = VoiceExpenseStep.CONFIRM
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Skip - Use Cash")
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
    }
}

@Composable
fun VoiceExpenseField(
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
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isComplete) Color(0xFF00D9A3) else Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.7f)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isComplete) FontWeight.Bold else FontWeight.Normal,
                    color = Color.White
                )
            }
        }
        
        if (isComplete) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Complete",
                tint = Color(0xFF00D9A3),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

enum class VoiceExpenseStep(val title: String, val description: String) {
    WELCOME("Welcome!", "Let's record your expense using voice"),
    AMOUNT_AND_CATEGORY("Expense Details", "Tell me the amount and what it's for"),
    PAYMENT_METHOD("Payment Method", "How did you pay?"),
    CONFIRM("Success!", "Your expense has been recorded")
}
