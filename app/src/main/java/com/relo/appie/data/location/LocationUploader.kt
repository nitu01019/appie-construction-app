package com.relo.appie.data.location

import android.content.Context
import android.location.Geocoder
import android.location.Location
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * LOCATION UPLOADER - DEPRECATED (DO NOT USE FOR CONTINUOUS TRACKING)
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * ⚠️ WARNING: This class was causing continuous Firestore writes!
 * 
 * OLD BEHAVIOR (REMOVED):
 * - Continuously uploaded location to Firestore
 * - Caused 10,000+ writes per day
 * - Filled up Firestore quota
 * 
 * NEW SYSTEM (OnDemandLocationManager):
 * - Location uploaded ONLY when manager requests
 * - Max 6 writes per 3-minute session
 * - ~29 writes per worker per day (88% reduction)
 * 
 * This class is kept for:
 * - Attendance check-in/out location (one-time writes)
 * - NOT for continuous tracking!
 * 
 * For live tracking, use OnDemandLocationManager instead.
 */
@Singleton
class LocationUploader @Inject constructor(
    private val context: Context,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    // Track last upload to prevent excessive writes
    private var lastUploadTime: Long = 0
    private var lastUploadedLocation: Location? = null
    
    /**
     * Upload location to Firestore - BLOCKED FOR CONTINUOUS TRACKING
     * 
     * ⚠️ THIS METHOD IS INTENTIONALLY BLOCKED!
     * It was causing 10,000+ Firestore writes per day.
     * 
     * For live tracking, use OnDemandLocationManager instead.
     * For attendance, use forceUploadForAttendance() below.
     */
    @Suppress("UNUSED_PARAMETER")
    suspend fun uploadLocation(locationResult: LocationResult.Success): Boolean {
        // ═══════════════════════════════════════════════════════════════════════════
        // ⚠️ BLOCKED: Continuous location uploads disabled!
        // Use OnDemandLocationManager for on-demand tracking (3 min sessions)
        // ═══════════════════════════════════════════════════════════════════════════
        android.util.Log.w(TAG, "⛔ uploadLocation() BLOCKED - Use OnDemandLocationManager for live tracking")
        return false
    }
    
    /**
     * Check if we should upload based on time and distance thresholds
     */
    private fun shouldUpload(newLocation: Location, currentTime: Long): Boolean {
        // Always upload if never uploaded before
        if (lastUploadedLocation == null) return true
        
        val timeSinceLastUpload = currentTime - lastUploadTime
        
        // Force upload if too long since last update
        if (timeSinceLastUpload >= LocationConfig.MAX_TIME_WITHOUT_UPDATE_MS) {
            android.util.Log.d(TAG, "⏰ Force upload - max time exceeded")
            return true
        }
        
        // Check minimum time between uploads
        if (timeSinceLastUpload < LocationConfig.MIN_TIME_BETWEEN_UPLOADS_MS) {
            return false
        }
        
        // Check if moved enough distance
        val distance = lastUploadedLocation?.distanceTo(newLocation) ?: Float.MAX_VALUE
        return distance >= LocationConfig.MIN_DISTANCE_FOR_UPDATE_METERS
    }
    
    /**
     * Build location data map for Firestore
     */
    private fun buildLocationData(
        location: Location,
        result: LocationResult.Success,
        address: AddressInfo,
        geohash: String
    ): Map<String, Any> {
        return mapOf(
            "location" to mapOf(
                "latitude" to location.latitude,
                "longitude" to location.longitude,
                "accuracy" to location.accuracy,
                "altitude" to location.altitude,
                "speed" to location.speed,
                "bearing" to location.bearing,
                "provider" to result.provider.name,
                "city" to address.city,
                "area" to address.area,
                "fullAddress" to address.fullAddress,
                "geohash" to geohash,
                "updatedAt" to System.currentTimeMillis()
            )
        )
    }
    
    /**
     * Upload to specified Firestore collection
     */
    private suspend fun uploadToCollection(
        collection: String,
        userId: String,
        locationData: Map<String, Any>
    ) {
        firestore.collection(collection)
            .document(userId)
            .set(locationData, SetOptions.merge())
            .await()
    }
    
    /**
     * Save to location history subcollection (for analytics/audit)
     */
    private suspend fun saveToLocationHistory(userId: String, locationData: Map<String, Any>) {
        try {
            val historyData = locationData.toMutableMap()
            historyData["timestamp"] = System.currentTimeMillis()
            
            firestore.collection(LocationConfig.COLLECTION_WORKERS)
                .document(userId)
                .collection(LocationConfig.SUBCOLLECTION_LOCATION_HISTORY)
                .add(historyData)
                .await()
        } catch (e: Exception) {
            // Non-critical, just log
            android.util.Log.w(TAG, "⚠️ Could not save location history: ${e.message}")
        }
    }
    
    /**
     * Reverse geocode coordinates to get address info
     */
    @Suppress("DEPRECATION")
    private fun reverseGeocode(latitude: Double, longitude: Double): AddressInfo {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            
            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]
                AddressInfo(
                    city = address.locality ?: address.subAdminArea ?: "",
                    area = address.subLocality ?: address.thoroughfare ?: "",
                    fullAddress = address.getAddressLine(0) ?: ""
                )
            } else {
                AddressInfo()
            }
        } catch (e: Exception) {
            android.util.Log.w(TAG, "⚠️ Reverse geocoding failed: ${e.message}")
            AddressInfo()
        }
    }
    
    /**
     * Calculate geohash for efficient geospatial queries
     * Geohash is a string that represents a geographic location
     * Used for efficient proximity queries at scale
     */
    private fun calculateGeohash(latitude: Double, longitude: Double, precision: Int = 7): String {
        val base32 = "0123456789bcdefghjkmnpqrstuvwxyz"
        var minLat = -90.0
        var maxLat = 90.0
        var minLon = -180.0
        var maxLon = 180.0
        var isEven = true
        var bit = 0
        var ch = 0
        val geohash = StringBuilder()
        
        while (geohash.length < precision) {
            if (isEven) {
                val mid = (minLon + maxLon) / 2
                if (longitude >= mid) {
                    ch = ch or (1 shl (4 - bit))
                    minLon = mid
                } else {
                    maxLon = mid
                }
            } else {
                val mid = (minLat + maxLat) / 2
                if (latitude >= mid) {
                    ch = ch or (1 shl (4 - bit))
                    minLat = mid
                } else {
                    maxLat = mid
                }
            }
            
            isEven = !isEven
            if (bit < 4) {
                bit++
            } else {
                geohash.append(base32[ch])
                bit = 0
                ch = 0
            }
        }
        
        return geohash.toString()
    }
    
    /**
     * Force upload current location (for on-demand tracking sessions)
     * 
     * ⚠️ This bypasses the blocked uploadLocation() and writes directly to Firestore.
     * Used ONLY by OnDemandLocationTrackingService for manager-requested tracking.
     * 
     * WRITES: Single document OVERWRITE (live_tracking/{userId}) - no accumulation!
     */
    suspend fun forceUpload(location: Location, provider: LocationProviderType = LocationProviderType.FUSED): Boolean {
        val userId = auth.currentUser?.uid ?: return false
        
        return try {
            val address = reverseGeocode(location.latitude, location.longitude)
            val geohash = calculateGeohash(location.latitude, location.longitude)
            val now = System.currentTimeMillis()
            
            val locationData = mapOf(
                "workerId" to userId,
                "location" to mapOf(
                    "latitude" to location.latitude,
                    "longitude" to location.longitude,
                    "accuracy" to location.accuracy,
                    "altitude" to location.altitude,
                    "speed" to location.speed,
                    "bearing" to location.bearing,
                    "provider" to provider.name,
                    "city" to address.city,
                    "area" to address.area,
                    "fullAddress" to address.fullAddress,
                    "geohash" to geohash
                ),
                "accuracy" to location.accuracy,
                "timestamp" to now,
                "expiresAt" to (now + 180_000L), // 3 minute expiry
                "address" to address.fullAddress,
                "provider" to location.provider
            )
            
            // CRITICAL: Use set() to OVERWRITE same document (not add())
            // This ensures no data accumulation in Firestore
            firestore.collection("live_tracking")
                .document(userId)
                .set(locationData)
                .await()
            
            android.util.Log.d(TAG, "✅ Force upload success: ${location.latitude}, ${location.longitude}")
            
            // Update tracking state
            lastUploadTime = now
            lastUploadedLocation = location
            
            true
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Force upload failed: ${e.message}")
            false
        }
    }
    
    companion object {
        private const val TAG = "LocationUploader"
    }
}

/**
 * Data class for reverse geocoded address info
 */
data class AddressInfo(
    val city: String = "",
    val area: String = "",
    val fullAddress: String = ""
)
