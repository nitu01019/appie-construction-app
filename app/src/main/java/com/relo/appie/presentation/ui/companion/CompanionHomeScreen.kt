@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
package com.relo.appie.presentation.ui.companion

import android.Manifest
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.relo.appie.domain.model.AttendanceState
import com.relo.appie.domain.model.DailyWorkerCount
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.ui.attendance.DailyWorkerCountDialog
import com.relo.appie.presentation.ui.attendance.ProjectSelectionBottomSheet
import com.relo.appie.presentation.ui.attendance.ProjectSelectionAction
import com.relo.appie.presentation.ui.attendance.SelectableProject
import com.relo.appie.presentation.ui.companion.WorkerCountSubmitState
import com.relo.appie.presentation.components.UnreadBadge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import com.relo.appie.util.rememberHapticFeedback

// ═══════════════════════════════════════════════════════════════════════════════════════════
// 🚀 COMPANION HOME SCREEN - OPTIMIZED for Butter-Smooth Performance + Haptic Feedback
// ═══════════════════════════════════════════════════════════════════════════════════════════
// Performance Optimizations:
// 1. Lifecycle-aware state collection (pauses when not visible)
// 2. Remember callbacks to prevent recomposition
// 3. Haptic feedback on all actions for premium feel
// 4. derivedStateOf for computed values
// ═══════════════════════════════════════════════════════════════════════════════════════════

// 🎨 PROFESSIONAL PALETTE - Clean & Modern
private val BackgroundWhite = Color(0xFFF8F9FA) // Slightly cooler white
private val CardWhite = Color(0xFFFFFFFF)
private val SurfaceLight = Color(0xFFF1F3F4)
private val TextBlack = Color(0xFF202124) // Soft black
private val TextDark = Color(0xFF3C4043)
private val TextGray = Color(0xFF5F6368)
private val TextMuted = Color(0xFF70757A)
private val BorderLight = Color(0xFFDADCE0)

// Professional Accents (Material 3 inspired)
private val AccentGreen = Color(0xFF1E8E3E) // Google Green 700
private val AccentRed = Color(0xFFD93025)   // Google Red 600
private val AccentBrown = Color(0xFF8D6E63) // Material Brown 400

// Subtle Professional Gradients (Linear but soft)
private val GreenGradient = Brush.linearGradient(listOf(Color(0xFF1E8E3E), Color(0xFF188038)))
private val RedGradient = Brush.linearGradient(listOf(Color(0xFFD93025), Color(0xFFC5221F)))
private val NeutralGradient = Brush.linearGradient(listOf(Color(0xFF5F6368), Color(0xFF3C4043)))
private val WarmGradient = Brush.linearGradient(listOf(Color(0xFFEA8600), Color(0xFFF57C00))) // Orange for 'Not Started'


