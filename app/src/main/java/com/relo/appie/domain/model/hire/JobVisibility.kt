package com.relo.appie.domain.model.hire

/**
 * Job Visibility Mode
 * Controls how a job posting appears in the feed and search.
 * 
 * Based on LinkedIn-inspired tiered visibility model adapted for India's daily wage reality.
 */
enum class JobVisibility {
    /**
     * FREE JOB (Default)
     * - 7 days visibility
     * - Lower feed priority
     * - Basic matching
     * - Best for: Small shop owners, individuals, daily wage needs
     */
    FREE,
    
    /**
     * PAID JOB (Boosted)
     * - 30 days visibility
     * - Higher feed priority
     * - Wider distance radius
     * - Highlighted card
     * - Best for: Contractors, urgent hiring, multiple workers
     */
    PAID,
    
    /**
     * URGENT JOB (Premium - Future)
     * - Pushed to top
     * - Instant notifications to matching workers
     * - Fastest responses
     */
    URGENT;
    
    fun displayName(): String = when (this) {
        FREE -> "Free"
        PAID -> "Boosted"
        URGENT -> "Urgent"
    }
    
    fun description(): String = when (this) {
        FREE -> "7 days • Basic visibility"
        PAID -> "30 days • Higher priority • Highlighted"
        URGENT -> "Top of feed • Instant notifications"
    }
    
    /**
     * Visibility duration in days
     */
    fun durationDays(): Int = when (this) {
        FREE -> 7
        PAID -> 30
        URGENT -> 30
    }
    
    /**
     * Feed priority weight (higher = appears first)
     */
    fun priorityWeight(): Double = when (this) {
        FREE -> 1.0
        PAID -> 2.0
        URGENT -> 3.0
    }
    
    /**
     * Distance radius multiplier
     */
    fun radiusMultiplier(): Double = when (this) {
        FREE -> 1.0
        PAID -> 1.5
        URGENT -> 2.0
    }
}
