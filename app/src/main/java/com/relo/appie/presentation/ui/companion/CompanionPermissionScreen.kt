package com.relo.appie.presentation.ui.companion

import android.Manifest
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import com.relo.appie.util.PermissionManager

private val PrimaryBlue = Color(0xFF1A237E)
private val AccentGreen = Color(0xFF22C55E)
private val AccentRed = Color(0xFFEF4444)
private val TextDark = Color(0xFF1F2937)
private val TextGray = Color(0xFF6B7280)

/**
 * Permission Screen - Shown after OTP success
 * 
 * AUTO-SKIPS if permissions were already granted at app startup.
 * Only shows UI if permissions are missing.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CompanionPermissionScreen(
    onAllPermissionsGranted: () -> Unit
) {
    val context = LocalContext.current
    
    // Permission states
    val locationPermission = rememberPermissionState(Manifest.permission.ACCESS_FINE_LOCATION)
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)
    
    val locationGranted = locationPermission.status.isGranted
    val cameraGranted = cameraPermission.status.isGranted
    
    // AUTO-SKIP: If permissions already granted (from app startup), skip this screen immediately
    LaunchedEffect(Unit) {
        if (PermissionManager.hasCameraPermission(context) && 
            PermissionManager.hasLocationPermission(context)) {
            onAllPermissionsGranted()
            return@LaunchedEffect
        }
    }
    
    // Also check when permission states update
    LaunchedEffect(locationGranted, cameraGranted) {
        if (locationGranted && cameraGranted) {
            onAllPermissionsGranted()
        }
    }
    
    Scaffold(
        containerColor = Color.White
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(40.dp))
            
            // Success Icon
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(AccentGreen, Color(0xFF16A34A))
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                text = "Login Successful!",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
            
            Text(
                text = "Grant permissions to continue",
                fontSize = 16.sp,
                color = TextGray
            )
            
            Spacer(modifier = Modifier.height(48.dp))
            
            // Permission Cards
            PermissionCard(
                icon = Icons.Default.LocationOn,
                title = "Location Permission",
                description = "Required to record your check-in/out location",
                isGranted = locationGranted,
                isPending = !locationGranted && !cameraGranted,
                showRationale = locationPermission.status.shouldShowRationale,
                onRequestPermission = {
                    locationPermission.launchPermissionRequest()
                }
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            PermissionCard(
                icon = Icons.Default.CameraAlt,
                title = "Camera Permission",
                description = "Required to capture attendance photo",
                isGranted = cameraGranted,
                isPending = locationGranted && !cameraGranted,
                showRationale = cameraPermission.status.shouldShowRationale,
                onRequestPermission = {
                    cameraPermission.launchPermissionRequest()
                }
            )
            
            Spacer(modifier = Modifier.weight(1f))
            
            // Status message
            if (!locationGranted || !cameraGranted) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFFEF3C7)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Camera and Location are required for attendance. Please grant both permissions to continue.",
                            fontSize = 14.sp,
                            color = Color(0xFF92400E)
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Continue button (only enabled when all granted)
            Button(
                onClick = onAllPermissionsGranted,
                enabled = locationGranted && cameraGranted,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                    disabledContainerColor = Color(0xFFE5E7EB)
                )
            ) {
                if (locationGranted && cameraGranted) {
                    Icon(Icons.Default.ArrowForward, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Continue to Dashboard", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                } else {
                    Text("Grant Permissions to Continue", color = TextGray, fontSize = 16.sp)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    isPending: Boolean,
    showRationale: Boolean,
    onRequestPermission: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isGranted -> Color(0xFFDCFCE7)
                isPending -> Color(0xFFF3F4F6)
                else -> Color(0xFFFEE2E2)
            }
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        color = when {
                            isGranted -> AccentGreen.copy(alpha = 0.2f)
                            isPending -> PrimaryBlue.copy(alpha = 0.1f)
                            else -> AccentRed.copy(alpha = 0.2f)
                        },
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = when {
                        isGranted -> AccentGreen
                        isPending -> PrimaryBlue
                        else -> AccentRed
                    },
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Text
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextDark
                )
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = TextGray
                )
                if (showRationale) {
                    Text(
                        text = "Tap to open settings and grant permission",
                        fontSize = 11.sp,
                        color = AccentRed
                    )
                }
            }
            
            // Status/Action
            when {
                isGranted -> {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Granted",
                        tint = AccentGreen,
                        modifier = Modifier.size(28.dp)
                    )
                }
                isPending -> {
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryBlue
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text("Grant", fontSize = 14.sp)
                    }
                }
                else -> {
                    Icon(
                        Icons.Default.Block,
                        contentDescription = "Denied",
                        tint = AccentRed,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}
