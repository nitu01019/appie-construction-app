package com.relo.appie.presentation.ui.companion

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

private const val TAG = "AutoCaptureCamera"
private const val AUTO_CAPTURE_DELAY_SECONDS = 15

/**
 * Smart Auto-Capture Camera Screen for Check-In/Check-Out
 * 
 * Features:
 * - 15-second countdown timer with UI
 * - Face detection with ML Kit - auto-captures immediately on face detection
 * - Timer fallback - auto-captures when timer reaches 0
 * - Manual capture button - user can tap anytime
 * - "Photo captured successfully" overlay after capture
 */
@Composable
fun AutoCaptureCameraScreen(
    actionType: String, // "CHECKIN" or "CHECKOUT"
    onPhotoCaptured: (Uri) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    // val lifecycleOwner = LocalLifecycleOwner.current // Unused
    
    var countdownSeconds by remember { mutableIntStateOf(AUTO_CAPTURE_DELAY_SECONDS) }
    var isCaptured by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var capturedUri by remember { mutableStateOf<Uri?>(null) }
    var faceDetected by remember { mutableStateOf(false) }
    var captureReason by remember { mutableStateOf("") } // "FACE", "TIMER", "MANUAL"
    
    val imageCapture = remember { 
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build() 
    }
    
    // Capture function
    val doCapture: (String) -> Unit = { reason ->
        if (!isCapturing && !isCaptured) {
            isCapturing = true
            captureReason = reason
            capturePhoto(
                context = context,
                imageCapture = imageCapture,
                executor = ContextCompat.getMainExecutor(context),
                onPhotoCaptured = { uri ->
                    capturedUri = uri
                    isCaptured = true
                    isCapturing = false
                    onPhotoCaptured(uri)
                },
                onError = { error ->
                    Log.e(TAG, "Capture failed ($reason): $error")
                    isCapturing = false
                }
            )
        }
    }
    
    // Countdown timer - auto-capture when reaches 0
    LaunchedEffect(isCaptured) {
        if (!isCaptured) {
            while (countdownSeconds > 0 && !isCaptured && !isCapturing) {
                delay(1000)
                if (!isCaptured && !isCapturing) {
                    countdownSeconds--
                }
            }
            // Timer reached 0 - auto-capture (fallback)
            if (countdownSeconds == 0 && !isCaptured && !isCapturing) {
                Log.d(TAG, "⏱️ Timer expired")
                // doCapture("TIMER") - AUTO-CAPTURE REMOVED
            }
        }
    }
    
    Box(modifier = Modifier.fillMaxSize()) {
        if (!isCaptured) {
            // Camera Preview with Face Detection
            SmartCameraPreview(
                imageCapture = imageCapture,
                modifier = Modifier.fillMaxSize(),
                onFaceDetected = { detected ->
                    if (detected && !faceDetected && !isCaptured && !isCapturing) {
                        faceDetected = true
                        Log.d(TAG, "😊 Face detected - showing indicator")
                        // doCapture("FACE") - AUTO-CAPTURE REMOVED
                    }
                }
            )
            
            // Overlay UI
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Cancel button
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cancel",
                            tint = Color.White
                        )
                    }
                    
                    // Action badge
                    Surface(
                        color = if (actionType == "CHECKIN") Color(0xFF22C55E) else Color(0xFFEF4444),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = if (actionType == "CHECKIN") "CHECK-IN" else "CHECK-OUT",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    
                    Spacer(modifier = Modifier.size(48.dp))
                }
                
                Spacer(modifier = Modifier.weight(1f))
                
                // Countdown Timer Display
                Surface(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Countdown number
                        Text(
                            text = "$countdownSeconds",
                            color = if (countdownSeconds <= 5) Color(0xFFEF4444) else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 48.sp
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Face detection indicator
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Default.Face,
                                contentDescription = null,
                                tint = if (faceDetected) Color(0xFF22C55E) else Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (faceDetected) "Face detected!" else "Looking for face...",
                                color = if (faceDetected) Color(0xFF22C55E) else Color.White.copy(alpha = 0.8f),
                                fontSize = 14.sp
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Face detection active\nTap button to capture",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Manual capture button
                Button(
                    onClick = { doCapture("MANUAL") },
                    enabled = !isCapturing,
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White
                    )
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = Color.DarkGray
                        )
                    } else {
                        Icon(
                            Icons.Default.Camera,
                            contentDescription = "Capture",
                            tint = Color.DarkGray,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
            }
        } else {
            // Photo Captured Success Overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF22C55E),
                        modifier = Modifier.size(80.dp)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "Photo captured successfully",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = when (captureReason) {
                            "FACE" -> "Captured via face detection"
                            "TIMER" -> "Captured via timer"
                            else -> "Captured manually"
                        },
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

/**
 * Smart Camera Preview with ML Kit Face Detection
 */
@Composable
fun SmartCameraPreview(
    imageCapture: ImageCapture,
    modifier: Modifier = Modifier,
    onFaceDetected: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    
    // Face detector
    val faceDetector = remember {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setMinFaceSize(0.15f)
            .build()
        FaceDetection.getClient(options)
    }
    
    // Store camera provider reference for cleanup
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    
    LaunchedEffect(Unit) {
        val cameraProvider = context.getCameraProvider()
        cameraProviderRef = cameraProvider
        
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }
        
        // Use FRONT camera for selfie
        val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
        
        // Image analysis for face detection
        val imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        
        val analysisExecutor = Executors.newSingleThreadExecutor()
        
        imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
            processImageForFaceDetection(imageProxy, faceDetector, onFaceDetected)
        }
        
        try {
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                imageCapture,
                imageAnalysis
            )
            Log.d(TAG, "✅ Camera bound with face detection (FRONT)")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Camera bind failed: ${e.message}")
        }
    }
    
    // Cleanup camera on dispose
    DisposableEffect(lifecycleOwner) {
        onDispose {
            try {
                cameraProviderRef?.unbindAll()
                faceDetector.close()
                Log.d(TAG, "✅ Camera and face detector released")
            } catch (e: Exception) {
                Log.e(TAG, "Cleanup error: ${e.message}")
            }
        }
    }
    
    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

