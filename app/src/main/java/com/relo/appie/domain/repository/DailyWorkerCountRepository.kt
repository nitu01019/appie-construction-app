package com.relo.appie.domain.repository

import com.relo.appie.domain.model.DailyWorkerCount
import com.relo.appie.domain.model.MonthlyWorkerSummary
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * DAILY WORKER COUNT REPOSITORY - Interface for Worker Count Operations
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Handles CRUD operations for daily worker counts per project.
 * 
 * OPERATIONS:
 * - Submit daily count (before checkout)
 * - Get count for specific date
 * - Get counts for date range
 * - Get monthly aggregates
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
interface DailyWorkerCountRepository {
    
    /**
     * Submit a daily worker count
     * Called before checkout
     * 
     * @param workerCount The worker count data with all categories
     * @return Resource with the saved count
     */
    suspend fun submitDailyCount(workerCount: DailyWorkerCount): Flow<Resource<DailyWorkerCount>>
    
    /**
     * Update an existing daily worker count
     * 
     * @param workerCount Updated count data
     * @return Resource with the updated count
     */
    suspend fun updateDailyCount(workerCount: DailyWorkerCount): Flow<Resource<DailyWorkerCount>>
    
    /**
     * Get worker count for a specific project and date
     * 
     * @param projectId Project ID
     * @param dateString Date string in "yyyy-MM-dd" format
     * @return Resource with the count (null if not found)
     */
    fun getDailyCountByDate(projectId: String, dateString: String): Flow<Resource<DailyWorkerCount?>>
    
    /**
     * Get all worker counts for a project within a date range
     * 
     * @param projectId Project ID
     * @param startDate Start date string "yyyy-MM-dd"
     * @param endDate End date string "yyyy-MM-dd"
     * @return Resource with list of counts
     */
    fun getDailyCountsByDateRange(
        projectId: String, 
        startDate: String, 
        endDate: String
    ): Flow<Resource<List<DailyWorkerCount>>>
    
    /**
     * Get all worker counts for a project (real-time)
     * 
     * @param projectId Project ID
     * @return Flow of counts (updates in real-time)
     */
    fun getDailyCountsForProject(projectId: String): Flow<Resource<List<DailyWorkerCount>>>
    
    /**
     * Get monthly summary for a project
     * 
     * @param projectId Project ID
     * @param month Month (1-12)
     * @param year Year (e.g., 2024)
     * @return Resource with monthly summary
     */
    fun getMonthlyAggregates(
        projectId: String, 
        month: Int, 
        year: Int
    ): Flow<Resource<MonthlyWorkerSummary>>
    
    /**
     * Get all monthly summaries for a project (for yearly view)
     * 
     * @param projectId Project ID
     * @param year Year
     * @return Resource with list of monthly summaries
     */
    fun getYearlySummaries(projectId: String, year: Int): Flow<Resource<List<MonthlyWorkerSummary>>>
    
    /**
     * Delete a daily count (admin only)
     * 
     * @param projectId Project ID
     * @param countId Count document ID
     * @return Resource with success/failure
     */
    suspend fun deleteDailyCount(projectId: String, countId: String): Flow<Resource<Unit>>
    
    /**
     * Check if count exists for today
     * 
     * @param projectId Project ID
     * @param companionId Companion ID
     * @param dateString Today's date string
     * @return true if count already exists
     */
    suspend fun hasCountForToday(
        projectId: String, 
        companionId: String, 
        dateString: String
    ): Boolean
}
