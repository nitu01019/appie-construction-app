package com.relo.appie.presentation.ui.location

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import com.relo.appie.data.location.DistanceResult
import com.relo.appie.domain.model.CompanionLocation
import com.relo.appie.domain.model.WorkerAvailability

/**
 * Companion Map Screen - Shows live locations of all companions on Google Maps
 * Managers can see real-time positions of their team members
 * Features: Real-time tracking, distance calculation, directions navigation
 * 
 * NEW: "Track Location" button opens OnDemandWorkerTrackingScreen for 3-minute live tracking
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanionMapScreen(
    onNavigateBack: () -> Unit,
    onTrackWorkerLocation: (workerId: String, workerName: String) -> Unit = { _, _ -> },
    viewModel: CompanionMapViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    
    // Camera position state
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(uiState.defaultLocation, 12f)
    }
    
    // Track manager's location for distance calculations
    val mapProperties = remember {
        mutableStateOf(
            MapProperties(
                isMyLocationEnabled = true,
                mapType = MapType.NORMAL
            )
        )
    }
    
    // Update manager location when camera moves (approximate from map center)
    LaunchedEffect(cameraPositionState.position) {
        viewModel.updateManagerLocation(cameraPositionState.position.target)
    }
    
    // Update camera when default location changes
    LaunchedEffect(uiState.defaultLocation) {
        if (!uiState.isLoading && uiState.companions.isNotEmpty()) {
            cameraPositionState.position = CameraPosition.fromLatLngZoom(uiState.defaultLocation, 12f)
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text("Companion Locations", fontWeight = FontWeight.Bold)
                        Text(
                            "${viewModel.getOnlineCompanionsCount()} online • ${viewModel.getCompanionsWithLocationCount()} tracked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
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
            // 🚀 OPTIMIZED Google Map - Hardware accelerated with smooth scrolling
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                properties = mapProperties.value,
                uiSettings = remember {
                    MapUiSettings(
                        zoomControlsEnabled = true,
                        myLocationButtonEnabled = true,
                        mapToolbarEnabled = false, // Disabled for faster response
                        compassEnabled = true,
                        scrollGesturesEnabled = true,
                        scrollGesturesEnabledDuringRotateOrZoom = true,
                        zoomGesturesEnabled = true,
                        tiltGesturesEnabled = true,
                        rotationGesturesEnabled = true
                    )
                }
            ) {
                // Add markers for each companion
                uiState.companions.filter { it.hasValidLocation() }.forEach { companion ->
                    val position = LatLng(companion.latitude, companion.longitude)
                    val markerColor = when {
                        companion.isCheckedIn -> BitmapDescriptorFactory.HUE_GREEN
                        companion.availability == WorkerAvailability.AVAILABLE -> BitmapDescriptorFactory.HUE_AZURE
                        else -> BitmapDescriptorFactory.HUE_RED
                    }
                    
                    // Get distance info for this companion
                    val companionWithDistance = viewModel.getCompanionWithDistance(companion.companionId)
                    val distanceText = companionWithDistance?.distanceToManager?.formattedDistance ?: ""
                    
                    Marker(
                        state = MarkerState(position = position),
                        title = companion.companionName,
                        snippet = buildString {
                            append(companion.getDisplayAddress())
                            if (distanceText.isNotEmpty()) {
                                append(" • $distanceText away")
                            }
                            append(" • ${companion.getLastUpdatedText()}")
                        },
                        icon = BitmapDescriptorFactory.defaultMarker(markerColor),
                        onClick = {
                            viewModel.selectCompanion(companion)
                            false // Return false to show info window
                        }
                    )
                }
                
                // Add markers for project sites
                uiState.projects.filter { it.latitude != 0.0 && it.longitude != 0.0 }.forEach { project ->
                    val position = LatLng(project.latitude, project.longitude)
                    Marker(
                        state = MarkerState(position = position),
                        title = "📍 ${project.name}",
                        snippet = "Project Site",
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE)
                    )
                }
            }
            
            // 🚀 FAST LOADING - Skeleton + Progress indicator
            if (uiState.isLoading) {
                // Show skeleton map placeholder for instant feedback
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFE8E8E8)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        // Pulsing location icon
                        val infiniteTransition = rememberInfiniteTransition(label = "loading")
                        val alpha by infiniteTransition.animateFloat(
                            initialValue = 0.3f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(800),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "pulse"
                        )
                        
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier
                                .size(64.dp)
                                .alpha(alpha),
                            tint = Color(0xFF1976D2)
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text(
                            "Loading map...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0xFF666666)
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF1976D2)
                        )
                    }
                }
            }
            
            // Error message
            uiState.error?.let { error ->
                Card(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = error,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            
            // Companion chips at bottom
            CompanionChipsRow(
                companions = uiState.companions,
                selectedCompanion = uiState.selectedCompanion,
                onCompanionClick = { companion ->
                    viewModel.selectCompanion(companion)
                    if (companion.hasValidLocation()) {
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(
                            LatLng(companion.latitude, companion.longitude),
                            15f
                        )
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            )
            
            // Selected companion detail card
            AnimatedVisibility(
                visible = uiState.selectedCompanion != null,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                uiState.selectedCompanion?.let { companion ->
                    val companionWithDistance = viewModel.getCompanionWithDistance(companion.companionId)
                    CompanionDetailCard(
                        companion = companion,
                        distance = uiState.selectedCompanionDistance,
                        nearestProject = companionWithDistance?.nearestProject,
                        onDismiss = { viewModel.clearSelection() },
                        onNavigate = { lat, lon ->
                            openGoogleMapsNavigation(context, lat, lon)
                        },
                        onCall = { phone ->
                            openDialer(context, phone)
                        },
                        onTrackLocation = { workerId, workerName ->
                            // Navigate to On-Demand tracking screen (3 min session)
                            onTrackWorkerLocation(workerId, workerName)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                }
            }
            
            // Legend
            MapLegend(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            )
        }
    }
}

/**
 * Horizontal scrollable chips showing all companions
 */
