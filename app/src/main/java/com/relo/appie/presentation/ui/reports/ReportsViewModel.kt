package com.relo.appie.presentation.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.model.ExpenseCategory
import com.relo.appie.domain.model.Income
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.ExpenseRepository
import com.relo.appie.domain.repository.IncomeRepository
import com.relo.appie.domain.repository.ProjectRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ReportsViewModel - Manages report data with project expenses AND income
 * 
 * Provides complete financial reporting:
 * - Expenses per project (money out)
 * - Income/Cash received per project (money in)
 * - Balance and savings tracking
 */
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    private val _projectsWithExpensesState = MutableStateFlow<UiState<List<ProjectWithExpenses>>>(UiState.Loading)
    val projectsWithExpensesState: StateFlow<UiState<List<ProjectWithExpenses>>> = _projectsWithExpensesState.asStateFlow()
    
    init {
        loadAllProjectsWithExpenses()
    }
    
    /**
     * Load all projects with their expenses AND income for comprehensive reports
     */
    fun loadAllProjectsWithExpenses() {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _projectsWithExpensesState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                _projectsWithExpensesState.value = UiState.Loading
                
                // Combine Projects, Expenses, AND Income for reactive reporting
                kotlinx.coroutines.flow.combine(
                    projectRepository.getAllProjects(userId),
                    expenseRepository.getAllExpenses(userId),
                    incomeRepository.getAllIncome(userId)
                ) { projectsRes, expensesRes, incomeRes ->
                    val projects = (projectsRes as? Resource.Success)?.data ?: emptyList()
                    val allExpenses = (expensesRes as? Resource.Success)?.data ?: emptyList()
                    val allIncomes = (incomeRes as? Resource.Success)?.data ?: emptyList()
                    
                    if (projects.isEmpty()) return@combine UiState.Empty
                    
                    val list = projects.map { project ->
                        val projectExpenses = allExpenses.filter { it.projectId == project.projectId }
                        val projectIncomes = allIncomes.filter { it.projectId == project.projectId }
                        
                        val totalExpenses = projectExpenses.sumOf { it.amount }
                        val totalIncome = projectIncomes.sumOf { it.amount }
                        val cashBalance = totalIncome - totalExpenses
                        
                        val categoryBreakdown = projectExpenses
                            .groupBy { it.category }
                            .mapValues { (_, expenses) -> expenses.sumOf { it.amount } }
                        
                        ProjectWithExpenses(
                            project = project,
                            expenses = projectExpenses,
                            incomes = projectIncomes,
                            totalExpenses = totalExpenses,
                            totalIncome = totalIncome,
                            cashBalance = cashBalance,
                            categoryBreakdown = categoryBreakdown
                        )
                    }
                    UiState.Success(list)
                }.collect { state ->
                    _projectsWithExpensesState.value = state
                }
            } catch (e: Exception) {
                _projectsWithExpensesState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }
}
