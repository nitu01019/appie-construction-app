package com.relo.appie.domain.model.worker

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * Worker Review - Trust from Real Work
 * 
 * Rules:
 * - Only allowed after WorkInstance is COMPLETED
 * - One review per work instance
 * - Cannot be edited or deleted
 * - Linked to workId for verification
 */
data class WorkerReview(
    val reviewId: String = "",
    
    // Link to completed work
    val workId: String = "",
    
    // Worker being reviewed
    val workerId: String = "",
    
    // Hirer giving review
    val hirerId: String = "",
    val hirerName: String = "",
    
    // Rating (1-5 stars)
    val rating: Int = 0,
    
    // Optional comment
    val comment: String = "",
    
    // Timestamp
    @ServerTimestamp
    val createdAt: Timestamp? = null
) {
    /**
     * Display rating as stars
     */
    fun displayStars(): String = "⭐".repeat(rating)
    
    /**
     * Validate rating is in range
     */
    fun isValid(): Boolean = rating in 1..5 && workId.isNotBlank() && workerId.isNotBlank()
}
