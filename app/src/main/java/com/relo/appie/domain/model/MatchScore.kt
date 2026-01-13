package com.relo.appie.domain.model

/**
 * Score result from the job matching engine.
 * Contains the final score and all component scores for debugging/display.
 */
data class MatchScore(
    val jobId: String,
    val finalScore: Double,
    
    // Component scores (0-100 each)
    val locationScore: Int,
    val skillScore: Int,
    val availabilityScore: Int,
    val freshnessScore: Int,
    
    // Additional info
    val distanceKm: Double
) {
    /**
     * Get match quality label
     */
    fun matchQuality(): MatchQuality = when {
        finalScore >= 80 -> MatchQuality.EXCELLENT
        finalScore >= 60 -> MatchQuality.GOOD
        finalScore >= 40 -> MatchQuality.FAIR
        else -> MatchQuality.LOW
    }
    
    /**
     * Format distance for display
     */
    fun formattedDistance(): String = when {
        distanceKm < 1 -> "${(distanceKm * 1000).toInt()}m"
        distanceKm < 10 -> String.format("%.1f km", distanceKm)
        else -> "${distanceKm.toInt()} km"
    }
    
    companion object {
        /**
         * Default score for MVP when not applying matching algorithm
         */
        fun default() = MatchScore(
            jobId = "",
            finalScore = 50.0,
            locationScore = 50,
            skillScore = 50,
            availabilityScore = 50,
            freshnessScore = 50,
            distanceKm = 0.0
        )
    }
}

/**
 * Match quality levels for display
 */
enum class MatchQuality {
    EXCELLENT,  // 80-100
    GOOD,       // 60-79
    FAIR,       // 40-59
    LOW;        // 0-39
    
    fun displayName(): String = when (this) {
        EXCELLENT -> "Excellent Match"
        GOOD -> "Good Match"
        FAIR -> "Fair Match"
        LOW -> "Available"
    }
    
    fun color(): Long = when (this) {
        EXCELLENT -> 0xFF4CAF50  // Green
        GOOD -> 0xFF8BC34A       // Light Green
        FAIR -> 0xFFFFC107       // Amber
        LOW -> 0xFF9E9E9E        // Grey
    }
}
