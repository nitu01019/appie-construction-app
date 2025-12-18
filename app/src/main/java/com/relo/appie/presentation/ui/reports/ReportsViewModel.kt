package com.relo.appie.presentation.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.model.ExpenseCategory
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.ExpenseRepository
import com.relo.appie.domain.repository.ProjectRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ReportsViewModel - Manages report data with project expenses
 */
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val expenseRepository: ExpenseRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    private val _projectsWithExpensesState = MutableStateFlow<UiState<List<ProjectWithExpenses>>>(UiState.Loading)
    val projectsWithExpensesState: StateFlow<UiState<List<ProjectWithExpenses>>> = _projectsWithExpensesState.asStateFlow()
    
    /**
     * Load all projects with their expenses for reports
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
                
                // Get all projects
                val projectsResource = projectRepository.getAllProjects(userId).first()
                
                when (projectsResource) {
                    is Resource.Success -> {
                        val projects = projectsResource.data ?: emptyList()
                        
                        if (projects.isEmpty()) {
                            _projectsWithExpensesState.value = UiState.Empty
                            return@launch
                        }
                        
                        // For each project, get expenses
                        val projectsWithExpenses = projects.map { project ->
                            val expensesResource = expenseRepository.getExpensesByProject(project.projectId).first()
                            val expenses = when (expensesResource) {
                                is Resource.Success -> expensesResource.data ?: emptyList()
                                else -> emptyList()
                            }
                            
                            val totalExpenses = expenses.sumOf { it.amount }
                            
                            // Group by category
                            val categoryBreakdown = expenses
                                .groupBy { it.category }
                                .mapValues { (_, categoryExpenses) -> 
                                    categoryExpenses.sumOf { it.amount } 
                                }
                            
                            ProjectWithExpenses(
                                project = project,
                                expenses = expenses,
                                totalExpenses = totalExpenses,
                                categoryBreakdown = categoryBreakdown
                            )
                        }
                        
                        _projectsWithExpensesState.value = UiState.Success(projectsWithExpenses)
                    }
                    is Resource.Error -> {
                        _projectsWithExpensesState.value = UiState.Error(
                            projectsResource.message ?: "Failed to load projects"
                        )
                    }
                    is Resource.Loading -> {
                        _projectsWithExpensesState.value = UiState.Loading
                    }
                }
            } catch (e: Exception) {
                _projectsWithExpensesState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }
}
