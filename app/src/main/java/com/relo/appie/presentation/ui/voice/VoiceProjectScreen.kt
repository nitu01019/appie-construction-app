package com.relo.appie.presentation.ui.voice

import androidx.compose.animation.core.*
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.ui.project.ProjectViewModel
import com.relo.appie.util.IndianNumberParser
import com.relo.appie.util.VoiceCommand
import com.relo.appie.util.VoiceRecognitionHelper
import kotlinx.coroutines.launch
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Voice-First Project Creation Screen
 * Complete project creation using voice commands
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceProjectScreen(
    onNavigateBack: () -> Unit,
    onProjectCreated: () -> Unit,
    viewModel: ProjectViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    
    // Check and request microphone permission
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            scope.launch {
                snackbarHostState.showSnackbar("माइक्रोफ़ोन की अनुमति ज़रूरी है / Microphone permission required")
            }
        }
    }
    
    LaunchedEffect(Unit) {
        // Request microphone permission on screen load
        if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) 
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }
    
    // Voice state
    var listening by remember { mutableStateOf(false) }
    var currentStep by remember { mutableStateOf(VoiceProjectStep.WELCOME) }
    
    // Project data
    var projectName by remember { mutableStateOf("") }
    var estimatedBudget by remember { mutableStateOf<Double?>(null) }
    var notes by remember { mutableStateOf("") }
    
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
        tts.value?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "voice_project")
    }
    
    fun speakStep(step: VoiceProjectStep, speakOnlyWelcome: Boolean = true) {
        // Only speak on welcome screen, not at every step
        if (speakOnlyWelcome && step != VoiceProjectStep.WELCOME && step != VoiceProjectStep.CONFIRM) {
            return
        }
        
        val message = when (step) {
            VoiceProjectStep.WELCOME -> "Welcome! Tap microphone and say project name, then budget, then notes."
            VoiceProjectStep.PROJECT_NAME -> "" // Don't speak
            VoiceProjectStep.BUDGET -> "" // Don't speak
            VoiceProjectStep.NOTES -> "" // Don't speak
            VoiceProjectStep.CONFIRM -> "Project created! Budget: ${formatIndianCurrency(estimatedBudget ?: 0.0)}"
        }
        if (message.isNotEmpty()) {
            speak(message)
        }
    }
    
    // Voice Recognition Helper
    val voiceHelper = remember {
        VoiceRecognitionHelper(
            context = context,
            onResult = { cmd ->
                when (currentStep) {
                    VoiceProjectStep.WELCOME -> {
                        // Any voice triggers start
                        currentStep = VoiceProjectStep.PROJECT_NAME
                        speakStep(currentStep)
                    }
                    VoiceProjectStep.PROJECT_NAME -> {
                        // Extract project name, remove budget-related words
                        when (cmd) {
                            is VoiceCommand.Unknown -> {
                                var cleanName = cmd.rawInput.trim()
                                
                                // Remove budget-related words that might be included
                                val budgetWords = listOf(
                                    "budget", "बजट", "lakh", "लाख", "crore", "करोड़",
                                    "rupees", "रुपये", "rupee", "rs", "₹"
                                )
                                
                                // Find where budget word starts and cut there
                                var cutIndex = cleanName.length
                                for (word in budgetWords) {
                                    val index = cleanName.lowercase().indexOf(word)
                                    if (index > 0 && index < cutIndex) {
                                        cutIndex = index
                                    }
                                }
                                
                                projectName = cleanName.substring(0, cutIndex).trim()
                                
                                if (projectName.isNotBlank()) {
                                    currentStep = VoiceProjectStep.BUDGET
                                }
                            }
                            else -> {
                                projectName = when (cmd) {
                                    is VoiceCommand.AddExpense -> cmd.description ?: ""
                                    is VoiceCommand.AddIncome -> cmd.description ?: ""
                                    else -> ""
                                }
                                if (projectName.isNotBlank()) {
                                    currentStep = VoiceProjectStep.BUDGET
                                }
                            }
                        }
                    }
                    VoiceProjectStep.BUDGET -> {
                        // Extract budget amount with better recognition
                        val amount = when (cmd) {
                            is VoiceCommand.AddExpense -> cmd.amount
                            is VoiceCommand.AddIncome -> cmd.amount
                            is VoiceCommand.Unknown -> {
                                // Enhanced parsing for large Indian numbers
                                parseEnhancedIndianNumber(cmd.rawInput)
                            }
                            else -> null
                        }
                        
                        if (amount != null && amount > 0) {
                            estimatedBudget = amount
                            currentStep = VoiceProjectStep.NOTES
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar("बजट समझ नहीं आया / Could not understand budget. Try: '50 lakh' or '10 crore'")
                            }
                        }
                    }
                    VoiceProjectStep.NOTES -> {
                        when (cmd) {
                            is VoiceCommand.Unknown -> {
                                val input = cmd.rawInput.lowercase()
                                if (input.contains("skip") || input.contains("no") || input.contains("nahi") || input.contains("छोड़")) {
                                    notes = ""
                                } else {
                                    notes = cmd.rawInput
                                }
                                
                                // Auto-add timestamp to notes
                                val timestamp = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date())
                                val finalNotes = if (notes.isBlank()) {
                                    "Created: $timestamp"
                                } else {
                                    "$notes\n\nCreated: $timestamp"
                                }
                                
                                currentStep = VoiceProjectStep.CONFIRM
                                // Create project
                                viewModel.createProject(
                                    projectName = projectName,
                                    location = "",
                                    clientName = "",
                                    clientContact = "",
                                    projectType = com.relo.appie.domain.model.ProjectType.RESIDENTIAL,
                                    estimatedBudget = estimatedBudget ?: 0.0,
                                    contractAmount = estimatedBudget ?: 0.0,
                                    description = finalNotes,
                                    photoUris = emptyList()
                                )
                            }
                            else -> {
                                notes = when (cmd) {
                                    is VoiceCommand.AddExpense -> cmd.description ?: ""
                                    is VoiceCommand.AddIncome -> cmd.description ?: ""
                                    else -> ""
                                }
                                
                                val timestamp = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date())
                                val finalNotes = "$notes\n\nCreated: $timestamp"
                                
                                currentStep = VoiceProjectStep.CONFIRM
                                viewModel.createProject(
                                    projectName = projectName,
                                    location = "",
                                    clientName = "",
                                    clientContact = "",
                                    projectType = com.relo.appie.domain.model.ProjectType.RESIDENTIAL,
                                    estimatedBudget = estimatedBudget ?: 0.0,
                                    contractAmount = estimatedBudget ?: 0.0,
                                    description = finalNotes,
                                    photoUris = emptyList()
                                )
                            }
                        }
                    }
                    VoiceProjectStep.CONFIRM -> {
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
    
    val saveState by viewModel.saveProjectState.collectAsStateWithLifecycle()
    
    // Handle save success - navigate quickly
    LaunchedEffect(saveState) {
        if (saveState is UiState.Success) {
            speakStep(VoiceProjectStep.CONFIRM)
            // Reduced delay - navigate faster while voice plays in background
            kotlinx.coroutines.delay(800)
            onProjectCreated()
        }
    }
    
    // Auto-speak on step change
    LaunchedEffect(currentStep) {
        if (currentStep == VoiceProjectStep.WELCOME) {
            kotlinx.coroutines.delay(200) // Reduced from 500ms
            speakStep(currentStep)
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Voice Project Creation") },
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Section - Compact
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Voice Animation - Smaller
                VoiceAnimationIndicator(listening = listening, size = 120.dp)
                
                // Step Indicator - Compact
                Text(
                    text = currentStep.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                
                Text(
                    text = currentStep.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            
            // Progress Cards - Compact
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceProjectField(
                        label = "Project Name",
                        value = projectName.ifEmpty { "Not set" },
                        isComplete = projectName.isNotBlank(),
                        icon = Icons.Default.Build
                    )
                    
                    VoiceProjectField(
                        label = "Budget",
                        value = if (estimatedBudget != null) formatIndianCurrency(estimatedBudget!!) else "Not set",
                        isComplete = estimatedBudget != null,
                        icon = Icons.Default.AccountBalance
                    )
                    
                    VoiceProjectField(
                        label = "Notes",
                        value = notes.ifEmpty { "None" },
                        isComplete = true,
                        icon = Icons.Default.Edit
                    )
                }
            }
            
            // Bottom Section - Microphone
            
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Microphone Button - Compact
                if (currentStep != VoiceProjectStep.CONFIRM) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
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
                            modifier = Modifier.size(40.dp),
                            tint = Color.White
                        )
                    }
                    
                    Text(
                        text = if (listening) "बोलें / Speaking..." else "टैप करें / Tap",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                
                // Loading
                if (saveState is UiState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                }
                
                // Skip button - Compact
                if (currentStep == VoiceProjectStep.NOTES) {
                    TextButton(
                        onClick = {
                            notes = ""
                            viewModel.createProject(
                                projectName = projectName,
                                location = "",
                                clientName = "",
                                clientContact = "",
                                projectType = com.relo.appie.domain.model.ProjectType.RESIDENTIAL,
                                estimatedBudget = estimatedBudget ?: 0.0,
                                contractAmount = estimatedBudget ?: 0.0,
                                description = notes,
                                photoUris = emptyList()
                            )
                            currentStep = VoiceProjectStep.CONFIRM
                        },
                        enabled = projectName.isNotBlank() && estimatedBudget != null
                    ) {
                        Text("Skip Notes")
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceProjectField(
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
                tint = if (isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isComplete) FontWeight.Bold else FontWeight.Normal,
                    color = if (isComplete) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        
        if (isComplete) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Complete",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun VoiceAnimationIndicator(listening: Boolean, size: androidx.compose.ui.unit.Dp = 200.dp) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_wave")
    val wave1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave1"
    )
    val wave2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing, delayMillis = 200),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave2"
    )
    
    Box(
        modifier = Modifier
            .size(size)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (listening) {
                val center = Offset(this.size.width / 2, this.size.height / 2)
                val maxRadius = this.size.minDimension / 2
                
                drawCircle(
                    color = Color(0xFF6200EE).copy(alpha = 0.3f * (1 - wave1)),
                    radius = maxRadius * wave1,
                    center = center
                )
                
                drawCircle(
                    color = Color(0xFF6200EE).copy(alpha = 0.3f * (1 - wave2)),
                    radius = maxRadius * wave2,
                    center = center
                )
            }
        }
        
        Icon(
            imageVector = Icons.Default.GraphicEq,
            contentDescription = "Voice Waves",
            modifier = Modifier.size(size / 2.5f),
            tint = if (listening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

enum class VoiceProjectStep(val title: String, val description: String) {
    WELCOME("Welcome!", "Let's create your project using voice"),
    PROJECT_NAME("Project Name", "Say the name of your project"),
    BUDGET("Budget", "Tell me the estimated budget"),
    NOTES("Additional Notes", "Any notes or say 'skip'"),
    CONFIRM("Success!", "Your project has been created")
}

fun formatIndianCurrency(amount: Double): String {
    return when {
        amount >= 10000000 -> "₹%.2f crore".format(amount / 10000000)
        amount >= 100000 -> "₹%.2f lakh".format(amount / 100000)
        amount >= 1000 -> "₹%.2f thousand".format(amount / 1000)
        else -> "₹%.2f".format(amount)
    }
}

/**
 * Enhanced parser for large Indian numbers
 * Handles: 50 lakh, 10 crore, 50 crore, 250 crore, etc.
 */
fun parseEnhancedIndianNumber(input: String): Double? {
    try {
        val text = input.lowercase().trim()
        
        // Direct number parsing
        val numberRegex = Regex("""(\d+(?:\.\d+)?)\s*(crore|करोड़|lakh|लाख|thousand|हजार)?""")
        val matches = numberRegex.findAll(text).toList()
        
        if (matches.isEmpty()) return null
        
        var total = 0.0
        
        for (match in matches) {
            val number = match.groupValues[1].toDoubleOrNull() ?: continue
            val unit = match.groupValues[2]
            
            val multiplier = when {
                unit.contains("crore") || unit.contains("करोड़") -> 10000000.0  // 1 crore
                unit.contains("lakh") || unit.contains("लाख") -> 100000.0       // 1 lakh
                unit.contains("thousand") || unit.contains("हजार") -> 1000.0    // 1 thousand
                else -> 1.0
            }
            
            total += number * multiplier
        }
        
        return if (total > 0) total else null
        
    } catch (e: Exception) {
        android.util.Log.e("VoiceProject", "Error parsing number: ${e.message}")
        return null
    }
}
