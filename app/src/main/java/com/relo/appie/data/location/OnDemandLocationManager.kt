package com.relo.appie.data.location

import android.content.Context
import android.location.Location
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ON-DEMAND LOCATION MANAGER - ZERO MEMORY USAGE WHEN IDLE
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * ⚠️ CRITICAL: NO CONTINUOUS LOCATION STORAGE!
 * 
 * This manager fetches location ONLY when manager requests it.
 * NO background location tracking. NO memory accumulation.
 * 
 * HOW IT WORKS:
 * 1. Worker checks in → Service starts, listens for tracking_triggers
 * 2. Manager clicks "Track Location" → Writes to tracking_triggers/{workerId}
 * 3. Worker receives trigger → Fetches FRESH GPS location (not from memory)
 * 4. Location uploaded to live_tracking/{workerId} → Single document OVERWRITE
 * 5. Every 30 sec → Fetch fresh GPS, overwrite same document (6 writes per 3 min)
 * 6. After 3 min OR manager stops → DELETE document, session ends
 * 7. Worker checks out → Stop listening, everything cleared
 * 
 * MEMORY USAGE:
 * - When idle (no manager request): O(0) - NOTHING stored
 * - During active session: O(1) - Single location, overwritten each time
 * - After session ends: O(0) - Everything cleared
 * 
 * PHONE STORAGE: COMPLETELY SAFE - Never fills up
 * FIRESTORE: ~12 writes/worker/day max (only when manager needs)
 * 
 * Collections:
 * - tracking_triggers/{workerId}: Manager writes request, worker listens
 * - live_tracking/{workerId}: Worker writes location (OVERWRITES same doc)
 */
