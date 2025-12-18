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
     * Record check-in timestamp for companion
     */
    suspend fun checkIn(companionId: String): Flow<Resource<Long>>
    
    /**
     * Record check-out timestamp for companion  
     */
    suspend fun checkOut(companionId: String): Flow<Resource<Long>>
}

