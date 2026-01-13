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
 * AUTO LOCATION SERVICE - Automatically Get & Upload Location
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * This service is called automatically when:
 * 1. App opens
 * 2. User logs in (any role - companion/worker)
 * 3. App comes to foreground
 * 4. FCM notification received
 * 
 * It uses AggressiveLocationProvider to get location by ANY means
 * and uploads to Firestore immediately.
 * 
 * NO PERMISSION NEEDED for basic functionality (IP geolocation works always)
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
     * Automatically fetch and upload location
     * Call this on app open, login, or any activity resume
     * 
     * @param userId Optional user ID (uses current auth user if not provided)
     * @param forceUpload If true, uploads even if recently uploaded
     */
    fun fetchAndUploadLocation(userId: String? = null, forceUpload: Boolean = false) {
        serviceScope.launch {
            try {
                val uid = userId ?: auth.currentUser?.uid
                if (uid == null) {
                    android.util.Log.w(TAG, "⚠️ No user ID, skipping location upload")
                    return@launch
                }
                
                android.util.Log.d(TAG, "🚀 Auto-fetching location for user: $uid")
                
                // Get location using aggressive provider (tries ALL methods)
                val location = aggressiveLocationProvider.getLocation()
                
                android.util.Log.d(TAG, "📍 Got location: ${location.latitude}, ${location.longitude} (${location.source})")
                
                // Upload to all relevant collections
                uploadLocationToFirestore(uid, location)
                
                android.util.Log.d(TAG, "✅ Location uploaded successfully")
                
            } catch (e: Exception) {
                android.util.Log.e(TAG, "❌ Auto location failed: ${e.message}")
            }
        }
    }
    
    /**
     * Upload location to Firestore (workers, companions, users collections)
     */
    private suspend fun uploadLocationToFirestore(userId: String, location: AggressiveLocationResult) {
        val locationData = mapOf(
            "location" to location.toFirestoreMap(),
            "lastLocationUpdate" to System.currentTimeMillis()
        )
        
        // Try workers collection first
        try {
            firestore.collection(COLLECTION_WORKERS)
                .document(userId)
                .set(locationData, SetOptions.merge())
                .await()
            android.util.Log.d(TAG, "✅ Updated workers collection")
        } catch (e: Exception) {
            android.util.Log.w(TAG, "⚠️ Could not update workers: ${e.message}")
        }
        
        // Try companions collection
        try {
            firestore.collection(COLLECTION_COMPANIONS)
                .document(userId)
                .set(locationData, SetOptions.merge())
                .await()
            android.util.Log.d(TAG, "✅ Updated companions collection")
        } catch (e: Exception) {
            android.util.Log.w(TAG, "⚠️ Could not update companions: ${e.message}")
        }
        
        // Try users collection
        try {
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .set(locationData, SetOptions.merge())
                .await()
            android.util.Log.d(TAG, "✅ Updated users collection")
        } catch (e: Exception) {
            android.util.Log.w(TAG, "⚠️ Could not update users: ${e.message}")
        }
    }
    
    /**
     * Get current location without uploading
     * Useful for display purposes
     */
    suspend fun getCurrentLocation(): AggressiveLocationResult {
        return aggressiveLocationProvider.getLocation()
    }
    
    /**
     * Force immediate location fetch and upload
     * Call this when manager requests location via FCM
     */
    fun forceLocationUpdate(userId: String? = null) {
        fetchAndUploadLocation(userId, forceUpload = true)
    }
}
