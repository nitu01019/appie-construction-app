package com.relo.appie.data.remote.notification

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ATTENDANCE NOTIFICATION SERVICE
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Modular, scalable service for sending attendance notifications to managers.
 * Follows the same pattern as OtpDeliveryService for consistency.
 * 
 * Features:
 * - Sends CHECK-IN and CHECK-OUT notifications to manager's notification stream
 * - Supports photo URL, location, and time metadata
 * - Fire-and-forget with logging (non-blocking)
 * - Thread-safe singleton pattern
 * 
 * Flow:
 * 1. Companion checks in/out
 * 2. Notification written to users/{managerId}/notifications
 * 3. Manager's RealtimeNotificationListener picks it up instantly
 * 4. Toast popup shown for 2 seconds, then stored in notification center
 * 
 * @author Rovo Dev
 */
@Singleton
class AttendanceNotificationService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    
    companion object {
        private const val TAG = "ATTENDANCE_NOTIFICATION"
        private const val NOTIFICATION_TIMEOUT_MS = 10000L // 10 seconds
    }
    
    /**
     * Send CHECK-IN notification to manager
     * 
     * @param managerId The contractor/manager's user ID
     * @param companionId The companion's ID
     * @param companionName The companion's display name
     * @param checkInTime Timestamp of check-in (milliseconds)
     * @param latitude GPS latitude
     * @param longitude GPS longitude
     * @param address Human-readable address (optional)
     * @param photoUrl URL of the check-in selfie (optional)
     * @param projectId Project ID if applicable (optional)
     * @param projectName Project name if applicable (optional)
     */
    suspend fun sendCheckInNotification(
        managerId: String,
        companionId: String,
        companionName: String,
        checkInTime: Long,
        latitude: Double,
        longitude: Double,
        address: String = "",
        photoUrl: String = "",
        projectId: String = "",
        projectName: String = ""
    ): NotificationResult = withContext(Dispatchers.IO) {
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "📥 CHECK-IN Notification Request")
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "Manager: $managerId")
        Log.d(TAG, "Companion: $companionName ($companionId)")
        
        if (managerId.isEmpty()) {
            Log.w(TAG, "⚠️ No managerId provided - skipping notification")
            return@withContext NotificationResult(
                success = false,
                message = "No manager ID provided"
            )
        }
        
        try {
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                .format(java.util.Date())
            val timeString = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                .format(java.util.Date(checkInTime))
            val notificationId = "checkin_${companionId}_${today}"
            
            // Build notification payload (matches NotificationType.CHECKIN)
            val notification = hashMapOf(
                "type" to "CHECKIN", // Must match NotificationType enum exactly
                "priority" to "high",
                "title" to "✅ Check-In: $companionName",
                "message" to "$companionName checked in at $timeString",
                "read" to false,
                "timestamp" to Timestamp.now(),
                "companionId" to companionId,
                "companionName" to companionName,
                "projectId" to projectId,
                "projectName" to projectName,
                "actionPayload" to hashMapOf(
                    "companionId" to companionId,
                    "companionName" to companionName,
                    "checkInTime" to checkInTime.toString(),
                    "checkInTimeFormatted" to timeString,
                    "dateString" to today,
                    "latitude" to latitude.toString(),
                    "longitude" to longitude.toString(),
                    "address" to address,
                    "photoUrl" to photoUrl,
                    "projectId" to projectId,
                    "projectName" to projectName
                )
            )
            
            Log.d(TAG, "📝 Writing notification to Firestore...")
            
            withTimeout(NOTIFICATION_TIMEOUT_MS) {
                firestore.collection("users")
                    .document(managerId)
                    .collection("notifications")
                    .document(notificationId)
                    .set(notification)
                    .await()
            }
            
            Log.d(TAG, "✅ CHECK-IN notification sent successfully")
            return@withContext NotificationResult(
                success = true,
                message = "Check-in notification sent to manager",
                notificationId = notificationId
            )
            
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Log.e(TAG, "❌ Timeout sending check-in notification")
            return@withContext NotificationResult(
                success = false,
                message = "Network timeout"
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error sending check-in notification: ${e.message}")
            return@withContext NotificationResult(
                success = false,
                message = e.message ?: "Unknown error"
            )
        }
    }
    
    /**
     * Send CHECK-OUT notification to manager
     * 
     * @param managerId The contractor/manager's user ID
     * @param companionId The companion's ID
     * @param companionName The companion's display name
     * @param checkOutTime Timestamp of check-out (milliseconds)
     * @param checkInTime Timestamp of check-in for duration calculation
     * @param latitude GPS latitude
     * @param longitude GPS longitude
     * @param address Human-readable address (optional)
     * @param photoUrl URL of the check-out selfie (optional)
     * @param hoursWorked Hours worked (calculated)
     * @param todayEarnings Earnings for today
     * @param classification "FULL_DAY" or "HALF_DAY"
     * @param projectId Project ID if applicable (optional)
     * @param projectName Project name if applicable (optional)
     */
    suspend fun sendCheckOutNotification(
        managerId: String,
        companionId: String,
        companionName: String,
        checkOutTime: Long,
        checkInTime: Long,
        latitude: Double,
        longitude: Double,
        address: String = "",
        photoUrl: String = "",
        hoursWorked: Double,
        todayEarnings: Double,
        classification: String,
        projectId: String = "",
        projectName: String = ""
    ): NotificationResult = withContext(Dispatchers.IO) {
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "📤 CHECK-OUT Notification Request")
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "Manager: $managerId")
        Log.d(TAG, "Companion: $companionName ($companionId)")
        Log.d(TAG, "Hours: $hoursWorked, Earnings: ₹$todayEarnings")
        
        if (managerId.isEmpty()) {
            Log.w(TAG, "⚠️ No managerId provided - skipping notification")
            return@withContext NotificationResult(
                success = false,
                message = "No manager ID provided"
            )
        }
        
        try {
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                .format(java.util.Date())
            val checkInTimeStr = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                .format(java.util.Date(checkInTime))
            val checkOutTimeStr = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                .format(java.util.Date(checkOutTime))
            val notificationId = "checkout_${companionId}_${today}"
            
            val hoursText = String.format("%.1f", hoursWorked)
            val attendanceType = if (classification == "FULL_DAY") "Full Day" else "Half Day"
            
            // Build notification payload (matches NotificationType.CHECKOUT)
            val notification = hashMapOf(
                "type" to "CHECKOUT", // Must match NotificationType enum exactly
                "priority" to "high",
                "title" to "🔴 Check-Out: $companionName",
                "message" to "$companionName checked out - $attendanceType ($hoursText hrs) - ₹${todayEarnings.toLong()}",
                "read" to false,
                "timestamp" to Timestamp.now(),
                "companionId" to companionId,
                "companionName" to companionName,
                "projectId" to projectId,
                "projectName" to projectName,
                "actionPayload" to hashMapOf(
                    "companionId" to companionId,
                    "companionName" to companionName,
                    "checkInTime" to checkInTime.toString(),
                    "checkInTimeFormatted" to checkInTimeStr,
                    "checkOutTime" to checkOutTime.toString(),
                    "checkOutTimeFormatted" to checkOutTimeStr,
                    "dateString" to today,
                    "latitude" to latitude.toString(),
                    "longitude" to longitude.toString(),
                    "address" to address,
                    "photoUrl" to photoUrl,
                    "hoursWorked" to hoursText,
                    "todayEarnings" to todayEarnings.toString(),
                    "classification" to classification,
                    "attendanceType" to attendanceType,
                    "projectId" to projectId,
                    "projectName" to projectName
                )
            )
            
            Log.d(TAG, "📝 Writing notification to Firestore...")
            
            withTimeout(NOTIFICATION_TIMEOUT_MS) {
                firestore.collection("users")
                    .document(managerId)
                    .collection("notifications")
                    .document(notificationId)
                    .set(notification)
                    .await()
            }
            
            Log.d(TAG, "✅ CHECK-OUT notification sent successfully")
            return@withContext NotificationResult(
                success = true,
                message = "Check-out notification sent to manager",
                notificationId = notificationId
            )
            
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Log.e(TAG, "❌ Timeout sending check-out notification")
            return@withContext NotificationResult(
                success = false,
                message = "Network timeout"
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error sending check-out notification: ${e.message}")
            return@withContext NotificationResult(
                success = false,
                message = e.message ?: "Unknown error"
            )
        }
    }
}

/**
 * Result of notification send operation
 */
data class NotificationResult(
    val success: Boolean,
    val message: String,
    val notificationId: String? = null
)
