package com.relo.appie.presentation.ui.worker

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.google.android.gms.location.LocationServices
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.SkillCategory
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.worker.AvailabilityStatus
import com.relo.appie.domain.model.worker.WorkerProfile
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale

// Colors
private val BgDark = Color(0xFF0F111A)
private val CardBg = Color(0xFF1A1D2E)
private val PrimaryBlue = Color(0xFF1976D2)
private val PrimaryPurple = Color(0xFF8E2DE2)
private val GreenSuccess = Color(0xFF4CAF50)

// Screen states
private enum class SetupState {
    CHECKING_PERMISSION,
    FETCHING_LOCATION,
    LOCATION_FETCHED,
    PROFILE_FORM
}

/**
 * Worker Profile Setup Screen - Premium Design
 * 
 * Flow:
 * 1. Check location permission → request if needed
 * 2. Fetch location with nice animation
 * 3. Show fetched location with confirmation
 * 4. Show profile form with photo upload
 */
@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerProfileSetupScreen(
    phone: String,
    onProfileCreated: (WorkerProfile) -> Unit,
    onBack: () -> Unit,
    viewModel: WorkerNetworkViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saveState by viewModel.saveProfileState.collectAsStateWithLifecycle()
    
    // State
    var setupState by remember { mutableStateOf(SetupState.CHECKING_PERMISSION) }
    var fetchedLocation by remember { mutableStateOf<Location?>(null) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showEnableGpsDialog by remember { mutableStateOf(false) }
    
    // Form state
    var name by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var selectedSkill by remember { mutableStateOf(SkillCategory.HELPER) }
    var experience by remember { mutableStateOf("") }
    var dailyWage by remember { mutableStateOf("") }
    var showSkillPicker by remember { mutableStateOf(false) }
    
    // Location permission launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            setupState = SetupState.FETCHING_LOCATION
            scope.launch {
                fetchedLocation = fetchLocation(context)
                setupState = SetupState.LOCATION_FETCHED
            }
        } else {
            showLocationDialog = true
        }
    }
    
    // Check permission on launch
    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        
        if (hasPermission) {
            // Check if GPS is enabled
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                setupState = SetupState.FETCHING_LOCATION
                scope.launch {
                    fetchedLocation = fetchLocation(context)
                    setupState = SetupState.LOCATION_FETCHED
                }
            } else {
                showEnableGpsDialog = true
            }
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    
    // Handle save success
    LaunchedEffect(saveState) {
        if (saveState is UiState.Success) {
            onProfileCreated((saveState as UiState.Success).data)
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .statusBarsPadding()
            .imePadding()
    ) {
        when (setupState) {
            SetupState.CHECKING_PERMISSION -> {
                // Just show loading while checking
                LocationFetchingScreen()
            }
            
            SetupState.FETCHING_LOCATION -> {
                LocationFetchingScreen()
            }
            
            SetupState.LOCATION_FETCHED -> {
                LocationFetchedScreen(
                    location = fetchedLocation,
                    onContinue = { setupState = SetupState.PROFILE_FORM }
                )
            }
            
            SetupState.PROFILE_FORM -> {
                ProfileFormScreen(
                    name = name,
                    onNameChange = { name = it },
                    phoneNumber = phoneNumber,
                    onPhoneChange = { phoneNumber = it.filter { c -> c.isDigit() }.take(10) },
                    selectedSkill = selectedSkill,
                    onSkillClick = { showSkillPicker = true },
                    experience = experience,
                    onExperienceChange = { experience = it },
                    dailyWage = dailyWage,
                    onDailyWageChange = { dailyWage = it.filter { c -> c.isDigit() } },
                    location = fetchedLocation,
                    isLoading = saveState is UiState.Loading,
                    error = (saveState as? UiState.Error)?.message,
                    onBack = onBack,
                    onSave = {
                        // Generate professional bio automatically
                        val generatedBio = com.relo.appie.util.WorkerBioGenerator.generateBio(
                            skill = selectedSkill,
                            experience = experience.trim(),
                            name = name.trim()
                        )
                        
                        // Generate unique login code: last 4 digits + @ + 3 random chars
                        val phoneLast4 = phoneNumber.takeLast(4)
                        val randomChars = (1..3).map { 
                            "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".random() 
                        }.joinToString("")
                        val loginCode = "$phoneLast4@$randomChars"
                        
                        val profile = WorkerProfile(
                            name = name.trim(),
                            phone = phoneNumber.trim(),
                            photo = "",  // Photo is captured separately in selfie screen
                            skill = selectedSkill,
                            experience = experience.trim(),
                            bio = generatedBio,
                            dailyWage = dailyWage.toDoubleOrNull() ?: 0.0,
                            location = fetchedLocation ?: Location(),
                            availability = AvailabilityStatus.AVAILABLE,
                            isVerified = true,
                            loginCode = loginCode
                        )
                        viewModel.saveProfile(profile)
                    }
                )
            }
        }
    }
    
    // Skill Picker Dialog
    if (showSkillPicker) {
        AlertDialog(
            onDismissRequest = { showSkillPicker = false },
            containerColor = CardBg,
            title = { 
                Text("Select Your Skill", color = Color.White, fontWeight = FontWeight.Bold) 
            },
            text = {
                Column {
                    listOf(
                        SkillCategory.MASON to "Mason (राजमिस्त्री)",
                        SkillCategory.CARPENTER to "Carpenter (बढ़ई)",
                        SkillCategory.ELECTRICIAN to "Electrician (बिजली मिस्त्री)",
                        SkillCategory.PLUMBER to "Plumber (प्लंबर)",
                        SkillCategory.PAINTER to "Painter (पेंटर)",
                        SkillCategory.HELPER to "Helper (मजदूर)",
                        SkillCategory.DRIVER to "Driver (ड्राइवर)",
                        SkillCategory.LOADER to "Loader (लोडर)"
                    ).forEach { (skill, label) ->
                        TextButton(
                            onClick = {
                                selectedSkill = skill
                                showSkillPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                label,
                                color = if (skill == selectedSkill) PrimaryBlue else Color.White,
                                fontWeight = if (skill == selectedSkill) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
    
    // Location permission denied dialog
    if (showLocationDialog) {
        AlertDialog(
            onDismissRequest = { showLocationDialog = false },
            containerColor = CardBg,
            title = { Text("Location Required", color = Color.White) },
            text = { 
                Text(
                    "We need your location to help hirers find you nearby. Please enable location permission in settings.",
                    color = Color.White.copy(alpha = 0.8f)
                ) 
            },
            confirmButton = {
                TextButton(onClick = {
                    showLocationDialog = false
                    // Open app settings
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }) {
                    Text("Open Settings", color = PrimaryBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    showLocationDialog = false
                    setupState = SetupState.PROFILE_FORM
                }) {
                    Text("Skip", color = Color.Gray)
                }
            }
        )
    }
    
    // Enable GPS dialog
    if (showEnableGpsDialog) {
        AlertDialog(
            onDismissRequest = { showEnableGpsDialog = false },
            containerColor = CardBg,
            title = { Text("Enable GPS", color = Color.White) },
            text = { 
                Text(
                    "Please enable GPS to fetch your location automatically.",
                    color = Color.White.copy(alpha = 0.8f)
                ) 
            },
            confirmButton = {
                TextButton(onClick = {
                    showEnableGpsDialog = false
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }) {
                    Text("Enable GPS", color = PrimaryBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    showEnableGpsDialog = false
                    setupState = SetupState.PROFILE_FORM
                }) {
                    Text("Skip", color = Color.Gray)
                }
            }
        )
    }
}

/**
 * Location Fetching Screen - Shows animated location pin
 */
@Composable
private fun LocationFetchingScreen() {
    val infiniteTransition = rememberInfiniteTransition(label = "location")
    val bounce by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bounce"
    )
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Location pin with animation
            Box(
                modifier = Modifier.offset(y = (-bounce).dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = PrimaryPurple,
                    modifier = Modifier.size(64.dp)
                )
            }
            
            // Pin shadow
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(8.dp)
                    .background(
                        Color.Black.copy(alpha = 0.1f),
                        shape = CircleShape
                    )
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Text(
                "Fetching your location...",
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = Color.Black
            )
        }
    }
}

/**
 * Location Fetched Screen - Shows confirmed location
 */
@Composable
private fun LocationFetchedScreen(
    location: Location?,
    onContinue: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            // Success checkmark in location pin style
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(GreenSuccess, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
            
            // Pin point below
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(16.dp)
                    .background(GreenSuccess)
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                "Delivering service at",
                fontSize = 16.sp,
                color = GreenSuccess,
                fontWeight = FontWeight.Medium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                location?.area?.ifBlank { location.city } ?: "Your Location",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                textAlign = TextAlign.Center
            )
            
            Text(
                "${location?.area ?: ""}, ${location?.city ?: ""}".trim(',', ' '),
                fontSize = 14.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(48.dp))
            
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess)
            ) {
                Text("Continue", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Profile Form Screen - Enter profile details
 */
@Composable
private fun ProfileFormScreen(
    name: String,
    onNameChange: (String) -> Unit,
    phoneNumber: String,
    onPhoneChange: (String) -> Unit,
    selectedSkill: SkillCategory,
    onSkillClick: () -> Unit,
    experience: String,
    onExperienceChange: (String) -> Unit,
    dailyWage: String,
    onDailyWageChange: (String) -> Unit,
    location: Location?,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSave: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .statusBarsPadding()
            .imePadding()
    ) {
        // Header with back button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
            ) {
                Icon(Icons.Default.ArrowBack, "Back")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "Create Profile",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            
            // Location Card
            if (location != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = GreenSuccess.copy(alpha = 0.1f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = GreenSuccess,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                location.area.ifBlank { location.city },
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                location.city,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
            
            // Form Fields
            ProfileTextField(
                value = name,
                onValueChange = onNameChange,
                label = "Your Name",
                icon = Icons.Default.Person
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Phone Number Field
            ProfileTextField(
                value = phoneNumber,
                onValueChange = onPhoneChange,
                label = "Phone Number",
                placeholder = "10 digit mobile number",
                prefix = "+91 ",
                keyboardType = KeyboardType.Phone,
                icon = Icons.Default.Phone
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Skill Selector
            @OptIn(ExperimentalMaterial3Api::class)
            Card(
                onClick = onSkillClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Work, null, tint = PrimaryBlue)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Your Skill", fontSize = 12.sp, color = Color.Gray)
                        Text(
                            selectedSkill.displayName(),
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Icon(Icons.Default.ArrowDropDown, null, tint = Color.White)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            ProfileTextField(
                value = experience,
                onValueChange = onExperienceChange,
                label = "Experience",
                placeholder = "e.g., 2 years",
                icon = Icons.Default.Timeline
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            ProfileTextField(
                value = dailyWage,
                onValueChange = onDailyWageChange,
                label = "Expected Daily Wage",
                prefix = "₹",
                keyboardType = KeyboardType.Number,
                icon = Icons.Default.CurrencyRupee
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Error message
            if (error != null) {
                Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }
            
            // Save Button
            val context = LocalContext.current
            Button(
                onClick = {
                    if (name.isBlank()) {
                        Toast.makeText(context, "Please enter your name", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (phoneNumber.length != 10) {
                        Toast.makeText(context, "Please enter valid 10-digit phone number", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onSave()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Text("Create Profile", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ProfileTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    prefix: String = "",
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = Color.Gray) },
        placeholder = if (placeholder.isNotBlank()) {{ Text(placeholder, color = Color.Gray) }} else null,
        prefix = if (prefix.isNotBlank()) {{ Text(prefix, color = Color.White) }} else null,
        leadingIcon = { Icon(icon, null, tint = PrimaryBlue) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
            focusedBorderColor = PrimaryBlue,
            unfocusedContainerColor = CardBg,
            focusedContainerColor = CardBg,
            unfocusedTextColor = Color.White,
            focusedTextColor = Color.White
        )
    )
}

/**
 * Fast location fetching - tries last known location first (instant),
 * falls back to fresh GPS with 5 second timeout
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@SuppressLint("MissingPermission")
private suspend fun fetchLocation(context: Context): Location {
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    
    // Step 1: Try last known location first (INSTANT)
    val lastKnown = try {
        locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: locationManager.getLastKnownLocation(LocationManager.FUSED_PROVIDER)
    } catch (e: Exception) {
        null
    }
    
    if (lastKnown != null) {
        android.util.Log.d("LocationFetch", "✅ Using last known location (instant)")
        return reverseGeocode(context, lastKnown.latitude, lastKnown.longitude)
    }
    
    android.util.Log.d("LocationFetch", "⏳ No cached location, requesting fresh...")
    
    // Step 2: Request fresh location with SHORT timeout (5 seconds)
    return kotlinx.coroutines.withTimeoutOrNull(5000L) {
        kotlinx.coroutines.suspendCancellableCoroutine<Location> { continuation ->
            val provider = when {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                else -> null
            }
            
            if (provider == null) {
                continuation.resume(Location()) {}
                return@suspendCancellableCoroutine
            }
            
            var isResumed = false
            
            val locationListener = object : android.location.LocationListener {
                override fun onLocationChanged(location: android.location.Location) {
                    if (isResumed) return
                    isResumed = true
                    locationManager.removeUpdates(this)
                    
                    val result = reverseGeocode(context, location.latitude, location.longitude)
                    continuation.resume(result) {}
                }
                
                @Deprecated("Deprecated in Android")
                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            
            try {
                locationManager.requestLocationUpdates(
                    provider,
                    0L,
                    0f,
                    locationListener,
                    android.os.Looper.getMainLooper()
                )
            } catch (e: Exception) {
                if (!isResumed) {
                    isResumed = true
                    continuation.resume(Location()) {}
                }
            }
            
            continuation.invokeOnCancellation {
                locationManager.removeUpdates(locationListener)
            }
        }
    } ?: Location()
}

/**
 * Reverse geocode coordinates to city/area names
 */
private fun reverseGeocode(context: Context, latitude: Double, longitude: Double): Location {
    return try {
        val geocoder = Geocoder(context, Locale.getDefault())
        @Suppress("DEPRECATION")
        val addresses = geocoder.getFromLocation(latitude, longitude, 1)
        
        if (!addresses.isNullOrEmpty()) {
            val addr = addresses[0]
            Location(
                city = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: "",
                area = addr.subLocality ?: addr.thoroughfare ?: addr.featureName ?: "",
                latitude = latitude,
                longitude = longitude
            )
        } else {
            Location(
                city = "%.4f".format(latitude),
                area = "%.4f".format(longitude),
                latitude = latitude,
                longitude = longitude
            )
        }
    } catch (e: Exception) {
        Location(
            city = "%.4f".format(latitude),
            area = "%.4f".format(longitude),
            latitude = latitude,
            longitude = longitude
        )
    }
}

