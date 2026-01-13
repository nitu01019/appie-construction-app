package com.relo.appie.domain.model.worker

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.SkillCategory

/**
 * Worker Profile for Hyperlocal Worker Network
 * 
 * This is a simplified LinkedIn-like profile for daily wage workers.
 * Workers build trust through completed work and reviews.
 */
data class WorkerProfile(
    val workerId: String = "",
    val name: String = "",
    val phone: String = "",
    val photo: String = "",
    
    // Primary skill (Mason, Driver, Helper, etc.)
    val skill: SkillCategory = SkillCategory.HELPER,
    
    // Additional skills
    val secondarySkills: List<String> = emptyList(),
    
    // Location
    val location: Location = Location(),
    
    // Experience (e.g., "2 years", "6 months")
    val experience: String = "",
    
    // Auto-generated professional bio/tagline
    val bio: String = "",
    
    // Expected daily wage
    val dailyWage: Double = 0.0,
    
    // Current availability
    val availability: AvailabilityStatus = AvailabilityStatus.AVAILABLE,
    
    // Rating (average of all reviews, 1-5)
    val rating: Double = 0.0,
    
    // Total number of reviews
    val totalReviews: Int = 0,
    
    // Total completed jobs
    val totalJobsCompleted: Int = 0,
    
    // Phone verified - uses @PropertyName to handle Firestore 'verified' field
    @com.google.firebase.firestore.PropertyName("verified")
    val isVerified: Boolean = false,
    
    // Unique login code (e.g., "3210@K9M") - used for dashboard login
    val loginCode: String = "",
    
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    
    @ServerTimestamp
    val updatedAt: Timestamp? = null
) {
    /**
     * Display rating as stars (e.g., "4.5 ⭐")
     */
    fun displayRating(): String {
        return if (totalReviews > 0) {
            "%.1f ⭐ (%d)".format(rating, totalReviews)
        } else {
            "New"
        }
    }
    
    /**
     * Display availability with color hint
     */
    fun availabilityText(): String = availability.displayText()
}

/**
 * Worker availability status
 */
enum class AvailabilityStatus {
    AVAILABLE,      // Ready for work
    BUSY,           // Currently working
    NOT_AVAILABLE;  // Not taking work
    
    fun displayText(): String = when (this) {
        AVAILABLE -> "Available"
        BUSY -> "Busy"
        NOT_AVAILABLE -> "Not Available"
    }
    
    fun colorHex(): Long = when (this) {
        AVAILABLE -> 0xFF4CAF50      // Green
        BUSY -> 0xFFFF9800           // Orange
        NOT_AVAILABLE -> 0xFF9E9E9E  // Gray
    }
}
