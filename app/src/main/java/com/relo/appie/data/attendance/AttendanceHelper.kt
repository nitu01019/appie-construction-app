package com.relo.appie.data.attendance

import android.content.Context
import android.location.Geocoder
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ATTENDANCE HELPER - Bridges Repository with Queue Manager
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * This helper provides a clean interface for the CompanionRepository to use
 * the AttendanceQueueManager for offline-first, scalable attendance operations.
 * 
 * USAGE:
 * - Repository calls attendanceHelper.queueCheckIn(...) for optimistic UI
 * - Queue manager handles offline storage, batch writes, and retry
 * - Worker count and other downstream features work unchanged
 * 
 * Backend devs: Use this helper in CompanionRepositoryImpl instead of direct
 * Firestore writes for check-in/check-out operations.
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class AttendanceHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val queueManager: AttendanceQueueManager,
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "AttendanceHelper"
    }

    /**
     * Queue a check-in with automatic worker info lookup
     * Returns immediately for optimistic UI - sync happens in background
     * 
     * @param companionId Worker's ID
     * @param photoUri Local photo file URI
     * @param latitude GPS latitude
     * @param longitude GPS longitude
     * @return QueueResult with status and timestamp
     */
    suspend fun queueCheckIn(
        companionId: String,
        photoUri: String,
        latitude: Double,
        longitude: Double
    ): QueueResult {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "📥 AttendanceHelper.queueCheckIn")
        Log.d(TAG, "═══════════════════════════════════════")
        
        // Fetch worker info from Firestore
        val workerInfo = fetchWorkerInfo(companionId)
        
        if (workerInfo == null) {
            Log.e(TAG, "❌ Worker not found: $companionId")
            return QueueResult(
                success = false,
                queueId = "",
                message = "Worker not found"
            )
        }
        
        // Get address from coordinates
        val lat = if (latitude != 0.0) latitude else workerInfo.latitude
        val lon = if (longitude != 0.0) longitude else workerInfo.longitude
        val address = getAddress(lat, lon)
        
        // Queue the check-in
        return queueManager.queueCheckIn(
            companionId = companionId,
            companionName = workerInfo.name,
            contractorId = workerInfo.contractorId,
            latitude = lat,
            longitude = lon,
            address = address,
            photoUri = photoUri,
            dailyWage = workerInfo.dailyWage,
            phone = workerInfo.phone
        )
    }

    /**
     * Queue a check-out with automatic worker info lookup and hours calculation
     * Returns immediately for optimistic UI - sync happens in background
     * 
     * @param companionId Worker's ID
     * @param photoUri Local photo file URI
     * @param latitude GPS latitude
     * @param longitude GPS longitude
     * @return QueueResult with status and timestamp
     */
    suspend fun queueCheckOut(
        companionId: String,
        photoUri: String,
        latitude: Double,
        longitude: Double
    ): QueueResult {
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "📤 AttendanceHelper.queueCheckOut")
        Log.d(TAG, "═══════════════════════════════════════")
        
        // Fetch worker info from Firestore
        val workerInfo = fetchWorkerInfo(companionId)
        
        if (workerInfo == null) {
            Log.e(TAG, "❌ Worker not found: $companionId")
            return QueueResult(
                success = false,
                queueId = "",
                message = "Worker not found"
            )
        }
        
        // Get address from coordinates
        val lat = if (latitude != 0.0) latitude else workerInfo.latitude
        val lon = if (longitude != 0.0) longitude else workerInfo.longitude
        val address = getAddress(lat, lon)
        
        // Find today's check-in to calculate hours
        val checkInInfo = findTodayCheckIn(companionId)
        val checkInTime = checkInInfo?.checkInTime ?: System.currentTimeMillis()
        val checkOutTime = System.currentTimeMillis()
        
        // Calculate hours worked
        val hoursWorked = (checkOutTime - checkInTime) / (1000.0 * 60 * 60)
        
        // Classify attendance (FULL_DAY >= 6 hours, HALF_DAY >= 3 hours)
        val classification = when {
            hoursWorked >= 6.0 -> "FULL_DAY"
            hoursWorked >= 3.0 -> "HALF_DAY"
            else -> "HALF_DAY"
        }
        
        // Calculate earnings
        val todayEarnings = when (classification) {
            "FULL_DAY" -> workerInfo.dailyWage
            "HALF_DAY" -> workerInfo.dailyWage / 2
            else -> 0.0
        }
        
        Log.d(TAG, "📊 Hours: $hoursWorked, Classification: $classification, Earnings: ₹$todayEarnings")
        
        // Queue the check-out
        return queueManager.queueCheckOut(
            companionId = companionId,
            companionName = workerInfo.name,
            contractorId = workerInfo.contractorId,
            latitude = lat,
            longitude = lon,
            address = address,
            photoUri = photoUri,
            checkInTime = checkInTime,
            hoursWorked = hoursWorked,
            todayEarnings = todayEarnings,
            classification = classification,
            dailyWage = workerInfo.dailyWage,
            phone = workerInfo.phone
        )
    }

    /**
     * Get pending queue count
     */
    fun getPendingCount() = queueManager.pendingCount

    /**
     * Force sync all pending items
     */
    suspend fun forceSyncPending() = queueManager.forceSyncPending()

    // ═══════════════════════════════════════════════════════════════════════════
    // PRIVATE HELPERS
    // ═══════════════════════════════════════════════════════════════════════════

    private suspend fun fetchWorkerInfo(companionId: String): WorkerInfo? {
        return try {
            // Try workers collection first (OTP login flow)
            val workerDoc = firestore.collection("workers")
                .document(companionId)
                .get()
                .await()
            
            if (workerDoc.exists()) {
                WorkerInfo(
                    id = companionId,
                    name = workerDoc.getString("name") ?: "Companion",
                    contractorId = workerDoc.getString("contractorId") 
                        ?: workerDoc.getString("userId") ?: "",
                    dailyWage = workerDoc.getDouble("dailyWage") ?: 500.0,
                    phone = workerDoc.getString("phone") ?: "",
                    latitude = workerDoc.getDouble("latitude") ?: 0.0,
                    longitude = workerDoc.getDouble("longitude") ?: 0.0
                )
            } else {
                // Fallback: companions collection
                val companionDoc = firestore.collection("companions")
                    .document(companionId)
                    .get()
                    .await()
                
                if (companionDoc.exists()) {
                    WorkerInfo(
                        id = companionId,
                        name = companionDoc.getString("name") ?: "Companion",
                        contractorId = companionDoc.getString("contractorId") ?: "",
                        dailyWage = companionDoc.getDouble("dailyWage") ?: 500.0,
                        phone = companionDoc.getString("phone") ?: "",
                        latitude = companionDoc.getDouble("latitude") ?: 0.0,
                        longitude = companionDoc.getDouble("longitude") ?: 0.0
                    )
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching worker info: ${e.message}")
            null
        }
    }

    private suspend fun findTodayCheckIn(companionId: String): CheckInInfo? {
        return try {
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                .format(java.util.Date())
            
            val attendance = firestore.collection("attendance")
                .whereEqualTo("workerId", companionId)
                .whereEqualTo("dateString", today)
                .whereEqualTo("status", "CHECKED_IN")
                .limit(1)
                .get()
                .await()
            
            if (!attendance.isEmpty) {
                val doc = attendance.documents[0]
                val checkInTimestamp = doc.getTimestamp("checkInTime")
                CheckInInfo(
                    attendanceId = doc.id,
                    checkInTime = checkInTimestamp?.toDate()?.time ?: System.currentTimeMillis()
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error finding check-in: ${e.message}")
            null
        }
    }

    private suspend fun getAddress(lat: Double, lon: Double): String {
        if (lat == 0.0 && lon == 0.0) return ""
        
        return withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                
                // Use new API for Android 13+ (API 33), fallback for older
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    var result = "Unknown location"
                    geocoder.getFromLocation(lat, lon, 1) { addresses ->
                        if (addresses.isNotEmpty()) {
                            val address = addresses[0]
                            result = listOfNotNull(
                                address.subLocality,
                                address.locality,
                                address.adminArea
                            ).joinToString(", ")
                        }
                    }
                    // Small delay to allow callback to complete
                    kotlinx.coroutines.delay(100)
                    result
                } else {
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(lat, lon, 1)
                    if (!addresses.isNullOrEmpty()) {
                        val address = addresses[0]
                        listOfNotNull(
                            address.subLocality,
                            address.locality,
                            address.adminArea
                        ).joinToString(", ")
                    } else {
                        "Unknown location"
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Geocoding error: ${e.message}")
                "Location: $lat, $lon"
            }
        }
    }

}

/**
 * Worker information for attendance processing
 */
data class WorkerInfo(
    val id: String,
    val name: String,
    val contractorId: String,
    val dailyWage: Double,
    val phone: String,
    val latitude: Double,
    val longitude: Double
)

/**
 * Check-in information for checkout processing
 */
data class CheckInInfo(
    val attendanceId: String,
    val checkInTime: Long
)
