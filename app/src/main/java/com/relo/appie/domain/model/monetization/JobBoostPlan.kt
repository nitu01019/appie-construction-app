package com.relo.appie.domain.model.monetization

/**
 * Job Boost Plans - Visibility-based monetization
 * 
 * Pricing Strategy (Early Stage):
 * - Free posting for everyone
 * - Paid = better visibility only
 * - Never charge workers
 * - Keep pricing LOW initially
 * 
 * @see VisibilityAlgorithm for ranking logic
 */
enum class JobBoostPlan(
    val displayName: String,
    val price: Int,           // in INR
    val durationDays: Int,
    val visibilityBoost: Int, // Added to visibility score
    val reachRadiusKm: Int,   // How far the job is shown
    val isHighlighted: Boolean
) {
    /**
     * FREE - Default plan for all jobs
     * - Normal visibility
     * - Limited reach (10 km)
     * - 7 days duration
     */
    FREE(
        displayName = "Free",
        price = 0,
        durationDays = 7,
        visibilityBoost = 0,
        reachRadiusKm = 10,
        isHighlighted = false
    ),
    
    /**
     * BOOST_3D - Short-term visibility boost
     * - ₹79 for 3 days
     * - Medium reach (25 km)
     * - Higher ranking
     */
    BOOST_3D(
        displayName = "Boost 3 Days",
        price = 79,
        durationDays = 3,
        visibilityBoost = 50,
        reachRadiusKm = 25,
        isHighlighted = true
    ),
    
    /**
     * BOOST_7D - Week-long visibility boost
     * - ₹149 for 7 days
     * - High reach (50 km)
     * - Better visibility than 3D
     */
    BOOST_7D(
        displayName = "Boost 7 Days",
        price = 149,
        durationDays = 7,
        visibilityBoost = 100,
        reachRadiusKm = 50,
        isHighlighted = true
    ),
    
    /**
     * BOOST_30D - PRIMARY REVENUE PLAN
     * - ₹249 for 30 days
     * - Very high reach (100 km)
     * - Maximum regular visibility
     */
    BOOST_30D(
        displayName = "Boost 30 Days",
        price = 249,
        durationDays = 30,
        visibilityBoost = 150,
        reachRadiusKm = 100,
        isHighlighted = true
    );
    
    companion object {
        /** Get plan by name, defaults to FREE */
        fun fromString(name: String): JobBoostPlan {
            return entries.find { it.name == name } ?: FREE
        }
        
        /** Get all paid plans */
        fun paidPlans(): List<JobBoostPlan> = listOf(BOOST_3D, BOOST_7D, BOOST_30D)
        
        /** Get recommended plan */
        fun recommended(): JobBoostPlan = BOOST_30D
    }
}

/**
 * Urgent Boost - Optional add-on for immediate visibility
 * Can be added on top of any plan
 */
data class UrgentBoost(
    val isActive: Boolean = false,
    val expiresAt: Long = 0,     // Timestamp
    val durationHours: Int = 24
) {
    companion object {
        const val PRICE_24H = 49   // ₹49 for 24 hours
        const val PRICE_48H = 99   // ₹99 for 48 hours
        const val VISIBILITY_BOOST = 200  // Added to visibility score
        const val REACH_RADIUS_KM = 150   // Maximum reach
        
        /** Create 24-hour urgent boost */
        fun create24H(): UrgentBoost {
            return UrgentBoost(
                isActive = true,
                expiresAt = System.currentTimeMillis() + (24 * 60 * 60 * 1000),
                durationHours = 24
            )
        }
        
        /** Create 48-hour urgent boost */
        fun create48H(): UrgentBoost {
            return UrgentBoost(
                isActive = true,
                expiresAt = System.currentTimeMillis() + (48 * 60 * 60 * 1000),
                durationHours = 48
            )
        }
    }
    
    /** Check if urgent boost is still valid */
    fun isValid(): Boolean = isActive && System.currentTimeMillis() < expiresAt
}

/**
 * Job Visibility Settings - Combined plan + urgent
 */
data class JobVisibilitySettings(
    val plan: JobBoostPlan = JobBoostPlan.FREE,
    val urgentBoost: UrgentBoost = UrgentBoost(),
    val boostPurchasedAt: Long = 0,
    val boostExpiresAt: Long = 0
) {
    /** Check if job has active paid boost */
    fun hasPaidBoost(): Boolean = plan != JobBoostPlan.FREE && !isBoostExpired()
    
    /** Check if boost has expired */
    fun isBoostExpired(): Boolean = boostExpiresAt > 0 && System.currentTimeMillis() > boostExpiresAt
    
    /** Check if urgent boost is active */
    fun hasUrgentBoost(): Boolean = urgentBoost.isValid()
    
    /** Get total visibility boost score */
    fun getTotalBoost(): Int {
        var boost = if (!isBoostExpired()) plan.visibilityBoost else 0
        if (hasUrgentBoost()) {
            boost += UrgentBoost.VISIBILITY_BOOST
        }
        return boost
    }
    
    /** Get effective reach radius in km */
    fun getEffectiveReachKm(): Int {
        return when {
            hasUrgentBoost() -> UrgentBoost.REACH_RADIUS_KM
            hasPaidBoost() -> plan.reachRadiusKm
            else -> JobBoostPlan.FREE.reachRadiusKm
        }
    }
    
    /** Create visibility settings for a plan */
    companion object {
        fun forPlan(plan: JobBoostPlan): JobVisibilitySettings {
            val now = System.currentTimeMillis()
            val expiresAt = now + (plan.durationDays * 24 * 60 * 60 * 1000L)
            return JobVisibilitySettings(
                plan = plan,
                boostPurchasedAt = now,
                boostExpiresAt = expiresAt
            )
        }
    }
}
