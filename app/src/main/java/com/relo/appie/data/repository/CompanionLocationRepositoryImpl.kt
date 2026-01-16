package com.relo.appie.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.relo.appie.domain.model.CompanionLocation
import com.relo.appie.domain.model.WorkerAvailability
import com.relo.appie.domain.repository.CompanionLocationRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of CompanionLocationRepository
 * Uses Firestore real-time listeners for live location tracking
 * Queries both 'companions' and 'workers' collections for complete coverage
 */
@Singleton
class CompanionLocationRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : CompanionLocationRepository {
    
    private val companionsCollection = "companions"
    private val workersCollection = "workers"
    
    /**
     * Get real-time location updates for all companions linked to a contractor
     * Uses Firestore snapshot listeners on BOTH companions and workers collections
     */
    override fun getCompanionLocationsRealtime(contractorId: String): Flow<Resource<List<CompanionLocation>>> = callbackFlow {
        trySend(Resource.Loading())
        
        var companionsListener: ListenerRegistration? = null
        var workersListener: ListenerRegistration? = null
        
        // Store results from both collections
        val companionsMap = mutableMapOf<String, CompanionLocation>()
        val workersMap = mutableMapOf<String, CompanionLocation>()
        
        fun emitCombinedResults() {
            // Merge both maps, workers take precedence (more recent OTP logins)
            val combined = (companionsMap + workersMap).values.toList()
            trySend(Resource.Success(combined))
        }
        
        fun parseDocument(doc: com.google.firebase.firestore.DocumentSnapshot): CompanionLocation? {
            return try {
                val locationMap = doc.get("location") as? Map<*, *>
                
                // Handle both old and new location formats
                val latitude = (locationMap?.get("latitude") as? Double) 
                    ?: (locationMap?.get("latitude") as? Number)?.toDouble() 
                    ?: 0.0
                val longitude = (locationMap?.get("longitude") as? Double)
                    ?: (locationMap?.get("longitude") as? Number)?.toDouble()
                    ?: 0.0
                val updatedAt = (locationMap?.get("updatedAt") as? Long)
                    ?: (locationMap?.get("updatedAt") as? Number)?.toLong()
                    ?: 0L
                
                // Get location source (from aggressive provider)
                @Suppress("UNUSED_VARIABLE")
                val locationSource = (locationMap?.get("source") as? String) ?: "UNKNOWN"
                
                CompanionLocation(
                    companionId = doc.id,
                    companionName = doc.getString("name") ?: "",
                    profilePhoto = doc.getString("profilePhoto") ?: "",
                    phone = doc.getString("phone") ?: "",
                    latitude = latitude,
                    longitude = longitude,
                    city = (locationMap?.get("city") as? String) ?: "",
                    area = (locationMap?.get("area") as? String) ?: "",
                    lastUpdated = updatedAt,
                    isOnline = doc.getBoolean("isCheckedIn") ?: false,
                    isCheckedIn = doc.getBoolean("isCheckedIn") ?: false,
                    skill = doc.getString("skill") ?: "HELPER",
                    availability = try {
                        WorkerAvailability.valueOf(doc.getString("availability") ?: "OFFLINE")
                    } catch (e: Exception) {
                        WorkerAvailability.OFFLINE
                    }
                )
            } catch (e: Exception) {
                android.util.Log.e("CompanionLocationRepo", "Error parsing doc: ${e.message}")
                null
            }
        }
        
        try {
            // Listen to companions collection
            companionsListener = firestore.collection(companionsCollection)
                .whereEqualTo("contractorId", contractorId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        android.util.Log.e("CompanionLocationRepo", "Companions listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    
                    if (snapshot != null) {
                        companionsMap.clear()
                        snapshot.documents.forEach { doc ->
                            parseDocument(doc)?.let { companionsMap[doc.id] = it }
                        }
                        emitCombinedResults()
                    }
                }
            
            // Listen to workers collection (OTP-logged workers)
            workersListener = firestore.collection(workersCollection)
                .whereEqualTo("contractorId", contractorId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        android.util.Log.e("CompanionLocationRepo", "Workers listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    
                    if (snapshot != null) {
                        workersMap.clear()
                        snapshot.documents.forEach { doc ->
                            parseDocument(doc)?.let { workersMap[doc.id] = it }
                        }
                        emitCombinedResults()
                    }
                }
                
        } catch (e: Exception) {
            trySend(Resource.Error(e.message ?: "Failed to set up location listener"))
        }
        
        awaitClose {
            companionsListener?.remove()
            workersListener?.remove()
        }
    }
    
    /**
     * Get single companion's location in real-time
     */
    override fun getCompanionLocationRealtime(companionId: String): Flow<Resource<CompanionLocation>> = callbackFlow {
        trySend(Resource.Loading())
        
        var listenerRegistration: ListenerRegistration? = null
        
        try {
            listenerRegistration = firestore.collection(companionsCollection)
                .document(companionId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(Resource.Error(error.message ?: "Failed to get companion location"))
                        return@addSnapshotListener
                    }
                    
                    if (snapshot != null && snapshot.exists()) {
                        try {
                            val locationMap = snapshot.get("location") as? Map<*, *>
                            
                            val location = CompanionLocation(
                                companionId = snapshot.id,
                                companionName = snapshot.getString("name") ?: "",
                                profilePhoto = snapshot.getString("profilePhoto") ?: "",
                                phone = snapshot.getString("phone") ?: "",
                                latitude = (locationMap?.get("latitude") as? Double) ?: 0.0,
                                longitude = (locationMap?.get("longitude") as? Double) ?: 0.0,
                                city = (locationMap?.get("city") as? String) ?: "",
                                area = (locationMap?.get("area") as? String) ?: "",
                                lastUpdated = (locationMap?.get("updatedAt") as? Long) ?: 0L,
                                isOnline = snapshot.getBoolean("isCheckedIn") ?: false,
                                isCheckedIn = snapshot.getBoolean("isCheckedIn") ?: false,
                                skill = snapshot.getString("skill") ?: "HELPER",
                                availability = try {
                                    WorkerAvailability.valueOf(snapshot.getString("availability") ?: "OFFLINE")
                                } catch (e: Exception) {
                                    WorkerAvailability.OFFLINE
                                }
                            )
                            
                            trySend(Resource.Success(location))
                        } catch (e: Exception) {
                            trySend(Resource.Error("Failed to parse location data"))
                        }
                    } else {
                        trySend(Resource.Error("Companion not found"))
                    }
                }
        } catch (e: Exception) {
            trySend(Resource.Error(e.message ?: "Failed to set up location listener"))
        }
        
        awaitClose {
            listenerRegistration?.remove()
        }
    }
    
    /**
     * Update companion's location in Firestore
     */
    override suspend fun updateCompanionLocation(
        companionId: String,
        latitude: Double,
        longitude: Double,
        city: String,
        area: String
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        
        try {
            val locationData = mapOf(
                "location" to mapOf(
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "city" to city,
                    "area" to area,
                    "updatedAt" to System.currentTimeMillis()
                )
            )
            
            firestore.collection(companionsCollection)
                .document(companionId)
                .update(locationData)
                .await()
            
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update location"))
        }
    }
}
