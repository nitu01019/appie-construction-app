package com.relo.appie.presentation.ui.worker

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.relo.appie.domain.model.BookingRequest
import com.relo.appie.domain.model.BookingStatus
import com.relo.appie.domain.model.Companion as WorkerCompanion
import com.relo.appie.domain.model.worker.DashboardStrings
import com.relo.appie.domain.repository.EarningsSummary
import com.relo.appie.data.local.preferences.LanguagePreferences
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner

// ═══════════════════════════════════════════════════════════════════
// COLORS - Clean White/Blue Professional Theme
// ═══════════════════════════════════════════════════════════════════
private val BgWhite = Color(0xFFF5F7FA)       // Light gray-white background
private val CardWhite = Color(0xFFFFFFFF)     // Pure white cards
private val TextDark = Color(0xFF1A1A2E)      // Dark text
private val TextLight = Color(0xFF6B7280)     // Light gray text
private val PrimaryBlue = Color(0xFF1A237E)   // Primary blue (like Language Selection)
private val AccentBlue = Color(0xFF2196F3)    // Accent blue
private val OnlineGreen = Color(0xFF4CAF50)   // Online status
private val OfflineRed = Color(0xFFE53935)    // Offline status
private val AccentYellow = Color(0xFFFFC107)  // Yellow for ratings

// Legacy colors - still used in some sections
private val CardBg = Color(0xFF1A1D2E)
private val SurfaceElevated = Color(0xFF22283A)
private val AccentOrange = Color(0xFFFF9800)
private val AccentPurple = Color(0xFF9C27B0)

