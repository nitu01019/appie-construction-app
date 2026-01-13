package com.relo.appie.domain.model.monetization

import com.relo.appie.domain.model.JobListing
import com.relo.appie.domain.model.Location
import kotlin.math.*

/**
 * Visibility Algorithm - Ranks jobs based on boost plan and other factors
 * 
 * ALGORITHM OVERVIEW:
 * ------------------
 * VisibilityScore = BaseScore + PlanBoost + UrgentBoost + RecencyBoost - DistancePenalty
 * 
 * REACH LOGIC:
 * ------------
 * - Free jobs: Only shown within 10 km
 * - Boosted jobs: Shown within plan's reach radius
 * - Urgent jobs: Maximum reach (150 km)
 * 
 * IMPORTANT RULES:
 * ---------------
 * ✅ Free jobs must ALWAYS appear (never hide)
 * ✅ Paid jobs rank HIGHER but don't block free jobs
 * ✅ Workers are NEVER charged
 */
object VisibilityAlgorithm {
    
    // Score Constants
    private const val BASE_SCORE = 100
    private const val MAX_RECENCY_BOOST = 50
    private const val RECENCY_DECAY_HOURS = 48  // Full decay over 48 hours
    
    // Distance Penalty
    private const val DISTANCE_PENALTY_PER_KM = 0.5
    
    /**
     * Calculate visibility score for a job
     * Higher score = appears higher in feed
     */
    fun calculateVisibilityScore(
        job: JobListing,
        visibilitySettings: JobVisibilitySettings,
        userLocation: Location? = null
    ): Double {
        var score = BASE_SCORE.toDouble()
        
        // 1. Add plan boost
        score += visibilitySettings.getTotalBoost()
        
        // 2. Add recency boost (newer jobs rank higher)
        val hoursSincePosted = (System.currentTimeMillis() - job.createdAt) / (1000.0 * 60 * 60)
        val recencyFactor = max(0.0, 1 - (hoursSincePosted / RECENCY_DECAY_HOURS))
        score += MAX_RECENCY_BOOST * recencyFactor
        
        // 3. Subtract distance penalty (if user location available)
        if (userLocation != null && job.location.latitude != 0.0) {
            val distanceKm = calculateDistance(
                userLocation.latitude, userLocation.longitude,
                job.location.latitude, job.location.longitude
            )
            score -= distanceKm * DISTANCE_PENALTY_PER_KM
        }
        
        // 4. Boost for positions still open
        if (job.numberOfPositions > 1) {
            score += 5 * min(job.numberOfPositions, 5)  // Max +25 for 5+ positions
        }
        
        return max(0.0, score)
    }
    
    /**
     * Check if job should be visible to user based on reach radius
     */
    fun isJobVisibleToUser(
        job: JobListing,
        visibilitySettings: JobVisibilitySettings,
        userLocation: Location?
    ): Boolean {
        // Always show if no location filtering needed
        if (userLocation == null) return true
        if (job.location.latitude == 0.0) return true
        
        val distanceKm = calculateDistance(
            userLocation.latitude, userLocation.longitude,
            job.location.latitude, job.location.longitude
        )
        
        val reachRadius = visibilitySettings.getEffectiveReachKm()
        return distanceKm <= reachRadius
    }
    
    /**
     * Sort jobs by visibility score (highest first)
     * Paid jobs will naturally rank higher due to boost
     * BUT free jobs are never hidden
     */
    fun sortJobsByVisibility(
        jobs: List<JobWithVisibility>,
        userLocation: Location? = null
    ): List<JobWithVisibility> {
        return jobs
            .filter { isJobVisibleToUser(it.job, it.visibility, userLocation) }
            .sortedByDescending { calculateVisibilityScore(it.job, it.visibility, userLocation) }
    }
    
    /**
     * Get jobs for feed with proper visibility ranking
     * 
     * Returns:
     * - Urgent jobs at top
     * - Then paid boosted jobs
     * - Then free jobs (time-sorted)
     */
    fun getJobsForFeed(
        jobs: List<JobWithVisibility>,
        userLocation: Location? = null,
        limit: Int = 50
    ): List<JobWithVisibility> {
        // Separate urgent and non-urgent
        val urgentJobs = jobs.filter { it.visibility.hasUrgentBoost() }
        val regularJobs = jobs.filter { !it.visibility.hasUrgentBoost() }
        
        // Sort each group
        val sortedUrgent = sortJobsByVisibility(urgentJobs, userLocation)
        val sortedRegular = sortJobsByVisibility(regularJobs, userLocation)
        
        // Combine: urgent first, then regular
        return (sortedUrgent + sortedRegular).take(limit)
    }
    
    /**
     * Calculate distance between two coordinates (Haversine formula)
     */
    private fun calculateDistance(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val earthRadiusKm = 6371.0
        
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        
        return earthRadiusKm * c
    }
}

/**
 * Job with visibility settings - Used for ranking
 */
data class JobWithVisibility(
    val job: JobListing,
    val visibility: JobVisibilitySettings
)

/**
 * Visibility Summary - For display in UI
 */
data class VisibilitySummary(
    val planName: String,
    val reachKm: Int,
    val isHighlighted: Boolean,
    val isUrgent: Boolean,
    val expiresIn: String,
    val visibilityScore: Int
) {
    companion object {
        fun fromSettings(
            settings: JobVisibilitySettings,
            job: JobListing
        ): VisibilitySummary {
            val expiresIn = if (settings.boostExpiresAt > 0) {
                val hoursLeft = (settings.boostExpiresAt - System.currentTimeMillis()) / (1000 * 60 * 60)
                when {
                    hoursLeft < 0 -> "Expired"
                    hoursLeft < 24 -> "${hoursLeft}h left"
                    else -> "${hoursLeft / 24}d left"
                }
            } else "No expiry"
            
            return VisibilitySummary(
                planName = settings.plan.displayName,
                reachKm = settings.getEffectiveReachKm(),
                isHighlighted = settings.plan.isHighlighted,
                isUrgent = settings.hasUrgentBoost(),
                expiresIn = expiresIn,
                visibilityScore = VisibilityAlgorithm.calculateVisibilityScore(
                    job, settings, null
                ).toInt()
            )
        }
    }
}

/**
 * Reach Level - For UI display
 */
enum class ReachLevel(val displayName: String, val color: Long) {
    LOW("Low Reach", 0xFF9CA3AF),      // Gray - Free
    MEDIUM("Medium Reach", 0xFF60A5FA), // Blue - 3D
    HIGH("High Reach", 0xFF34D399),     // Green - 7D
    VERY_HIGH("Very High Reach", 0xFFFBBF24), // Yellow - 30D
    MAXIMUM("Maximum Reach", 0xFFEF4444);  // Red - Urgent
    
    companion object {
        fun fromSettings(settings: JobVisibilitySettings): ReachLevel {
            return when {
                settings.hasUrgentBoost() -> MAXIMUM
                settings.plan == JobBoostPlan.BOOST_30D -> VERY_HIGH
                settings.plan == JobBoostPlan.BOOST_7D -> HIGH
                settings.plan == JobBoostPlan.BOOST_3D -> MEDIUM
                else -> LOW
            }
        }
    }
}
