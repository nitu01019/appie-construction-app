package com.relo.appie.presentation.components

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.R
import com.relo.appie.domain.model.ContractorNotification
import com.relo.appie.domain.model.NotificationType
import com.relo.appie.data.local.preferences.NotificationCachePreferences
import com.relo.appie.data.local.preferences.NotificationCachePreferences.CachedNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Realtime Notification Listener
 * 
 * listens to users/{contractorId}/notifications collection
 * and displays actionable alerts instantly.
 * Also triggers local system notifications for attendance events!
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun RealtimeNotificationListener(
    contractorId: String,
    notificationCache: NotificationCachePreferences? = null,
    onNotificationClick: (ContractorNotification) -> Unit = {}
) {
    if (contractorId.isEmpty()) return
    
    var notifications by remember { mutableStateOf<List<ContractorNotification>>(emptyList()) }
    val firestore = remember { FirebaseFirestore.getInstance() }
    val cacheScope = rememberCoroutineScope()
    val context = LocalContext.current
    
    // Track seen notification IDs to avoid duplicate local notifications
    val seenNotificationIds = remember { mutableStateOf<Set<String>>(emptySet()) }
    
    // Realtime Listener
    DisposableEffect(contractorId) {
        android.util.Log.d("NotificationListener", "🎧 Starting realtime listener for: $contractorId")
        
        val listener = firestore.collection("users")
            .document(contractorId)
            .collection("notifications")
            .whereEqualTo("read", false)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    android.util.Log.e("NotificationListener", "❌ Listener error: ${error?.message}")
                    return@addSnapshotListener
                }
                
                val newNotifications = snapshot.documents.mapNotNull { doc ->
                    try {
                        @Suppress("UNCHECKED_CAST")
                        val payload = doc.get("actionPayload") as? Map<String, String> ?: emptyMap()
                        ContractorNotification(
                            id = doc.id,
                            type = try { NotificationType.valueOf(doc.getString("type") ?: "INFO") } catch(e: Exception) { NotificationType.INFO },
                            title = doc.getString("title") ?: "",
                            message = doc.getString("message") ?: "",
                            read = doc.getBoolean("read") ?: false,
                            actionPayload = payload,
                            timestamp = doc.getTimestamp("timestamp")
                        )
                    } catch (e: Exception) {
                        null
                    }
                }.sortedByDescending { it.timestamp?.seconds ?: 0 }
                
                android.util.Log.d("NotificationListener", "📬 Got ${newNotifications.size} unread notifications")
                
                // Check for NEW attendance notifications (not seen before)
                newNotifications.forEach { notification ->
                    if (notification.id !in seenNotificationIds.value && 
                        (notification.type == NotificationType.CHECKIN || notification.type == NotificationType.CHECKOUT)) {
                        // Trigger local notification
                        showLocalNotification(context, notification)
                        seenNotificationIds.value = seenNotificationIds.value + notification.id
                        android.util.Log.d("NotificationListener", "🔔 Triggered local notification: ${notification.title}")
                        
                        // Cache notification locally for notification center
                        notificationCache?.let { cache ->
                            cacheScope.launch {
                                val cachedNotification = CachedNotification(
                                    id = notification.id,
                                    type = when (notification.type) {
                                        NotificationType.CHECKIN -> NotificationCachePreferences.NotificationType.CHECK_IN
                                        NotificationType.CHECKOUT -> NotificationCachePreferences.NotificationType.CHECK_OUT
                                        NotificationType.WORKER_COUNT -> NotificationCachePreferences.NotificationType.WORKER_COUNT
                                        NotificationType.LOGIN_REQUEST -> NotificationCachePreferences.NotificationType.OTP_REQUEST
                                        else -> NotificationCachePreferences.NotificationType.GENERAL
                                    },
                                    title = notification.title,
                                    message = notification.message,
                                    timestamp = notification.timestamp?.toDate()?.time ?: System.currentTimeMillis(),
                                    isRead = false,
                                    data = mapOf(
                                        "companionId" to (notification.companionId ?: ""),
                                        "projectId" to (notification.projectId ?: ""),
                                        "companionName" to (notification.companionName ?: "")
                                    )
                                )
                                cache.addNotification(cachedNotification)
                                android.util.Log.d("NotificationListener", "💾 Cached notification: ${notification.title}")
                            }
                        }
                    }
                }
                
                // Filter out LOGIN_REQUEST notifications - these are shown by OtpNotificationCard
                // Only show CHECKIN, CHECKOUT, ALERT, INFO notifications here
                notifications = newNotifications.filter { notification ->
                    notification.type != NotificationType.LOGIN_REQUEST
                }
            }
        
        onDispose {
            listener.remove()
        }
    }
    
    // Display Notifications
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        notifications.forEach { notification ->
            AnimatedVisibility(
                visible = true,
                enter = slideInVertically() + fadeIn(),
                exit = slideOutVertically() + fadeOut()
            ) {
                NotificationBanner(
                    notification = notification,
                    onDismiss = {
                        // Mark as read in Firestore
                        firestore.collection("users")
                            .document(contractorId)
                            .collection("notifications")
                            .document(notification.id)
                            .update("read", true)
                    }
                )
            }
        }
    }
}

