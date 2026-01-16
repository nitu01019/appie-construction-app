@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@file:Suppress("UNUSED_PARAMETER")
package com.relo.appie.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.*
import com.relo.appie.data.location.LocationConfig
import com.relo.appie.data.location.LocationProvider
import com.relo.appie.data.location.LocationResult
import com.relo.appie.data.location.LocationUploader
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * LOCATION UPDATE WORKER - DISABLED (PERIODIC UPLOADS BLOCKED)
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * ⚠️ WARNING: Periodic location uploads have been DISABLED!
 * 
 * OLD BEHAVIOR (REMOVED):
 * - Ran every 15 minutes
 * - Uploaded location to Firestore workers collection
 * - 96 writes per worker per day (4/hour × 24 hours)
 * - 9,600 writes for 100 workers per day!
 * 
 * NEW SYSTEM (OnDemandLocationManager):
 * - Location uploaded ONLY when manager requests via tracking_triggers
 * - Max 6 writes per 3-minute session
 * - ~29 writes per worker per day
 * 
 * This worker is now BLOCKED - doWork() returns success immediately.
 * schedule() and triggerImmediate() do nothing.
 */
@HiltWorker
class LocationUpdateWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val locationProvider: LocationProvider,
    private val locationUploader: LocationUploader,
    private val aggressiveLocationProvider: com.relo.appie.data.location.AggressiveLocationProvider
) : CoroutineWorker(context, workerParams) {
    
    override suspend fun doWork(): Result {
        // ═══════════════════════════════════════════════════════════════════════════
        // ⛔ BLOCKED: Periodic location uploads disabled to prevent quota exhaustion!
        // This worker was uploading every 15 minutes = 96 writes per worker per day
        // For 100 workers = 9,600 writes/day just from this worker!
        // 
        // NEW SYSTEM: Use OnDemandLocationManager (manager-triggered, 3 min sessions)
        // ═══════════════════════════════════════════════════════════════════════════
        android.util.Log.w(TAG, "⛔ LocationUpdateWorker BLOCKED - periodic uploads disabled")
        android.util.Log.w(TAG, "   Use OnDemandLocationManager for live tracking")
        return Result.success() // Return success to prevent retry loops
        
        /* ═══════════════════ ORIGINAL CODE DISABLED ═══════════════════
        android.util.Log.d(TAG, "🔄 LocationUpdateWorker starting...")
        
        // Check if location sharing is enabled
        if (!isLocationSharingEnabled()) {
            android.util.Log.d(TAG, "⏭️ Location sharing disabled, skipping")
            return Result.success()
        }
        
        return try {
            // First try: Standard LocationProvider
            when (val result = locationProvider.getCurrentLocation()) {
                is LocationResult.Success -> {
                    android.util.Log.d(TAG, "📍 Got location (standard): \${result.location.latitude}, \${result.location.longitude}")
                    
                    // Upload to Firestore
                    val uploaded = locationUploader.uploadLocation(result)
                    if (uploaded) {
                        android.util.Log.d(TAG, "✅ Location uploaded successfully")
                        Result.success()
                    } else {
                        android.util.Log.w(TAG, "⚠️ Upload skipped (no significant change)")
                        Result.success()
                    }
                }
                is LocationResult.Error -> {
                    android.util.Log.w(TAG, "⚠️ Standard location failed: \${result.message}")
                    
                    // FALLBACK: Use AggressiveLocationProvider
                    // This tries: GPS → Network → Cell Tower → IP Geolocation → Stored Location
                    android.util.Log.d(TAG, "🔄 Using AggressiveLocationProvider as fallback...")
                    
                    try {
                        val aggressiveResult = aggressiveLocationProvider.getLocation()
                        android.util.Log.d(TAG, "📍 Got location (aggressive/${aggressiveResult.source}): ${aggressiveResult.latitude}, ${aggressiveResult.longitude}")
                        
                        // Upload aggressive result to Firestore
                        uploadAggressiveLocation(aggressiveResult)
                        
                        android.util.Log.d(TAG, "✅ Aggressive location uploaded successfully")
                        Result.success()
                    } catch (e: Exception) {
                        android.util.Log.e(TAG, "❌ Aggressive location also failed: ${e.message}")
                        Result.retry()
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Worker failed: \${e.message}")
            Result.retry()
        }
        ═══════════════════ END ORIGINAL CODE DISABLED ═══════════════════ */
    }
    
    /**
     * Upload location from AggressiveLocationProvider to Firestore
     */
    private suspend fun uploadAggressiveLocation(result: com.relo.appie.data.location.AggressiveLocationResult) {
        val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
        val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
        val userId = auth.currentUser?.uid
        
        // Also try to get workerId from session prefs
        val prefs = applicationContext.getSharedPreferences("companion_session", Context.MODE_PRIVATE)
        val workerId = prefs.getString("worker_id", null)
        
        val targetId = workerId ?: userId ?: return
        
        val locationData = mapOf(
            "location" to mapOf(
                "latitude" to result.latitude,
                "longitude" to result.longitude,
                "accuracy" to result.accuracy,
                "source" to result.source.name,
                "city" to result.city,
                "area" to result.area,
                "updatedAt" to System.currentTimeMillis()
            ),
            "lastLocationUpdate" to com.google.firebase.Timestamp.now()
        )
        
        // Update workers collection
        try {
            firestore.collection("workers")
                .document(targetId)
                .update(locationData)
                .awaitTask()
            android.util.Log.d(TAG, "✅ Location updated in workers collection")
        } catch (e: Exception) {
            android.util.Log.w(TAG, "⚠️ Could not update workers: ${e.message}")
        }
    }
    
    private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitTask(): T? {
        return try {
            kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                this.addOnSuccessListener { result ->
                    cont.resume(result, null)
                }.addOnFailureListener { _ ->
                    cont.resume(null, null)
                }.addOnCanceledListener {
                    cont.cancel()
                }
            }
        } catch (e: Exception) {
            null
        }
    }
    
    /**
     * Check if user has enabled location sharing
     * This respects user preference and check-in status
     */
    private fun isLocationSharingEnabled(): Boolean {
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_LOCATION_SHARING_ENABLED, false)
    }
    
    companion object {
        private const val TAG = "LocationUpdateWorker"
        private const val PREFS_NAME = "location_prefs"
        private const val KEY_LOCATION_SHARING_ENABLED = "location_sharing_enabled"
        
        const val WORK_NAME = "periodic_location_update"
        
        /**
         * Schedule periodic location updates
         * Call this when user checks in
         */
        fun schedule(context: Context) {
            android.util.Log.d(TAG, "📅 Scheduling periodic location updates...")
            
            // Save preference
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_LOCATION_SHARING_ENABLED, true)
                .apply()
            
            // Create constraints
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            
            // Create periodic work request (minimum 15 minutes)
            val workRequest = PeriodicWorkRequestBuilder<LocationUpdateWorker>(
                LocationConfig.WORK_MANAGER_INTERVAL_MINUTES,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .addTag(WORK_NAME)
                .build()
            
            // Enqueue unique work (replace if exists)
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    workRequest
                )
            
            android.util.Log.d(TAG, "✅ Periodic work scheduled")
        }
        
        /**
         * Cancel periodic location updates
         * Call this when user checks out
         */
        fun cancel(context: Context) {
            android.util.Log.d(TAG, "🛑 Cancelling periodic location updates...")
            
            // Save preference
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_LOCATION_SHARING_ENABLED, false)
                .apply()
            
            // Cancel work
            WorkManager.getInstance(context)
                .cancelUniqueWork(WORK_NAME)
            
            android.util.Log.d(TAG, "✅ Periodic work cancelled")
        }
        
        /**
         * ⛔ BLOCKED - Immediate location updates disabled
         * Use OnDemandLocationManager for live tracking instead
         */
        fun triggerImmediate(context: Context) {
            android.util.Log.w(TAG, "⛔ triggerImmediate() BLOCKED - Use OnDemandLocationManager")
            // Do nothing - periodic uploads disabled
        }
    }
}
