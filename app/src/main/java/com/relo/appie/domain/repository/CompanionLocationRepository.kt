package com.relo.appie.domain.repository

import com.relo.appie.domain.model.CompanionLocation
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

/**
 * Repository for real-time companion location tracking
 * Allows managers to view live locations of all their companions
 */
interface CompanionLocationRepository {
    
    /**
     * Get real-time location updates for all companions linked to a contractor
     * Uses Firestore snapshot listener for live updates
     * @param contractorId The manager's user ID
     * @return Flow of companion locations that updates in real-time
     */
    fun getCompanionLocationsRealtime(contractorId: String): Flow<Resource<List<CompanionLocation>>>
    
    /**
     * Get single companion's location in real-time
     * @param companionId The companion's ID
     * @return Flow of companion location updates
     */
    fun getCompanionLocationRealtime(companionId: String): Flow<Resource<CompanionLocation>>
    
    /**
     * Update companion's location in Firestore
     * Called by companion app when location changes
     * @param companionId The companion's ID
     * @param latitude Current latitude
     * @param longitude Current longitude
     * @param city Reverse geocoded city name
     * @param area Reverse geocoded area name
     */
    suspend fun updateCompanionLocation(
        companionId: String,
        latitude: Double,
        longitude: Double,
        city: String = "",
        area: String = ""
    ): Flow<Resource<Unit>>
}