/**
 * 🚀 COMPANION DASHBOARD
 * Professional Mobile Interface with Drawer Navigation
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Suppress("UNUSED_PARAMETER", "UNUSED_VARIABLE")
@android.annotation.SuppressLint("MissingPermission")
@Composable
fun CompanionHomeScreen(
    onLogout: () -> Unit,
    onNavigateToFindWork: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToChat: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {}, // Separate notification center navigation
    onNavigateToSettings: () -> Unit = {},
    onNavigateToPrivacyPolicy: () -> Unit = {},
    viewModel: CompanionViewModel = hiltViewModel()
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val uiState by viewModel.attendanceUiState.collectAsStateWithLifecycle()
    val localSession by viewModel.localAttendanceSession.collectAsStateWithLifecycle()
    val totalChatUnreadCount by viewModel.totalChatUnreadCount.collectAsStateWithLifecycle()
    
    // ═══════════════════════════════════════════════════════════════════════
    // CHECKOUT FLOW STATE - Project Selection & Daily Worker Count
    // ═══════════════════════════════════════════════════════════════════════
    val showProjectSelection by viewModel.showProjectSelection.collectAsStateWithLifecycle()
    val showWorkerCountDialog by viewModel.showWorkerCountDialog.collectAsStateWithLifecycle()
    val workerCountSubmitState by viewModel.workerCountSubmitState.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val selectedProjectName by viewModel.selectedProjectName.collectAsStateWithLifecycle()
    val assignedProjects by viewModel.preRenderedProjects.collectAsStateWithLifecycle()
    val skipDialogsAndCheckout by viewModel.skipDialogsAndCheckout.collectAsStateWithLifecycle()
    val checkoutFlowMessage by viewModel.checkoutFlowMessage.collectAsStateWithLifecycle()
    
    // Track if we need to capture photo after worker count submission
    var pendingCheckoutAfterWorkerCount by remember { mutableStateOf(false) }
    
    val context = LocalContext.current
    
    // ═══════════════════════════════════════════════════════════════════════
    // 🔔 CHECKOUT FLOW TOAST NOTIFICATIONS
    // Show toast messages for different checkout scenarios
    // ═══════════════════════════════════════════════════════════════════════
    LaunchedEffect(checkoutFlowMessage) {
        checkoutFlowMessage?.let { message ->
            android.widget.Toast.makeText(
                context,
                message,
                android.widget.Toast.LENGTH_SHORT
            ).show()
            viewModel.clearCheckoutFlowMessage()
        }
    }
    val scope = rememberCoroutineScope()
    
    // 📳 HAPTIC: Initialize haptic feedback for premium feel
    val haptic = rememberHapticFeedback()
    
    // ═══════════════════════════════════════════════════════════════════════
    // PLAY STORE COMPLIANCE: Location Consent Dialog
    // ═══════════════════════════════════════════════════════════════════════
    var showConsentDialog by remember { 
        mutableStateOf(!com.relo.appie.presentation.ui.compliance.hasLocationConsent(context)) 
    }
    
    // Show consent dialog if not already consented
    if (showConsentDialog) {
        com.relo.appie.presentation.ui.compliance.LocationConsentDialog(
            onAccept = {
                showConsentDialog = false
                // Start location tracking after consent
                try {
                    com.relo.appie.worker.LocationUpdateWorker.schedule(context)
                } catch (e: Exception) {
                    android.util.Log.e("CompanionHome", "Failed to start location worker: ${e.message}")
                }
            },
            onDecline = {
                // User declined - show toast and logout
                android.widget.Toast.makeText(
                    context,
                    "Location consent is required to use this app as a companion",
                    android.widget.Toast.LENGTH_LONG
                ).show()
                onLogout()
            },
            onPrivacyPolicyClick = onNavigateToPrivacyPolicy
        )
    }
    
    // Drawer state
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    
    // Extract profile data
    val profileData = when (val state = profileState) {
        is UiState.Success -> state.data
        else -> null
    }
    val workerName = profileData?.name ?: "Worker"
    val workerPhone = profileData?.phone ?: ""
    val workerPhoto = profileData?.profilePhoto ?: ""
    
    // 🎯 PURE FUNCTION: Derive state directly from sealed AttendanceUiState
    // Only isProcessing is local state (for loading indicator during network calls)
    var isProcessing by remember { mutableStateOf(false) }
    
    // Reset processing when sealed state changes - but with debounce to prevent flicker
    LaunchedEffect(uiState) {
        // Small delay to prevent rapid state changes from causing flicker
        delay(100)
        isProcessing = false
    }
    
    // 🛡️ ANTI-FLICKER: Use derivedStateOf for stable UI rendering
    val stableUiState by remember {
        derivedStateOf { uiState }
    }
    
    // Get checkInTime from sealed state (for timer and display)
    val currentUiState = uiState // Local val for smart cast
    val checkInTime = when (currentUiState) {
        is AttendanceUiState.CheckedIn -> currentUiState.checkInTime
        else -> localSession.checkInTime // fallback for checkout/loading display
    }
    
    // Timer state
    var elapsedSeconds by remember { mutableStateOf(0L) }
    
    // Timer ticker - starts/stops based on sealed state
    LaunchedEffect(uiState, checkInTime) {
        if (uiState is AttendanceUiState.CheckedIn && checkInTime > 0) {
            while (true) {
                elapsedSeconds = (System.currentTimeMillis() - checkInTime) / 1000
                delay(1000)
            }
        }
    }
    
    // Camera/Location state
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var showCamera by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var showEnableGpsDialog by remember { mutableStateOf(false) }
    var capturedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var capturedLatitude by remember { mutableStateOf(0.0) }
    var capturedLongitude by remember { mutableStateOf(0.0) }
    var capturedAddress by remember { mutableStateOf("") }
    
    // ═══════════════════════════════════════════════════════════════════════
    // 📍 PRE-FETCH GPS LOCATION - Start fetching as soon as screen loads
    // This ensures location is ready BEFORE user takes photo (Google Maps style)
    // ═══════════════════════════════════════════════════════════════════════
    var currentLatitude by remember { mutableStateOf(0.0) }
    var currentLongitude by remember { mutableStateOf(0.0) }
    var currentAddress by remember { mutableStateOf("") }
    var locationAccuracy by remember { mutableStateOf(Float.MAX_VALUE) }
    var isLocationReady by remember { mutableStateOf(false) }
    var locationStatusText by remember { mutableStateOf("Getting location...") }
    
    // FusedLocationProvider for real GPS
    val fusedLocationClient = remember {
        com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(context)
    }
    
    // LocationManager to check GPS status
    val locationManager = remember {
        context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
    }
    
    // Settings client to request GPS enable
    val settingsClient = remember {
        com.google.android.gms.location.LocationServices.getSettingsClient(context)
    }
    
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)
    val locationPermission = rememberPermissionState(Manifest.permission.ACCESS_FINE_LOCATION)
    
    // 📍 START CONTINUOUS LOCATION UPDATES WHEN SCREEN LOADS
    LaunchedEffect(locationPermission.status.isGranted) {
        if (locationPermission.status.isGranted) {
            android.util.Log.d("CompanionHome", "📍 Starting continuous location updates...")
            
            // Create location request for continuous updates (Google Maps style)
            val locationRequest = com.google.android.gms.location.LocationRequest.Builder(
                com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                3000L // Update every 3 seconds
            ).setMinUpdateIntervalMillis(1000L) // Fastest update: 1 second
             .setWaitForAccurateLocation(false) // Don't wait, give us what you have
             .build()
            
            val locationCallback = object : com.google.android.gms.location.LocationCallback() {
                override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                    result.lastLocation?.let { location ->
                        val accuracy = location.accuracy
                        android.util.Log.d("CompanionHome", "📍 Location update: ${location.latitude}, ${location.longitude} (accuracy: ${accuracy}m)")
                        
                        // Update if this is better accuracy or first location
                        if (accuracy < locationAccuracy || !isLocationReady) {
                            currentLatitude = location.latitude
                            currentLongitude = location.longitude
                            locationAccuracy = accuracy
                            isLocationReady = true
                            
                            // Update status text
                            locationStatusText = when {
                                accuracy <= 10f -> "GPS: Excellent"
                                accuracy <= 30f -> "GPS: Good"
                                accuracy <= 100f -> "GPS: Fair"
                                else -> "GPS: Acquiring..."
                            }
                            
                            // Get address in background (don't block)
                            scope.launch {
                                try {
                                    val address = getAddressFromLocation(context, currentLatitude, currentLongitude)
                                    if (address.isNotEmpty()) {
                                        currentAddress = address
                                    }
                                } catch (e: Exception) {
                                    android.util.Log.w("CompanionHome", "Geocoding error: ${e.message}")
                                }
                            }
                        }
                    }
                }
            }
            
            // Start location updates
            try {
                fusedLocationClient.requestLocationUpdates(
                    locationRequest,
                    locationCallback,
                    android.os.Looper.getMainLooper()
                )
                android.util.Log.d("CompanionHome", "✅ Location updates started")
            } catch (e: SecurityException) {
                android.util.Log.e("CompanionHome", "❌ Location permission error: ${e.message}")
            }
        }
    }
    
    // GPS Enable request launcher
    val gpsEnableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result: androidx.activity.result.ActivityResult ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            // GPS was turned on, proceed with camera
            android.util.Log.d("CompanionHome", "✅ GPS enabled by user, opening camera...")
            showCamera = true
        } else {
            // User declined to turn on GPS
            android.util.Log.w("CompanionHome", "❌ User declined to enable GPS")
            android.widget.Toast.makeText(
                context,
                "GPS is required for accurate location. Please enable GPS.",
                android.widget.Toast.LENGTH_LONG
            ).show()
            isProcessing = false
            pendingAction = null
        }
    }
    
    /**
     * Check if GPS is enabled and prompt to turn it on if not
     */
    val checkAndEnableGps: (() -> Unit) -> Unit = { onGpsReady ->
        val isGpsEnabled = locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)
        
        if (isGpsEnabled) {
            android.util.Log.d("CompanionHome", "✅ GPS is already enabled")
            onGpsReady()
        } else {
            android.util.Log.d("CompanionHome", "⚠️ GPS is OFF, requesting to turn on...")
            
            // Create location request for HIGH ACCURACY
            val locationRequest = com.google.android.gms.location.LocationRequest.Builder(
                com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                10000L
            ).build()
            
            val builder = com.google.android.gms.location.LocationSettingsRequest.Builder()
                .addLocationRequest(locationRequest)
                .setAlwaysShow(true) // This shows the dialog even if GPS is already on but not high accuracy
            
            settingsClient.checkLocationSettings(builder.build())
                .addOnSuccessListener {
                    // GPS is on (or just got turned on)
                    android.util.Log.d("CompanionHome", "✅ Location settings OK")
                    onGpsReady()
                }
                .addOnFailureListener { exception ->
                    if (exception is com.google.android.gms.common.api.ResolvableApiException) {
                        try {
                            // Show dialog to turn on GPS
                            android.util.Log.d("CompanionHome", "📍 Showing GPS enable dialog...")
                            val intentSenderRequest = androidx.activity.result.IntentSenderRequest.Builder(
                                exception.resolution.intentSender
                            ).build()
                            gpsEnableLauncher.launch(intentSenderRequest)
                        } catch (sendEx: android.content.IntentSender.SendIntentException) {
                            android.util.Log.e("CompanionHome", "❌ Error showing GPS dialog: ${sendEx.message}")
                            showEnableGpsDialog = true
                        }
                    } else {
                        android.util.Log.e("CompanionHome", "❌ GPS settings error: ${exception.message}")
                        showEnableGpsDialog = true
                    }
                }
        }
    }
    
    // Handle photo captured from AutoCaptureCameraScreen
    // 📍 INSTANT: Uses pre-fetched location - no waiting!
    fun onPhotoCaptured(uri: Uri) {
        android.util.Log.d("CompanionHome", "📷 Photo captured: $uri")
        capturedPhotoUri = uri
        showCamera = false
        
        // Use pre-fetched location (already being tracked in background)
        if (isLocationReady && currentLatitude != 0.0 && currentLongitude != 0.0) {
            // Location already available - INSTANT!
            capturedLatitude = currentLatitude
            capturedLongitude = currentLongitude
            capturedAddress = if (currentAddress.isNotEmpty()) {
                currentAddress
            } else {
                "${String.format("%.6f", capturedLatitude)}, ${String.format("%.6f", capturedLongitude)}"
            }
            
            android.util.Log.d("CompanionHome", "✅ Using pre-fetched location: $capturedLatitude, $capturedLongitude (accuracy: ${locationAccuracy}m)")
            android.util.Log.d("CompanionHome", "📍 Address: $capturedAddress")
            
            // Show confirmation dialog INSTANTLY
            showConfirmDialog = true
            android.util.Log.d("CompanionHome", "🔔 Showing confirmation dialog (instant)")
        } else {
            // Location not ready yet - quick fetch with short timeout
            android.util.Log.w("CompanionHome", "⚠️ Pre-fetched location not ready, doing quick fetch...")
            
            scope.launch {
                try {
                    val cancellationTokenSource = com.google.android.gms.tasks.CancellationTokenSource()
                    
                    // Quick fetch with 5 second timeout
                    val gpsLocation = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                        kotlinx.coroutines.suspendCancellableCoroutine<android.location.Location?> { continuation ->
                            fusedLocationClient.getCurrentLocation(
                                com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                                cancellationTokenSource.token
                            ).addOnSuccessListener { loc -> 
                                continuation.resume(loc, null) 
                            }.addOnFailureListener { e ->
                                android.util.Log.w("CompanionHome", "⚠️ Quick GPS fetch failed: ${e.message}")
                                continuation.resume(null, null) 
                            }
                        }
                    }
                    
                    if (gpsLocation != null) {
                        capturedLatitude = gpsLocation.latitude
                        capturedLongitude = gpsLocation.longitude
                        
                        // Quick geocoding
                        try {
                            val address = getAddressFromLocation(context, capturedLatitude, capturedLongitude)
                            capturedAddress = if (address.isNotEmpty()) address else "${String.format("%.6f", capturedLatitude)}, ${String.format("%.6f", capturedLongitude)}"
                        } catch (e: Exception) {
                            capturedAddress = "${String.format("%.6f", capturedLatitude)}, ${String.format("%.6f", capturedLongitude)}"
                        }
                        
                        android.util.Log.d("CompanionHome", "✅ Quick fetch location: $capturedLatitude, $capturedLongitude")
                        showConfirmDialog = true
                    } else {
                        // Failed - show error
                        android.widget.Toast.makeText(
                            context,
                            "Could not get GPS location. Please ensure GPS is ON and try again.",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                        
                        isProcessing = false
                        pendingAction = null
                        capturedPhotoUri = null
                    }
                } catch (e: Exception) {
                    android.util.Log.e("CompanionHome", "❌ Quick fetch error: ${e.message}")
                    android.widget.Toast.makeText(context, "Location error. Please try again.", android.widget.Toast.LENGTH_SHORT).show()
                    isProcessing = false
                    pendingAction = null
                    capturedPhotoUri = null
                }
            }
        }
    }
    
    fun startGatedAction(action: String) {
        android.util.Log.d("CompanionHome", "⚡ startGatedAction($action) called")
        pendingAction = action
        isProcessing = true
        
        val cameraGranted = cameraPermission.status.isGranted
        val locationGranted = locationPermission.status.isGranted
        android.util.Log.d("CompanionHome", "📍 Permissions: camera=$cameraGranted, location=$locationGranted")
        
        // Step 1: Check camera permission
        if (!cameraGranted) {
            android.util.Log.d("CompanionHome", "🔐 Requesting camera permission...")
            cameraPermission.launchPermissionRequest()
            return
        }
        
        // Step 2: Check location permission
        if (!locationGranted) {
            android.util.Log.d("CompanionHome", "📍 Requesting location permission...")
            locationPermission.launchPermissionRequest()
            return
        }
        
        // Step 3: Check if GPS is enabled and prompt to turn it on
        android.util.Log.d("CompanionHome", "📍 Checking GPS status...")
        checkAndEnableGps {
            // GPS is ready, open camera
            android.util.Log.d("CompanionHome", "📸 GPS ready, opening AutoCaptureCameraScreen...")
            showCamera = true
        }
    }
    
    // Handle permission results - retry action after permissions granted
    LaunchedEffect(cameraPermission.status.isGranted, locationPermission.status.isGranted) {
        if (pendingAction != null && !showCamera && !showConfirmDialog) {
            val cameraGranted = cameraPermission.status.isGranted
            val locationGranted = locationPermission.status.isGranted
            
            if (cameraGranted && locationGranted) {
                android.util.Log.d("CompanionHome", "✅ Both permissions granted, checking GPS...")
                // Check GPS and open camera
                checkAndEnableGps {
                    showCamera = true
                }
            } else if (cameraGranted && !locationGranted) {
                android.util.Log.d("CompanionHome", "📍 Camera granted, requesting location permission...")
                locationPermission.launchPermissionRequest()
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════
    // 🎯 HANDLE DIRECT CHECKOUT (No projects assigned - skip dialogs)
    // When companion has no assigned projects, skip worker count dialog
    // and directly start camera flow for checkout
    // ═══════════════════════════════════════════════════════════════════════
    LaunchedEffect(skipDialogsAndCheckout) {
        if (skipDialogsAndCheckout) {
            android.util.Log.d("CompanionHome", "📋 No projects assigned - starting direct checkout camera flow")
            viewModel.resetSkipDialogsFlag()
            isProcessing = true
            // Show toast notification
            android.widget.Toast.makeText(
                context,
                "No project assigned. Taking checkout photo...",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            // Directly start the camera flow for checkout
            startGatedAction("CHECKOUT")
        }
    }
    
    // Show AutoCaptureCameraScreen when camera is needed
    if (showCamera && pendingAction != null) {
        AutoCaptureCameraScreen(
            actionType = pendingAction!!,
            onPhotoCaptured = { uri ->
                onPhotoCaptured(uri)
            },
            onCancel = {
                android.util.Log.d("CompanionHome", "❌ Camera cancelled")
                showCamera = false
                pendingAction = null
                isProcessing = false
            }
        )
        return // Don't render the rest of the screen while camera is showing
    }
    
    // Main Screen with Navigation Drawer
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            CompanionDrawerContent(
                workerName = workerName,
                workerPhone = workerPhone,
                workerPhoto = workerPhoto,
                dailyWage = profileData?.dailyWage ?: 0.0,
                totalEarnings = profileData?.totalEarnings ?: 0.0,
                chatUnreadCount = totalChatUnreadCount,
                onProfileClick = {
                    scope.launch { drawerState.close() }
                    onNavigateToProfile()
                },
                onChatClick = {
                    scope.launch { drawerState.close() }
                    onNavigateToChat()
                },
                onFindWorkClick = {
                    scope.launch { drawerState.close() }
                    onNavigateToFindWork()
                },
                onSettingsClick = {
                    scope.launch { drawerState.close() }
                    onNavigateToSettings()
                },
                onLogout = {
                    scope.launch { drawerState.close() }
                    onLogout()
                }
            )
        },
        gesturesEnabled = true
    ) {
        Scaffold(
            topBar = {
                CompanionTopBar(
                    workerName = workerName,
                    workerPhoto = workerPhoto,
                    unreadCount = totalChatUnreadCount,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onProfileClick = onNavigateToProfile,
                    onNotificationClick = onNavigateToNotifications // Navigate to notification center (NOT chat)
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onNavigateToChat,
                    containerColor = AccentGreen,
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Chat,
                        contentDescription = "Chat",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        ) { paddingValues ->
            // ═══════════════════════════════════════════════════════════════════
            // 🚀 LANDSCAPE MODE DETECTION - Adaptive layout for companion screen
            // ═══════════════════════════════════════════════════════════════════
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            val horizontalPadding = if (isLandscape) 24.dp else 16.dp
            val verticalPadding = if (isLandscape) 8.dp else 16.dp
            val itemSpacing = if (isLandscape) 12.dp else 16.dp
            
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(BackgroundWhite)
            ) {
                if (isLandscape) {
                    // ═══════════════════════════════════════════════════════════════
                    // LANDSCAPE: Two-column layout - Status/Actions on left, Stats on right
                    // ═══════════════════════════════════════════════════════════════
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Left Column: Status Card + Action Buttons
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(itemSpacing)
                        ) {
                            // Status Card
                            StatusCard(
                                uiState = stableUiState,
                                checkInTime = checkInTime,
                                elapsedSeconds = elapsedSeconds
                            )
                            
                            // Action Buttons
                            ActionButtonsRow(
                                uiState = stableUiState,
                                isProcessing = isProcessing,
                                onCheckIn = {
                                    android.util.Log.d("CompanionHome", "🟢 CHECK-IN CLICKED! uiState=$uiState")
                                    isProcessing = true
                                    startGatedAction("CHECKIN")
                                },
                                onCheckOut = {
                                    android.util.Log.d("CompanionHome", "🔴 CHECK-OUT CLICKED! uiState=$uiState")
                                    viewModel.initiateCheckout()
                                }
                            )
                        }
                        
                        // Right Column: Earnings Dashboard + Stats Grid
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(itemSpacing)
                        ) {
                            // Earnings Dashboard
                            EarningsDashboard(
                                dailyWage = when (val state = profileState) {
                                    is UiState.Success -> state.data?.dailyWage ?: 0.0
                                    else -> 0.0
                                },
                                todayEarnings = when (val state = profileState) {
                                    is UiState.Success -> state.data?.todayEarnings ?: 0.0
                                    else -> 0.0
                                },
                                weekEarnings = when (val state = profileState) {
                                    is UiState.Success -> state.data?.thisWeekEarnings ?: 0.0
                                    else -> 0.0
                                },
                                monthEarnings = when (val state = profileState) {
                                    is UiState.Success -> state.data?.thisMonthEarnings ?: 0.0
                                    else -> 0.0
                                }
                            )
                            
                            // Stats Grid
                            StatsGrid(
                                daysWorked = profileData?.totalDaysWorked ?: 0,
                                weekDays = profileData?.thisWeekDays ?: 0,
                                monthDays = profileData?.thisMonthDays ?: 0
                            )
                            
                            Spacer(modifier = Modifier.height(40.dp))
                        }
                    }
                } else {
                    // ═══════════════════════════════════════════════════════════════
                    // PORTRAIT: Original single-column vertical layout
                    // ═══════════════════════════════════════════════════════════════
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                        verticalArrangement = Arrangement.spacedBy(itemSpacing)
                    ) {
                        // Status Card
                        StatusCard(
                            uiState = stableUiState,
                            checkInTime = checkInTime,
                            elapsedSeconds = elapsedSeconds
                        )
                        
                        // Action Buttons
                        ActionButtonsRow(
                            uiState = stableUiState,
                            isProcessing = isProcessing,
                            onCheckIn = {
                                android.util.Log.d("CompanionHome", "🟢 CHECK-IN CLICKED! uiState=$uiState")
                                isProcessing = true
                                startGatedAction("CHECKIN")
                            },
                            onCheckOut = {
                                android.util.Log.d("CompanionHome", "🔴 CHECK-OUT CLICKED! uiState=$uiState")
                                viewModel.initiateCheckout()
                            }
                        )
                        
                        // Debug: Log current state
                        android.util.Log.d("CompanionHome", "📊 State: uiState=$uiState, isProcessing=$isProcessing")
                        
                        // Earnings Dashboard
                        EarningsDashboard(
                            dailyWage = when (val state = profileState) {
                                is UiState.Success -> state.data?.dailyWage ?: 0.0
                                else -> 0.0
                            },
                            todayEarnings = when (val state = profileState) {
                                is UiState.Success -> state.data?.todayEarnings ?: 0.0
                                else -> 0.0
                            },
                            weekEarnings = when (val state = profileState) {
                                is UiState.Success -> state.data?.thisWeekEarnings ?: 0.0
                                else -> 0.0
                            },
                            monthEarnings = when (val state = profileState) {
                                is UiState.Success -> state.data?.thisMonthEarnings ?: 0.0
                                else -> 0.0
                            }
                        )
                        
                        // Stats Grid
                        StatsGrid(
                            daysWorked = profileData?.totalDaysWorked ?: 0,
                            weekDays = profileData?.thisWeekDays ?: 0,
                            monthDays = profileData?.thisMonthDays ?: 0
                        )
                        
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }
    }
    
    // Debug: Log dialog state
    android.util.Log.d("CompanionHome", "🔎 Dialog check: showConfirmDialog=$showConfirmDialog, capturedPhotoUri=$capturedPhotoUri, locationReady=$isLocationReady, pendingAction=$pendingAction")
    
    // 🎯 FIX: Ensure confirmation dialog shows when photo is captured
    // This handles cases where the dialog might not show due to race conditions
    LaunchedEffect(capturedPhotoUri, isLocationReady) {
        if (capturedPhotoUri != null && isLocationReady && pendingAction != null && !showCamera && !showConfirmDialog) {
            android.util.Log.d("CompanionHome", "🔄 Auto-showing confirmation dialog - photo and location ready")
            // Small delay to ensure state is stable
            delay(100)
            if (capturedPhotoUri != null && !showConfirmDialog) {
                showConfirmDialog = true
            }
        }
    }
    
    // Manual GPS Enable Dialog (fallback when automatic prompt fails)
    if (showEnableGpsDialog) {
        AlertDialog(
            onDismissRequest = { 
                showEnableGpsDialog = false
                isProcessing = false
                pendingAction = null
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = Color(0xFF4CAF50),
                    modifier = Modifier.size(48.dp)
                )
            },
            title = {
                Text(
                    "GPS Required",
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Exact GPS location is required for accurate attendance tracking.",
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        "Please turn ON your GPS/Location and try again.",
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF4CAF50)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEnableGpsDialog = false
                        // Open device location settings
                        try {
                            val intent = android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            android.widget.Toast.makeText(
                                context,
                                "Please enable GPS in Settings",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                        isProcessing = false
                        pendingAction = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEnableGpsDialog = false
                        isProcessing = false
                        pendingAction = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
    
    // ═══════════════════════════════════════════════════════════════════════
    // 📋 PROJECT SELECTION BOTTOM SHEET - For checkout with multiple projects
    // With smooth enter/exit animations
    // ═══════════════════════════════════════════════════════════════════════
    AnimatedVisibility(
        visible = showProjectSelection,
        enter = fadeIn(animationSpec = tween(300)) + slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = tween(300, easing = FastOutSlowInEasing)
        ),
        exit = fadeOut(animationSpec = tween(200)) + slideOutVertically(
            targetOffsetY = { it / 2 },
            animationSpec = tween(200)
        )
    ) {
        val selectableProjects = assignedProjects.map { project ->
            SelectableProject(
                projectId = project.projectId,
                projectName = project.projectName,
                address = project.location,
                isCurrentProject = project.projectId == selectedProjectId
            )
        }
        
        ProjectSelectionBottomSheet(
            projects = selectableProjects,
            actionType = ProjectSelectionAction.CHECK_OUT,
            currentProjectId = selectedProjectId,
            onProjectSelected = { project ->
                android.util.Log.d("CompanionHome", "📋 Project selected: ${project.projectName}")
                viewModel.onProjectSelectedForCheckout(project.projectId, project.projectName)
            },
            onDismiss = {
                viewModel.dismissProjectSelection()
            }
        )
    }
    
    // ═══════════════════════════════════════════════════════════════════════
    // 📊 DAILY WORKER COUNT DIALOG - Before checkout photo capture
    // Using if statement for cleaner state management (dialog handles its own animations)
    // ═══════════════════════════════════════════════════════════════════════
    if (showWorkerCountDialog) {
        val companion = (profileState as? UiState.Success)?.data
        
        DailyWorkerCountDialog(
            projectId = selectedProjectId ?: "",
            projectName = selectedProjectName ?: "General",
            companionId = companion?.companionId ?: "",
            companionName = companion?.name ?: "Companion",
            managerId = companion?.contractorId ?: "",
            onSubmit = { workerCount ->
                android.util.Log.d("CompanionHome", "📊 Worker count submitted: ${workerCount.totalWorkers} workers")
                // Mark that we need to capture photo after submission BEFORE calling submit
                pendingCheckoutAfterWorkerCount = true
                viewModel.submitWorkerCount(workerCount)
            },
            onDismiss = {
                android.util.Log.d("CompanionHome", "❌ Worker count dialog dismissed")
                viewModel.dismissWorkerCountDialog()
                isProcessing = false
            },
            isLoading = workerCountSubmitState is WorkerCountSubmitState.Submitting
        )
    }
    
    // ═══════════════════════════════════════════════════════════════════════
    // 🎯 HANDLE WORKER COUNT SUBMISSION SUCCESS - Trigger photo capture
    // This LaunchedEffect monitors the submission state and triggers camera flow
    // ═══════════════════════════════════════════════════════════════════════
    LaunchedEffect(workerCountSubmitState, pendingCheckoutAfterWorkerCount) {
        android.util.Log.d("CompanionHome", "🔄 workerCountSubmitState changed: $workerCountSubmitState, pending=$pendingCheckoutAfterWorkerCount")
        
        if (workerCountSubmitState is WorkerCountSubmitState.Success && pendingCheckoutAfterWorkerCount) {
            android.util.Log.d("CompanionHome", "✅ Worker count saved successfully!")
            android.util.Log.d("CompanionHome", "📸 Starting camera flow for checkout photo...")
            
            // Small delay to ensure dialog is fully dismissed
            delay(100)
            
            pendingCheckoutAfterWorkerCount = false
            isProcessing = true
            
            // Now start the camera flow for checkout photo
            startGatedAction("CHECKOUT")
        } else if (workerCountSubmitState is WorkerCountSubmitState.Error) {
            android.util.Log.e("CompanionHome", "❌ Worker count submission failed: ${(workerCountSubmitState as WorkerCountSubmitState.Error).message}")
            pendingCheckoutAfterWorkerCount = false
            isProcessing = false
            // Show error toast
            android.widget.Toast.makeText(
                context,
                "Failed to save worker count. Please try again.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }
    
    // Confirmation Dialog
    if (showConfirmDialog && capturedPhotoUri != null) {
        android.util.Log.d("CompanionHome", "🎉 SHOWING CONFIRMATION DIALOG!")
        ConfirmationDialog(
            photoUri = capturedPhotoUri!!,
            action = pendingAction ?: "CHECKIN",
            latitude = capturedLatitude,
            longitude = capturedLongitude,
            address = capturedAddress,
            onConfirm = {
                android.util.Log.d("CompanionHome", "✅ User confirmed - submitting...")
                android.util.Log.d("CompanionHome", "📷 Photo URI to send: $capturedPhotoUri")
                android.util.Log.d("CompanionHome", "📷 Photo URI string: ${capturedPhotoUri.toString()}")
                showConfirmDialog = false
                viewModel.setCapturedData(
                    capturedPhotoUri.toString(),
                    capturedLatitude,
                    capturedLongitude,
                    context
                )
                android.util.Log.d("CompanionHome", "📷 setCapturedData called, now calling ${pendingAction}")
                if (pendingAction == "CHECKIN") {
                    viewModel.checkIn()
                } else {
                    viewModel.checkOut()
                    // Reset checkout flow state after checkout completes
                    viewModel.resetCheckoutFlowState()
                }
                pendingAction = null
                // Reset captured data
                capturedAddress = ""
            },
            onDismiss = {
                android.util.Log.d("CompanionHome", "❌ User cancelled")
                showConfirmDialog = false
                pendingAction = null
                isProcessing = false
                capturedAddress = ""
                // No rollback needed - sealed state is authoritative
            }
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// 🎨 FUTURISTIC COMPONENTS
// ═══════════════════════════════════════════════════════════════

@Composable
private fun FuturisticHeader(
    workerName: String,
    onLogout: () -> Unit,
    onProfileClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Hamburger Menu (Left)
        IconButton(
            onClick = onProfileClick,
            modifier = Modifier
                .size(48.dp)
                .background(SurfaceLight, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Profile",
                tint = TextBlack
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) { // Centered Name
            Text(
                text = "Good ${getGreeting()}",
                fontSize = 14.sp,
                color = TextMuted
            )
            Text(
                text = workerName,
                fontSize = 24.sp, // Slightly smaller to fit centered
                fontWeight = FontWeight.Bold,
                color = TextBlack
            )
        }
        
        // Logout (Right) - Keeping it for quick access, or could remove if purely in profile
        IconButton(
            onClick = onLogout,
            modifier = Modifier
                .size(48.dp)
                .background(SurfaceLight, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Outlined.Logout,
                contentDescription = "Logout",
                tint = TextGray
            )
        }
    }
}

@Composable
private fun StatusCard(
    uiState: AttendanceUiState,
    checkInTime: Long,
    elapsedSeconds: Long
) {
    // 🎯 Pure function: derive all visuals from sealed state
    val statusGradient = when (uiState) {
        is AttendanceUiState.CheckedOut -> NeutralGradient
        is AttendanceUiState.CheckedIn -> GreenGradient
        is AttendanceUiState.CanCheckIn, AttendanceUiState.Loading -> WarmGradient
    }
    
    val statusText = when (uiState) {
        is AttendanceUiState.CheckedOut -> "SHIFT COMPLETE"
        is AttendanceUiState.CheckedIn -> "ON DUTY"
        is AttendanceUiState.CanCheckIn, AttendanceUiState.Loading -> "OFF DUTY"
    }
    
    val statusIcon = when (uiState) {
        is AttendanceUiState.CheckedOut -> Icons.Default.CheckCircle
        is AttendanceUiState.CheckedIn -> Icons.Default.Timer
        is AttendanceUiState.CanCheckIn, AttendanceUiState.Loading -> Icons.Default.Schedule
    }
    
    val isCheckedIn = uiState is AttendanceUiState.CheckedIn
    val isCheckedOut = uiState is AttendanceUiState.CheckedOut
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(16.dp), spotColor = Color(0x20000000)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(statusGradient)
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.White.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = statusText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.9f),
                        letterSpacing = 1.sp
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Timer - Responsive size for small phones
                val timerText = if (isCheckedIn || isCheckedOut) {
                    formatTimer(elapsedSeconds)
                } else {
                    "--:--:--" // Cleaner than 00:00:00
                }
                
                // Use BoxWithConstraints for responsive font size
                BoxWithConstraints {
                    val timerFontSize = when {
                        maxWidth < 300.dp -> 32.sp  // Very small phones
                        maxWidth < 360.dp -> 40.sp  // Small phones
                        maxWidth < 400.dp -> 48.sp  // Medium phones
                        else -> 52.sp               // Large phones/tablets
                    }
                    
                    Text(
                        text = timerText,
                        fontSize = timerFontSize,
                        fontWeight = FontWeight.Light,
                        color = Color.White,
                        letterSpacing = 1.5.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        maxLines = 1
                    )
                }
                
                // Check-in time display
                if ((isCheckedIn || isCheckedOut) && checkInTime > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Started • ${SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(checkInTime))}",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionButtonsRow(
    uiState: AttendanceUiState,
    isProcessing: Boolean,
    onCheckIn: () -> Unit,
    onCheckOut: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // CHECK-IN BUTTON - pure function of sealed state
        ActionButton(
            modifier = Modifier.weight(1f),
            title = when (uiState) {
                is AttendanceUiState.CheckedOut -> "Done for Today"
                is AttendanceUiState.CheckedIn -> "Checked In"
                is AttendanceUiState.CanCheckIn, AttendanceUiState.Loading -> "Check In"
            },
            icon = Icons.Default.Login,
            gradient = when (uiState) {
                is AttendanceUiState.CheckedIn, is AttendanceUiState.CheckedOut -> GreenGradient
                is AttendanceUiState.CanCheckIn, AttendanceUiState.Loading -> WarmGradient
            },
            isEnabled = uiState is AttendanceUiState.CanCheckIn && !isProcessing,
            isActive = uiState is AttendanceUiState.CheckedIn,
            showCheckmark = uiState is AttendanceUiState.CheckedIn || uiState is AttendanceUiState.CheckedOut,
            onClick = onCheckIn
        )
        
        // CHECK-OUT BUTTON - pure function of sealed state
        ActionButton(
            modifier = Modifier.weight(1f),
            title = when (uiState) {
                is AttendanceUiState.CheckedOut -> "Checked Out"
                else -> "Check Out"
            },
            icon = Icons.Default.Logout,
            gradient = when (uiState) {
                is AttendanceUiState.CheckedOut -> NeutralGradient
                else -> RedGradient
            },
            isEnabled = uiState is AttendanceUiState.CheckedIn && !isProcessing,
            isActive = uiState is AttendanceUiState.CheckedOut,
            showCheckmark = uiState is AttendanceUiState.CheckedOut,
            onClick = onCheckOut
        )
    }
}

@Composable
private fun ActionButton(
    modifier: Modifier = Modifier,
    title: String,
    icon: ImageVector,
    gradient: Brush,
    isEnabled: Boolean,
    isActive: Boolean,
    showCheckmark: Boolean = false,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    
    // 📳 HAPTIC: Initialize haptic feedback for premium feel
    val haptic = rememberHapticFeedback()
    
    // 🚀 OPTIMIZED: Subtle Scale with faster response
    val scale by animateFloatAsState(
        targetValue = if (isPressed && isEnabled) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "buttonScale"
    )
    
    // Clean Elevation
    val elevation by animateDpAsState(
        targetValue = if (isPressed && isEnabled) 2.dp else if (isEnabled) 4.dp else 0.dp,
        label = "buttonElevation"
    )

    Card(
        modifier = modifier
            .height(80.dp) // Reduced height
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(elevation, RoundedCornerShape(16.dp), spotColor = Color(0x10000000)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isEnabled || isActive) gradient 
                    else Brush.linearGradient(listOf(SurfaceLight, SurfaceLight))
                )
                .then(
                    if (!isEnabled && !isActive) 
                        Modifier.background(Color.Black.copy(alpha = 0.05f)) // Lighter disabled state
                    else Modifier
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null, // Custom animation
                    enabled = isEnabled
                ) {
                    // Haptic Lite
                    try {
                        @Suppress("DEPRECATION")
                        (context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator)
                            ?.vibrate(10L)
                    } catch (e: SecurityException) { }
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isEnabled || isActive) Color.White else TextMuted,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isEnabled || isActive) Color.White else TextMuted
                    )
                    if (showCheckmark) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Done",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun EarningsDashboard(
    dailyWage: Double,
    todayEarnings: Double,
    weekEarnings: Double,
    monthEarnings: Double
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(20.dp), spotColor = Color(0x15000000)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AccentGreen.copy(alpha = 0.12f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = AccentGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "Earnings",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextBlack
                    )
                }
                // Daily wage badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AccentGreen.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = "₹${String.format("%.0f", dailyWage)}/day",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = AccentGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Earnings row with responsive layout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                EarningItem(
                    label = "Today",
                    amount = todayEarnings,
                    color = AccentGreen
                )
                // Divider
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(40.dp)
                        .background(BorderLight)
                )
                EarningItem(
                    label = "This Week",
                    amount = weekEarnings,
                    color = AccentBrown
                )
                // Divider
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(40.dp)
                        .background(BorderLight)
                )
                EarningItem(
                    label = "This Month",
                    amount = monthEarnings,
                    color = TextDark
                )
            }
        }
    }
}

