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
import java.util.concurrent.TimeUnit

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * LOCATION UPDATE WORKER - WorkManager Periodic Location Sync
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Uses WorkManager for reliable periodic location updates that survive:
 * - App being killed
 * - Device reboot (with BootReceiver)
 * - Doze mode (with expedited work)
 * 
 * This is the BACKUP mechanism when foreground service is not running.
 * Runs every 15 minutes (Android minimum for periodic work).
 * 
 * SCALABILITY:
 * - Uses constraints to optimize battery
 * - Only runs when user is checked-in
 * - Batches with other app work
 * 
 * SECURITY:
 * - Only updates if user is authenticated
 * - Respects user's location sharing preference
 */
@HiltWorker
class LocationUpdateWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val locationProvider: LocationProvider,
    private val locationUploader: LocationUploader
) : CoroutineWorker(context, workerParams) {
    
    override suspend fun doWork(): Result {
        android.util.Log.d(TAG, "🔄 LocationUpdateWorker starting...")
        
        // Check if location sharing is enabled
        if (!isLocationSharingEnabled()) {
            android.util.Log.d(TAG, "⏭️ Location sharing disabled, skipping")
            return Result.success()
        }
        
        return try {
            // Get current location with fallback chain
            when (val result = locationProvider.getCurrentLocation()) {
                is LocationResult.Success -> {
                    android.util.Log.d(TAG, "📍 Got location: ${result.location.latitude}, ${result.location.longitude}")
                    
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
                    android.util.Log.e(TAG, "❌ Location error: ${result.message}")
                    // Retry later
                    Result.retry()
                }
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Worker failed: ${e.message}")
            Result.retry()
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
         * Trigger immediate location update (one-time)
         * Used for FCM wake-up or manual refresh
         */
        fun triggerImmediate(context: Context) {
            android.util.Log.d(TAG, "⚡ Triggering immediate location update...")
            
            val workRequest = OneTimeWorkRequestBuilder<LocationUpdateWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            
            WorkManager.getInstance(context)
                .enqueue(workRequest)
        }
    }
}
