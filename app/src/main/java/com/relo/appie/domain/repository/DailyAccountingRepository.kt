package com.relo.appie.domain.repository

import com.relo.appie.domain.model.DailyAccounting
import com.relo.appie.domain.model.MonthlyAccounting
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

/**
 * Repository for daily accounting operations
 */
interface DailyAccountingRepository {
    
    /**
     * Get or create today's accounting record
     */
    fun getTodayAccounting(userId: String): Flow<Resource<DailyAccounting>>
    
    /**
     * Add expense to today's total (atomic increment)
     */
    suspend fun addExpense(userId: String, amount: Double): Flow<Resource<DailyAccounting>>
    
    /**
     * Add income to today's total (atomic increment)
     */
    suspend fun addIncome(userId: String, amount: Double): Flow<Resource<DailyAccounting>>
    
    /**
     * Get monthly totals by aggregating daily records
     */
    fun getMonthlyTotals(userId: String, month: Int, year: Int): Flow<Resource<MonthlyAccounting>>
    
    /**
     * Get accounting for a specific date
     */
    fun getAccountingByDate(userId: String, date: String): Flow<Resource<DailyAccounting>>
}