@Composable
private fun EarningItem(
    label: String,
    amount: Double,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = TextMuted,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "₹${String.format("%.0f", amount)}",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun StatsGrid(
    daysWorked: Int,
    weekDays: Int,
    monthDays: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.CalendarToday,
            value = daysWorked.toString(),
            label = "Total Days",
            color = AccentBrown
        )
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.DateRange,
            value = weekDays.toString(),
            label = "This Week",
            color = AccentGreen
        )
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.Event,
            value = monthDays.toString(),
            label = "This Month",
            color = TextDark
        )
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    value: String,
    label: String,
    color: Color
) {
    Card(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(16.dp), spotColor = Color(0x12000000)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Icon with colored background circle
            Surface(
                shape = CircleShape,
                color = color.copy(alpha = 0.1f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextBlack
            )
            Text(
                text = label,
                fontSize = 10.sp,
                color = TextMuted,
                maxLines = 1,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ConfirmationDialog(
    photoUri: Uri,
    action: String,
    latitude: Double = 0.0,
    longitude: Double = 0.0,
    address: String = "",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (action == "CHECKIN") Icons.Default.Login else Icons.Default.Logout,
                    contentDescription = null,
                    tint = if (action == "CHECKIN") AccentGreen else AccentRed,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = if (action == "CHECKIN") "Confirm Check-In" else "Confirm Check-Out",
                    color = TextBlack,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Photo Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceLight),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = coil.compose.rememberAsyncImagePainter(
                            model = photoUri,
                            error = coil.compose.rememberAsyncImagePainter(model = android.R.drawable.ic_menu_camera)
                        ),
                        contentDescription = "Captured Photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                }
                
                // Location Info
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = AccentBrown,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (address.isNotEmpty()) address else "Location captured",
                                fontSize = 13.sp,
                                color = TextDark,
                                maxLines = 2
                            )
                            if (latitude != 0.0 && longitude != 0.0) {
                                Text(
                                    text = "%.4f, %.4f".format(latitude, longitude),
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = AccentGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                
                // Time
                Text(
                    text = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date()),
                    fontSize = 14.sp,
                    color = AccentBrown,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (action == "CHECKIN") AccentGreen else AccentRed
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Submit", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        }
    )
}

// ═══════════════════════════════════════════════════════════════
// 📦 UTILITY FUNCTIONS
// ═══════════════════════════════════════════════════════════════

private fun formatTimer(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return String.format("%02d:%02d:%02d", hours, minutes, secs)
}

private fun getGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Morning"
        hour < 17 -> "Afternoon"
        else -> "Evening"
    }
}

/**
 * Reverse geocode location to human-readable address
 */
private suspend fun getAddressFromLocation(
    context: android.content.Context,
    latitude: Double,
    longitude: Double
): String {
    if (latitude == 0.0 && longitude == 0.0) return "Location not available"
    
    return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            if (android.location.Geocoder.isPresent()) {
                val geocoder = android.location.Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                
                if (!addresses.isNullOrEmpty()) {
                    val address = addresses[0]
                    val sb = StringBuilder()
                    
                    // Build a compact address
                    if (address.featureName != null && address.featureName != address.subLocality) {
                        sb.append(address.featureName).append(", ")
                    }
                    if (address.subLocality != null) {
                        sb.append(address.subLocality).append(", ")
                    } else if (address.thoroughfare != null) {
                        sb.append(address.thoroughfare).append(", ")
                    }
                    if (address.locality != null) {
                        sb.append(address.locality)
                    }
                    
                    val result = sb.toString().trimEnd(',', ' ')
                    if (result.isNotEmpty()) result else "Location captured"
                } else {
                    "Location captured"
                }
            } else {
                "Lat: %.4f, Lng: %.4f".format(latitude, longitude)
            }
        } catch (e: Exception) {
            android.util.Log.e("CompanionHome", "Geocoding error: ${e.message}")
            "Location captured"
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// 🎨 TOP APP BAR
// ═══════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompanionTopBar(
    workerName: String,
    workerPhoto: String,
    unreadCount: Int = 0,
    onMenuClick: () -> Unit,
    onProfileClick: () -> Unit,
    onNotificationClick: () -> Unit = {}
) {
    TopAppBar(
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Profile Photo
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SurfaceLight)
                        .clickable { onProfileClick() },
                    contentAlignment = Alignment.Center
                ) {
                    if (workerPhoto.isNotEmpty()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(workerPhoto)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Profile",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = TextGray,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                
                Column {
                    Text(
                        text = "Welcome back,",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                    Text(
                        text = workerName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBlack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Menu",
                    tint = TextBlack
                )
            }
        },
        actions = {
            // Notification icon with unread badge
            Box {
                IconButton(onClick = onNotificationClick) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Notifications",
                        tint = TextBlack
                    )
                }
                // Show badge if there are unread notifications
                if (unreadCount > 0) {
                    UnreadBadge(
                        count = unreadCount,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-4).dp, y = 8.dp)
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = CardWhite,
            titleContentColor = TextBlack
        )
    )
}

