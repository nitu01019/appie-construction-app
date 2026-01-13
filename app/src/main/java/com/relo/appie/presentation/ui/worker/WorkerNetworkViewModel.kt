package com.relo.appie.presentation.ui.worker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.SkillCategory
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.worker.*
import com.relo.appie.domain.repository.WorkerNetworkRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for Worker Network feature
 * Handles worker profiles, work discovery, and reviews
 */
@HiltViewModel
class WorkerNetworkViewModel @Inject constructor(
    private val repository: WorkerNetworkRepository
) : ViewModel() {
    
    // ═══════════════════════════════════════════════════════════════
    // WORKER PROFILE STATE
    // ═══════════════════════════════════════════════════════════════
    
    private val _profileState = MutableStateFlow<UiState<WorkerProfile>>(UiState.Empty)
    val profileState: StateFlow<UiState<WorkerProfile>> = _profileState.asStateFlow()
    
    private val _saveProfileState = MutableStateFlow<UiState<WorkerProfile>>(UiState.Empty)
    val saveProfileState: StateFlow<UiState<WorkerProfile>> = _saveProfileState.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════
    // WORKER DISCOVERY STATE
    // ═══════════════════════════════════════════════════════════════
    
    private val _workersState = MutableStateFlow<UiState<List<WorkerProfile>>>(UiState.Empty)
    val workersState: StateFlow<UiState<List<WorkerProfile>>> = _workersState.asStateFlow()
    
    private val _selectedWorker = MutableStateFlow<WorkerProfile?>(null)
    val selectedWorker: StateFlow<WorkerProfile?> = _selectedWorker.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════
    // WORK REQUESTS STATE
    // ═══════════════════════════════════════════════════════════════
    
    private val _workRequestsState = MutableStateFlow<UiState<List<WorkInstance>>>(UiState.Empty)
    val workRequestsState: StateFlow<UiState<List<WorkInstance>>> = _workRequestsState.asStateFlow()
    
    private val _workHistoryState = MutableStateFlow<UiState<List<WorkInstance>>>(UiState.Empty)
    val workHistoryState: StateFlow<UiState<List<WorkInstance>>> = _workHistoryState.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════
    // REVIEWS STATE
    // ═══════════════════════════════════════════════════════════════
    
    private val _reviewsState = MutableStateFlow<UiState<List<WorkerReview>>>(UiState.Empty)
    val reviewsState: StateFlow<UiState<List<WorkerReview>>> = _reviewsState.asStateFlow()
    
    // Filter state
    private val _selectedSkillFilter = MutableStateFlow<SkillCategory?>(null)
    val selectedSkillFilter: StateFlow<SkillCategory?> = _selectedSkillFilter.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════
    // WORKER PROFILE METHODS
    // ═══════════════════════════════════════════════════════════════
    
    fun loadProfile(workerId: String) {
        viewModelScope.launch {
            _profileState.value = UiState.Loading
            when (val result = repository.getWorkerProfile(workerId)) {
                is Resource.Success -> _profileState.value = UiState.Success(result.data!!)
                is Resource.Error -> _profileState.value = UiState.Error(result.message ?: "Failed to load profile")
                is Resource.Loading -> _profileState.value = UiState.Loading
            }
        }
    }
    
    fun loadProfileByPhone(phone: String) {
        viewModelScope.launch {
            _profileState.value = UiState.Loading
            when (val result = repository.getWorkerProfileByPhone(phone)) {
                is Resource.Success -> _profileState.value = UiState.Success(result.data!!)
                is Resource.Error -> _profileState.value = UiState.Error(result.message ?: "Profile not found")
                is Resource.Loading -> _profileState.value = UiState.Loading
            }
        }
    }
    
    fun saveProfile(profile: WorkerProfile) {
        android.util.Log.d("WorkerVM", "🚀 saveProfile called for: ${profile.name}")
        android.util.Log.d("WorkerVM", "📷 Photo URI: ${profile.photo.take(100)}")
        viewModelScope.launch {
            android.util.Log.d("WorkerVM", "📤 Setting state to Loading...")
            _saveProfileState.value = UiState.Loading
            
            android.util.Log.d("WorkerVM", "💾 Calling repository.saveWorkerProfile with photo: ${profile.photo.take(50)}")
            when (val result = repository.saveWorkerProfile(profile)) {
                is Resource.Success -> {
                    android.util.Log.d("WorkerVM", "✅ Save SUCCESS: ${result.data?.workerId}")
                    _saveProfileState.value = UiState.Success(result.data!!)
                    _profileState.value = UiState.Success(result.data)
                }
                is Resource.Error -> {
                    android.util.Log.e("WorkerVM", "❌ Save ERROR: ${result.message}")
                    _saveProfileState.value = UiState.Error(result.message ?: "Failed to save")
                }
                is Resource.Loading -> {
                    android.util.Log.d("WorkerVM", "⏳ Still loading...")
                    _saveProfileState.value = UiState.Loading
                }
            }
        }
    }
    
    fun updateAvailability(workerId: String, status: AvailabilityStatus) {
        viewModelScope.launch {
            repository.updateAvailability(workerId, status)
            // Reload profile after update
            loadProfile(workerId)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════
    // WORKER DISCOVERY METHODS
    // ═══════════════════════════════════════════════════════════════
    
    fun findWorkers(skill: SkillCategory? = null, location: Location? = null) {
        viewModelScope.launch {
            _workersState.value = UiState.Loading
            _selectedSkillFilter.value = skill
            
            repository.findWorkers(skill, location, availableOnly = true).collect { result ->
                _workersState.value = when (result) {
                    is Resource.Success -> UiState.Success(result.data ?: emptyList())
                    is Resource.Error -> UiState.Error(result.message ?: "Failed to find workers")
                    is Resource.Loading -> UiState.Loading
                }
            }
        }
    }
    
    fun loadTopRatedWorkers(forceRefresh: Boolean = false) {
        // Skip if already loaded and not forcing refresh
        if (!forceRefresh && _workersState.value is UiState.Success) {
            android.util.Log.d("WorkerVM", "📦 Using cached workers")
            return
        }
        
        viewModelScope.launch {
            _workersState.value = UiState.Loading
            repository.getTopRatedWorkers(15).collect { result -> // Limit to 15 for speed
                _workersState.value = when (result) {
                    is Resource.Success -> UiState.Success(result.data ?: emptyList())
                    is Resource.Error -> UiState.Error(result.message ?: "Failed to load workers")
                    is Resource.Loading -> UiState.Loading
                }
            }
        }
    }
    
    fun selectWorker(worker: WorkerProfile) {
        _selectedWorker.value = worker
        loadWorkerReviews(worker.workerId)
    }
    
    fun clearSelectedWorker() {
        _selectedWorker.value = null
        _reviewsState.value = UiState.Empty
    }
    
    // ═══════════════════════════════════════════════════════════════
    // WORK REQUESTS METHODS
    // ═══════════════════════════════════════════════════════════════
    
    fun createWorkRequest(
        worker: WorkerProfile,
        hirerId: String,
        hirerName: String,
        hirerPhone: String,
        description: String = ""
    ) {
        viewModelScope.launch {
            val workInstance = WorkInstance(
                workerId = worker.workerId,
                workerName = worker.name,
                workerPhone = worker.phone,
                hirerId = hirerId,
                hirerName = hirerName,
                hirerPhone = hirerPhone,
                skill = worker.skill,
                location = worker.location,
                description = description,
                dailyWage = worker.dailyWage,
                status = WorkStatus.PENDING
            )
            repository.createWorkRequest(workInstance)
        }
    }
    
    fun loadWorkerWorkRequests(workerId: String) {
        viewModelScope.launch {
            repository.getWorkerWorkRequests(workerId).collect { result ->
                _workRequestsState.value = when (result) {
                    is Resource.Success -> UiState.Success(result.data ?: emptyList())
                    is Resource.Error -> UiState.Error(result.message ?: "Failed to load requests")
                    is Resource.Loading -> UiState.Loading
                }
            }
        }
    }
    
    fun loadWorkerWorkHistory(workerId: String) {
        viewModelScope.launch {
            repository.getWorkerWorkHistory(workerId).collect { result ->
                _workHistoryState.value = when (result) {
                    is Resource.Success -> UiState.Success(result.data ?: emptyList())
                    is Resource.Error -> UiState.Error(result.message ?: "Failed to load history")
                    is Resource.Loading -> UiState.Loading
                }
            }
        }
    }
    
    fun respondToWorkRequest(workId: String, accepted: Boolean) {
        viewModelScope.launch {
            repository.respondToWorkRequest(workId, accepted)
        }
    }
    
    fun completeWork(workId: String) {
        viewModelScope.launch {
            repository.completeWork(workId)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════
    // REVIEWS METHODS
    // ═══════════════════════════════════════════════════════════════
    
    fun loadWorkerReviews(workerId: String) {
        viewModelScope.launch {
            repository.getWorkerReviews(workerId).collect { result ->
                _reviewsState.value = when (result) {
                    is Resource.Success -> UiState.Success(result.data ?: emptyList())
                    is Resource.Error -> UiState.Error(result.message ?: "Failed to load reviews")
                    is Resource.Loading -> UiState.Loading
                }
            }
        }
    }
    
    fun submitReview(
        workId: String,
        workerId: String,
        hirerId: String,
        hirerName: String,
        rating: Int,
        comment: String
    ) {
        viewModelScope.launch {
            val review = WorkerReview(
                workId = workId,
                workerId = workerId,
                hirerId = hirerId,
                hirerName = hirerName,
                rating = rating,
                comment = comment
            )
            repository.submitReview(review)
        }
    }
    
    fun resetStates() {
        _profileState.value = UiState.Empty
        _saveProfileState.value = UiState.Empty
    }
}