@Singleton
class OnDemandLocationManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firestore: FirebaseFirestore,
    private val locationProvider: LocationProvider
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    // ═══════════════════════════════════════════════════════════════════════════
    // NO CONTINUOUS MEMORY STORAGE - Location fetched fresh each time
    // ═══════════════════════════════════════════════════════════════════════════
    
    // Track if we're currently in an active tracking session
    private val _isTrackingSessionActive = MutableStateFlow(false)
    val isTrackingSessionActive: StateFlow<Boolean> = _isTrackingSessionActive.asStateFlow()
    
    // Track current session info for cleanup
    private var currentSessionWorkerId: String? = null
    
    // Listener for tracking triggers
    private var triggerListener: ListenerRegistration? = null
    
    companion object {
        private const val TAG = "OnDemandLocationMgr"
        
        // Firestore collections
        const val COLLECTION_LIVE_TRACKING = "live_tracking"
        const val COLLECTION_TRACKING_TRIGGERS = "tracking_triggers"
        
        // Session timeout (3 minutes as per PRD)
        // After 3 minutes, tracking STOPS and page should auto-close
        const val SESSION_TIMEOUT_MS = 180_000L // 3 minutes
        
        // Location update interval during active session
        // 30 seconds = 6 writes per 3-minute session (not unlimited!)
        // ⚠️ IMPORTANT: This MUST match OnDemandLocationTrackingService.SESSION_INTERVAL_MS
        const val ACTIVE_SESSION_INTERVAL_MS = 30_000L // 30 seconds
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // WORKER SIDE: Listen for tracking triggers and respond
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Start listening for tracking triggers from manager
     * Called when companion dashboard opens
     */
    fun startListeningForTriggers(workerId: String) {
        if (workerId.isEmpty()) {
            android.util.Log.w(TAG, "⚠️ Cannot listen for triggers - empty workerId")
            return
        }
        
        // Remove existing listener
        triggerListener?.remove()
        
        android.util.Log.d(TAG, "👂 Starting to listen for tracking triggers for worker: $workerId")
        
        triggerListener = firestore.collection(COLLECTION_TRACKING_TRIGGERS)
            .document(workerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e(TAG, "❌ Trigger listener error: ${error.message}")
                    return@addSnapshotListener
                }
                
                if (snapshot != null && snapshot.exists()) {
                    val isActive = snapshot.getBoolean("isActive") ?: false
                    val requesterId = snapshot.getString("requesterId") ?: ""
                    val sessionId = snapshot.getString("sessionId") ?: ""
                    val requestedAt = snapshot.getLong("requestedAt") ?: 0L
                    
                    android.util.Log.d(TAG, "📥 Trigger received: isActive=$isActive, requesterId=$requesterId")
                    
                    if (isActive && requesterId.isNotEmpty()) {
                        // Check if request is recent (within last 5 seconds to avoid stale triggers)
                        val now = System.currentTimeMillis()
                        if (now - requestedAt < 5000) {
                            // Start responding with location
                            startTrackingSession(workerId, requesterId, sessionId)
                        } else {
                            android.util.Log.d(TAG, "⏭️ Ignoring stale trigger (${(now - requestedAt) / 1000}s old)")
                        }
                    } else if (!isActive) {
                        // Manager stopped tracking
                        stopTrackingSession(workerId)
                    }
                }
            }
    }
    
    /**
     * Stop listening for triggers (when companion dashboard closes)
     * Also cleans up any active tracking session to prevent data accumulation
     */
    fun stopListeningForTriggers(workerId: String? = null) {
        triggerListener?.remove()
        triggerListener = null
        
        // Clean up any active session
        if (_isTrackingSessionActive.value) {
            val workerIdToCleanup = workerId ?: currentSessionWorkerId
            if (workerIdToCleanup != null) {
                cleanupTrackingSession(workerIdToCleanup)
            }
        }
        
        // No memory to clear - we don't store anything!
        android.util.Log.d(TAG, "🛑 Stopped listening for tracking triggers (nothing in memory to clear)")
    }
    
    /**
     * Start an active tracking session - upload location to live_tracking
     * CRITICAL: This is the ONLY time location is written to Firestore
     */
    private fun startTrackingSession(workerId: String, requesterId: String, sessionId: String) {
        if (_isTrackingSessionActive.value) {
            android.util.Log.d(TAG, "⚠️ Tracking session already active")
            return
        }
        
        _isTrackingSessionActive.value = true
        currentSessionWorkerId = workerId
        android.util.Log.d(TAG, "🚀 Starting tracking session for manager: $requesterId (will auto-stop in 3 min)")
        
        scope.launch {
            val sessionStart = System.currentTimeMillis()
            
            // Upload location immediately and then every 30 seconds
            // CRITICAL: Only 6 writes max per 3-minute session (not unlimited!)
            while (_isTrackingSessionActive.value) {
                // Check timeout - AUTO CLEANUP after 3 minutes
                if (System.currentTimeMillis() - sessionStart > SESSION_TIMEOUT_MS) {
                    android.util.Log.d(TAG, "⏰ Session timeout reached (3 minutes) - AUTO CLEANUP")
                    break
                }
                
                // Get current location and upload (overwrites same document)
                uploadLocationToLiveTracking(workerId, requesterId, sessionId)
                
                // Wait before next update
                kotlinx.coroutines.delay(ACTIVE_SESSION_INTERVAL_MS)
            }
            
            // CRITICAL: Cleanup after session ends - DELETE the document
            cleanupTrackingSession(workerId)
            android.util.Log.d(TAG, "✅ Tracking session completed and cleaned up")
        }
    }
    
    /**
     * Stop active tracking session and CLEAN UP all data
     */
    private fun stopTrackingSession(workerId: String) {
        android.util.Log.d(TAG, "🛑 Stopping tracking session and cleaning up...")
        _isTrackingSessionActive.value = false
        
        // Clean up everything
        cleanupTrackingSession(workerId)
    }
    
    /**
     * Clean up tracking session - DELETE all tracking data
     * CRITICAL: This ensures no data accumulates in Firestore
     */
    private fun cleanupTrackingSession(workerId: String) {
        _isTrackingSessionActive.value = false
        currentSessionWorkerId = null
        
        scope.launch {
            try {
                // DELETE the live_tracking document (not just clear fields)
                firestore.collection(COLLECTION_LIVE_TRACKING)
                    .document(workerId)
                    .delete()
                    .await()
                android.util.Log.d(TAG, "🗑️ DELETED live_tracking document for worker: $workerId")
                
                // Also clear the trigger to prevent re-triggering
                firestore.collection(COLLECTION_TRACKING_TRIGGERS)
                    .document(workerId)
                    .update("isActive", false)
                    .await()
                android.util.Log.d(TAG, "🗑️ Deactivated tracking trigger for worker: $workerId")
                
            } catch (e: Exception) {
                android.util.Log.w(TAG, "⚠️ Cleanup warning: ${e.message}")
            }
        }
    }
    
    /**
     * Upload FRESH location to live_tracking collection (SINGLE DOCUMENT OVERWRITE)
     * 
     * ⚠️ CRITICAL: Fetches FRESH GPS location every time - NO memory storage!
     * This ensures phone memory never fills up.
     */
    private suspend fun uploadLocationToLiveTracking(workerId: String, requesterId: String, sessionId: String) {
        // ALWAYS fetch fresh GPS - never use stored location
        android.util.Log.d(TAG, "📡 Fetching FRESH GPS location...")
        
        when (val result = locationProvider.getCurrentLocation()) {
            is LocationResult.Success -> {
                android.util.Log.d(TAG, "✅ Got fresh location: ${result.location.latitude}, ${result.location.longitude}")
                uploadLocationData(workerId, result.location, requesterId, sessionId)
            }
            is LocationResult.Error -> {
                android.util.Log.e(TAG, "❌ Could not get fresh location: ${result.message}")
            }
        }
    }
    
    /**
     * Actually upload location data to Firestore
     */
    private suspend fun uploadLocationData(workerId: String, location: Location, requesterId: String, sessionId: String) {
        try {
            val now = System.currentTimeMillis()
            val expiresAt = now + SESSION_TIMEOUT_MS
            
            // Get address (optional, for display)
            val address = getAddressFromLocation(location)
            
            val locationData = mapOf(
                "workerId" to workerId,
                "location" to mapOf(
                    "latitude" to location.latitude,
                    "longitude" to location.longitude,
                    "accuracy" to location.accuracy,
                    "altitude" to location.altitude,
                    "speed" to location.speed,
                    "bearing" to location.bearing
                ),
                "accuracy" to location.accuracy,
                "timestamp" to now,
                "expiresAt" to expiresAt,
                "requesterId" to requesterId,
                "sessionId" to sessionId,
                "address" to address,
                "provider" to location.provider
            )
            
            // CRITICAL: Use set() to OVERWRITE same document (not add())
            firestore.collection(COLLECTION_LIVE_TRACKING)
                .document(workerId) // Same document ID = overwrite
                .set(locationData)
                .await()
            
            android.util.Log.d(TAG, "✅ Location uploaded to live_tracking: ${location.latitude}, ${location.longitude}")
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to upload location: ${e.message}")
        }
    }
    
    /**
     * Get address from location coordinates
     */
    @Suppress("DEPRECATION")
    private fun getAddressFromLocation(location: Location): String {
        return try {
            val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
            val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
            if (!addresses.isNullOrEmpty()) {
                addresses[0].getAddressLine(0) ?: ""
            } else {
                ""
            }
        } catch (e: Exception) {
            ""
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // MANAGER SIDE: Request location and observe live tracking
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Manager requests location from a specific worker
     * Writes to tracking_triggers collection
     */
    suspend fun requestWorkerLocation(workerId: String, managerId: String): Boolean {
        return try {
            val sessionId = "${managerId}_${System.currentTimeMillis()}"
            
            val triggerData = mapOf(
                "isActive" to true,
                "requesterId" to managerId,
                "sessionId" to sessionId,
                "requestedAt" to System.currentTimeMillis(),
                "expiresAt" to (System.currentTimeMillis() + SESSION_TIMEOUT_MS)
            )
            
            firestore.collection(COLLECTION_TRACKING_TRIGGERS)
                .document(workerId)
                .set(triggerData)
                .await()
            
            android.util.Log.d(TAG, "✅ Location request sent for worker: $workerId")
            true
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to send location request: ${e.message}")
            false
        }
    }
    
    /**
     * Manager stops tracking a worker - CLEANS UP ALL DATA
     * CRITICAL: This deletes the location data, preventing accumulation
     */
    suspend fun stopTrackingWorker(workerId: String): Boolean {
        return try {
            android.util.Log.d(TAG, "🛑 Manager stopping tracking for worker: $workerId")
            
            // Set isActive to false - this tells the worker to stop uploading
            firestore.collection(COLLECTION_TRACKING_TRIGGERS)
                .document(workerId)
                .update("isActive", false)
                .await()
            
            // DELETE the live_tracking document - no data remains
            firestore.collection(COLLECTION_LIVE_TRACKING)
                .document(workerId)
                .delete()
                .await()
            
            android.util.Log.d(TAG, "✅ Stopped tracking and DELETED data for worker: $workerId")
            true
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to stop tracking: ${e.message}")
            false
        }
    }
    
    /**
     * Manager observes live location of a worker
     * Returns Flow of LiveTrackingData
     * 
     * IMPORTANT: When this flow is cancelled (manager navigates away),
     * call stopTrackingWorker() to clean up data
     */
    fun observeWorkerLiveLocation(workerId: String): Flow<LiveTrackingData?> = callbackFlow {
        android.util.Log.d(TAG, "👀 Manager started observing location for worker: $workerId")
        
        val listener = firestore.collection(COLLECTION_LIVE_TRACKING)
            .document(workerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e(TAG, "❌ Live tracking listener error: ${error.message}")
                    trySend(null)
                    return@addSnapshotListener
                }
                
                if (snapshot != null && snapshot.exists()) {
                    val locationMap = snapshot.get("location") as? Map<*, *>
                    val latitude = (locationMap?.get("latitude") as? Number)?.toDouble() ?: 0.0
                    val longitude = (locationMap?.get("longitude") as? Number)?.toDouble() ?: 0.0
                    val accuracy = (snapshot.get("accuracy") as? Number)?.toFloat() ?: 0f
                    val timestamp = snapshot.getLong("timestamp") ?: 0L
                    val expiresAt = snapshot.getLong("expiresAt") ?: 0L
                    val address = snapshot.getString("address") ?: ""
                    
                    // Check if expired - if so, data should be cleaned up
                    if (System.currentTimeMillis() > expiresAt) {
                        android.util.Log.d(TAG, "⏰ Live tracking data expired - cleaning up")
                        // Auto-cleanup expired data
                        scope.launch {
                            try {
                                firestore.collection(COLLECTION_LIVE_TRACKING)
                                    .document(workerId)
                                    .delete()
                                    .await()
                            } catch (_: Exception) {}
                        }
                        trySend(null)
                    } else {
                        trySend(LiveTrackingData(
                            workerId = workerId,
                            latitude = latitude,
                            longitude = longitude,
                            accuracy = accuracy,
                            timestamp = timestamp,
                            expiresAt = expiresAt,
                            address = address
                        ))
                    }
                } else {
                    trySend(null)
                }
            }
        
        awaitClose { 
            listener.remove()
            android.util.Log.d(TAG, "👋 Manager stopped observing location for worker: $workerId")
        }
    }
    
    /**
     * Get FRESH location for check-in/check-out (attendance events)
     * Returns fresh GPS location - does NOT store in memory
     */
    suspend fun getFreshLocationForAttendance(): Location? {
        android.util.Log.d(TAG, "📡 Fetching fresh GPS for attendance...")
        return when (val result = locationProvider.getCurrentLocation()) {
            is LocationResult.Success -> {
                android.util.Log.d(TAG, "✅ Got fresh location for attendance: ${result.location.latitude}, ${result.location.longitude}")
                result.location
            }
            is LocationResult.Error -> {
                android.util.Log.e(TAG, "❌ Could not get location for attendance: ${result.message}")
                null
            }
        }
    }
}

/**
 * Data class for live tracking location data
 */
data class LiveTrackingData(
    val workerId: String,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val timestamp: Long,
    val expiresAt: Long,
    val address: String = ""
) {
    val isExpired: Boolean
        get() = System.currentTimeMillis() > expiresAt
    
    val remainingTimeMs: Long
        get() = maxOf(0, expiresAt - System.currentTimeMillis())
    
    val remainingTimeSeconds: Int
        get() = (remainingTimeMs / 1000).toInt()
}
