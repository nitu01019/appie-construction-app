package com.relo.appie.presentation.ui.project

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Timestamp
import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.ProjectPhoto
import com.relo.appie.domain.model.ProjectStatus
import com.relo.appie.domain.model.ProjectType
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.ExpenseRepository
import com.relo.appie.domain.repository.ProjectRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ProjectViewModel - Manages project operations
 * As per PRD Feature 3: Project Management
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@HiltViewModel
class ProjectViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val expenseRepository: ExpenseRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    // Project List State
    private val _projectsState = MutableStateFlow<UiState<List<Project>>>(UiState.Loading)
    val projectsState: StateFlow<UiState<List<Project>>> = _projectsState.asStateFlow()
    
    // Single Project State
    private val _projectDetailState = MutableStateFlow<UiState<Project>>(UiState.Loading)
    val projectDetailState: StateFlow<UiState<Project>> = _projectDetailState.asStateFlow()
    
    // Project Expenses State
    private val _projectExpensesState = MutableStateFlow<UiState<List<Expense>>>(UiState.Loading)
    val projectExpensesState: StateFlow<UiState<List<Expense>>> = _projectExpensesState.asStateFlow()
    
    // Save Project State
    private val _saveProjectState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val saveProjectState: StateFlow<UiState<String>> = _saveProjectState.asStateFlow()
    
    // Upload Progress
    private val _uploadProgress = MutableStateFlow(0)
    val uploadProgress: StateFlow<Int> = _uploadProgress.asStateFlow()
    
    init {
        loadProjects()
    }
    
    /**
     * Load all projects for current user
     */
    fun loadProjects() {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _projectsState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                _projectsState.value = UiState.Loading
                
                projectRepository.getAllProjects(userId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _projectsState.value = UiState.Loading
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
     * Load single project by ID
     */
    fun loadProjectDetail(projectId: String) {
        viewModelScope.launch {
            try {
                _projectDetailState.value = UiState.Loading
                
                projectRepository.getProjectById(projectId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _projectDetailState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            val project = resource.data
                            _projectDetailState.value = if (project != null) {
                                UiState.Success(project)
                            } else {
                                UiState.Error("Project not found")
                            }
                        }
                        is Resource.Error -> {
                            _projectDetailState.value = UiState.Error(
                                resource.message ?: "Failed to load project"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _projectDetailState.value = UiState.Error(e.message ?: "Unknown error")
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
        photoUris: List<Uri>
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
                
                _saveProjectState.value = UiState.Loading
                
                // Create project with empty photos first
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
                    photos = emptyList() // Will be added after upload
                )
                
                // Save project and get ID
                projectRepository.addProject(project).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Keep loading state
                        }
                        is Resource.Success -> {
                            val savedProject = resource.data
                            if (savedProject != null) {
                                _saveProjectState.value = UiState.Success(savedProject.projectId)
                                // Refresh project list
                                loadProjects()
                            }
                        }
                        is Resource.Error -> {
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
                            loadProjects()
                            loadProjectDetail(project.projectId)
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
                            loadProjects()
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
                            loadProjects()
                            loadProjectDetail(projectId)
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
     * Load expenses for a specific project
     */
    fun loadProjectExpenses(projectId: String) {
        viewModelScope.launch {
            try {
                _projectExpensesState.value = UiState.Loading
                
                expenseRepository.getExpensesByProject(projectId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _projectExpensesState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            val expenses = resource.data ?: emptyList()
                            _projectExpensesState.value = if (expenses.isEmpty()) {
                                UiState.Empty
                            } else {
                                UiState.Success(expenses)
                            }
                        }
                        is Resource.Error -> {
                            _projectExpensesState.value = UiState.Error(
                                resource.message ?: "Failed to load expenses"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _projectExpensesState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }
}
