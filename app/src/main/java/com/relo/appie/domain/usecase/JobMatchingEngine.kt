package com.relo.appie.domain.usecase

import com.relo.appie.domain.model.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Job Matching Engine
 * 
 * Implements the scoring algorithm for matching workers to job listings.
 * This is a pure domain logic class with no external dependencies.
 * 
 * Scoring Formula:
 * FinalScore = (LocationScore × 0.40) + (SkillScore × 0.30) 
 *            + (AvailabilityScore × 0.20) + (FreshnessScore × 0.10)
 */
@Singleton
class JobMatchingEngine @Inject constructor() {
    
    companion object {
        // Weights for scoring components
        private const val WEIGHT_LOCATION = 0.40
        private const val WEIGHT_SKILL = 0.30
        private const val WEIGHT_AVAILABILITY = 0.20
        private const val WEIGHT_FRESHNESS = 0.10
    }
    
    /**
     * Rank all job listings based on worker profile and filters.
     * Returns list sorted by match score (highest first).
     */
    fun rankJobs(
        jobs: List<JobListing>,
        workerLocation: Location,
        workerSkill: SkillCategory,
        filters: JobFilters
    ): List<Pair<JobListing, MatchScore>> {
        return jobs
            .filter { job -> applyFilters(job, workerLocation, filters) }
            .map { job -> 
                val score = calculateScore(job, workerLocation, workerSkill)
                job to score
            }
            .sortedByDescending { it.second.finalScore }
    }
    
    /**
     * Apply filters to a job listing.
     * Returns true if job passes all filters.
     */
    private fun applyFilters(
        job: JobListing, 
        workerLocation: Location,
        filters: JobFilters
    ): Boolean {
        // Only show open jobs
        if (job.status != JobStatus.OPEN) return false
        
        // Distance filter
        if (filters.maxDistanceKm != null) {
            val distance = workerLocation.distanceTo(job.location)
            if (distance > filters.maxDistanceKm) return false
        }
        
        // Pay range filter
        if (filters.minPay != null && job.payAmount < filters.minPay) return false
        if (filters.maxPay != null && job.payAmount > filters.maxPay) return false
        
        // Skill category filter
        if (filters.skillCategories.isNotEmpty() && 
            job.requiredSkill !in filters.skillCategories) {
            return false
        }
        
        // Immediate only filter
        if (filters.immediateOnly && !job.isImmediate) return false
        
        // Source type filter
        if (filters.sourceTypes.isNotEmpty() && 
            job.sourceType !in filters.sourceTypes) {
            return false
        }
        
        return true
    }
    
    /**
     * Calculate match score for a job listing against worker profile.
     */
    fun calculateScore(
        job: JobListing,
        workerLocation: Location,
        workerSkill: SkillCategory
    ): MatchScore {
        val distanceKm = workerLocation.distanceTo(job.location)
        
        // Location Score (40% weight)
        val locationScore = calculateLocationScore(distanceKm)
        
        // Skill Score (30% weight)
        val skillScore = calculateSkillScore(job.requiredSkill, workerSkill)
        
        // Availability Score (20% weight)
        val availabilityScore = calculateAvailabilityScore(job)
        
        // Freshness Score (10% weight)
        val freshnessScore = calculateFreshnessScore(job)
        
        // Calculate weighted final score
        val finalScore = (locationScore * WEIGHT_LOCATION) +
                        (skillScore * WEIGHT_SKILL) +
                        (availabilityScore * WEIGHT_AVAILABILITY) +
                        (freshnessScore * WEIGHT_FRESHNESS)
        
        return MatchScore(
            jobId = job.id,
            finalScore = finalScore,
            locationScore = locationScore,
            skillScore = skillScore,
            availabilityScore = availabilityScore,
            freshnessScore = freshnessScore,
            distanceKm = distanceKm
        )
    }
    
    /**
     * Calculate location score based on distance.
     * Closer jobs get higher scores.
     */
    private fun calculateLocationScore(distanceKm: Double): Int {
        return when {
            distanceKm < 2.0 -> 100    // Very close (walking distance)
            distanceKm < 5.0 -> 80     // Close (short commute)
            distanceKm < 10.0 -> 60    // Moderate distance
            distanceKm < 20.0 -> 40    // Far but reachable
            distanceKm < 50.0 -> 20    // Long commute
            else -> 0                   // Too far
        }
    }
    
    /**
     * Calculate skill match score.
     * Exact match = 100, Related skill = 50, No match = 0
     */
    private fun calculateSkillScore(
        requiredSkill: SkillCategory,
        workerSkill: SkillCategory
    ): Int {
        return when {
            requiredSkill == workerSkill -> 100
            requiredSkill == SkillCategory.GENERAL -> 80
            workerSkill == SkillCategory.GENERAL -> 60
            requiredSkill.isRelatedTo(workerSkill) -> 50
            workerSkill.isRelatedTo(requiredSkill) -> 50
            else -> 0
        }
    }
    
    /**
     * Calculate availability score based on start date.
     * Immediate/today jobs get higher scores.
     */
    private fun calculateAvailabilityScore(job: JobListing): Int {
        if (job.isImmediate) return 100
        
        val daysUntilStart = job.daysUntilStart()
        return when {
            daysUntilStart <= 0 -> 100   // Today/immediate
            daysUntilStart <= 3 -> 85    // Next few days
            daysUntilStart <= 7 -> 70    // This week
            daysUntilStart <= 14 -> 50   // Next 2 weeks
            daysUntilStart <= 30 -> 40   // This month
            else -> 20                    // Later
        }
    }
    
    /**
     * Calculate freshness score based on posting time.
     * Recent postings get higher scores.
     */
    private fun calculateFreshnessScore(job: JobListing): Int {
        val hoursOld = job.hoursAgo()
        return when {
            hoursOld < 1 -> 100      // Just posted
            hoursOld < 3 -> 90       // Within 3 hours
            hoursOld < 6 -> 80       // Within 6 hours
            hoursOld < 12 -> 70      // Within 12 hours
            hoursOld < 24 -> 60      // Within 1 day
            hoursOld < 48 -> 50      // Within 2 days
            hoursOld < 72 -> 40      // Within 3 days
            hoursOld < 168 -> 30     // Within 1 week
            else -> 20               // Older
        }
    }
}
