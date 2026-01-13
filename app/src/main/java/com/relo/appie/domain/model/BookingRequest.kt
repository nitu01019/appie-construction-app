package com.relo.appie.domain.model

/**
 * Booking Request from Customer App
 * Real-time Firestore document from booking_requests collection
 */
data class BookingRequest(
    val requestId: String = "",
    val workerId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val skill: String = "",  // HELPER, MASON, ELECTRICIAN, etc.
    val pickupLocation: Location = Location(),
    val address: String = "",
    val status: BookingStatus = BookingStatus.PENDING,
    val otp: String? = null,
    val otpVerified: Boolean = false,
    val estimatedWage: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    // Status change timestamps
    val acceptedAt: Long? = null,
    val arrivedAt: Long? = null,
    val workStartedAt: Long? = null,
    val completedAt: Long? = null
) {
    /**
     * Calculate distance from worker to pickup location
     */
    fun distanceFrom(workerLocation: Location): Double {
        return workerLocation.distanceTo(pickupLocation)
    }
    
    /**
     * Check if request is still actionable (pending and not expired)
     * Requests expire after 30 seconds
     */
    fun isActionable(): Boolean {
        val thirtySecondsMs = 30_000L
        return status == BookingStatus.PENDING && 
               (System.currentTimeMillis() - createdAt) < thirtySecondsMs
    }
    
    /**
     * Check if OTP verification is required (when arrived)
     */
    fun requiresOtpVerification(): Boolean {
        return status == BookingStatus.ARRIVED && !otpVerified
    }
}

/**
 * Booking Status Flow:
 * PENDING → ACCEPTED → EN_ROUTE → ARRIVED → IN_PROGRESS → COMPLETED
 *        ↘ REJECTED
 *                   ↘ CANCELLED (at any point by customer)
 */
enum class BookingStatus {
    PENDING,        // Waiting for worker response
    ACCEPTED,       // Worker accepted, preparing to leave
    REJECTED,       // Worker declined
    EN_ROUTE,       // Worker is on the way
    ARRIVED,        // Worker reached pickup location
    IN_PROGRESS,    // Work has started (OTP verified)
    COMPLETED,      // Work finished
    CANCELLED       // Cancelled by customer/system
}
