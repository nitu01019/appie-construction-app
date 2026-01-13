package com.relo.appie.presentation.ui.companion

import android.Manifest
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.relo.appie.domain.model.AttendanceState
import com.relo.appie.domain.model.UiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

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
@Composable
fun CompanionHomeScreen(
    onLogout: () -> Unit,
    onNavigateToFindWork: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToChat: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToPrivacyPolicy: () -> Unit = {},
    viewModel: CompanionViewModel = hiltViewModel()
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val uiState by viewModel.attendanceUiState.collectAsStateWithLifecycle()
    val localSession by viewModel.localAttendanceSession.collectAsStateWithLifecycle()
    
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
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
    
    // Reset processing when sealed state changes
    LaunchedEffect(uiState) {
        isProcessing = false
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
    var capturedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var capturedLatitude by remember { mutableStateOf(0.0) }
    var capturedLongitude by remember { mutableStateOf(0.0) }
    var capturedAddress by remember { mutableStateOf("") }
    
    // FusedLocationProvider for real GPS
    val fusedLocationClient = remember {
        com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(context)
    }
    
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)
    val locationPermission = rememberPermissionState(Manifest.permission.ACCESS_FINE_LOCATION)
    
    // Handle photo captured from AutoCaptureCameraScreen
    fun onPhotoCaptured(uri: Uri) {
        android.util.Log.d("CompanionHome", "📷 Photo captured: $uri")
        capturedPhotoUri = uri
        showCamera = false
        capturedAddress = "Fetching location..."
        
        // Fetch location after photo is captured
        try {
            // Use getCurrentLocation for PRECISE location instead of lastLocation
            // High accuracy, with a cancellation token
            val cancellationTokenSource = com.google.android.gms.tasks.CancellationTokenSource()
            
            fusedLocationClient.getCurrentLocation(
                com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                cancellationTokenSource.token
            ).addOnSuccessListener { location ->
                    android.util.Log.d("CompanionHome", "📍 Precise Location result: $location")
                    
                    if (location != null) {
                        capturedLatitude = location.latitude
                        capturedLongitude = location.longitude
                        android.util.Log.d("CompanionHome", "✅ GPS: $capturedLatitude, $capturedLongitude")
                        
                        // Get address in background
                        scope.launch {
                            capturedAddress = getAddressFromLocation(context, capturedLatitude, capturedLongitude)
                            android.util.Log.d("CompanionHome", "📍 Address: $capturedAddress")
                        }
                    } else {
                        android.util.Log.w("CompanionHome", "⚠️ Location is null")
                        capturedLatitude = 0.0
                        capturedLongitude = 0.0
                        capturedAddress = "Location unavailable"
                    }
                    
                    // Show confirmation dialog
                    android.util.Log.d("CompanionHome", "🔔 Showing confirmation dialog")
                    showConfirmDialog = true
                }
                .addOnFailureListener { e ->
                    android.util.Log.e("CompanionHome", "❌ Location failed: ${e.message}")
                    capturedLatitude = 0.0
                    capturedLongitude = 0.0
                    capturedAddress = "Location error"
                    showConfirmDialog = true
                }
        } catch (e: Exception) {
            android.util.Log.e("CompanionHome", "❌ Error: ${e.message}")
            showConfirmDialog = true
        }
    }
    
    fun startGatedAction(action: String) {
        android.util.Log.d("CompanionHome", "⚡ startGatedAction($action) called")
        pendingAction = action
        isProcessing = true
        
        val cameraGranted = cameraPermission.status.isGranted
        val locationGranted = locationPermission.status.isGranted
        android.util.Log.d("CompanionHome", "📍 Permissions: camera=$cameraGranted, location=$locationGranted")
        
        if (cameraGranted && locationGranted) {
            android.util.Log.d("CompanionHome", "📸 Opening AutoCaptureCameraScreen...")
            showCamera = true
        } else if (!cameraGranted) {
            android.util.Log.d("CompanionHome", "🔐 Requesting camera permission...")
            cameraPermission.launchPermissionRequest()
        } else if (!locationGranted) {
            android.util.Log.d("CompanionHome", "🔐 Requesting location permission...")
            locationPermission.launchPermissionRequest()
        }
    }
    
    // Handle permission results - retry action after permission granted
    LaunchedEffect(cameraPermission.status.isGranted, locationPermission.status.isGranted) {
        if (pendingAction != null && cameraPermission.status.isGranted && locationPermission.status.isGranted && !showCamera && !showConfirmDialog) {
            android.util.Log.d("CompanionHome", "✅ Permissions granted, opening camera for $pendingAction")
            showCamera = true
        } else if (pendingAction != null && cameraPermission.status.isGranted && !locationPermission.status.isGranted) {
            android.util.Log.d("CompanionHome", "🔐 Camera granted, now requesting location...")
            locationPermission.launchPermissionRequest()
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
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onProfileClick = onNavigateToProfile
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(BackgroundWhite)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
            
            // Status Card - pure function of sealed state
            StatusCard(
                uiState = uiState,
                checkInTime = checkInTime,
                elapsedSeconds = elapsedSeconds
            )
            
            // Action Buttons - pure function of sealed state
            ActionButtonsRow(
                uiState = uiState,
                isProcessing = isProcessing,
                onCheckIn = {
                    android.util.Log.d("CompanionHome", "🟢 CHECK-IN CLICKED! uiState=$uiState")
                    isProcessing = true
                    startGatedAction("CHECKIN")
                },
                onCheckOut = {
                    android.util.Log.d("CompanionHome", "🔴 CHECK-OUT CLICKED! uiState=$uiState")
                    isProcessing = true
                    startGatedAction("CHECKOUT")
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
    
    // Debug: Log dialog state
    android.util.Log.d("CompanionHome", "🔎 Dialog check: showConfirmDialog=$showConfirmDialog, capturedPhotoUri=$capturedPhotoUri")
    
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
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Timer
                val timerText = if (isCheckedIn || isCheckedOut) {
                    formatTimer(elapsedSeconds)
                } else {
                    "--:--:--" // Cleaner than 00:00:00
                }
                
                Text(
                    text = timerText,
                    fontSize = 56.sp, // Larger, thin
                    fontWeight = FontWeight.Light,
                    color = Color.White,
                    letterSpacing = 2.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                )
                
                // Check-in time display
                if ((isCheckedIn || isCheckedOut) && checkInTime > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Started • ${SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(checkInTime))}",
                        fontSize = 13.sp,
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
                is AttendanceUiState.CheckedIn -> "Checked In ✓"
                is AttendanceUiState.CanCheckIn, AttendanceUiState.Loading -> "Check In"
            },
            icon = Icons.Default.Login,
            gradient = when (uiState) {
                is AttendanceUiState.CheckedIn, is AttendanceUiState.CheckedOut -> GreenGradient
                is AttendanceUiState.CanCheckIn, AttendanceUiState.Loading -> WarmGradient
            },
            isEnabled = uiState is AttendanceUiState.CanCheckIn && !isProcessing,
            isActive = uiState is AttendanceUiState.CheckedIn,
            onClick = onCheckIn
        )
        
        // CHECK-OUT BUTTON - pure function of sealed state
        ActionButton(
            modifier = Modifier.weight(1f),
            title = when (uiState) {
                is AttendanceUiState.CheckedOut -> "Checked Out ✓"
                else -> "Check Out"
            },
            icon = Icons.Default.Logout,
            gradient = when (uiState) {
                is AttendanceUiState.CheckedOut -> NeutralGradient
                else -> RedGradient
            },
            isEnabled = uiState is AttendanceUiState.CheckedIn && !isProcessing,
            isActive = uiState is AttendanceUiState.CheckedOut,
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
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    
    // Subtle Scale
    val scale by animateFloatAsState(
        targetValue = if (isPressed && isEnabled) 0.98f else 1f,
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
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isEnabled || isActive) Color.White else TextMuted
                )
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
            .shadow(4.dp, RoundedCornerShape(16.dp), spotColor = Color(0x10000000)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "💰 Earnings",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextBlack
                )
                Text(
                    text = "₹${String.format("%.0f", dailyWage)}/day",
                    fontSize = 14.sp,
                    color = AccentGreen
                )
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                EarningItem(
                    label = "Today",
                    amount = todayEarnings,
                    color = AccentGreen
                )
                EarningItem(
                    label = "This Week",
                    amount = weekEarnings,
                    color = AccentBrown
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
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "₹${String.format("%.0f", amount)}",
            fontSize = 20.sp,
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
            .shadow(2.dp, RoundedCornerShape(12.dp), spotColor = Color(0x10000000)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = TextBlack
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = TextMuted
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
    onMenuClick: () -> Unit,
    onProfileClick: () -> Unit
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
            IconButton(onClick = { /* Notifications */ }) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = "Notifications",
                    tint = TextBlack
                )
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
                onClick = onChatClick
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
    tint: Color = TextDark
) {
    NavigationDrawerItem(
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint
            )
        },
        label = {
            Text(
                text = label,
                color = tint,
                fontWeight = FontWeight.Medium
            )
        },
        selected = false,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = Color.Transparent
        )
    )
}
