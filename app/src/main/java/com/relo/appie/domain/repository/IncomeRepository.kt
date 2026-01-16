package com.relo.appie.domain.repository

import android.net.Uri
import com.relo.appie.domain.model.Income
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

/**
 * IncomeRepository - Repository interface for income/cash received operations
 * 
 * Handles all income/payment tracking from clients for projects
 */
interface IncomeRepository {
    
    /**
     * Get all income entries for a contractor
     */
    fun getAllIncome(contractorId: String): Flow<Resource<List<Income>>>
    
    /**
     * Get all income entries for a specific project
     */
    fun getIncomeByProject(projectId: String): Flow<Resource<List<Income>>>
    
    /**
     * Get income entries by date range
     */
    fun getIncomeByDateRange(
        contractorId: String,
        startDate: Long,
        endDate: Long
    ): Flow<Resource<List<Income>>>
    
    /**
     * Add a new income entry
     */
    suspend fun addIncome(income: Income, proofUri: Uri?): Flow<Resource<Income>>
    
    /**
     * Update an existing income entry
     */
    suspend fun updateIncome(income: Income, proofUri: Uri?): Flow<Resource<Income>>
    
    /**
     * Delete an income entry
     */
    suspend fun deleteIncome(incomeId: String): Flow<Resource<Boolean>>
    
    /**
     * Get total income for a contractor (reactive)
     */
    suspend fun getTotalIncome(contractorId: String): Flow<Resource<Double>>
    
    /**
     * Get total income for a specific project (reactive)
     */
    fun getTotalIncomeByProject(projectId: String): Flow<Resource<Double>>
}
