package com.relo.appie.domain.repository

import com.relo.appie.domain.model.BookingRequest
import com.relo.appie.domain.model.BookingStatus
import com.relo.appie.domain.model.Companion as WorkerCompanion
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.WorkerAvailability
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

/**
 * Repository for Worker Dashboard operations
 * Handles availability, location broadcasting, booking requests, and earnings
 */
interface WorkerDashboardRepository {
    
    // ═══════════════════════════════════════════════════════════════════
    // AVAILABILITY & LOCATION
    // ═══════════════════════════════════════════════════════════════════
    
    /**
     * Update worker's availability status (AVAILABLE/OFFLINE/BUSY)
     * @param workerId The worker's profile ID
     * @param availability New availability status
     */
    suspend fun updateAvailability(
        workerId: String, 
        availability: WorkerAvailability
    ): Flow<Resource<Unit>>
    
    /**
     * Broadcast worker's current location to Firestore
     * Called periodically (every 30-60 seconds) when worker is online
     * @param workerId The worker's profile ID
     * @param location Current GPS location
     */
    suspend fun updateLocation(
        workerId: String, 
        location: Location
    ): Flow<Resource<Unit>>
    
    /**
     * Get current worker profile with real-time updates
     * @param workerId The worker's profile ID
     */
    fun getWorkerProfile(workerId: String): Flow<Resource<WorkerCompanion?>>
    
    /**
     * Get worker profile by phone number (for login)
     * @param phoneNumber The worker's phone number (10 digits without country code)
     */
    fun getWorkerByPhone(phoneNumber: String): Flow<Resource<WorkerCompanion?>>
    
    /**
     * Get worker profile by login code (for code-based login)
     * @param loginCode The worker's unique login code (e.g., "3210@K9M")
     */
    fun getWorkerByLoginCode(loginCode: String): Flow<Resource<WorkerCompanion?>>
    
    // ═══════════════════════════════════════════════════════════════════
    // BOOKING REQUESTS - REAL-TIME LISTENERS
    // ═══════════════════════════════════════════════════════════════════
    
    /**
     * Listen for incoming booking requests in real-time
     * Returns Flow that emits whenever a new PENDING request comes in
     * @param workerId The worker's profile ID
     */
    fun listenForBookingRequests(workerId: String): Flow<BookingRequest?>
    
    /**
     * Get active booking for worker (ACCEPTED, EN_ROUTE, ARRIVED, IN_PROGRESS)
     * @param workerId The worker's profile ID
     */
    fun getActiveBooking(workerId: String): Flow<BookingRequest?>
    
    /**
     * Accept a booking request
     * Updates status to ACCEPTED and sets acceptedAt timestamp
     * @param requestId The booking request ID
     */
    suspend fun acceptBooking(requestId: String): Flow<Resource<Unit>>
    
    /**
     * Reject a booking request
     * Updates status to REJECTED
     * @param requestId The booking request ID
     */
    suspend fun rejectBooking(requestId: String): Flow<Resource<Unit>>
    
    /**
     * Update booking status (EN_ROUTE, ARRIVED, etc.)
     * @param requestId The booking request ID
     * @param status New status
     */
    suspend fun updateBookingStatus(
        requestId: String, 
        status: BookingStatus
    ): Flow<Resource<Unit>>
    
    // ═══════════════════════════════════════════════════════════════════
    // OTP VERIFICATION
    // ═══════════════════════════════════════════════════════════════════
    
    /**
     * Verify OTP entered by worker
     * Compares with OTP stored in booking request
     * @param requestId The booking request ID
     * @param enteredOtp The OTP entered by worker
     * @return Success if OTP matches, Error otherwise
     */
    suspend fun verifyOtp(
        requestId: String, 
        enteredOtp: String
    ): Flow<Resource<Boolean>>
    
    /**
     * Start work after OTP verification
     * Updates status to IN_PROGRESS and sets workStartedAt
     * @param requestId The booking request ID
     */
    suspend fun startWork(requestId: String): Flow<Resource<Unit>>
    
    /**
     * Complete the job
     * Updates status to COMPLETED and sets completedAt
     * @param requestId The booking request ID
     */
    suspend fun completeJob(requestId: String): Flow<Resource<Unit>>
    
    // ═══════════════════════════════════════════════════════════════════
    // EARNINGS & HISTORY
    // ═══════════════════════════════════════════════════════════════════
    
    /**
     * Get earnings summary for worker
     * @param workerId The worker's profile ID
     * @return Earnings summary with today/week/month totals
     */
    fun getEarnings(workerId: String): Flow<Resource<EarningsSummary>>
    
    /**
     * Get job history for worker
     * @param workerId The worker's profile ID
     * @param limit Max number of records to fetch
     */
    fun getJobHistory(
        workerId: String, 
        limit: Int = 20
    ): Flow<Resource<List<BookingRequest>>>
}

/**
 * Earnings summary for dashboard display
 */
data class EarningsSummary(
    val todayEarnings: Double = 0.0,
    val todayJobs: Int = 0,
    val weekEarnings: Double = 0.0,
    val weekJobs: Int = 0,
    val monthEarnings: Double = 0.0,
    val monthJobs: Int = 0,
    val totalEarnings: Double = 0.0,
    val totalJobs: Int = 0
)