/**
 * Worker Dashboard Screen
 * Main screen for workers to manage availability, view bookings, and track earnings
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun WorkerDashboardScreen(
    workerId: String,
    onNavigateToProfile: () -> Unit = {},
    onChangeLanguage: () -> Unit = {},
    onLogout: () -> Unit = {},
    viewModel: WorkerDashboardViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    
    // Initialize ViewModel
    LaunchedEffect(workerId) {
        viewModel.initialize(workerId)
    }
    
    // OPTIMIZATION: Lifecycle-aware state collection - pauses when screen not visible
    val workerProfile by viewModel.workerProfile.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
    val incomingRequest by viewModel.incomingRequest.collectAsStateWithLifecycle()
    val requestCountdown by viewModel.requestCountdown.collectAsStateWithLifecycle()
    val activeBooking by viewModel.activeBooking.collectAsStateWithLifecycle()
    val earnings by viewModel.earnings.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    
    // Location permission
    val locationPermission = rememberPermissionState(Manifest.permission.ACCESS_FINE_LOCATION)
    
    val lifecycleOwner = LocalLifecycleOwner.current

    // Get language code and strings with auto-refresh on Resume
    val languagePrefs = remember { LanguagePreferences(context) }
    var languageCode by remember { mutableStateOf(languagePrefs.getLanguageCode()) }
    
    // Refresh language when screen resumes (confirms language change navigation)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val newCode = languagePrefs.getLanguageCode()
                if (newCode != languageCode) {
                    languageCode = newCode
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    
    val strings = remember(languageCode) { DashboardStrings.getStrings(languageCode) }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgWhite)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            DashboardHeader(
                worker = workerProfile,
                strings = strings,
                earnings = earnings,
                onProfileClick = onNavigateToProfile,
                onChangeLanguage = onChangeLanguage,
                onLogout = onLogout
            )
            
            // Login Code Banner - Shows worker their unique login code
            workerProfile?.let { worker ->
                if (worker.identifier.isNotBlank()) {
                    LoginCodeBanner(
                        loginCode = worker.identifier,
                        strings = strings
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Online/Offline Toggle
            OnlineToggleSection(
                isOnline = isOnline,
                isLoading = isLoading,
                currentLocation = currentLocation,
                strings = strings,
                onToggle = {
                    if (!locationPermission.status.isGranted) {
                        locationPermission.launchPermissionRequest()
                    } else {
                        viewModel.toggleAvailability()
                    }
                }
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // Active Job Card (if any)
            activeBooking?.let { booking ->
                ActiveJobCard(
                    booking = booking,
                    onEnRoute = { viewModel.setEnRoute() },
                    onArrived = { viewModel.setArrived() },
                    onVerifyOtp = { otp -> viewModel.verifyOtp(otp) },
                    onComplete = { viewModel.completeJob() },
                    onNavigate = { lat, lng ->
                        val uri = Uri.parse("google.navigation:q=$lat,$lng")
                        val mapIntent = Intent(Intent.ACTION_VIEW, uri)
                        mapIntent.setPackage("com.google.android.apps.maps")
                        context.startActivity(mapIntent)
                    },
                    onCall = { phone ->
                        val callIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                        context.startActivity(callIntent)
                    }
                )
            }
            
            // Center area - empty for future use
            Spacer(modifier = Modifier.weight(1f))
            
            Spacer(modifier = Modifier.height(80.dp)) // Bottom padding for footer
        }
        
        // Incoming Request Overlay
        AnimatedVisibility(
            visible = incomingRequest != null,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            incomingRequest?.let { request ->
                IncomingBookingOverlay(
                    request = request,
                    countdown = requestCountdown,
                    workerLocation = currentLocation,
                    onAccept = { viewModel.acceptBooking() },
                    onReject = { viewModel.rejectBooking() }
                )
            }
        }
        
        // Error Snackbar
        error?.let { errorMessage ->
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                action = {
                    TextButton(onClick = { viewModel.clearError() }) {
                        Text("OK", color = Color.White)
                    }
                }
            ) {
                Text(errorMessage)
            }
        }
        
        // Loading Overlay
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = AccentBlue)
            }
        }
        
        // Rating Footer - Fixed at bottom
        RatingFooter(
            rating = workerProfile?.rating ?: 0.0,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

// ═══════════════════════════════════════════════════════════════════
// DASHBOARD HEADER
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun DashboardHeader(
    worker: WorkerCompanion?,
    strings: com.relo.appie.domain.model.worker.DashboardText,
    earnings: EarningsSummary,
    onProfileClick: () -> Unit,
    onChangeLanguage: () -> Unit,
    onLogout: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    var showEarningsDialog by remember { mutableStateOf(false) }
    
    // Blue header bar
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(PrimaryBlue, Color(0xFF303F9F))
                )
            )
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Hamburger Menu Button (LEFT)
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Menu",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                
                // Dropdown Menu
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier.background(CardWhite)
                ) {
                    // Earnings option
                    DropdownMenuItem(
                        text = { 
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AccountBalanceWallet, null, tint = OnlineGreen)
                                Spacer(Modifier.width(12.dp))
                                Text(strings.earnings, color = TextDark)
                            }
                        },
                        onClick = { 
                            showMenu = false
                            showEarningsDialog = true
                        }
                    )
                    // Jobs Done option
                    DropdownMenuItem(
                        text = { 
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.WorkHistory, null, tint = AccentBlue)
                                Spacer(Modifier.width(12.dp))
                                Text(strings.jobsDone, color = TextDark)
                            }
                        },
                        onClick = { showMenu = false }
                    )
                    // Reviews option
                    DropdownMenuItem(
                        text = { 
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.RateReview, null, tint = AccentYellow)
                                Spacer(Modifier.width(12.dp))
                                Text(strings.reviews, color = TextDark)
                            }
                        },
                        onClick = { showMenu = false }
                    )
                    Divider()
                    // My Profile option
                    DropdownMenuItem(
                        text = { 
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, null, tint = PrimaryBlue)
                                Spacer(Modifier.width(12.dp))
                                Text(strings.myProfile, color = TextDark)
                            }
                        },
                        onClick = { 
                            showMenu = false
                            onProfileClick()
                        }
                    )
                    // Change Language option
                    DropdownMenuItem(
                        text = { 
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Language, null, tint = AccentBlue)
                                Spacer(Modifier.width(12.dp))
                                Text(strings.changeLanguage, color = TextDark)
                            }
                        },
                        onClick = { 
                            showMenu = false
                            onChangeLanguage()
                        }
                    )
                    Divider()
                    // Logout option
                    DropdownMenuItem(
                        text = { 
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Logout, null, tint = OfflineRed)
                                Spacer(Modifier.width(12.dp))
                                Text(strings.logout, color = OfflineRed)
                            }
                        },
                        onClick = { 
                            showMenu = false
                            onLogout()
                        }
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // Welcome text (CENTER)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.welcomeBack,
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Text(
                    text = worker?.name ?: "Worker",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            
            // Profile Photo (RIGHT)
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color.White, CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
                    .clickable(onClick = onProfileClick),
                contentAlignment = Alignment.Center
            ) {
                if (worker?.profilePhoto?.isNotEmpty() == true) {
                    AsyncImage(
                        model = worker.profilePhoto,
                        contentDescription = "Profile",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
    
    // Earnings Dialog
    if (showEarningsDialog) {
        AlertDialog(
            onDismissRequest = { showEarningsDialog = false },
            title = { 
                Text(
                    text = strings.earnings,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    EarningsDialogItem(
                        label = strings.today,
                        amount = earnings.todayEarnings,
                        jobs = earnings.todayJobs,
                        jobsLabel = strings.jobs,
                        color = OnlineGreen
                    )
                    EarningsDialogItem(
                        label = strings.thisWeek,
                        amount = earnings.weekEarnings,
                        jobs = earnings.weekJobs,
                        jobsLabel = strings.jobs,
                        color = AccentBlue
                    )
                    EarningsDialogItem(
                        label = strings.thisMonth,
                        amount = earnings.monthEarnings,
                        jobs = earnings.monthJobs,
                        jobsLabel = strings.jobs,
                        color = PrimaryBlue
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showEarningsDialog = false }) {
                    Text("OK", color = AccentBlue)
                }
            },
            containerColor = CardWhite
        )
    }
}

@Composable
private fun EarningsDialogItem(
    label: String,
    amount: Double,
    jobs: Int,
    jobsLabel: String,
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = TextLight, fontSize = 14.sp)
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "₹${amount.toInt()}",
                fontWeight = FontWeight.Bold,
                color = color,
                fontSize = 18.sp
            )
            Text(
                text = "$jobs $jobsLabel",
                color = TextLight,
                fontSize = 12.sp
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════
// LOGIN CODE BANNER
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun LoginCodeBanner(
    loginCode: String,
    strings: com.relo.appie.domain.model.worker.DashboardText
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Key icon in circle
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(AccentBlue.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = null,
                    tint = AccentBlue,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.yourLoginCode,
                    fontSize = 12.sp,
                    color = TextLight
                )
                Text(
                    text = loginCode,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentBlue,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = TextLight,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.noteThisCode,
                        fontSize = 11.sp,
                        color = TextLight
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════
// ONLINE/OFFLINE TOGGLE - Simple Switch
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun OnlineToggleSection(
    isOnline: Boolean,
    isLoading: Boolean,
    currentLocation: com.relo.appie.domain.model.Location?,
    strings: com.relo.appie.domain.model.worker.DashboardText,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Toggle Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Status Icon
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isOnline) OnlineGreen.copy(alpha = 0.15f) else OfflineRed.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Default.WifiTethering else Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = if (isOnline) OnlineGreen else OfflineRed,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    Column {
                        Text(
                            text = if (isOnline) strings.receivingBroadcasts else strings.broadcastsOff,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextDark
                        )
                        Text(
                            text = if (isOnline) strings.youWillReceiveJobs else strings.turnOnToReceiveJobs,
                            fontSize = 12.sp,
                            color = TextLight
                        )
                    }
                }
                
                // Switch Toggle
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = AccentBlue
                    )
                } else {
                    Switch(
                        checked = isOnline,
                        onCheckedChange = { onToggle() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = OnlineGreen,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = TextLight.copy(alpha = 0.5f)
                        )
                    )
                }
            }
            
            // Location info when online
            if (isOnline && currentLocation != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Divider(color = TextLight.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(12.dp))
                
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = OnlineGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (currentLocation.area.isNotEmpty()) {
                            "${currentLocation.area}, ${currentLocation.city}"
                        } else {
                            strings.broadcastingLocation
                        },
                        fontSize = 13.sp,
                        color = OnlineGreen
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════
// ACTIVE JOB CARD
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun ActiveJobCard(
    booking: BookingRequest,
    onEnRoute: () -> Unit,
    onArrived: () -> Unit,
    onVerifyOtp: (String) -> Unit,
    onComplete: () -> Unit,
    onNavigate: (Double, Double) -> Unit,
    onCall: (String) -> Unit
) {
    var showOtpDialog by remember { mutableStateOf(false) }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active Job",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                
                StatusBadge(status = booking.status)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Customer Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(AccentBlue.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = AccentBlue
                    )
                }
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = booking.customerName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = booking.skill,
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                }
                
                // Call Button
                IconButton(
                    onClick = { onCall(booking.customerPhone) },
                    modifier = Modifier
                        .size(44.dp)
                        .background(OnlineGreen.copy(alpha = 0.2f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Call",
                        tint = OnlineGreen
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Location
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceElevated)
                    .clickable { 
                        onNavigate(
                            booking.pickupLocation.latitude, 
                            booking.pickupLocation.longitude
                        ) 
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = AccentOrange
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = booking.address.ifEmpty { booking.pickupLocation.area },
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
                Icon(
                    imageVector = Icons.Default.Navigation,
                    contentDescription = "Navigate",
                    tint = AccentBlue
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Estimated Earning
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Estimated: ",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.6f)
                )
                Text(
                    text = "₹${booking.estimatedWage.toInt()}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnlineGreen
                )
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // Action Buttons based on status
            when (booking.status) {
                BookingStatus.ACCEPTED -> {
                    ActionButton(
                        text = "I'm on the way",
                        icon = Icons.Default.DirectionsCar,
                        color = AccentBlue,
                        onClick = onEnRoute
                    )
                }
                BookingStatus.EN_ROUTE -> {
                    ActionButton(
                        text = "I've arrived",
                        icon = Icons.Default.Place,
                        color = AccentOrange,
                        onClick = onArrived
                    )
                }
                BookingStatus.ARRIVED -> {
                    ActionButton(
                        text = "Enter OTP to Start Work",
                        icon = Icons.Default.Lock,
                        color = AccentPurple,
                        onClick = { showOtpDialog = true }
                    )
                }
                BookingStatus.IN_PROGRESS -> {
                    ActionButton(
                        text = "Complete Job",
                        icon = Icons.Default.CheckCircle,
                        color = OnlineGreen,
                        onClick = onComplete
                    )
                }
                else -> {}
            }
        }
    }
    
    // OTP Dialog
    if (showOtpDialog) {
        OtpVerificationDialog(
            onVerify = { otp ->
                onVerifyOtp(otp)
                showOtpDialog = false
            },
            onDismiss = { showOtpDialog = false }
        )
    }
}

@Composable
private fun StatusBadge(status: BookingStatus) {
    val (color, text) = when (status) {
        BookingStatus.ACCEPTED -> AccentBlue to "Accepted"
        BookingStatus.EN_ROUTE -> AccentOrange to "En Route"
        BookingStatus.ARRIVED -> AccentPurple to "Arrived"
        BookingStatus.IN_PROGRESS -> OnlineGreen to "In Progress"
        else -> Color.Gray to status.name
    }
    
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = color.copy(alpha = 0.2f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = color
        )
    }
}

@Composable
private fun ActionButton(
    text: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// ═══════════════════════════════════════════════════════════════════
// EARNINGS DASHBOARD
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun EarningsDashboard(earnings: EarningsSummary) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = "Earnings",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                EarningItem(
                    label = "Today",
                    amount = earnings.todayEarnings,
                    jobs = earnings.todayJobs,
                    color = OnlineGreen
                )
                
                VerticalDivider()
                
                EarningItem(
                    label = "This Week",
                    amount = earnings.weekEarnings,
                    jobs = earnings.weekJobs,
                    color = AccentBlue
                )
                
                VerticalDivider()
                
                EarningItem(
                    label = "This Month",
                    amount = earnings.monthEarnings,
                    jobs = earnings.monthJobs,
                    color = PrimaryBlue
                )
            }
        }
    }
}

@Composable
private fun EarningItem(
    label: String,
    amount: Double,
    jobs: Int,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = TextLight
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "₹${amount.toInt()}",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = "$jobs jobs",
            fontSize = 11.sp,
            color = TextLight
        )
    }
}

@Composable
private fun VerticalDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(50.dp)
            .background(TextLight.copy(alpha = 0.3f))
    )
}

// ═══════════════════════════════════════════════════════════════════
// QUICK STATS
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun QuickStatsGrid(worker: WorkerCompanion?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.Star,
            value = String.format("%.1f", worker?.rating ?: 0.0),
            label = "Rating",
            color = AccentYellow
        )
        
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.WorkHistory,
            value = "${worker?.totalJobsCompleted ?: 0}",
            label = "Jobs Done",
            color = AccentBlue
        )
        
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.ThumbUp,
            value = "${worker?.totalReviews ?: 0}",
            label = "Reviews",
            color = PrimaryBlue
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
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = TextLight
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════
// RATING FOOTER
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun RatingFooter(
    rating: Double,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = CardWhite,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // Star icons (5 stars)
            repeat(5) { index ->
                val filled = index < rating.toInt()
                val halfFilled = index == rating.toInt() && (rating - rating.toInt()) >= 0.5
                
                Icon(
                    imageVector = when {
                        filled -> Icons.Default.Star
                        halfFilled -> Icons.Default.StarHalf
                        else -> Icons.Default.StarOutline
                    },
                    contentDescription = null,
                    tint = AccentYellow,
                    modifier = Modifier.size(32.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Rating text
            Text(
                text = String.format("%.1f", rating),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
        }
    }
}
