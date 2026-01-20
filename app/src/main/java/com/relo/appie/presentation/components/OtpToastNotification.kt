package com.relo.appie.presentation.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OTP TOAST NOTIFICATION
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * A floating toast-style notification that appears from the TOP of the screen.
 * Does NOT scroll with content - stays fixed at top.
 * 
 * FEATURES:
 * - Slides in from top like a system notification
 * - Can be swiped to dismiss (left or right)
 * - Auto-dismisses after timeout if not interacted with
 * - When dismissed without viewing OTP, adds to notification badge
 * - Supports multiple pending OTP requests (shows one at a time)
 * 
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Composable
fun OtpToastNotification(
    contractorId: String,
    modifier: Modifier = Modifier,
    onAddToNotifications: (OtpRequest) -> Unit = {},
    onOtpViewed: (OtpRequest) -> Unit = {}
) {
    var pendingRequests by remember { mutableStateOf<List<OtpRequest>>(emptyList()) }
    var listenerRegistration by remember { mutableStateOf<ListenerRegistration?>(null) }
    var currentRequest by remember { mutableStateOf<OtpRequest?>(null) }
    var isExpanded by remember { mutableStateOf(false) }
    var dismissedRequests by remember { mutableStateOf<Set<String>>(emptySet()) }
    
    val scope = rememberCoroutineScope()
    
    // Listen for OTP requests in real-time
    DisposableEffect(contractorId) {
        if (contractorId.isBlank()) {
            return@DisposableEffect onDispose { }
        }
        
        val firestore = FirebaseFirestore.getInstance()
        
        val listener = firestore.collection("otp_requests")
            .whereEqualTo("verified", false)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                
                val requests = snapshot.documents.mapNotNull { doc ->
                    val expiresAt = doc.getLong("expiresAt") ?: 0
                    if (System.currentTimeMillis() > expiresAt) return@mapNotNull null
                    
                    // Skip already dismissed requests
                    if (dismissedRequests.contains(doc.id)) return@mapNotNull null
                    
                    OtpRequest(
                        phoneNumber = doc.id,
                        workerName = doc.getString("workerName") ?: "Companion",
                        otp = doc.getString("otp") ?: "",
                        expiresAt = expiresAt,
                        createdAt = doc.getLong("createdAt") ?: 0
                    )
                }.sortedByDescending { it.createdAt }
                
                pendingRequests = requests
                
                // Log for debugging
                android.util.Log.d("OtpToast", "Received ${requests.size} OTP requests")
                requests.forEach { req ->
                    android.util.Log.d("OtpToast", "Request: ${req.workerName}, OTP: ${req.otp}")
                }
                
                // Show the most recent request if nothing is currently shown
                if (currentRequest == null && requests.isNotEmpty()) {
                    currentRequest = requests.first()
                    android.util.Log.d("OtpToast", "Setting currentRequest to: ${requests.first().workerName}")
                }
            }
        
        listenerRegistration = listener
        
        onDispose {
            listenerRegistration?.remove()
        }
    }
    
    // Auto-dismiss after 15 seconds if not expanded
    LaunchedEffect(currentRequest, isExpanded) {
        if (currentRequest != null && !isExpanded) {
            delay(15000) // 15 seconds
            currentRequest?.let { request ->
                // Add to notifications if not viewed
                onAddToNotifications(request)
                dismissedRequests = dismissedRequests + request.phoneNumber
                currentRequest = null
                
                // Show next request if available
                val nextRequest = pendingRequests.firstOrNull { 
                    !dismissedRequests.contains(it.phoneNumber) 
                }
                currentRequest = nextRequest
            }
        }
    }
    
    // Toast notification UI
    AnimatedVisibility(
        visible = currentRequest != null,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        ) + fadeIn(),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(300)
        ) + fadeOut(),
        modifier = modifier
            .fillMaxWidth()
            .zIndex(1000f)
    ) {
        currentRequest?.let { request ->
            OtpToastCard(
                request = request,
                isExpanded = isExpanded,
                onExpand = { 
                    isExpanded = true 
                    onOtpViewed(request)
                },
                onDismiss = { addToNotifications ->
                    if (addToNotifications) {
                        onAddToNotifications(request)
                    }
                    dismissedRequests = dismissedRequests + request.phoneNumber
                    currentRequest = null
                    isExpanded = false
                    
                    // Show next request
                    scope.launch {
                        delay(300)
                        val nextRequest = pendingRequests.firstOrNull { 
                            !dismissedRequests.contains(it.phoneNumber) 
                        }
                        currentRequest = nextRequest
                    }
                },
                onCollapse = { isExpanded = false }
            )
        }
    }
}

@Composable
private fun OtpToastCard(
    request: OtpRequest,
    isExpanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: (addToNotifications: Boolean) -> Unit,
    onCollapse: () -> Unit
) {
    var offsetX by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    val dismissThreshold = with(density) { 100.dp.toPx() }
    
    // Timer for countdown
    var remainingSeconds by remember { mutableStateOf(0L) }
    
    LaunchedEffect(request) {
        while (true) {
            remainingSeconds = ((request.expiresAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
            if (remainingSeconds <= 0) break
            delay(1000)
        }
    }
    
    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .offset { IntOffset(offsetX.roundToInt(), 0) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (kotlin.math.abs(offsetX) > dismissThreshold) {
                            // Swiped far enough - dismiss and add to notifications
                            onDismiss(true)
                        }
                        offsetX = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        offsetX += dragAmount
                    }
                )
            }
            .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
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
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header Row - Always visible
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Animated key icon
                        Icon(
                            Icons.Default.Key,
                            contentDescription = null,
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "Login Request",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "${request.workerName} wants to login",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp
                            )
                        }
                    }
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Timer badge
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (remainingSeconds < 60) Color.Red.copy(alpha = 0.3f) 
                                   else Color.White.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "${minutes}:${seconds.toString().padStart(2, '0')}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        
                        // Close button
                        IconButton(
                            onClick = { onDismiss(true) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                
                // Expandable OTP section
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // OTP Display Card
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
                                    fontSize = 32.sp,
                                    letterSpacing = 4.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        // Collapse button
                        TextButton(
                            onClick = onCollapse,
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                        ) {
                            Icon(
                                Icons.Default.ExpandLess,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hide OTP", fontSize = 12.sp)
                        }
                    }
                }
                
                // Tap to expand hint (when collapsed)
                if (!isExpanded) {
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Button(
                        onClick = onExpand,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.2f),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tap to view OTP", fontWeight = FontWeight.Medium)
                    }
                    
                    // Swipe hint
                    Text(
                        text = "← Swipe to dismiss →",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
