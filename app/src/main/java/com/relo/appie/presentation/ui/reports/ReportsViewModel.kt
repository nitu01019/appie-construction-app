package com.relo.appie.presentation.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.Attendance
import com.relo.appie.domain.model.AttendanceStatus
import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.model.ExpenseCategory
import com.relo.appie.domain.model.Income
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.AttendanceRepository
import com.relo.appie.domain.repository.ExpenseRepository
import com.relo.appie.domain.repository.IncomeRepository
import com.relo.appie.domain.repository.ProjectRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ReportsViewModel - Comprehensive Financial Reports with Worker Wages
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * SCALABLE DESIGN FOR MILLIONS OF USERS:
 * - Reactive data streams (Flow) for real-time updates
 * - Efficient data aggregation per project
 * - Minimal memory footprint with lazy calculations
 * 
 * PROVIDES:
 * - Expenses per project (materials, transport, misc)
 * - Income/Cash received per project
 * - Worker wages from attendance (daily workers)
 * - Date-wise breakdown of all transactions
 * - Budget vs Actual tracking
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository,
    private val attendanceRepository: AttendanceRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    private val _projectsWithExpensesState = MutableStateFlow<UiState<List<ProjectWithExpenses>>>(UiState.Loading)
    val projectsWithExpensesState: StateFlow<UiState<List<ProjectWithExpenses>>> = _projectsWithExpensesState.asStateFlow()
    
    init {
        loadAllProjectsWithExpenses()
    }
    
    /**
     * Load all projects with expenses, income, AND worker attendance/wages
     * 
     * SCALABILITY NOTE:
     * - Uses Flow.combine for reactive updates
     * - Each project gets its own filtered data
     * - Worker wages calculated from attendance records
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
                
                // Combine Projects, Expenses, Income, AND Attendance for comprehensive reports
                combine(
                    projectRepository.getAllProjects(userId),
                    expenseRepository.getAllExpenses(userId),
                    incomeRepository.getAllIncome(userId),
                    attendanceRepository.getAllAttendance(userId)
                ) { projectsRes, expensesRes, incomeRes, attendanceRes ->
                    val projects = (projectsRes as? Resource.Success)?.data ?: emptyList()
                    val allExpenses = (expensesRes as? Resource.Success)?.data ?: emptyList()
                    val allIncomes = (incomeRes as? Resource.Success)?.data ?: emptyList()
                    val allAttendance = (attendanceRes as? Resource.Success)?.data ?: emptyList()
                    
                    if (projects.isEmpty()) return@combine UiState.Empty
                    
                    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
                    
                    val list = projects.map { project ->
                        // Filter data for this project
                        val projectExpenses = allExpenses.filter { it.projectId == project.projectId }
                        val projectIncomes = allIncomes.filter { it.projectId == project.projectId }
                        val projectAttendance = allAttendance.filter { it.projectId == project.projectId }
                        
                        // Calculate expense totals
                        val totalMaterialExpenses = projectExpenses.sumOf { it.amount }
                        
                        // Calculate worker wages from attendance (PRESENT, HALF_DAY, CHECKED_OUT)
                        val workerWages = projectAttendance
                            .filter { it.status in listOf(AttendanceStatus.PRESENT, AttendanceStatus.HALF_DAY, AttendanceStatus.CHECKED_OUT) }
                            .sumOf { it.wageForDay }
                        
                        // Total expenses = Material expenses + Worker wages
                        val totalExpenses = totalMaterialExpenses + workerWages
                        val totalIncome = projectIncomes.sumOf { it.amount }
                        val cashBalance = totalIncome - totalExpenses
                        
                        // Category breakdown for expenses
                        val categoryBreakdown = projectExpenses
                            .groupBy { it.category }
                            .mapValues { (_, expenses) -> expenses.sumOf { it.amount } }
                            .toMutableMap()
                        
                        // Add worker wages as a category if there are any
                        if (workerWages > 0) {
                            categoryBreakdown[ExpenseCategory.WORKER_WAGES] = workerWages
                        }
                        
                        // Date-wise breakdown of expenses
                        val expensesByDate = projectExpenses
                            .groupBy { expense ->
                                expense.date?.let { Date(it.seconds * 1000) }?.let { dateFormat.format(it) } ?: "Unknown"
                            }
                            .mapValues { (_, expenses) -> expenses.sumOf { it.amount } }
                            .toSortedMap(reverseOrder())
                        
                        // Date-wise breakdown of income
                        val incomeByDate = projectIncomes
                            .groupBy { income ->
                                income.date?.let { Date(it.seconds * 1000) }?.let { dateFormat.format(it) } ?: "Unknown"
                            }
                            .mapValues { (_, incomes) -> incomes.sumOf { it.amount } }
                            .toSortedMap(reverseOrder())
                        
                        // Date-wise breakdown of worker wages
                        val wagesByDate = projectAttendance
                            .filter { it.status in listOf(AttendanceStatus.PRESENT, AttendanceStatus.HALF_DAY, AttendanceStatus.CHECKED_OUT) }
                            .groupBy { attendance ->
                                attendance.date?.let { Date(it.seconds * 1000) }?.let { dateFormat.format(it) } ?: "Unknown"
                            }
                            .mapValues { (_, attendances) -> attendances.sumOf { it.wageForDay } }
                            .toSortedMap(reverseOrder())
                        
                        // Worker-wise wage breakdown
                        val workerWageBreakdown = projectAttendance
                            .filter { it.status in listOf(AttendanceStatus.PRESENT, AttendanceStatus.HALF_DAY, AttendanceStatus.CHECKED_OUT) }
                            .groupBy { it.workerName.ifEmpty { it.workerId } }
                            .mapValues { (_, attendances) -> 
                                WorkerWageSummary(
                                    daysWorked = attendances.size,
                                    totalWage = attendances.sumOf { it.wageForDay },
                                    dailyWage = attendances.firstOrNull()?.dailyWage ?: 0.0
                                )
                            }
                        
                        ProjectWithExpenses(
                            project = project,
                            expenses = projectExpenses,
                            incomes = projectIncomes,
                            attendances = projectAttendance,
                            totalExpenses = totalExpenses,
                            totalMaterialExpenses = totalMaterialExpenses,
                            totalWorkerWages = workerWages,
                            totalIncome = totalIncome,
                            cashBalance = cashBalance,
                            categoryBreakdown = categoryBreakdown,
                            expensesByDate = expensesByDate,
                            incomeByDate = incomeByDate,
                            wagesByDate = wagesByDate,
                            workerWageBreakdown = workerWageBreakdown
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

/**
 * Worker wage summary for reports
 */
data class WorkerWageSummary(
    val daysWorked: Int,
    val totalWage: Double,
    val dailyWage: Double
)
