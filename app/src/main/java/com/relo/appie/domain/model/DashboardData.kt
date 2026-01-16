package com.relo.appie.domain.model

/**
 * DashboardData - Complete dashboard metrics
 * As per PRD Dashboard requirements
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
data class DashboardData(
    // Project metrics
    val totalProjects: Int = 0,
    val runningProjects: Int = 0,
    val completedProjects: Int = 0,  // Only projects with COMPLETED status
    val runningProjectsList: List<Project> = emptyList(),
    
    // Worker metrics
    val totalWorkers: Int = 0,
    val activeWorkers: Int = 0,
    
    // Financial metrics
    val totalExpenses: Double = 0.0,
    val monthlyExpenses: Double = 0.0,
    val todayExpenses: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val todayIncome: Double = 0.0,
    val netProfit: Double = 0.0,
    val profitMargin: Double = 0.0,
    val outstandingPayments: Double = 0.0,
    
    // Activity data
    val recentExpenses: List<Expense> = emptyList(),
    val recentActivities: List<String> = emptyList(),
    val expensesByCategory: Map<String, Double> = emptyMap(),
    val monthlyTrend: List<DailyExpense> = emptyList()
)

data class DailyExpense(
    val day: Int,
    val amount: Double
)
