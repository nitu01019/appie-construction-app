package com.relo.appie.domain.repository

import com.relo.appie.domain.model.Companion
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

/**
 * Repository for Companion (Worker) operations
 */
interface CompanionRepository {
    
    /**
     * Create new companion profile (first-time registration)
     */
    suspend fun createCompanion(companion: Companion): Flow<Resource<Companion>>
    
    /**
     * Get companion by Firebase Auth userId
     */
    fun getCompanionByUserId(userId: String): Flow<Resource<Companion?>>
    
    /**
     * Get all companions linked to a contractor
     */
    fun getCompanionsByContractor(contractorId: String): Flow<Resource<List<Companion>>>
    
    /**
     * Update companion profile
     */
    suspend fun updateCompanion(companion: Companion): Flow<Resource<Companion>>
    
    /**
     * Check if companion profile exists for user
     */
    suspend fun hasCompanionProfile(userId: String): Boolean
    
    /**
     * Record check-in timestamp for companion with photo and location
     * @param companionId The companion's ID
     * @param photoUri Optional photo URI (can be empty string if not captured)
     * @param latitude Location latitude (0.0 if not available)
     * @param longitude Location longitude (0.0 if not available)
     */
    suspend fun checkIn(
        companionId: String, 
        photoUri: String = "", 
        latitude: Double = 0.0, 
        longitude: Double = 0.0
    ): Flow<Resource<Long>>
    
    /**
     * Record check-out timestamp for companion with photo and location
     * @param companionId The companion's ID  
     * @param photoUri Optional photo URI (can be empty string if not captured)
     * @param latitude Location latitude (0.0 if not available)
     * @param longitude Location longitude (0.0 if not available)
     */
    suspend fun checkOut(
        companionId: String,
        photoUri: String = "",
        latitude: Double = 0.0,
        longitude: Double = 0.0
    ): Flow<Resource<Long>>
    
    /**
     * Remove companion from manager's team
     * This removes the companion record and their association with the manager
     * The companion can be re-added later by the same or different manager
     * 
     * @param companionId The companion's ID to remove
     * @param contractorId The manager's ID (for verification)
     */
    suspend fun removeCompanion(companionId: String, contractorId: String): Flow<Resource<Unit>>
}

