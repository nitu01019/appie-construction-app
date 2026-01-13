package com.relo.appie.domain.model.worker

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.SkillCategory

/**
 * Work Instance - Tracks a single job between Worker and Hirer
 * 
 * Flow: Request → Accept → Ongoing → Complete → Review
 * Reviews are only allowed after COMPLETED status.
 */
data class WorkInstance(
    val workId: String = "",
    
    // Worker details
    val workerId: String = "",
    val workerName: String = "",
    val workerPhone: String = "",
    
    // Hirer details  
    val hirerId: String = "",
    val hirerName: String = "",
    val hirerPhone: String = "",
    
    // Work details
    val skill: SkillCategory = SkillCategory.GENERAL,
    val location: Location = Location(),
    val description: String = "",
    
    // Agreed wage
    val dailyWage: Double = 0.0,
    
    // Status
    val status: WorkStatus = WorkStatus.PENDING,
    
    // Has review been submitted?
    val hasReview: Boolean = false,
    
    // Dates
    @ServerTimestamp
    val requestedAt: Timestamp? = null,
    
    @ServerTimestamp
    val acceptedAt: Timestamp? = null,
    
    @ServerTimestamp
    val completedAt: Timestamp? = null
)

/**
 * Work status lifecycle
 */
enum class WorkStatus {
    PENDING,     // Hirer requested, waiting for worker response
    ACCEPTED,    // Worker accepted, ready to start
    ONGOING,     // Work in progress
    COMPLETED,   // Work done, review allowed
    CANCELLED,   // Cancelled by either party
    DECLINED;    // Worker declined the request
    
    fun displayText(): String = when (this) {
        PENDING -> "Pending"
        ACCEPTED -> "Accepted"
        ONGOING -> "In Progress"
        COMPLETED -> "Completed"
        CANCELLED -> "Cancelled"
        DECLINED -> "Declined"
    }
    
    fun colorHex(): Long = when (this) {
        PENDING -> 0xFFFF9800     // Orange
        ACCEPTED -> 0xFF2196F3    // Blue
        ONGOING -> 0xFF9C27B0     // Purple
        COMPLETED -> 0xFF4CAF50   // Green
        CANCELLED -> 0xFFF44336   // Red
        DECLINED -> 0xFF9E9E9E    // Gray
    }
}
