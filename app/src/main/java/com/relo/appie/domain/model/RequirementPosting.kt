package com.relo.appie.domain.model

import com.relo.appie.domain.model.hire.JobVisibility

/**
 * A job requirement posted by a Hirer.
 * These are one-off or short-term work needs.
 */
data class RequirementPosting(
    val requirementId: String = "",
    val hirerId: String = "",
    val hirerName: String = "",
    val hirerPhone: String = "",
    
    // Work type
    val hireType: HireType = HireType.DAILY_WAGE_WORKER,
    val customRoleTitle: String? = null,  // Used when hireType = CUSTOM
    
    // Job details
    val title: String = "",
    val description: String = "",
    val location: Location = Location(),
    val workAddress: String = "",
    
    // Requirements
    val numberOfWorkers: Int = 1,
    val experienceRequired: Boolean = false,
    
    // Pay info
    val payAmount: Double = 0.0,
    val payType: PayType = PayType.DAILY,
    
    // Timing
    val startDate: Long = System.currentTimeMillis(),
    val endDate: Long? = null,              // Null for ongoing/undefined duration
    val immediate: Boolean = true,          // Start immediately (matches Firestore field)
    val workingHours: String = "",          // e.g., "9 AM - 6 PM"
    
    // Visibility mode (FREE/PAID/URGENT)
    val visibility: JobVisibility = JobVisibility.FREE,
    
    // Status
    val status: RequirementStatus = RequirementStatus.OPEN,
    val applicantsCount: Int = 0,
    val hiredCount: Int = 0,
    val viewCount: Int = 0,
    
    // Metadata
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Payment type for job requirements
 */
enum class PayType {
    HOURLY,
    DAILY,
    WEEKLY,
    MONTHLY,
    FIXED;     // One-time fixed payment
    
    fun displayName(): String = when (this) {
        HOURLY -> "per hour"
        DAILY -> "per day"
        WEEKLY -> "per week"
        MONTHLY -> "per month"
        FIXED -> "fixed"
    }
}

/**
 * Status of a requirement posting
 */
enum class RequirementStatus {
    OPEN,       // Accepting applications
    FILLED,     // All positions filled
    CLOSED,     // Manually closed by hirer
    EXPIRED;    // Past end date
    
    fun displayName(): String = when (this) {
        OPEN -> "Open"
        FILLED -> "Filled"
        CLOSED -> "Closed"
        EXPIRED -> "Expired"
    }
}