@Composable
private fun CompanionChipsRow(
    companions: List<CompanionLocation>,
    selectedCompanion: CompanionLocation?,
    onCompanionClick: (CompanionLocation) -> Unit,
    modifier: Modifier = Modifier
) {
    if (companions.isEmpty()) return
    
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        items(companions) { companion ->
            CompanionChip(
                companion = companion,
                isSelected = companion.companionId == selectedCompanion?.companionId,
                onClick = { onCompanionClick(companion) }
            )
        }
    }
}

/**
 * Individual companion chip
 */
@Composable
private fun CompanionChip(
    companion: CompanionLocation,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        companion.isCheckedIn -> Color(0xFF4CAF50).copy(alpha = 0.2f)
        else -> MaterialTheme.colorScheme.surface
    }
    
    val statusColor = when {
        companion.isCheckedIn -> Color(0xFF4CAF50)
        companion.availability == WorkerAvailability.AVAILABLE -> Color(0xFF2196F3)
        else -> Color(0xFFE91E63)
    }
    
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = backgroundColor,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Profile photo with status indicator
            Box {
                if (companion.profilePhoto.isNotEmpty()) {
                    AsyncImage(
                        model = companion.profilePhoto,
                        contentDescription = companion.companionName,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = companion.companionName.firstOrNull()?.uppercase() ?: "?",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                
                // Status dot
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                        .align(Alignment.BottomEnd)
                )
            }
            
            Column {
                Text(
                    text = companion.companionName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (companion.hasValidLocation()) companion.getLastUpdatedText() else "No location",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
}

/**
 * Detailed card showing selected companion info with distance and navigation
 * Includes "Track Location" button for on-demand live tracking (3 min max)
 */
@Composable
private fun CompanionDetailCard(
    companion: CompanionLocation,
    distance: DistanceResult?,
    nearestProject: NearestProjectInfo?,
    onDismiss: () -> Unit,
    onNavigate: (Double, Double) -> Unit,
    onCall: (String) -> Unit,
    onTrackLocation: (workerId: String, workerName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Profile photo
                    if (companion.profilePhoto.isNotEmpty()) {
                        AsyncImage(
                            model = companion.profilePhoto,
                            contentDescription = companion.companionName,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = companion.companionName.firstOrNull()?.uppercase() ?: "?",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    
                    Column {
                        Text(
                            text = companion.companionName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = companion.phone,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
                
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Distance and ETA Section (NEW)
            distance?.let { dist ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        // Distance
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = dist.formattedDistance,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Distance",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        
                        // Divider
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(40.dp)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                        )
                        
                        // ETA Driving
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = dist.etaDriving.formatted,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "🚗 By Car",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        
                        // Divider
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(40.dp)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                        )
                        
                        // Direction
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = dist.direction,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = "Direction",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(12.dp))
            }
            
            // Nearest Project Section (NEW)
            nearestProject?.let { project ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Business,
                        contentDescription = null,
                        tint = Color(0xFFFF9800),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Nearest: ${project.projectName} (${project.distance.formattedDistance})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            // Location and Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StatusChip(
                    icon = Icons.Default.LocationOn,
                    text = companion.getDisplayAddress(),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StatusChip(
                    icon = if (companion.isCheckedIn) Icons.Default.CheckCircle else Icons.Default.Cancel,
                    text = if (companion.isCheckedIn) "Checked In" else "Not Checked In",
                    color = if (companion.isCheckedIn) Color(0xFF4CAF50) else Color(0xFFE91E63)
                )
                
                StatusChip(
                    icon = Icons.Default.AccessTime,
                    text = "Updated ${companion.getLastUpdatedText()}",
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            
            if (companion.skill.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                StatusChip(
                    icon = Icons.Default.Work,
                    text = companion.skill,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // ═══════════════════════════════════════════════════════════════════════
            // TRACK LOCATION BUTTON - On-Demand Live Tracking (3 min max)
            // ═══════════════════════════════════════════════════════════════════════
            Button(
                onClick = { 
                    onTrackLocation(companion.companionId, companion.companionName)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF5722) // Orange - stands out
                ),
                enabled = companion.isCheckedIn // Only track if checked in
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (companion.isCheckedIn) "Track Live Location (3 min)" else "Worker Not Checked In",
                    fontWeight = FontWeight.Bold
                )
            }
            
            if (companion.isCheckedIn) {
                Text(
                    text = "📍 Fetches fresh GPS every 30 sec • Auto-closes after 3 min",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Action Buttons (Navigation & Call)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Navigate Button
                Button(
                    onClick = { 
                        if (companion.hasValidLocation()) {
                            onNavigate(companion.latitude, companion.longitude)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4285F4)
                    ),
                    enabled = companion.hasValidLocation()
                ) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Directions")
                }
                
                // Call Button
                Button(
                    onClick = { 
                        if (companion.phone.isNotEmpty()) {
                            onCall(companion.phone)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4CAF50)
                    ),
                    enabled = companion.phone.isNotEmpty()
                ) {
                    Icon(
                        imageVector = Icons.Default.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Call")
                }
            }
        }
    }
}

/**
 * Status chip component
 */
@Composable
private fun StatusChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = color
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
        )
    }
}

/**
 * Map legend showing marker colors
 */
@Composable
private fun MapLegend(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
        )
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LegendItem(color = Color(0xFF4CAF50), text = "Checked In")
            LegendItem(color = Color(0xFF2196F3), text = "Available")
            LegendItem(color = Color(0xFFE91E63), text = "Offline")
        }
    }
}

/**
 * Individual legend item
 */
@Composable
private fun LegendItem(color: Color, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// HELPER FUNCTIONS - Navigation & Communication
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Open Google Maps with navigation to the specified coordinates
 * Falls back to browser if Google Maps is not installed
 */
private fun openGoogleMapsNavigation(context: Context, latitude: Double, longitude: Double) {
    try {
        // Try Google Maps app first
        val gmmIntentUri = Uri.parse("google.navigation:q=$latitude,$longitude&mode=d")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        
        if (mapIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(mapIntent)
        } else {
            // Fallback to browser
            val browserUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude&travelmode=driving")
            context.startActivity(Intent(Intent.ACTION_VIEW, browserUri))
        }
    } catch (e: Exception) {
        android.util.Log.e("CompanionMapScreen", "Failed to open navigation: ${e.message}")
    }
}

/**
 * Open phone dialer with the specified number
 */
private fun openDialer(context: Context, phoneNumber: String) {
    try {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:$phoneNumber")
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        android.util.Log.e("CompanionMapScreen", "Failed to open dialer: ${e.message}")
    }
}
