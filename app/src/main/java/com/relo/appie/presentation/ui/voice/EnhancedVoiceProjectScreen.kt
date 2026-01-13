package com.relo.appie.presentation.ui.voice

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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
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
import com.relo.appie.domain.model.ProjectType
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.ui.project.ProjectViewModel
import com.relo.appie.util.SimpleProjectVoiceParser
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Enhanced Voice-First Project Creation Screen
 * 
 * Features:
 * - Single-line voice input: "Project name Satwari budget 50 lakh notes order cement"
 * - Step-by-step input: Can say each field separately
 * - NO Text-to-Speech: Silent operation
 * - Written command guide: Shows instructions on screen
 * - Keyword-based extraction: Parses based on keywords like "project name", "budget", "notes"
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnhancedVoiceProjectScreen(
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
        if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) 
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }
    
    // Voice state
    var listening by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) } // Hidden by default
    var recognizedText by remember { mutableStateOf("") }
    var hasStartedListening by remember { mutableStateOf(false) } // Track if mic was pressed
    
    // Project data - accumulated from voice input
    var parsedData by remember { mutableStateOf(SimpleProjectVoiceParser.ParsedProjectData(rawInput = "")) }
    var projectName by remember { mutableStateOf("") }
    var estimatedBudget by remember { mutableStateOf<Double?>(null) }
    var location by remember { mutableStateOf("") }
    var clientName by remember { mutableStateOf("") }
    
    // Update UI fields when parsedData changes - WITH LOGGING
    LaunchedEffect(parsedData.rawInput) {
        android.util.Log.d("VoiceProject", "=== LaunchedEffect TRIGGERED ===")
        android.util.Log.d("VoiceProject", "parsedData.projectName: ${parsedData.projectName}")
        android.util.Log.d("VoiceProject", "parsedData.budget: ${parsedData.budget}")
        android.util.Log.d("VoiceProject", "parsedData.location: ${parsedData.location}")
        android.util.Log.d("VoiceProject", "parsedData.clientName: ${parsedData.clientName}")
        
        if (parsedData.projectName != null) {
            projectName = parsedData.projectName!!
            android.util.Log.d("VoiceProject", "✓ Updated projectName to: $projectName")
        }
        if (parsedData.budget != null) {
            estimatedBudget = parsedData.budget!!
            android.util.Log.d("VoiceProject", "✓ Updated budget to: $estimatedBudget")
        }
        if (parsedData.location != null) {
            location = parsedData.location!!
            android.util.Log.d("VoiceProject", "✓ Updated location to: $location")
        }
        if (parsedData.clientName != null) {
            clientName = parsedData.clientName!!
            android.util.Log.d("VoiceProject", "✓ Updated clientName to: $clientName")
        }
    }
    
    val saveState by viewModel.saveProjectState.collectAsStateWithLifecycle()
    
    // Handle project creation success
    LaunchedEffect(saveState) {
        when (val state = saveState) {
            is UiState.Success<*> -> {
                scope.launch {
                    snackbarHostState.showSnackbar("✅ Project created successfully!")
                }
                kotlinx.coroutines.delay(1000)
                onProjectCreated()
            }
            is UiState.Error -> {
                scope.launch {
                    snackbarHostState.showSnackbar("❌ Error: ${state.message}")
                }
            }
            else -> {}
        }
    }
    
    // Voice Recognition Helper - Bypass MultiLanguageNLPParser and use raw text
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
                                android.speech.SpeechRecognizer.ERROR_NO_MATCH -> "कुछ समझ नहीं आया / No speech recognized"
                                android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "आवाज़ नहीं सुनाई दी / No speech heard"
                                else -> "Speech error: $error"
                            }
                            scope.launch { snackbarHostState.showSnackbar(message) }
                        }
                        
                        override fun onResults(results: android.os.Bundle?) {
                            listening = false
                            val matches = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                            if (!matches.isNullOrEmpty()) {
                                val rawInput = matches[0] // Get raw voice text directly
                                android.util.Log.d("VoiceProject", "Raw voice: $rawInput")
                                
                                recognizedText = rawInput
                                
                                // Parse using SIMPLE parser - Better extraction
                                val newData = SimpleProjectVoiceParser.parseProjectInput(rawInput)
                                
                                android.util.Log.d("VoiceProject", "Parsed: name=${newData.projectName}, budget=${newData.budget}, location=${newData.location}, client=${newData.clientName}")
                                
                                // Merge with existing data (accumulate)
                                parsedData = SimpleProjectVoiceParser.ParsedProjectData(
                                    projectName = newData.projectName ?: parsedData.projectName,
                                    budget = newData.budget ?: parsedData.budget,
                                    location = newData.location ?: parsedData.location,
                                    clientName = newData.clientName ?: parsedData.clientName,
                                    rawInput = rawInput
                                )
                                
                                // Show what was recognized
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
                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "en-IN") // Changed to English to avoid Hindi script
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
                            "Voice Project Creation",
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
            // Decorative wave shape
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
                        
                        Text(
                            "📝 Speak in ONE LINE or STEP BY STEP:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        
                        Text(
                            "Example 1 (One Line):\n\"Project naam Hospital budget 50 lakh location Delhi client Sharma\"",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        
                        Text(
                            "Example 2 (Step by Step):\nFirst: \"Project naam School\"\nThen: \"Budget 25 lakh\"\nThen: \"Location Mumbai\"\nLast: \"Client Patel\"",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        
                        Divider(modifier = Modifier.padding(vertical = 8.dp))
                        
                        Text(
                            "🔑 Keywords:",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "• Project name / naam / का नाम\n• Budget / बजट / lakh / crore\n• Location / jagah / जगह\n• Date / tarikh / तारीख",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        }
                    }
                }
            }
            
            // Voice Animation - Compact
            VoiceAnimationIndicator(listening = listening, size = 100.dp)
            
            // Recognized Text Display
            if (recognizedText.isNotBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Last Heard:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            recognizedText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            
            // Project Fields - Show what's been captured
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
                    
                    VoiceProjectField(
                        label = "Project Name",
                        value = projectName.ifBlank { "Not set" },
                        isComplete = projectName.isNotBlank(),
                        icon = Icons.Default.Build
                    )
                    
                    VoiceProjectField(
                        label = "Budget",
                        value = estimatedBudget?.let { formatIndianCurrency(it) } ?: "Not set",
                        isComplete = estimatedBudget != null,
                        icon = Icons.Default.CurrencyRupee
                    )
                    
                    VoiceProjectField(
                        label = "Location",
                        value = location.ifBlank { "Optional" },
                        isComplete = location.isNotBlank(),
                        icon = Icons.Default.LocationOn
                    )
                    
                    VoiceProjectField(
                        label = "Client Name",
                        value = clientName.ifBlank { "Optional" },
                        isComplete = clientName.isNotBlank(),
                        icon = Icons.Default.Person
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
                    if (listening) "Speaking... / टैप करें" else "टैप करें / Tap to speak",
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
                            parsedData = SimpleProjectVoiceParser.ParsedProjectData(rawInput = "")
                            projectName = ""
                            estimatedBudget = null
                            location = ""
                            clientName = ""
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
                            val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                            val currentDateTime = dateFormat.format(Date())
                            
                            viewModel.createProject(
                                projectName = projectName,
                                location = location,
                                clientName = clientName,
                                clientContact = "",
                                projectType = ProjectType.RESIDENTIAL,
                                estimatedBudget = estimatedBudget ?: 0.0,
                                contractAmount = estimatedBudget ?: 0.0,
                                description = "Created on: $currentDateTime",
                                photoUris = emptyList()
                            )
                        },
                        enabled = projectName.isNotBlank() && estimatedBudget != null && estimatedBudget!! > 0,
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
                        Text("Create Project", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
        }
    }
}
