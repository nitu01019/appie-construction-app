package com.relo.appie.domain.model

/**
 * Summary data for a completed project
 * Used in the completion summary dialog
 */
data class ProjectSummary(
    val projectId: String,
    val projectName: String,
    val estimatedBudget: Double,
    val totalExpenses: Double,
    val companionWages: Double,
    val materialCosts: Double,
    val profitOrLoss: Double,
    val isProfit: Boolean,
    val startDate: String,
    val endDate: String,
    val duration: String
)
