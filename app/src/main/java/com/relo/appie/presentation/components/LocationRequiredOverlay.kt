package com.relo.appie.presentation.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import android.provider.Settings
import androidx.compose.animation.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * LOCATION REQUIRED OVERLAY - Persistent Dialog During Working Hours
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Shows a NON-DISMISSIBLE dialog when:
 * 1. Companion is checked in (working hours)
 * 2. GPS/Location is turned OFF
 * 
 * Auto-dismisses when:
 * 1. Location is turned back ON
 * 2. Companion checks out (working hours end)
 * 
 * SECURITY: Ensures accurate attendance and location tracking during work
 */

/**
 * Check if GPS is enabled
 */
fun isGpsEnabled(context: Context): Boolean {
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
}

/**
 * Check if any location provider is enabled (GPS or Network)
 */
fun isLocationEnabled(context: Context): Boolean {
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
           locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
}

/**
 * Composable that monitors location status and shows overlay when disabled
 * 
 * @param isCheckedIn Whether the companion is currently checked in (working)
 * @param content The main content to display (CompanionHomeScreen content)
 */
@Composable
fun LocationRequiredWrapper(
    isCheckedIn: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    
    // Track location enabled state
    var isLocationOn by remember { mutableStateOf(isLocationEnabled(context)) }
    
    // Listen for location provider changes
    DisposableEffect(Unit) {
        val locationReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                // Check location status when provider changes
                isLocationOn = isLocationEnabled(context)
                android.util.Log.d("LocationOverlay", "📍 Location status changed: $isLocationOn")
            }
        }
        
        val filter = IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION)
        context.registerReceiver(locationReceiver, filter)
        
        // Initial check
        isLocationOn = isLocationEnabled(context)
        
        onDispose {
            try {
                context.unregisterReceiver(locationReceiver)
            } catch (e: Exception) {
                // Receiver might not be registered
            }
        }
    }
    
    // Periodic check every 2 seconds as backup
    LaunchedEffect(isCheckedIn) {
        while (isCheckedIn) {
            isLocationOn = isLocationEnabled(context)
            kotlinx.coroutines.delay(2000L)
        }
    }
    
    // Show content
    content()
    
    // Show overlay dialog when checked in AND location is OFF
    val shouldShowDialog = isCheckedIn && !isLocationOn
    
    AnimatedVisibility(
        visible = shouldShowDialog,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut()
    ) {
        LocationRequiredDialog(
            onOpenSettings = {
                // Open location settings
                val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(intent)
            }
        )
    }
}

/**
 * Non-dismissible dialog shown when location is required but disabled
 */
@Composable
private fun LocationRequiredDialog(
    onOpenSettings: () -> Unit
) {
    Dialog(
        onDismissRequest = { /* Cannot dismiss - must turn on location */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .wrapContentHeight(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Warning Icon with pulsing animation
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFEBEE),
                                    Color(0xFFFFCDD2)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOff,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = Color(0xFFE53935)
                    )
                }
                
                Spacer(modifier = Modifier.height(20.dp))
                
                // Title
                Text(
                    text = "Location Required",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1A1A),
                    textAlign = TextAlign.Center
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Message
                Text(
                    text = "Your location is turned OFF.\n\nDuring working hours, location must be enabled for accurate attendance tracking.",
                    fontSize = 15.sp,
                    color = Color(0xFF666666),
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Sub-message
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFF3E0)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = Color(0xFFFF9800)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "This dialog will close automatically when you turn on location.",
                            fontSize = 13.sp,
                            color = Color(0xFFE65100),
                            lineHeight = 18.sp
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Open Settings Button
                Button(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4CAF50)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Open Location Settings",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Note
                Text(
                    text = "You cannot dismiss this until location is enabled",
                    fontSize = 12.sp,
                    color = Color(0xFF999999),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Preview
 */
@androidx.compose.ui.tooling.preview.Preview
@Composable
private fun LocationRequiredDialogPreview() {
    LocationRequiredDialog(onOpenSettings = {})
}
