package com.relo.appie.presentation.ui.location

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.delay

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ON-DEMAND WORKER TRACKING SCREEN
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * This screen shows the LIVE location of a SPECIFIC worker when manager requests.
 * 
 * KEY BEHAVIOR:
 * - Manager clicks "Track Location" on a worker → Opens this screen
 * - Triggers location request to worker's device
 * - Worker fetches FRESH GPS and sends to Firestore (every 30 sec)
 * - After 3 MINUTES → Page AUTO-CLOSES (navigates back)
 * - Manager must reopen to track again
 * 
 * NO UNLIMITED TRACKING - Only 3 minutes max per session!
 * NO CONTINUOUS FIRESTORE - Only ~6 writes per session (30 sec × 6 = 3 min)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnDemandWorkerTrackingScreen(
    workerId: String,
    workerName: String,
    onNavigateBack: () -> Unit,
    viewModel: OnDemandWorkerTrackingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    
    // Start tracking when screen opens
    LaunchedEffect(workerId) {
        viewModel.startTrackingWorker(workerId)
    }
    
    // AUTO-CLOSE after 3 minutes timeout
    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) {
            // Show timeout message briefly, then navigate back
            delay(2000) // Show message for 2 seconds
            onNavigateBack()
        }
    }
    
    // Cleanup when leaving screen
    DisposableEffect(workerId) {
        onDispose {
            viewModel.stopTrackingWorker(workerId)
        }
    }
    
    // Camera position state
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            uiState.workerLocation ?: LatLng(20.5937, 78.9629), // Default: India center
            16f
        )
    }
    
    // Update camera when location changes
    LaunchedEffect(uiState.workerLocation) {
        uiState.workerLocation?.let { location ->
            cameraPositionState.position = CameraPosition.fromLatLngZoom(location, 16f)
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Tracking: $workerName", fontWeight = FontWeight.Bold)
                        // Show remaining time
                        if (uiState.remainingTimeSeconds > 0) {
                            Text(
                                "Auto-close in ${uiState.remainingTimeSeconds / 60}:${String.format("%02d", uiState.remainingTimeSeconds % 60)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.remainingTimeSeconds < 30) 
                                    MaterialTheme.colorScheme.error 
                                else 
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                // Session expired - show timeout message
                uiState.sessionExpired -> {
                    SessionExpiredOverlay()
                }
                
                // Loading state
                uiState.isLoading -> {
                    LoadingOverlay(workerName = workerName)
                }
                
                // Error state
                uiState.error != null -> {
                    ErrorOverlay(
                        error = uiState.error!!,
                        onRetry = { viewModel.startTrackingWorker(workerId) }
                    )
                }
                
                // Location available - show map
                uiState.workerLocation != null -> {
                    // Google Map
                    GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState,
                        properties = MapProperties(mapType = MapType.NORMAL),
                        uiSettings = MapUiSettings(
                            zoomControlsEnabled = true,
                            myLocationButtonEnabled = false
                        )
                    ) {
                        // Worker marker
                        uiState.workerLocation?.let { location ->
                            Marker(
                                state = MarkerState(position = location),
                                title = workerName,
                                snippet = "Last updated: ${uiState.lastUpdateTime}"
                            )
                        }
                    }
                    
                    // Info card at bottom
                    LocationInfoCard(
                        workerName = workerName,
                        address = uiState.address,
                        accuracy = uiState.accuracy,
                        lastUpdateTime = uiState.lastUpdateTime,
                        remainingTime = uiState.remainingTimeSeconds,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                    )
                }
                
                // Waiting for location
                else -> {
                    WaitingForLocationOverlay(workerName = workerName)
                }
            }
        }
    }
}

@Composable
private fun SessionExpiredOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                Icons.Default.Timer,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                "Session Expired",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "3-minute tracking limit reached.\nReturning to previous screen...",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            CircularProgressIndicator(
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

@Composable
private fun LoadingOverlay(workerName: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator()
            Text(
                "Requesting location from $workerName...",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                "Worker's device is fetching GPS",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun WaitingForLocationOverlay(workerName: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator()
            Text(
                "Waiting for $workerName's location...",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun ErrorOverlay(error: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                Icons.Default.Error,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                "Could not get location",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            Button(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}

@Composable
private fun LocationInfoCard(
    workerName: String,
    address: String,
    accuracy: Float,
    lastUpdateTime: String,
    remainingTime: Int,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Worker name with online indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color.Green)
                )
                Text(
                    workerName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            
            // Address
            if (address.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
            
            Divider()
            
            // Stats row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Accuracy
                Column {
                    Text(
                        "Accuracy",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Text(
                        "${accuracy.toInt()}m",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                
                // Last update
                Column {
                    Text(
                        "Updated",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Text(
                        lastUpdateTime,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                
                // Time remaining
                Column {
                    Text(
                        "Time Left",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Text(
                        "${remainingTime / 60}:${String.format("%02d", remainingTime % 60)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (remainingTime < 30) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
