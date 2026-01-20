package com.relo.appie.presentation.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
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
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

// 🚀 Premium easing for smooth animations (uses SmoothEasing from SmoothComponents.kt)
private val ExitEasing = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OTP NOTIFICATION CARD - Real-time OTP Display for Managers
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Displays on Manager's dashboard when a Companion requests to login.
 * Manager can see the OTP and tell it to the Companion if SMS fails.
 * 
 * DATA STRUCTURE (Firestore):
 * ───────────────────────────
 * /contractors/{managerId}/notifications/{auto-id}
 *    - type: "COMPANION_LOGIN_OTP"
 *    - otp: "123456"
 *    - companionPhone: "+919876543210"
 *    - companionName: "Worker Name"
 *    - read: false
 *    - createdAt: Timestamp
 *    - expiresAt: Timestamp
 * 
 * Also listens to /users/{managerId}/notifications for backwards compatibility
 * 
 * SCALABILITY:
 * - Real-time listeners auto-scale with Firestore
 * - Only fetches unread OTP notifications (efficient query)
 * - Auto-dismisses expired OTPs
 * 
 * @author Appiey Team
 * @since 1.0.0
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Composable
fun OtpNotificationCard(
    contractorId: String,
    onDismiss: (String) -> Unit = {}
) {
    var pendingRequests by remember { mutableStateOf<List<OtpRequest>>(emptyList()) }
    var listenerRegistrations by remember { mutableStateOf<List<ListenerRegistration>>(emptyList()) }
    
    // Listen for OTP notifications in real-time from BOTH collections
    DisposableEffect(contractorId) {
        if (contractorId.isEmpty()) return@DisposableEffect onDispose { }
        
        val firestore = FirebaseFirestore.getInstance()
        val registrations = mutableListOf<ListenerRegistration>()
        val allRequests = mutableMapOf<String, OtpRequest>()
        
        // Helper to update state
        fun updateRequests() {
            pendingRequests = allRequests.values
                .filter { System.currentTimeMillis() < it.expiresAt }
                .sortedByDescending { it.createdAt }
        }
        
        // Helper to parse notification document
        fun parseOtpNotification(doc: com.google.firebase.firestore.DocumentSnapshot): OtpRequest? {
            val type = doc.getString("type") ?: return null
            if (type != "COMPANION_LOGIN_OTP") return null
            
            val expiresAt = doc.getTimestamp("expiresAt")?.toDate()?.time 
                ?: (doc.getLong("expiresAt") ?: 0)
            if (System.currentTimeMillis() > expiresAt) return null
            
            val isRead = doc.getBoolean("read") ?: false
            if (isRead) return null
            
            return OtpRequest(
                notificationId = doc.id,
                phoneNumber = doc.getString("companionPhone") ?: "",
                workerName = doc.getString("companionName") ?: "Companion",
                otp = doc.getString("otp") ?: "",
                expiresAt = expiresAt,
                createdAt = doc.getTimestamp("createdAt")?.toDate()?.time 
                    ?: (doc.getLong("createdAt") ?: System.currentTimeMillis())
            )
        }
        
        // Listener 1: contractors/{managerId}/notifications (PRIMARY)
        val listener1 = firestore.collection("contractors")
            .document(contractorId)
            .collection("notifications")
            .whereEqualTo("type", "COMPANION_LOGIN_OTP")
            .whereEqualTo("read", false)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(5)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("OtpNotificationCard", "contractors listener error: ${error.message}")
                    return@addSnapshotListener
                }
                
                snapshot?.documents?.forEach { doc ->
                    parseOtpNotification(doc)?.let { request ->
                        allRequests["contractors_${doc.id}"] = request
                    }
                }
                updateRequests()
            }
        registrations.add(listener1)
        
        // Listener 2: users/{managerId}/notifications (BACKWARDS COMPATIBILITY)
        val listener2 = firestore.collection("users")
            .document(contractorId)
            .collection("notifications")
            .whereEqualTo("type", "COMPANION_LOGIN_OTP")
            .whereEqualTo("read", false)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(5)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("OtpNotificationCard", "users listener error: ${error.message}")
                    return@addSnapshotListener
                }
                
                snapshot?.documents?.forEach { doc ->
                    parseOtpNotification(doc)?.let { request ->
                        allRequests["users_${doc.id}"] = request
                    }
                }
                updateRequests()
            }
        registrations.add(listener2)
        
        listenerRegistrations = registrations
        
        onDispose {
            listenerRegistrations.forEach { it.remove() }
        }
    }
    
    // Show notification cards with smooth RIGHT-TO-LEFT slide animation
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        pendingRequests.forEachIndexed { index, request ->
            key(request.notificationId) {
                // 🚀 Staggered entry for multiple notifications
                var isVisible by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(index * 80L) // Stagger each card
                    isVisible = true
                }
                
                AnimatedVisibility(
                    visible = isVisible,
                    // 🚀 SMOOTH RIGHT-TO-LEFT SLIDE - Premium WhatsApp/iOS style
                    enter = slideInHorizontally(
                        initialOffsetX = { fullWidth -> fullWidth }, // Slide from RIGHT
                        animationSpec = tween(
                            durationMillis = 320,
                            easing = SmoothEasing
                        )
                    ) + fadeIn(
                        animationSpec = tween(
                            durationMillis = 200,
                            delayMillis = 50
                        )
                    ),
                    // 🚀 SMOOTH EXIT TO RIGHT - Dismiss animation
                    exit = slideOutHorizontally(
                        targetOffsetX = { fullWidth -> fullWidth }, // Slide to RIGHT
                        animationSpec = tween(
                            durationMillis = 250,
                            easing = ExitEasing
                        )
                    ) + fadeOut(
                        animationSpec = tween(durationMillis = 150)
                    )
                ) {
                    OtpCard(
                        request = request,
                        onDismiss = { 
                            onDismiss(request.phoneNumber)
                            // Mark as read in Firestore
                            markOtpNotificationAsRead(contractorId, request.notificationId)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Mark OTP notification as read in Firestore
 * Updates both contractors and users collections for safety
 */
private fun markOtpNotificationAsRead(contractorId: String, notificationId: String) {
    val firestore = FirebaseFirestore.getInstance()
    
    // Try contractors collection first (primary)
    firestore.collection("contractors")
        .document(contractorId)
        .collection("notifications")
        .document(notificationId)
        .update("read", true)
        .addOnFailureListener {
            // Try users collection as fallback
            firestore.collection("users")
                .document(contractorId)
                .collection("notifications")
                .document(notificationId)
                .update("read", true)
        }
}

@Composable
private fun OtpCard(
    request: OtpRequest,
    onDismiss: () -> Unit
) {
    // Auto-refresh timer every second
    var remainingTime by remember { mutableStateOf(((request.expiresAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0)) }
    
    LaunchedEffect(request.notificationId) {
        while (remainingTime > 0) {
            kotlinx.coroutines.delay(1000)
            remainingTime = ((request.expiresAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
        }
    }
    
    val minutes = remainingTime / 60
    val seconds = remainingTime % 60
    
    // Don't show if expired
    if (remainingTime <= 0) return
    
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
                            text = "🔐 Login Request",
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
                
                // Worker info with phone
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "${request.workerName} wants to login",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    
                    if (request.phoneNumber.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Phone,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = request.phoneNumber,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                        }
                    }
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
                        
                        // Large OTP display with spacing
                        Text(
                            text = request.otp.chunked(3).joinToString("  "),
                            color = Color(0xFF1A237E),
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            letterSpacing = 4.sp,
                            textAlign = TextAlign.Center
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Timer with color change when low
                        Text(
                            text = if (remainingTime < 60) 
                                "⚠️ Expires in ${seconds}s" 
                            else 
                                "Expires in ${minutes}m ${seconds}s",
                            color = if (remainingTime < 60) Color.Red else Color.Gray,
                            fontSize = 12.sp,
                            fontWeight = if (remainingTime < 60) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

/**
 * OTP Request data class
 * Represents a pending OTP login request from a Companion
 */
data class OtpRequest(
    val notificationId: String = "",
    val phoneNumber: String = "",
    val workerName: String = "",
    val otp: String = "",
    val expiresAt: Long = 0L,
    val createdAt: Long = 0L
)
