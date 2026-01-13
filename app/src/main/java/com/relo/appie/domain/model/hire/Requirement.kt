package com.relo.appie.domain.model.hire

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * A job requirement posted by a Hirer
 * Workers can discover and apply to these requirements
 * 
 * This is part of the isolated Hire Module for role-less hiring flow.
 */
data class Requirement(
    val requirementId: String = "",
    val hirerId: String = "",       // Link to HireProfile
    val hirerName: String = "",     // Denormalized for display
    val hirerPhone: String = "",
    
    // Job details
    val title: String = "",         // e.g. "Truck Driver Needed"
    val workType: WorkType = WorkType.DAILY_WAGE_WORKER,
    val customWorkType: String = "", // For OTHER type
    val description: String = "",   // Optional notes
    
    // Location
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val city: String = "",
    val area: String = "",
    val locationDescription: String = "", // e.g. "Near ABC Market"
    
    // Duration & Schedule
    val workDuration: WorkDuration = WorkDuration.DAILY,
    val startDate: Long = 0L,       // Epoch millis
    val endDate: Long? = null,      // For contract/monthly
    
    // Compensation
    val salaryAmount: Double = 0.0,
    val salaryType: SalaryType = SalaryType.PER_DAY,
    
    // Status & Stats
    val status: RequirementStatus = RequirementStatus.ACTIVE,
    val viewCount: Int = 0,
    val applicantCount: Int = 0,
    
    // Timestamps
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val closedAt: Timestamp? = null
)

/**
 * Type of work needed
 */
enum class WorkType {
    DAILY_WAGE_WORKER,  // दिहाड़ी मजदूर
    SHOP_HELPER,        // दुकान सहायक
    MARKET_HELPER,      // मंडी सहायक
    TRUCK_DRIVER,       // ट्रक ड्राइवर
    TRACTOR_DRIVER,     // ट्रैक्टर ड्राइवर
    LOADER_UNLOADER,    // लोडर/अनलोडर
    HELPER_ASSISTANT,   // सहायक
    OTHER               // Custom role
}

/**
 * Duration of work
 */
enum class WorkDuration {
    DAILY,      // Single day
    WEEKLY,     // 1 week
    MONTHLY,    // 1 month
    CONTRACT    // Fixed contract period
}

/**
 * Salary payment type
 */
enum class SalaryType {
    PER_DAY,
    PER_WEEK,
    PER_MONTH,
    FIXED_CONTRACT
}

/**
 * Status of a requirement posting
 */
enum class RequirementStatus {
    ACTIVE,     // Open for applications
    PAUSED,     // Temporarily hidden
    CLOSED,     // Filled or cancelled
    EXPIRED     // Auto-closed after time
}
