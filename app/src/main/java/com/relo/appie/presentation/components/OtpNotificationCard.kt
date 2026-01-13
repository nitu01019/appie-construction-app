package com.relo.appie.presentation.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

/**
 * OTP Notification Card - Shows pending login requests from companions
 * 
 * Displays on contractor's dashboard when a companion requests to login.
 * Contractor can see the OTP and tell it to the companion.
 */
@Composable
fun OtpNotificationCard(
    contractorId: String,
    onDismiss: (String) -> Unit = {}
) {
    var pendingRequests by remember { mutableStateOf<List<OtpRequest>>(emptyList()) }
    var listenerRegistration by remember { mutableStateOf<ListenerRegistration?>(null) }
    
    // Listen for OTP requests in real-time
    DisposableEffect(contractorId) {
        val firestore = FirebaseFirestore.getInstance()
        
        val listener = firestore.collection("otp_requests")
            .whereEqualTo("verified", false)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                
                val requests = snapshot.documents.mapNotNull { doc ->
                    val expiresAt = doc.getLong("expiresAt") ?: 0
                    if (System.currentTimeMillis() > expiresAt) return@mapNotNull null
                    
                    OtpRequest(
                        phoneNumber = doc.id,
                        workerName = doc.getString("workerName") ?: "Companion",
                        otp = doc.getString("otp") ?: "",
                        expiresAt = expiresAt,
                        createdAt = doc.getLong("createdAt") ?: 0
                    )
                }.sortedByDescending { it.createdAt }
                
                pendingRequests = requests
            }
        
        listenerRegistration = listener
        
        onDispose {
            listenerRegistration?.remove()
        }
    }
    
    // Show notification cards
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        pendingRequests.forEach { request ->
            AnimatedVisibility(
                visible = true,
                enter = slideInVertically() + fadeIn(),
                exit = slideOutVertically() + fadeOut()
            ) {
                OtpCard(
                    request = request,
                    onDismiss = { 
                        onDismiss(request.phoneNumber)
                        pendingRequests = pendingRequests.filter { it.phoneNumber != request.phoneNumber }
                    }
                )
            }
        }
    }
}

@Composable
private fun OtpCard(
    request: OtpRequest,
    onDismiss: () -> Unit
) {
    val remainingTime = ((request.expiresAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
    val minutes = remainingTime / 60
    val seconds = remainingTime % 60
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF1A237E),
                            Color(0xFF3949AB)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Key,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Login Request",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                    
                    IconButton(
                        onClick = onDismiss,
                        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss")
                    }
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Worker info
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "${request.workerName} wants to login",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 14.sp
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // OTP Display
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Tell them this OTP:",
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Large OTP display
                        Text(
                            text = request.otp.chunked(3).joinToString(" "),
                            color = Color(0xFF1A237E),
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            letterSpacing = 8.sp,
                            textAlign = TextAlign.Center
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Timer
                        Text(
                            text = "Expires in ${minutes}m ${seconds}s",
                            color = if (remainingTime < 60) Color.Red else Color.Gray,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

data class OtpRequest(
    val phoneNumber: String,
    val workerName: String,
    val otp: String,
    val expiresAt: Long,
    val createdAt: Long
)
