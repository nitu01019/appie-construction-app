package com.relo.appie.data.location

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * AUTO LOCATION SERVICE - DEPRECATED (CONTINUOUS UPLOADS DISABLED)
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * ⚠️ WARNING: Automatic location uploads have been DISABLED!
 * 
 * OLD BEHAVIOR (REMOVED):
 * - Uploaded to workers, companions, AND users collections on every app open
 * - Caused massive Firestore write quota consumption
 * - 3 writes × every app open × all users = unlimited writes!
 * 
 * NEW SYSTEM (OnDemandLocationManager):
 * - Location uploaded ONLY when manager requests via tracking_triggers
 * - Max 6 writes per 3-minute session
 * - ~29 writes per worker per day
 * 
 * This class is now BLOCKED except for getCurrentLocation() which
 * returns location WITHOUT uploading to Firestore.
 */
@Singleton
class AutoLocationService @Inject constructor(
    private val context: Context,
    private val aggressiveLocationProvider: AggressiveLocationProvider,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    companion object {
        private const val TAG = "AutoLocationService"
        private const val COLLECTION_WORKERS = "workers"
        private const val COLLECTION_COMPANIONS = "companions"
        private const val COLLECTION_USERS = "users"
    }
    
    /**
     * ⛔ BLOCKED - Automatic location uploads disabled
     * 
     * This method was uploading to 3 collections on every app open!
     * Use OnDemandLocationManager for live tracking instead.
     */
    @Suppress("UNUSED_PARAMETER")
    fun fetchAndUploadLocation(userId: String? = null, forceUpload: Boolean = false) {
        // ═══════════════════════════════════════════════════════════════════════════
        // ⛔ BLOCKED: Auto location uploads disabled to prevent quota exhaustion!
        // Was writing to workers, companions, AND users collections = 3 writes/call!
        // Use OnDemandLocationManager for on-demand tracking (manager-triggered)
        // ═══════════════════════════════════════════════════════════════════════════
        android.util.Log.w(TAG, "⛔ fetchAndUploadLocation() BLOCKED - Use OnDemandLocationManager")
    }
    
    /**
     * ⛔ BLOCKED - Upload disabled
     */
    @Suppress("UNUSED_PARAMETER")
    private suspend fun uploadLocationToFirestore(userId: String, location: AggressiveLocationResult) {
        android.util.Log.w(TAG, "⛔ uploadLocationToFirestore() BLOCKED")
    }
    
    /**
     * Get current location WITHOUT uploading to Firestore
     * This is safe to use - no Firestore writes
     */
    suspend fun getCurrentLocation(): AggressiveLocationResult {
        return aggressiveLocationProvider.getLocation()
    }
    
    /**
     * ⛔ BLOCKED - Force upload disabled
     * Use OnDemandLocationManager.requestWorkerLocation() instead
     */
    @Suppress("UNUSED_PARAMETER")
    fun forceLocationUpdate(userId: String? = null) {
        android.util.Log.w(TAG, "⛔ forceLocationUpdate() BLOCKED - Use OnDemandLocationManager")
    }
}