/**
 * Show a local system notification for attendance events
 */
private fun showLocalNotification(context: Context, notification: ContractorNotification) {
    val channelId = "attendance_alerts"
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    
    // Create channel for Android O+
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            channelId,
            "Attendance Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Real-time attendance alerts from companions"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 100, 300)
        }
        notificationManager.createNotificationChannel(channel)
    }
    
    val localNotification = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(notification.title)
        .setContentText(notification.message)
        .setStyle(NotificationCompat.BigTextStyle().bigText(notification.message))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_EVENT)
        .setAutoCancel(true)
        .setVibrate(longArrayOf(0, 300, 100, 300))
        .build()
    
    notificationManager.notify(notification.id.hashCode(), localNotification)
}

@Composable
fun NotificationBanner(
    notification: ContractorNotification,
    onDismiss: () -> Unit
) {
    val isCheckIn = notification.type == NotificationType.CHECKIN
    val isCheckOut = notification.type == NotificationType.CHECKOUT
    val isAttendanceNotification = isCheckIn || isCheckOut
    
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = when(notification.type) {
                NotificationType.LOGIN_REQUEST -> Color(0xFFE8F5E9) // Light Green
                NotificationType.ALERT -> Color(0xFFFFEBEE) // Light Red
                NotificationType.CHECKIN -> Color(0xFFE3F2FD) // Light Blue for Check-in
                NotificationType.CHECKOUT -> Color(0xFFFFF8E1) // Light Amber for Check-out
                else -> Color(0xFFE3F2FD) // Light Blue
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header Row with dismiss button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = if (isCheckIn) Color(0xFF2E7D32) else if (isCheckOut) Color(0xFFE65100) else Color.Black.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = notification.title,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        fontSize = 14.sp
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(
                        Icons.Default.Close, 
                        contentDescription = "Dismiss",
                        tint = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Attendance notification with photo
            if (isAttendanceNotification) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Photo Preview
                    val photoUrl = notification.actionPayload["photoUrl"] ?: ""
                    if (photoUrl.isNotEmpty()) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .size(80.dp)
                                .background(Color.Gray.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            // Use Coil to load image
                            androidx.compose.foundation.Image(
                                painter = coil.compose.rememberAsyncImagePainter(
                                    model = photoUrl,
                                    error = coil.compose.rememberAsyncImagePainter(model = android.R.drawable.ic_menu_camera)
                                ),
                                contentDescription = "Attendance Photo",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Gray.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        }
                    }
                    
                    // Details Column
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Time
                        val timeFormatted = notification.actionPayload["checkInTimeFormatted"] 
                            ?: notification.actionPayload["checkOutTimeFormatted"] 
                            ?: ""
                        if (timeFormatted.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.AccessTime,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = Color.Black.copy(alpha = 0.6f)
                                )
                                Text(
                                    text = timeFormatted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.Black
                                )
                            }
                        }
                        
                        // Address (converted, not lat/lng)
                        val address = notification.actionPayload["address"] ?: ""
                        if (address.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocationOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = Color.Black.copy(alpha = 0.6f)
                                )
                                Text(
                                    text = address,
                                    fontSize = 11.sp,
                                    color = Color.Black.copy(alpha = 0.7f),
                                    maxLines = 2
                                )
                            }
                        }
                        
                        // For checkout: Show classification (FULL_DAY, HALF_DAY, ABSENT)
                        if (isCheckOut) {
                            val classification = notification.actionPayload["classification"] ?: ""
                            val hoursWorked = notification.actionPayload["hoursWorked"] ?: ""
                            val todayEarnings = notification.actionPayload["todayEarnings"]?.toDoubleOrNull()?.toInt() ?: 0
                            
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Classification Badge
                                val (badgeColor, badgeText) = when(classification) {
                                    "FULL_DAY" -> Color(0xFF2E7D32) to "FULL DAY"
                                    "HALF_DAY" -> Color(0xFFFF8F00) to "HALF DAY"
                                    "ABSENT" -> Color(0xFFD32F2F) to "ABSENT"
                                    else -> Color.Gray to classification
                                }
                                
                                if (classification.isNotEmpty()) {
                                    androidx.compose.material3.Surface(
                                        color = badgeColor.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                
                                // Hours worked
                                if (hoursWorked.isNotEmpty()) {
                                    Text(
                                        text = "$hoursWorked hrs",
                                        fontSize = 10.sp,
                                        color = Color.Black.copy(alpha = 0.6f)
                                    )
                                }
                                
                                // Earnings
                                if (todayEarnings > 0) {
                                    Text(
                                        text = "₹$todayEarnings",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Non-attendance notification
                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black.copy(alpha = 0.8f)
                )
                
                // Specific Action UI for Login Request
                if (notification.type == NotificationType.LOGIN_REQUEST) {
                    val otp = notification.actionPayload["otp"]
                    if (!otp.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "OTP: $otp",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color(0xFF2E7D32)
                        )
                    }
                }
            }
        }
    }
}