/**
 * Process image for face detection using ML Kit
 */
@SuppressLint("UnsafeOptInUsageError")
private fun processImageForFaceDetection(
    imageProxy: ImageProxy,
    faceDetector: com.google.mlkit.vision.face.FaceDetector,
    onFaceDetected: (Boolean) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage != null) {
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        
        faceDetector.process(image)
            .addOnSuccessListener { faces ->
                if (faces.isNotEmpty()) {
                    Log.d(TAG, "😊 ${faces.size} face(s) detected")
                    onFaceDetected(true)
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Face detection failed: ${e.message}")
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    } else {
        imageProxy.close()
    }
}

private suspend fun Context.getCameraProvider(): ProcessCameraProvider {
    return suspendCoroutine { continuation ->
        ProcessCameraProvider.getInstance(this).also { future ->
            future.addListener({
                continuation.resume(future.get())
            }, ContextCompat.getMainExecutor(this))
        }
    }
}

private fun capturePhoto(
    context: Context,
    imageCapture: ImageCapture,
    executor: Executor,
    onPhotoCaptured: (Uri) -> Unit,
    onError: (String) -> Unit
) {
    // Save to app cache directory for guaranteed access (no permission issues)
    val photoFile = java.io.File(
        context.cacheDir,
        "attendance_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
    )
    
    val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
    
    imageCapture.takePicture(
        outputOptions,
        executor,
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                val savedUri = Uri.fromFile(photoFile)
                Log.d(TAG, "✅ Photo saved to cache: $savedUri")
                Log.d(TAG, "📁 File exists: ${photoFile.exists()}, size: ${photoFile.length()} bytes")
                onPhotoCaptured(savedUri)
            }
            
            override fun onError(exception: ImageCaptureException) {
                Log.e(TAG, "❌ Photo capture error: ${exception.message}")
                onError(exception.message ?: "Unknown error")
            }
        }
    )
}

