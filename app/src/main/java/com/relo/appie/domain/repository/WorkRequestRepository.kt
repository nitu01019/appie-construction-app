package com.relo.appie.domain.repository

import com.relo.appie.domain.model.WorkRequest
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

/**
 * Repository for Work Request (Ping) operations
 */
interface WorkRequestRepository {
    
    /**
     * Send a work request ping from companion to contractor
     */
    suspend fun sendWorkRequest(
        companionId: String,
        companionName: String,
        companionPhone: String,
        contractorId: String,
        companionLocation: com.relo.appie.domain.model.Location
    ): Flow<Resource<WorkRequest>>
    
    /**
     * Get all pending work requests for a contractor
     */
    fun getRequestsForContractor(contractorId: String): Flow<Resource<List<WorkRequest>>>
    
    /**
     * Get all work requests sent by a companion
     */
    fun getRequestsByCompanion(companionId: String): Flow<Resource<List<WorkRequest>>>
    
    /**
     * Accept a work request and assign companion to project
     */
    suspend fun acceptRequest(requestId: String, projectId: String): Flow<Resource<WorkRequest>>
    
    /**
     * Reject a work request
     */
    suspend fun rejectRequest(requestId: String): Flow<Resource<Unit>>
}
