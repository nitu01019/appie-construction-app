package com.relo.appie.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * DAILY WORKER COUNT MODEL
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Tracks daily worker counts submitted by companion before checkout.
 * 
 * Categories:
 * - Male Workers (labor)
 * - Female Workers (labor)
 * - Masons (skilled workers)
 * 
 * Each category has:
 * - count: Number of workers
 * - dailyWage: Per-person daily wage
 * - totalWage: count × dailyWage (calculated)
 * 
 * FIRESTORE PATH:
 * projects/{projectId}/daily_worker_counts/{countId}
 * 
 * SCALABILITY:
 * - Subcollection per project for sharding
 * - Date-indexed for efficient queries
 * - Aggregations computed via Cloud Functions
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
data class DailyWorkerCount(
    val id: String = "",
    val projectId: String = "",
    val projectName: String = "",
    val companionId: String = "",
    val companionName: String = "",
    val managerId: String = "",
    
    // Date of the count (start of day)
    @ServerTimestamp 
    val date: Timestamp? = null,
    val dateString: String = "", // "2024-01-15" for easy queries
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MALE WORKERS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    val maleWorkerCount: Int = 0,
    val maleWorkerDailyWage: Double = 0.0,
    val maleWorkerTotalWage: Double = 0.0, // count × dailyWage
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // FEMALE WORKERS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    val femaleWorkerCount: Int = 0,
    val femaleWorkerDailyWage: Double = 0.0,
    val femaleWorkerTotalWage: Double = 0.0, // count × dailyWage
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MASONS (Skilled Workers)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    val masonCount: Int = 0,
    val masonDailyWage: Double = 0.0,
    val masonTotalWage: Double = 0.0, // count × dailyWage
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // TOTALS (Auto-calculated)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    val totalWorkers: Int = 0,          // male + female + mason
    val totalWageForDay: Double = 0.0,  // sum of all totalWages
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // METADATA
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    @ServerTimestamp 
    val submittedAt: Timestamp? = null,
    val notes: String = ""
) {
    /**
     * Calculate totals from individual counts
     */
    fun calculateTotals(): DailyWorkerCount {
        val maleTotal = maleWorkerCount * maleWorkerDailyWage
        val femaleTotal = femaleWorkerCount * femaleWorkerDailyWage
        val masonTotal = masonCount * masonDailyWage
        
        return copy(
            maleWorkerTotalWage = maleTotal,
            femaleWorkerTotalWage = femaleTotal,
            masonTotalWage = masonTotal,
            totalWorkers = maleWorkerCount + femaleWorkerCount + masonCount,
            totalWageForDay = maleTotal + femaleTotal + masonTotal
        )
    }
    
    /**
     * Validate that at least one worker count is entered
     */
    fun isValid(): Boolean {
        return totalWorkers > 0 || (maleWorkerCount > 0 || femaleWorkerCount > 0 || masonCount > 0)
    }
    
    /**
     * Get formatted summary for notification
     */
    fun getNotificationSummary(): String {
        val parts = mutableListOf<String>()
        if (maleWorkerCount > 0) parts.add("$maleWorkerCount Male")
        if (femaleWorkerCount > 0) parts.add("$femaleWorkerCount Female")
        if (masonCount > 0) parts.add("$masonCount Mason")
        return parts.joinToString(", ")
    }
    
    /**
     * Get formatted wage summary
     */
    fun getWageSummary(): String {
        return "₹${totalWageForDay.toLong()}"
    }
    
    companion object {
        /**
         * Create empty count for a project
         */
        fun createEmpty(
            projectId: String,
            projectName: String,
            companionId: String,
            companionName: String,
            managerId: String,
            dateString: String
        ): DailyWorkerCount {
            return DailyWorkerCount(
                id = "${projectId}_${dateString}_${companionId}",
                projectId = projectId,
                projectName = projectName,
                companionId = companionId,
                companionName = companionName,
                managerId = managerId,
                dateString = dateString
            )
        }
    }
}

/**
 * Monthly summary of worker counts (aggregated by Cloud Function)
 */
data class MonthlyWorkerSummary(
    val projectId: String = "",
    val projectName: String = "",
    val month: Int = 0,      // 1-12
    val year: Int = 0,       // e.g., 2024
    
    // Totals for the month
    val totalMaleWorkerDays: Int = 0,    // Sum of all male worker counts
    val totalFemaleWorkerDays: Int = 0,  // Sum of all female worker counts
    val totalMasonDays: Int = 0,         // Sum of all mason counts
    
    val totalMaleWages: Double = 0.0,
    val totalFemaleWages: Double = 0.0,
    val totalMasonWages: Double = 0.0,
    
    val grandTotalWorkerDays: Int = 0,
    val grandTotalWages: Double = 0.0,
    
    // Daily breakdown (optional - for detailed view)
    val dailyBreakdown: List<DailyWorkerCount> = emptyList(),
    
    // Metadata
    val lastUpdated: Timestamp? = null
)

/**
 * Worker category enum for UI
 */
enum class WorkerCategory(val displayName: String, val emoji: String) {
    MALE_WORKER("Male Workers", "👷"),
    FEMALE_WORKER("Female Workers", "👷‍♀️"),
    MASON("Masons", "🧱")
}
