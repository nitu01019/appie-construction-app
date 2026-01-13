package com.relo.appie.domain.model

/**
 * Unified job listing model for the Find Work matching engine.
 * Aggregates jobs from both Contractors (projects) and Hirers (requirements).
 * 
 * This is a READ-ONLY view model - it does not modify source data.
 */
data class JobListing(
    val id: String = "",
    val sourceType: JobSourceType = JobSourceType.CONTRACTOR,
    val sourceId: String = "",      // contractorId or hirerId
    
    // Display info
    val title: String = "",
    val description: String = "",
    val postedByName: String = "",
    val postedByPhone: String = "",
    val postedByVerified: Boolean = false,
    
    // Work details
    val requiredSkill: SkillCategory = SkillCategory.GENERAL,
    val numberOfPositions: Int = 1,
    val experienceRequired: Boolean = false,
    
    // Location
    val location: Location = Location(),
    val workAddress: String = "",
    
    // Pay info
    val payAmount: Double = 0.0,
    val payType: PayType = PayType.DAILY,
    
    // Timing
    val startDate: Long = System.currentTimeMillis(),
    val endDate: Long? = null,
    val isImmediate: Boolean = true,
    val durationDays: Int? = null,
    val workingHours: String = "",
    
    // Metadata
    val createdAt: Long = System.currentTimeMillis(),
    val status: JobStatus = JobStatus.OPEN,
    val applicantsCount: Int = 0,
    
    // Corporate Fields - Basic
    val companyLogo: String? = null,
    val workMode: String? = null,
    val benefits: List<String> = emptyList(),
    val packageMin: Long? = null,
    val packageMax: Long? = null,
    val industry: String? = null,
    val minExperience: Int = 0,
    val maxExperience: Int = 0,
    
    // Corporate Fields - Classification (NEW)
    val designation: String = "",
    val department: String = "",
    val role: String = "",
    val industryType: String = "",
    val employmentType: String = "",
    val shift: String = "",
    
    // Corporate Fields - Skills (NEW)
    val mustHaveSkills: List<String> = emptyList(),
    val goodToHaveSkills: List<String> = emptyList(),
    
    // Corporate Fields - Time & Venue (NEW)
    val eventStartDate: String = "",
    val eventEndDate: String = "",
    val eventTiming: String = "",
    val contactPerson: String = "",
    val contactPhone: String = "",
    val venueAddress: String = "",
    val venueCity: String = "",
    val venueState: String = "",
    val venuePincode: String = "",
    
    // Corporate Fields - Education (NEW)
    val educationRequired: List<String> = emptyList(),
    
    // ══════════════════════════════════════════════════════════════════
    // MONETIZATION - Visibility & Boost Settings
    // ══════════════════════════════════════════════════════════════════
    val boostPlan: String = "FREE",           // JobBoostPlan enum name
    val isUrgent: Boolean = false,            // Urgent add-on active
    val boostPurchasedAt: Long = 0,           // When boost was purchased
    val boostExpiresAt: Long = 0,             // When boost expires
    val urgentExpiresAt: Long = 0,            // When urgent expires
    val isHighlighted: Boolean = false        // Visual highlight in job card
) {
    /**
     * Calculate days from now until start date
     */
    fun daysUntilStart(): Int {
        val now = System.currentTimeMillis()
        val diff = startDate - now
        return if (diff <= 0) 0 else (diff / (24 * 60 * 60 * 1000)).toInt()
    }
    
    /**
     * Calculate hours since posting
     */
    fun hoursAgo(): Long {
        val now = System.currentTimeMillis()
        return (now - createdAt) / (60 * 60 * 1000)
    }
    
    /**
     * Format pay for display
     */
    fun formattedPay(): String {
        return "₹${payAmount.toLong()} ${payType.displayName()}"
    }
    
    fun formattedExperience(): String {
        return if (minExperience == 0 && maxExperience == 0) "Fresher"
        else if (maxExperience == 0) "$minExperience+ Yrs"
        else "$minExperience - $maxExperience Yrs"
    }
    
    private fun formatSalary(amount: Long): String {
        return when {
            amount >= 100000 -> "${amount / 100000}L"
            amount >= 1000 -> "${amount / 1000}K"
            else -> amount.toString()
        }
    }
    
    /**
     * Get relative time string
     */
    fun timeAgo(): String {
        val hours = hoursAgo()
        return when {
            hours < 1 -> "Just now"
            hours < 24 -> "${hours}h ago"
            hours < 48 -> "Yesterday"
            hours < 168 -> "${hours / 24}d ago"
            else -> "${hours / 168}w ago"
        }
    }
}

/**
 * Source of the job listing
 */
enum class JobSourceType {
    CONTRACTOR,  // From existing Contractor projects
    HIRER;       // From new Hire requirements
    
    fun displayName(): String = when (this) {
        CONTRACTOR -> "Contractor"
        HIRER -> "Hirer"
    }
    
    fun badgeColor(): Long = when (this) {
        CONTRACTOR -> 0xFF1976D2  // Blue
        HIRER -> 0xFF388E3C       // Green
    }
}

/**
 * Status of a job listing
 */
enum class JobStatus {
    OPEN,
    FILLED,
    CLOSED;
    
    fun displayName(): String = when (this) {
        OPEN -> "Open"
        FILLED -> "Filled"
        CLOSED -> "Closed"
    }
}
