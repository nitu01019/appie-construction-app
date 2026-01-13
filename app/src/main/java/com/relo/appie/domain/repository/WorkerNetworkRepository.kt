package com.relo.appie.domain.repository

import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.SkillCategory
import com.relo.appie.domain.model.worker.WorkerProfile
import com.relo.appie.domain.model.worker.WorkerReview
import com.relo.appie.domain.model.worker.WorkInstance
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

/**
 * Repository for Worker Network operations
 * Handles worker profiles, work instances, and reviews
 */
interface WorkerNetworkRepository {
    
    // ═══════════════════════════════════════════════════════════════
    // WORKER PROFILE
    // ═══════════════════════════════════════════════════════════════
    
    /** Create or update worker profile */
    suspend fun saveWorkerProfile(profile: WorkerProfile): Resource<WorkerProfile>
    
    /** Get worker profile by ID */
    suspend fun getWorkerProfile(workerId: String): Resource<WorkerProfile>
    
    /** Get worker profile by phone number */
    suspend fun getWorkerProfileByPhone(phone: String): Resource<WorkerProfile>
    
    /** Update worker availability status */
    suspend fun updateAvailability(workerId: String, availability: com.relo.appie.domain.model.worker.AvailabilityStatus): Resource<Unit>
    
    // ═══════════════════════════════════════════════════════════════
    // WORKER DISCOVERY (FOR HIRERS)
    // ═══════════════════════════════════════════════════════════════
    
    /** Find workers by skill and location */
    fun findWorkers(
        skill: SkillCategory? = null,
        location: Location? = null,
        availableOnly: Boolean = true
    ): Flow<Resource<List<WorkerProfile>>>
    
    /** Get top rated workers */
    fun getTopRatedWorkers(limit: Int = 10): Flow<Resource<List<WorkerProfile>>>
    
    // ═══════════════════════════════════════════════════════════════
    // WORK INSTANCES
    // ═══════════════════════════════════════════════════════════════
    
    /** Create work request (hirer → worker) */
    suspend fun createWorkRequest(workInstance: WorkInstance): Resource<WorkInstance>
    
    /** Worker responds to request (accept/decline) */
    suspend fun respondToWorkRequest(
        workId: String, 
        accepted: Boolean
    ): Resource<WorkInstance>
    
    /** Mark work as completed */
    suspend fun completeWork(workId: String): Resource<WorkInstance>
    
    /** Get work requests for worker */
    fun getWorkerWorkRequests(workerId: String): Flow<Resource<List<WorkInstance>>>
    
    /** Get work history for worker */
    fun getWorkerWorkHistory(workerId: String): Flow<Resource<List<WorkInstance>>>
    
    /** Get hirer's work requests */
    fun getHirerWorkRequests(hirerId: String): Flow<Resource<List<WorkInstance>>>
    
    // ═══════════════════════════════════════════════════════════════
    // REVIEWS
    // ═══════════════════════════════════════════════════════════════
    
    /** Submit review for completed work */
    suspend fun submitReview(review: WorkerReview): Resource<WorkerReview>
    
    /** Get reviews for a worker */
    fun getWorkerReviews(workerId: String): Flow<Resource<List<WorkerReview>>>
    
    /** Check if work has been reviewed */
    suspend fun hasReview(workId: String): Boolean
}
