package com.relo.appie.presentation.ui.worker

import androidx.compose.animation.core.*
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.domain.model.BookingRequest
import com.relo.appie.domain.model.Location

// Colors
private val BgDark = Color(0xFF0F111A)
private val CardBg = Color(0xFF1A1D2E)
private val AccentGreen = Color(0xFF4CAF50)
private val AccentRed = Color(0xFFE53935)
private val AccentBlue = Color(0xFF2196F3)
private val AccentOrange = Color(0xFFFF9800)

/**
 * Full-screen overlay for incoming booking requests
 * Features:
 * - Customer info display
 * - Distance calculation  
 * - 30-second countdown with visual indicator
 * - Accept/Reject buttons
 * - Pulsing animation for urgency
 */
@Composable
fun IncomingBookingOverlay(
    request: BookingRequest,
    countdown: Int,
    workerLocation: Location?,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    // Pulsing animation for urgency
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    
    // Calculate distance if worker location is available
    val distance = workerLocation?.let { 
        request.pickupLocation.let { pickup ->
            workerLocation.distanceTo(pickup)
        }
    } ?: 0.0
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .scale(pulseScale),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Countdown Timer
                CountdownCircle(countdown = countdown)
                
                Spacer(modifier = Modifier.height(20.dp))
                
                // New Booking Request Title
                Text(
                    text = "New Job Request!",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Customer Info
                CustomerInfoRow(
                    icon = Icons.Default.Person,
                    label = "Customer",
                    value = request.customerName
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Job Type
                CustomerInfoRow(
                    icon = Icons.Default.Work,
                    label = "Job Type",
                    value = request.skill
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Location
                CustomerInfoRow(
                    icon = Icons.Default.LocationOn,
                    label = "Location",
                    value = request.address.ifEmpty { 
                        "${request.pickupLocation.area}, ${request.pickupLocation.city}"
                    }
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Distance
                CustomerInfoRow(
                    icon = Icons.Default.NearMe,
                    label = "Distance",
                    value = String.format("%.1f km away", distance),
                    valueColor = AccentBlue
                )
                
                Spacer(modifier = Modifier.height(20.dp))
                
                // Estimated Earning - Highlighted
                EarningHighlight(amount = request.estimatedWage)
                
                Spacer(modifier = Modifier.height(28.dp))
                
                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Reject Button
                    Button(
                        onClick = onReject,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentRed)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "REJECT",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    // Accept Button
                    Button(
                        onClick = onAccept,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ACCEPT",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownCircle(countdown: Int) {
    val progress = countdown / 30f
    val color = when {
        countdown <= 10 -> AccentRed
        countdown <= 20 -> AccentOrange
        else -> AccentGreen
    }
    
    Box(
        modifier = Modifier.size(80.dp),
        contentAlignment = Alignment.Center
    ) {
        // Background circle
        CircularProgressIndicator(
            progress = 1f,
            modifier = Modifier.fillMaxSize(),
            color = Color.White.copy(alpha = 0.1f),
            strokeWidth = 6.dp,
        )
        
        // Progress circle
        CircularProgressIndicator(
            progress = progress,
            modifier = Modifier.fillMaxSize(),
            color = color,
            strokeWidth = 6.dp,
        )
        
        // Countdown text
        Text(
            text = "$countdown",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun CustomerInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    valueColor: Color = Color.White
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.5f),
            modifier = Modifier.size(24.dp)
        )
        
        Spacer(modifier = Modifier.width(12.dp))
        
        Column {
            Text(
                text = label,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.5f)
            )
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = valueColor
            )
        }
    }
}

@Composable
private fun EarningHighlight(amount: Double) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        AccentGreen.copy(alpha = 0.2f),
                        AccentGreen.copy(alpha = 0.1f)
                    )
                )
            )
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Estimated Earning",
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "₹${amount.toInt()}",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = AccentGreen
            )
        }
    }
}
