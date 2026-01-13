package com.relo.appie.presentation.ui.worker.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.relo.appie.data.local.preferences.LanguagePreferences
import com.relo.appie.domain.model.worker.SelfieInstructions
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

// Colors
private val AccentYellow = Color(0xFFFFC107)
private val AccentBlue = Color(0xFF2196F3)
private val DarkOverlay = Color(0x99000000)
private val GreenSuccess = Color(0xFF4CAF50)
private val BgDark = Color(0xFF0F111A)

// Screen state
private enum class SelfieScreenState {
    INSTRUCTIONS,
    CAMERA
}

/**
 * Selfie Capture Screen with Instructions
 * Two-step flow:
 * 1. Instructions screen with TTS in selected language
 * 2. Live Camera preview with silhouette overlay
 */
@Composable
fun SelfieCaptureScreen(
    onPhotoTaken: (Uri) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var screenState by remember { mutableStateOf(SelfieScreenState.INSTRUCTIONS) }
    
    // Get selected language
    val languagePrefs = remember { LanguagePreferences(context) }
    val languageCode = remember { languagePrefs.getLanguageCode() }
    
    // TTS
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    
    // Initialize TTS with language pre-set for instant speech
    DisposableEffect(languageCode) {
        val textToSpeech = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val locale = getLocaleForLanguage(languageCode)
                tts?.language = locale
                tts?.setSpeechRate(1.0f)  // Normal speed
                ttsReady = true
            }
        }
        tts = textToSpeech
        
        onDispose {
            textToSpeech.stop()
            textToSpeech.shutdown()
        }
    }
    
    // Speak instructions function - instant playback
    fun speakInstructions() {
        if (!ttsReady) return
        
        tts?.let { textToSpeech ->
            isSpeaking = true
            
            val instructions = SelfieInstructions.getInstructions(languageCode)
            val fullText = instructions.joinToString(". ") { it.spokenText }
            
            textToSpeech.speak(fullText, TextToSpeech.QUEUE_FLUSH, null, "selfie_instructions")
            
            // Reset speaking state after estimated duration
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                isSpeaking = false
            }, 8000) // 8 seconds for 5 instructions
        }
    }
    
    when (screenState) {
        SelfieScreenState.INSTRUCTIONS -> {
            InstructionsScreen(
                languageCode = languageCode,
                isSpeaking = isSpeaking,
                onListen = { speakInstructions() },
                onStartCamera = { screenState = SelfieScreenState.CAMERA },
                onBack = onBack
            )
        }
        SelfieScreenState.CAMERA -> {
            LiveCameraScreen(
                onPhotoTaken = onPhotoTaken,
                onBack = { screenState = SelfieScreenState.INSTRUCTIONS }
            )
        }
    }
}

/**
 * Instructions Screen - Shows before camera
 * Responsive layout for all languages and screen sizes
 */
