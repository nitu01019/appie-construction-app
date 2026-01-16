package com.relo.appie.presentation.ui.voice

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.*
import com.relo.appie.presentation.ui.income.IncomeViewModel
import com.relo.appie.presentation.ui.project.ProjectViewModel
import com.relo.appie.util.VoiceCommand
import com.relo.appie.util.VoiceRecognitionHelper
import kotlinx.coroutines.launch
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Voice-First Income Recording Screen
 * Record money received from clients using voice
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceIncomeScreen(
    projectId: String = "",
    onNavigateBack: () -> Unit,
    onIncomeCreated: () -> Unit,
    incomeViewModel: IncomeViewModel = hiltViewModel(),
    projectViewModel: ProjectViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    
    var listening by remember { mutableStateOf(false) }
    var currentStep by remember { mutableStateOf(VoiceIncomeStep.WELCOME) }
    
    var amount by remember { mutableStateOf<Double?>(null) }
    var clientName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var selectedProject by remember { mutableStateOf<Project?>(null) }
    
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
        tts.value?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "voice_income")
    }
    
    fun speakStep(step: VoiceIncomeStep) {
        val message = when (step) {
            VoiceIncomeStep.WELCOME -> "Welcome! Let's record money received. Press and hold the microphone."
            VoiceIncomeStep.AMOUNT_AND_CLIENT -> "Tell me the amount and from whom. For example: 'received 5 lakh from Mr. Sharma'"
            VoiceIncomeStep.PAYMENT_METHOD -> "How did you receive payment? Say cash, UPI, bank transfer, or cheque"
            VoiceIncomeStep.CONFIRM -> "Income recorded! Received ${formatIndianCurrency(amount ?: 0.0)} from $clientName"
        }
        speak(message)
    }
    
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
    
    val voiceHelper = remember {
        VoiceRecognitionHelper(
            context = context,
            onResult = { cmd ->
                when (currentStep) {
                    VoiceIncomeStep.WELCOME -> {
                        currentStep = VoiceIncomeStep.AMOUNT_AND_CLIENT
                        speakStep(currentStep)
                    }
                    VoiceIncomeStep.AMOUNT_AND_CLIENT -> {
                        when (cmd) {
                            is VoiceCommand.AddIncome -> {
                                amount = cmd.amount
                                description = cmd.description ?: ""
                                
                                // Try to extract client name from description
                                if (!cmd.description.isNullOrBlank()) {
                                    val words = cmd.description.split(" ")
                                    val fromIndex = words.indexOfFirst { it.lowercase() in listOf("from", "se", "by") }
                                    if (fromIndex >= 0 && fromIndex < words.size - 1) {
                                        clientName = words.drop(fromIndex + 1).joinToString(" ")
                                    } else {
                                        clientName = cmd.description
                                    }
                                }
                                
                                speak("Got it! ${formatIndianCurrency(cmd.amount)} from ${clientName.ifEmpty { "client" }}")
                                currentStep = VoiceIncomeStep.PAYMENT_METHOD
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
                                    snackbarHostState.showSnackbar("Try saying: 'received 5 lakh from Mr. Sharma'") 
                                }
                            }
                            else -> {}
                        }
                    }
                    VoiceIncomeStep.PAYMENT_METHOD -> {
                        when (cmd) {
                            is VoiceCommand.Unknown -> {
                                val input = cmd.rawInput.lowercase()
                                paymentMethod = when {
                                    input.contains("cash") || input.contains("nakad") -> PaymentMethod.CASH
                                    input.contains("upi") || input.contains("online") || input.contains("paytm") -> PaymentMethod.UPI
                                    input.contains("bank") || input.contains("transfer") -> PaymentMethod.BANK_TRANSFER
                                    input.contains("cheque") || input.contains("check") -> PaymentMethod.CHEQUE
                                    else -> PaymentMethod.CASH
                                }
                                
                                speak("Payment method: ${paymentMethod.name.replace("_", " ")}")
                                
                                incomeViewModel.createIncomeForProject(
                                    projectId = projectId,
                                    amount = amount ?: 0.0,
                                    clientName = clientName,
                                    description = description,
                                    paymentMethod = paymentMethod
                                )
                                currentStep = VoiceIncomeStep.CONFIRM
                            }
                            else -> {
                                paymentMethod = PaymentMethod.CASH
                                incomeViewModel.createIncomeForProject(
                                    projectId = projectId,
                                    amount = amount ?: 0.0,
                                    clientName = clientName,
                                    description = description,
                                    paymentMethod = paymentMethod
                                )
                                currentStep = VoiceIncomeStep.CONFIRM
                            }
                        }
                    }
                    VoiceIncomeStep.CONFIRM -> {}
                }
            },
            onError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onListening = { listening = it }
        )
    }
    
    val saveState by incomeViewModel.saveIncomeState.collectAsStateWithLifecycle()
    
    LaunchedEffect(saveState) {
        if (saveState is UiState.Success) {
            speakStep(VoiceIncomeStep.CONFIRM)
            // Reduced delay - navigate faster while voice plays in background
            kotlinx.coroutines.delay(800)
            onIncomeCreated()
        }
    }
    
    LaunchedEffect(currentStep) {
        if (currentStep == VoiceIncomeStep.WELCOME) {
            kotlinx.coroutines.delay(200) // Reduced from 500ms
            speakStep(currentStep)
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Voice Income Recording") },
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
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            
            VoiceAnimationIndicator(listening = listening)
            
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
            
            if (selectedProject != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Link, null, modifier = Modifier.size(16.dp))
                        Text(
                            "Project: ${selectedProject!!.projectName}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VoiceIncomeField(
                        "Amount",
                        if (amount != null) formatIndianCurrency(amount!!) else "Not set",
                        amount != null,
                        Icons.Default.CurrencyRupee
                    )
                    VoiceIncomeField(
                        "From (Client)",
                        clientName.ifEmpty { "Not set" },
                        clientName.isNotBlank(),
                        Icons.Default.Person
                    )
                    VoiceIncomeField(
                        "Payment Method",
                        paymentMethod.name.replace("_", " "),
                        currentStep == VoiceIncomeStep.CONFIRM,
                        Icons.Default.Payment
                    )
                }
            }
            
            if (currentStep == VoiceIncomeStep.AMOUNT_AND_CLIENT) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Example Commands:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("• 'Received 5 lakh from Mr. Sharma'", style = MaterialTheme.typography.bodySmall)
                        Text("• 'Got 2.5 crore payment'", style = MaterialTheme.typography.bodySmall)
                        Text("• '50000 advance from client'", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            if (currentStep != VoiceIncomeStep.CONFIRM) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(if (listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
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
                        if (listening) Icons.Default.Stop else Icons.Default.Mic,
                        if (listening) "Tap to Stop" else "Tap to Start",
                        modifier = Modifier.size(60.dp),
                        tint = Color.White
                    )
                }
                
                Text(
                    if (listening) "बोलें... / Speaking... (Tap to stop)" else "टैप करें और बोलें / Tap to speak",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center
                )
            }
            
            if (saveState is UiState.Loading) {
                CircularProgressIndicator()
            }
            
            if (currentStep == VoiceIncomeStep.PAYMENT_METHOD) {
                OutlinedButton(
                    onClick = {
                        paymentMethod = PaymentMethod.CASH
                        incomeViewModel.createIncomeForProject(
                            projectId = projectId,
                            amount = amount ?: 0.0,
                            clientName = clientName,
                            description = description,
                            paymentMethod = paymentMethod
                        )
                        currentStep = VoiceIncomeStep.CONFIRM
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

@Composable
fun VoiceIncomeField(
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = if (isComplete) FontWeight.Bold else FontWeight.Normal)
            }
        }
        if (isComplete) {
            Icon(Icons.Default.CheckCircle, "Complete", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        }
    }
}

enum class VoiceIncomeStep(val title: String, val description: String) {
    WELCOME("Welcome!", "Let's record money received"),
    AMOUNT_AND_CLIENT("Income Details", "Amount and client name"),
    PAYMENT_METHOD("Payment Method", "How did you receive payment?"),
    CONFIRM("Success!", "Income has been recorded")
}
