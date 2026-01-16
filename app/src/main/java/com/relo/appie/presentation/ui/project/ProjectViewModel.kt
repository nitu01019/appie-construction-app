package com.relo.appie.presentation.ui.project

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Timestamp
import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.model.Income
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.ProjectPhoto
import com.relo.appie.domain.model.ProjectStatus
import com.relo.appie.domain.model.ProjectType
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.ExpenseRepository
import com.relo.appie.domain.repository.IncomeRepository
import com.relo.appie.domain.repository.ProjectRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.relo.appie.domain.model.ProjectSummary

/**
 * ProjectViewModel - Manages project operations
 * As per PRD Feature 3: Project Management
 * 
 * Now includes Income/Cash Received tracking per project
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@HiltViewModel
class ProjectViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository,
    private val workerRepository: com.relo.appie.domain.repository.WorkerRepository,
    private val chatRepository: com.relo.appie.domain.repository.ChatRepository,
    private val auth: FirebaseAuth,
    private val managerDataCache: com.relo.appie.data.cache.ManagerDataCache
) : ViewModel() {
    
    // Project List State
    private val _projectsState = MutableStateFlow<UiState<List<Project>>>(UiState.Loading)
    val projectsState: StateFlow<UiState<List<Project>>> = _projectsState.asStateFlow()
    
    // PRE-RENDERING: Expose cached projects for instant UI display
    val preRenderedProjects: StateFlow<List<Project>> = managerDataCache.preRenderedProjects
    
    // Unified Accounting State (Project + Expenses + Derived Totals)
    private val _projectAccountingState = MutableStateFlow<UiState<ProjectWithAccounting>>(UiState.Loading)
    val projectAccountingState: StateFlow<UiState<ProjectWithAccounting>> = _projectAccountingState.asStateFlow()
    
    // Assigned Workers State
    private val _assignedWorkersState = MutableStateFlow<UiState<List<com.relo.appie.domain.model.Worker>>>(UiState.Empty)
    val assignedWorkersState: StateFlow<UiState<List<com.relo.appie.domain.model.Worker>>> = _assignedWorkersState.asStateFlow()
    
    // All Workers State (for selection)
    private val _allWorkersState = MutableStateFlow<UiState<List<com.relo.appie.domain.model.Worker>>>(UiState.Loading)
    val allWorkersState: StateFlow<UiState<List<com.relo.appie.domain.model.Worker>>> = _allWorkersState.asStateFlow()
    
    // Save Project State
    private val _saveProjectState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val saveProjectState: StateFlow<UiState<String>> = _saveProjectState.asStateFlow()
    
    // Project Completion State
    private val _projectCompletionState = MutableStateFlow<UiState<ProjectSummary>>(UiState.Empty)
    val projectCompletionState: StateFlow<UiState<ProjectSummary>> = _projectCompletionState.asStateFlow()
    
    // Upload Progress
    private val _uploadProgress = MutableStateFlow(0)
    val uploadProgress: StateFlow<Int> = _uploadProgress.asStateFlow()
    
    init {
        loadProjects()
    }
    
    /**
     * Load all projects for current user
     */
    /**
     * Load all projects for current user
     * @param silent If true, does not emit Loading state (useful for background refresh)
     */
    fun loadProjects(silent: Boolean = false) {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _projectsState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                if (!silent) {
                    _projectsState.value = UiState.Loading
                }
                
                projectRepository.getAllProjects(userId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            if (!silent) {
                                _projectsState.value = UiState.Loading
                            }
                        }
                        is Resource.Success -> {
                            val projects = resource.data ?: emptyList()
                            _projectsState.value = if (projects.isEmpty()) {
                                UiState.Empty
                            } else {
                                UiState.Success(projects)
                            }
                        }
                        is Resource.Error -> {
                            // Only show error if we don't have data, or show via OneTimeEvent (not implemented here)
                            // For now, if silent, we might swallow error or just log it, 
                            // but let's update state to show error if we want user to know sync failed.
                            // However, if we preserve optimistic UI, we might not want to replace it with Error.
                            // Let's just update state as usual for now.
                            _projectsState.value = UiState.Error(
                                resource.message ?: "Failed to load projects"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _projectsState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }
    
    /**
     * Load project detail with expenses AND income reactively
     * Provides complete financial picture for each project
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun loadProjectDetailWithAccounting(projectId: String) {
        viewModelScope.launch {
            try {
                _projectAccountingState.value = UiState.Loading
                
                // Combine project detail, expenses, AND income into a single reactive flow
                combine(
                    projectRepository.getProjectById(projectId),
                    expenseRepository.getExpensesByProject(projectId),
                    incomeRepository.getIncomeByProject(projectId)
                ) { projectRes, expensesRes, incomeRes ->
                    val project = (projectRes as? Resource.Success)?.data
                    val expenses = (expensesRes as? Resource.Success)?.data ?: emptyList()
                    val incomes = (incomeRes as? Resource.Success)?.data ?: emptyList()
                    
                    if (project != null) {
                        // Trigger workers loading in background
                        if (project.assignedWorkerIds.isNotEmpty()) {
                            loadAssignedWorkers(project.assignedWorkerIds)
                        } else {
                            _assignedWorkersState.value = UiState.Empty
                        }
                        
                        // Calculate derived totals
                        val totalExpenses = expenses.sumOf { it.amount }
                        val totalIncome = incomes.sumOf { it.amount }
                        val remainingBudget = project.estimatedBudget - totalExpenses
                        val cashBalance = totalIncome - totalExpenses // Money in hand
                        
                        UiState.Success(
                            ProjectWithAccounting(
                                project = project,
                                expenses = expenses,
                                incomes = incomes,
                                totalExpenses = totalExpenses,
                                totalIncome = totalIncome,
                                remainingBudget = remainingBudget,
                                cashBalance = cashBalance
                            )
                        )
                    } else if (projectRes is Resource.Error) {
                        UiState.Error(projectRes.message ?: "Failed to load project")
                    } else if (projectRes is Resource.Loading) {
                        UiState.Loading
                    } else {
                        UiState.Error("Project not found")
                    }
                }.collect { state ->
                    _projectAccountingState.value = state
                }
            } catch (e: Exception) {
                _projectAccountingState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }
    
    /**
     * Create new project with photos
     * Photos will be compressed and uploaded to Firebase Storage
     */
    fun createProject(
        projectName: String,
        location: String,
        clientName: String,
        clientContact: String,
        projectType: ProjectType,
        estimatedBudget: Double,
        contractAmount: Double,
        description: String,
        @Suppress("UNUSED_PARAMETER") photoUris: List<Uri>
    ) {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _saveProjectState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                if (projectName.isBlank()) {
                    _saveProjectState.value = UiState.Error("Project name is required")
                    return@launch
                }
                
                // Photos are optional - can be added later
                // if (photoUris.isEmpty()) {
                //     _saveProjectState.value = UiState.Error("At least 1 photo is required")
                //     return@launch
                // }
                
                // Create project with basic data
                val project = Project(
                    userId = userId,
                    projectName = projectName,
                    location = location,
                    clientName = clientName,
                    clientContact = clientContact,
                    projectType = projectType,
                    estimatedBudget = estimatedBudget,
                    contractAmount = contractAmount,
                    description = description,
                    status = ProjectStatus.PLANNING,
                    progress = 0,
                    photos = emptyList()
                )

                // Optimistic UI Update: Create a temporary project object to show in the list immediately
                val tempProject = project.copy(
                    projectId = "temp_${System.currentTimeMillis()}",
                    projectName = "$projectName (Saving...)"
                )
                
                val currentList = (_projectsState.value as? UiState.Success)?.data ?: emptyList()
                _projectsState.value = UiState.Success(currentList + tempProject)

                // Save project and get ID
                projectRepository.addProject(project).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _saveProjectState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            val savedProject = resource.data
                            if (savedProject != null) {
                                _saveProjectState.value = UiState.Success(savedProject.projectId)
                                // Listener in loadProjects() will pick up the real project and remove the temp one
                            }
                        }
                        is Resource.Error -> {
                            // Rollback optimistic update
                            _projectsState.value = UiState.Success(currentList)
                            _saveProjectState.value = UiState.Error(
                                resource.message ?: "Failed to create project"
                            )
                        }
                    }
                }
                
                // TODO: Upload photos in background
                // For now, project is created without photos
                // Photos can be uploaded separately using updateProject
                
            } catch (e: Exception) {
                _saveProjectState.value = UiState.Error(e.message ?: "Failed to create project")
            }
        }
    }
    
    /**
     * Update existing project
     */
    fun updateProject(project: Project) {
        viewModelScope.launch {
            try {
                _saveProjectState.value = UiState.Loading
                
                projectRepository.updateProject(project).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _saveProjectState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            _saveProjectState.value = UiState.Success(project.projectId)
                            // Real-time listener will update lists and details automatically
                        }
                        is Resource.Error -> {
                            _saveProjectState.value = UiState.Error(
                                resource.message ?: "Failed to update project"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _saveProjectState.value = UiState.Error(e.message ?: "Failed to update project")
            }
        }
    }
    
    /**
     * Delete project
     */
    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            try {
                projectRepository.deleteProject(projectId).collect { resource ->
                    when (resource) {
                        is Resource.Success -> {
                            // Real-time listener handles UI update
                        }
                        is Resource.Error -> {
                            // Handle error
                        }
                        else -> {}
                    }
                }
            } catch (e: Exception) {
                // Handle error
            }
        }
    }
    
    /**
     * Update project status
     */
    fun updateProjectStatus(projectId: String, status: ProjectStatus) {
        viewModelScope.launch {
            try {
                projectRepository.updateProjectStatus(projectId, status).collect { resource ->
                    when (resource) {
                        is Resource.Success -> {
                            // Real-time listener handles UI update
                        }
                        else -> {}
                    }
                }
            } catch (e: Exception) {
                // Handle error
            }
        }
    }
    
    /**
     * Reset save state
     */
    fun resetSaveState() {
        _saveProjectState.value = UiState.Empty
    }
    
    /**
     * Complete a project and generate summary
     */
    fun completeProject(projectId: String) {
        viewModelScope.launch {
            try {
                _projectCompletionState.value = UiState.Loading
                
                // Get current accounting state
                val accountingState = _projectAccountingState.value
                if (accountingState !is UiState.Success) {
                    _projectCompletionState.value = UiState.Error("Project data not loaded")
                    return@launch
                }
                
                val data = accountingState.data
                val project = data.project
                val expenses = data.expenses
                
                // Calculate companion wages
                val companionWages = expenses
                    .filter { it.category == com.relo.appie.domain.model.ExpenseCategory.WORKER_WAGES }
                    .sumOf { it.amount }
                
                // Calculate material costs
                val materialCosts = data.totalExpenses - companionWages
                
                // Calculate profit/loss
                val profitOrLoss = project.estimatedBudget - data.totalExpenses
                
                // Calculate duration
                val startDate = project.createdAt ?: com.google.firebase.Timestamp.now()
                val endDate = com.google.firebase.Timestamp.now()
                val durationMs = endDate.toDate().time - startDate.toDate().time
                val durationDays = (durationMs / (1000 * 60 * 60 * 24)).toInt()
                val durationText = when {
                    durationDays == 0 -> "Today"
                    durationDays == 1 -> "1 day"
                    durationDays < 30 -> "$durationDays days"
                    else -> "${durationDays / 30} months, ${durationDays % 30} days"
                }
                
                val dateFormat = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
                
                val summary = ProjectSummary(
                    projectId = projectId,
                    projectName = project.projectName,
                    estimatedBudget = project.estimatedBudget,
                    totalExpenses = data.totalExpenses,
                    companionWages = companionWages,
                    materialCosts = materialCosts,
                    profitOrLoss = kotlin.math.abs(profitOrLoss),
                    isProfit = profitOrLoss >= 0,
                    startDate = dateFormat.format(startDate.toDate()),
                    endDate = dateFormat.format(endDate.toDate()),
                    duration = durationText
                )
                
                // Update project status to COMPLETED
                projectRepository.updateProjectStatus(projectId, ProjectStatus.COMPLETED).collect { resource ->
                    when (resource) {
                        is Resource.Success -> {
                            _projectCompletionState.value = UiState.Success(summary)
                        }
                        is Resource.Error -> {
                            _projectCompletionState.value = UiState.Error(resource.message ?: "Failed to complete project")
                        }
                        else -> {}
                    }
                }
                
            } catch (e: Exception) {
                _projectCompletionState.value = UiState.Error(e.message ?: "Failed to complete project")
            }
        }
    }
    
    /**
     * Reset completion state
     */
    fun resetCompletionState() {
        _projectCompletionState.value = UiState.Empty
    }
    
    /**
     * Load details for all assigned workers
     */
    private fun loadAssignedWorkers(workerIds: List<String>) {
        viewModelScope.launch {
            try {
                if (workerIds.isEmpty()) {
                    _assignedWorkersState.value = UiState.Empty
                    return@launch
                }
                
                _assignedWorkersState.value = UiState.Loading
                
                // Combine real-time flows for each assigned worker
                val workerFlows = workerIds.map { workerRepository.getWorkerById(it) }
                
                kotlinx.coroutines.flow.combine(workerFlows) { resources ->
                    val workers = resources.mapNotNull { (it as? Resource.Success)?.data }
                    if (workers.isEmpty()) UiState.Empty else UiState.Success(workers)
                }.collect { state ->
                    _assignedWorkersState.value = state
                }
            } catch (e: Exception) {
                _assignedWorkersState.value = UiState.Error(e.message ?: "Failed to load assigned workers")
            }
        }
    }
    
    /**
     * Load all workers for the user (to show in assignment dialog)
     */
    fun loadAllWorkers() {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid ?: return@launch
                _allWorkersState.value = UiState.Loading
                workerRepository.getAllWorkers(userId).collect { resource ->
                    when (resource) {
                        is Resource.Success -> {
                            val data = resource.data ?: emptyList()
                            _allWorkersState.value = if (data.isEmpty()) UiState.Empty else UiState.Success(data)
                        }
                        is Resource.Error -> _allWorkersState.value = UiState.Error(resource.message ?: "Error")
                        else -> {}
                    }
                }
            } catch (e: Exception) {
                _allWorkersState.value = UiState.Error(e.message ?: "Error")
            }
        }
    }
    
    /**
     * Assign a companion to a project (SCALABLE)
     * 
     * Uses new members subcollection for unlimited members per project.
     * Also maintains legacy assignedWorkerIds array for backward compatibility.
     */
    fun assignWorkerToProject(project: Project, workerId: String) {
        if (project.assignedWorkerIds.contains(workerId)) return
        
        viewModelScope.launch {
            try {
                // Get worker name for the member record
                val workerName = (_assignedWorkersState.value as? UiState.Success)
                    ?.data?.find { it.workerId == workerId }?.name ?: ""
                
                // Add to scalable members subcollection
                chatRepository.addProjectMember(project.projectId, workerId, workerName)
                    .onSuccess {
                        android.util.Log.d("ProjectViewModel", "Added member $workerId to project ${project.projectId}")
                    }
                    .onFailure { e ->
                        android.util.Log.e("ProjectViewModel", "Failed to add member: ${e.message}")
                    }
                
                // Also update the project document (triggers real-time update)
                val updatedProject = project.copy(
                    assignedWorkerIds = project.assignedWorkerIds + workerId
                )
                updateProject(updatedProject)
                
            } catch (e: Exception) {
                android.util.Log.e("ProjectViewModel", "Failed to assign worker: ${e.message}")
            }
        }
    }
    
    /**
     * Unassign a companion from a project
     */
    fun unassignWorkerFromProject(project: Project, workerId: String) {
        viewModelScope.launch {
            try {
                // Remove from scalable members subcollection
                chatRepository.removeProjectMember(project.projectId, workerId)
                    .onSuccess {
                        android.util.Log.d("ProjectViewModel", "Removed member $workerId from project ${project.projectId}")
                    }
                    .onFailure { e ->
                        android.util.Log.e("ProjectViewModel", "Failed to remove member: ${e.message}")
                    }
                
                // Also update the project document
                val updatedProject = project.copy(
                    assignedWorkerIds = project.assignedWorkerIds - workerId
                )
                updateProject(updatedProject)
                
            } catch (e: Exception) {
                android.util.Log.e("ProjectViewModel", "Failed to unassign worker: ${e.message}")
            }
        }
    }
}

/**
 * Encapsulates project data with real-time accounting totals
 * Includes both expenses (money out) and income (cash received from client)
 */
data class ProjectWithAccounting(
    val project: Project,
    val expenses: List<Expense>,
    val incomes: List<Income> = emptyList(),
    val totalExpenses: Double,
    val totalIncome: Double = 0.0,
    val remainingBudget: Double,
    val cashBalance: Double = 0.0  // totalIncome - totalExpenses (money in hand)
)