@Composable
private fun InstructionsScreen(
    languageCode: String,
    isSpeaking: Boolean,
    onListen: () -> Unit,
    onStartCamera: () -> Unit,
    onBack: () -> Unit
) {
    val instructions = remember(languageCode) { SelfieInstructions.getInstructions(languageCode) }
    val title = remember(languageCode) { SelfieInstructions.getTitle(languageCode) }
    val startButtonText = remember(languageCode) { SelfieInstructions.getStartButtonText(languageCode) }
    val listenButtonText = remember(languageCode) { SelfieInstructions.getListenButtonText(languageCode) }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1A237E),
                        BgDark
                    )
                )
            )
            .statusBarsPadding()
    ) {
        // Large camera icon in background (transparent)
        Icon(
            imageVector = Icons.Default.CameraAlt,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.05f),
            modifier = Modifier
                .size(300.dp)
                .align(Alignment.Center)
        )
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Back Button
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = title,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                lineHeight = 30.sp
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // Instructions List
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.1f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    instructions.forEachIndexed { index, instruction ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Checkmark icon
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(GreenSuccess.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = GreenSuccess,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            
                            Spacer(modifier = Modifier.width(12.dp))
                            
                            Text(
                                text = instruction.text,
                                fontSize = 14.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 20.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        
                        if (index < instructions.size - 1) {
                            Divider(
                                color = Color.White.copy(alpha = 0.1f),
                                modifier = Modifier.padding(start = 36.dp)
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            // Listen Button
            OutlinedButton(
                onClick = onListen,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(
                    width = 2.dp,
                    color = AccentBlue
                )
            ) {
                Icon(
                    imageVector = Icons.Default.VolumeUp,
                    contentDescription = null,
                    tint = AccentBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isSpeaking) "🔊 ..." else listenButtonText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = AccentBlue
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Start Camera Button
            Button(
                onClick = onStartCamera,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentYellow)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = startButtonText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * Live Camera Screen with CameraX Preview and Silhouette Overlay
 */
@Composable
private fun LiveCameraScreen(
    onPhotoTaken: (Uri) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    
    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }
    
    // Request permission on first compose
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        if (hasCameraPermission) {
            // CameraX Preview
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()
                        
                        // Preview use case
                        val preview = Preview.Builder()
                            .build()
                            .also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                        
                        // ImageCapture use case
                        imageCapture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build()
                        
                        // Use front camera for selfie
                        val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                        
                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                cameraSelector,
                                preview,
                                imageCapture
                            )
                        } catch (e: Exception) {
                            Log.e("CameraX", "Use case binding failed", e)
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )
            
            // Silhouette Overlay - camera visible INSIDE person shape, faded OUTSIDE
            Canvas(
                modifier = Modifier.fillMaxSize()
            ) {
                val w = size.width
                val h = size.height
                
                // Create person silhouette - BIGGER face area to fit person properly
                val silhouettePath = Path().apply {
                    // HEAD - Much bigger, positioned lower (around 1/3 from top)
                    val headCenterX = w * 0.5f
                    val headCenterY = h * 0.32f  // Lower - at 32% from top
                    val headWidth = w * 0.55f    // MUCH wider - 55% of screen
                    val headHeight = h * 0.24f   // Taller - 24% of screen height
                    
                    // Draw head oval (no ears - just clean oval)
                    addOval(
                        androidx.compose.ui.geometry.Rect(
                            left = headCenterX - headWidth / 2,
                            top = headCenterY - headHeight / 2,
                            right = headCenterX + headWidth / 2,
                            bottom = headCenterY + headHeight / 2
                        )
                    )
                    
                    // NECK + SHOULDERS + BODY - Natural proportions
                    val neckTopY = headCenterY + headHeight / 2 - h * 0.02f
                    val neckWidth = w * 0.30f   // Wide neck - 30% of screen
                    val shoulderY = h * 0.52f   // Shoulders at 52% from top
                    val shoulderWidth = w * 0.95f  // Wide shoulders - almost full width
                    val bodyBottomY = h  // Extends to bottom
                    
                    // Start from left side of neck
                    moveTo(headCenterX - neckWidth / 2, neckTopY)
                    
                    // Left neck down
                    lineTo(headCenterX - neckWidth / 2, shoulderY - h * 0.03f)
                    
                    // Left shoulder curve (natural curve outward)
                    quadraticBezierTo(
                        headCenterX - neckWidth * 0.6f, shoulderY + h * 0.03f,
                        headCenterX - shoulderWidth / 2, shoulderY + h * 0.08f
                    )
                    
                    // Left side down to bottom
                    lineTo(headCenterX - shoulderWidth / 2, bodyBottomY)
                    
                    // Bottom edge
                    lineTo(headCenterX + shoulderWidth / 2, bodyBottomY)
                    
                    // Right side up to shoulder
                    lineTo(headCenterX + shoulderWidth / 2, shoulderY + h * 0.08f)
                    
                    // Right shoulder curve (natural curve inward to neck)
                    quadraticBezierTo(
                        headCenterX + neckWidth * 0.6f, shoulderY + h * 0.03f,
                        headCenterX + neckWidth / 2, shoulderY - h * 0.03f
                    )
                    
                    // Right neck up
                    lineTo(headCenterX + neckWidth / 2, neckTopY)
                    
                    close()
                }
                
                // Draw faded overlay OUTSIDE the silhouette, camera visible INSIDE
                clipPath(silhouettePath, clipOp = androidx.compose.ui.graphics.ClipOp.Difference) {
                    drawRect(color = Color(0x99888888))  // Semi-transparent gray fade outside
                }
            }
        } else {
            // No camera permission
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Camera permission required",
                        color = Color.White,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("Grant Permission")
                    }
                }
            }
        }
        
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            Text(
                text = "Selfie",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        
        // Capture button at bottom
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 60.dp)
        ) {
            // Outer ring
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .border(4.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                // Inner capture button
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(if (isCapturing) Color.Gray else Color.White)
                        .clickable(enabled = !isCapturing && hasCameraPermission) {
                            isCapturing = true
                            // Capture photo
                            val photoFile = File(
                                context.cacheDir,
                                "selfie_${System.currentTimeMillis()}.jpg"
                            )
                            val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                            
                            imageCapture?.takePicture(
                                outputOptions,
                                Executors.newSingleThreadExecutor(),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                        val savedUri = Uri.fromFile(photoFile)
                                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                                            onPhotoTaken(savedUri)
                                        }
                                    }
                                    
                                    override fun onError(exception: ImageCaptureException) {
                                        Log.e("CameraX", "Photo capture failed", exception)
                                        isCapturing = false
                                    }
                                }
                            )
                        }
                )
            }
        }
        
        // Instruction text
        Text(
            text = "Position your face in the outline",
            fontSize = 14.sp,
            color = Color.White.copy(alpha = 0.7f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 160.dp)
        )
    }
}

/**
 * Get locale for language code
 */
private fun getLocaleForLanguage(languageCode: String): Locale {
    return when (languageCode) {
        "hi" -> Locale("hi", "IN")
        "mr" -> Locale("mr", "IN")
        "ta" -> Locale("ta", "IN")
        "te" -> Locale("te", "IN")
        "kn" -> Locale("kn", "IN")
        "ml" -> Locale("ml", "IN")
        "bn" -> Locale("bn", "IN")
        "gu" -> Locale("gu", "IN")
        "pa" -> Locale("pa", "IN")
        "or" -> Locale("or", "IN")
        "as" -> Locale("as", "IN")
        else -> Locale.US
    }
}