// ═══════════════════════════════════════════════════════════════
// 🎨 NAVIGATION DRAWER CONTENT
// ═══════════════════════════════════════════════════════════════

@Composable
private fun CompanionDrawerContent(
    workerName: String,
    workerPhone: String,
    workerPhoto: String,
    dailyWage: Double,
    totalEarnings: Double,
    chatUnreadCount: Int = 0,
    onProfileClick: () -> Unit,
    onChatClick: () -> Unit,
    onFindWorkClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLogout: () -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = CardWhite,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxHeight()
        ) {
            // Profile Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1E8E3E), Color(0xFF0D652D))
                        )
                    )
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Profile Photo
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                            .border(3.dp, Color.White, CircleShape)
                            .clickable { onProfileClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (workerPhoto.isNotEmpty()) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(workerPhoto)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Profile",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Profile",
                                tint = Color.White,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Text(
                        text = workerName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    
                    if (workerPhone.isNotEmpty()) {
                        Text(
                            text = workerPhone,
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Quick Stats
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "₹${dailyWage.toInt()}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Daily Wage",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                        
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(40.dp)
                                .background(Color.White.copy(alpha = 0.3f))
                        )
                        
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "₹${totalEarnings.toInt()}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Total Earned",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Navigation Items
            DrawerMenuItem(
                icon = Icons.Outlined.Person,
                label = "My Profile",
                onClick = onProfileClick
            )
            
            DrawerMenuItem(
                icon = Icons.Outlined.Chat,
                label = "Chat with Manager",
                onClick = onChatClick,
                badgeCount = chatUnreadCount
            )
            
            DrawerMenuItem(
                icon = Icons.Outlined.Work,
                label = "Find Work",
                onClick = onFindWorkClick
            )
            
            DrawerMenuItem(
                icon = Icons.Outlined.Settings,
                label = "Settings",
                onClick = onSettingsClick
            )
            
            Spacer(modifier = Modifier.weight(1f))
            
            Divider(color = BorderLight, thickness = 1.dp)
            
            // Logout
            DrawerMenuItem(
                icon = Icons.Outlined.ExitToApp,
                label = "Logout",
                onClick = onLogout,
                tint = AccentRed
            )
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DrawerMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = TextDark,
    badgeCount: Int = 0
) {
    NavigationDrawerItem(
        icon = {
            Box {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint
                )
                // WhatsApp-style green badge
                if (badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 6.dp, y = (-4).dp)
                            .size(if (badgeCount > 9) 18.dp else 16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF25D366)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        label = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = tint,
                    fontWeight = if (badgeCount > 0) FontWeight.Bold else FontWeight.Medium
                )
                // Additional badge on the right side for visibility
                if (badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF25D366)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        selected = false,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = Color.Transparent
        )
    )
}
