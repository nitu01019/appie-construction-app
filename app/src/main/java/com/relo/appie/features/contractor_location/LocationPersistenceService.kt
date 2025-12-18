package com.relo.appie.features.contractor_location

import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.domain.model.Location
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Step 2: Location Persistence Service
 * Writes contractor location to Firestore
 */
@Singleton
class LocationPersistenceService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val usersCollection = "users"
    
    /**
     * Save contractor location to Firestore
     * Updates /users/{contractorId} with location fields
     */
    suspend fun saveContractorLocation(
        contractorId: String,
        location: Location
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        
        try {
            val locationData = mapOf(
                "location" to mapOf(
                    "latitude" to location.latitude,
                    "longitude" to location.longitude,
                    "city" to location.city,
                    "area" to location.area,
                    "updatedAt" to System.currentTimeMillis()
                )
            )
            
            firestore.collection(usersCollection)
                .document(contractorId)
                .update(locationData)
                .await()
            
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            // If document doesn't exist, try to set instead of update
            try {
                val locationData = mapOf(
                    "location" to mapOf(
                        "latitude" to location.latitude,
                        "longitude" to location.longitude,
                        "city" to location.city,
                        "area" to location.area,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                
                firestore.collection(usersCollection)
                    .document(contractorId)
                    .set(locationData, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                
                emit(Resource.Success(Unit))
            } catch (e2: Exception) {
                emit(Resource.Error(e2.message ?: "Failed to save location"))
            }
        }
    }
    
    /**
     * Get contractor location from Firestore
     */
    suspend fun getContractorLocation(contractorId: String): Flow<Resource<Location>> = flow {
        emit(Resource.Loading())
        
        try {
            val document = firestore.collection(usersCollection)
                .document(contractorId)
                .get()
                .await()
            
            if (document.exists()) {
                val locationMap = document.get("location") as? Map<*, *>
                if (locationMap != null) {
                    val location = Location(
                        latitude = (locationMap["latitude"] as? Double) ?: 0.0,
                        longitude = (locationMap["longitude"] as? Double) ?: 0.0,
                        city = (locationMap["city"] as? String) ?: "",
                        area = (locationMap["area"] as? String) ?: "",
                        updatedAt = (locationMap["updatedAt"] as? Long) ?: 0L
                    )
                    emit(Resource.Success(location))
                } else {
                    emit(Resource.Error("No location data found"))
                }
            } else {
                emit(Resource.Error("Contractor profile not found"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to get location"))
        }
    }
}
