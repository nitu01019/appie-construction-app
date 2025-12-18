package com.relo.appie.domain.repository

import com.relo.appie.domain.model.DashboardData
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

interface DashboardRepository {
    fun getDashboardData(contractorId: String): Flow<Resource<DashboardData>>
    fun getMonthlyExpenses(contractorId: String, month: Int, year: Int): Flow<Resource<Double>>
    fun getExpensesByCategory(contractorId: String): Flow<Resource<Map<String, Double>>>
}
