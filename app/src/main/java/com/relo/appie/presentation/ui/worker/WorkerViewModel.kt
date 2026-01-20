package com.relo.appie.presentation.ui.worker

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.data.cache.ManagerDataCache
import com.relo.appie.data.paging.PaginationConfig
import com.relo.appie.data.paging.PaginationState
import com.relo.appie.domain.model.*
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Debouncer
import com.relo.appie.util.DebounceConfig
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * WORKER VIEW MODEL - OPTIMIZED WITH CACHING & DEBOUNCING
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * OPTIMIZATIONS:
 * 1. Integrated with ManagerDataCache for instant display
 * 2. Debounced search functionality
 * 3. Pagination support for large worker lists
 * 
 * Backend devs: Workers are cached via ManagerDataCache for instant access
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@HiltViewModel
class WorkerViewModel @Inject constructor(
    private val workerRepository: WorkerRepository,
    private val attendanceRepository: com.relo.appie.domain.repository.AttendanceRepository,
    private val auth: FirebaseAuth,
    private val managerDataCache: ManagerDataCache
) : ViewModel() {
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // OPTIMIZATION: Debouncer for search functionality
    // ═══════════════════════════════════════════════════════════════════════════════
    private val searchDebouncer = Debouncer(DebounceConfig.SEARCH_DELAY)
    
    // OPTIMIZATION: Pagination state for large worker lists
    private val _paginationState = MutableStateFlow(PaginationState<Worker>())
    val paginationState: StateFlow<PaginationState<Worker>> = _paginationState.asStateFlow()
    
    // Workers List State
    private val _workersState = MutableStateFlow<UiState<List<Worker>>>(UiState.Loading)
    val workersState: StateFlow<UiState<List<Worker>>> = _workersState.asStateFlow()
    
    // Single Worker State
    private val _workerDetailState = MutableStateFlow<UiState<Worker>>(UiState.Loading)
    val workerDetailState: StateFlow<UiState<Worker>> = _workerDetailState.asStateFlow()
    
    // Worker Attendance State
    private val _attendanceState = MutableStateFlow<UiState<List<Attendance>>>(UiState.Loading)
    val attendanceState: StateFlow<UiState<List<Attendance>>> = _attendanceState.asStateFlow()
    
    // Attendance Summary State
    private val _summaryState = MutableStateFlow<UiState<Map<String, Any>>>(UiState.Loading)
    val summaryState: StateFlow<UiState<Map<String, Any>>> = _summaryState.asStateFlow()
    
    // Save Worker State
    private val _saveWorkerState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val saveWorkerState: StateFlow<UiState<String>> = _saveWorkerState.asStateFlow()
    
    init {
        loadWorkers()
    }
    
    /**
     * Load all workers for current user
     * OPTIMIZATION: Uses ManagerDataCache for instant display
     */
    fun loadWorkers() {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _workersState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                // OPTIMIZATION: Show cached workers instantly (no loading spinner)
                val cachedWorkers = managerDataCache.preRenderedWorkers.value
                if (cachedWorkers.isNotEmpty()) {
                    _workersState.value = UiState.Success(cachedWorkers)
                } else {
                    _workersState.value = UiState.Loading
                }
                
                workerRepository.getAllWorkers(userId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Only show loading if no cached data
                            if (cachedWorkers.isEmpty()) {
                                _workersState.value = UiState.Loading
                            }
                        }
                        is Resource.Success -> {
                            val workers = resource.data ?: emptyList()
                            _workersState.value = if (workers.isEmpty()) {
                                UiState.Empty
                            } else {
                                UiState.Success(workers)
                            }
                        }
                        is Resource.Error -> {
                            _workersState.value = UiState.Error(
                                resource.message ?: "Failed to load workers"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _workersState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }
    
    /**
     * Load single worker by ID
     */
    fun loadWorkerDetail(workerId: String) {
        // Guard against empty ID
        if (workerId.isBlank()) {
            _workerDetailState.value = UiState.Error("Invalid companion ID")
            return
        }
        
        viewModelScope.launch {
            try {
                _workerDetailState.value = UiState.Loading
                
                workerRepository.getWorkerById(workerId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _workerDetailState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            val worker = resource.data
                            _workerDetailState.value = if (worker != null) {
                                // Load attendance and summary for this worker
                                loadAttendance(workerId)
                                loadSummary(workerId)
                                UiState.Success(worker)
                            } else {
                                UiState.Error("Companion not found")
                            }
                        }
                        is Resource.Error -> {
                            _workerDetailState.value = UiState.Error(
                                resource.message ?: "Failed to load companion"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _workerDetailState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }
    
    /**
     * Load attendance for a specific companion
     */
    fun loadAttendance(workerId: String) {
        viewModelScope.launch {
            attendanceRepository.getAttendanceByWorker(workerId).collect { resource ->
                _attendanceState.value = when (resource) {
                    is Resource.Loading -> UiState.Loading
                    is Resource.Success -> {
                        val data = resource.data ?: emptyList()
                        if (data.isEmpty()) UiState.Empty else UiState.Success(data)
                    }
                    is Resource.Error -> UiState.Error(resource.message ?: "Error")
                }
            }
        }
    }
    
    /**
     * Load summary for a specific companion
     */
    fun loadSummary(workerId: String) {
        viewModelScope.launch {
            attendanceRepository.getWorkerAttendanceSummary(workerId).collect { resource ->
                _summaryState.value = when (resource) {
                    is Resource.Loading -> UiState.Loading
                    is Resource.Success -> {
                        val data = resource.data ?: emptyMap()
                        if (data.isEmpty()) UiState.Empty else UiState.Success(data)
                    }
                    is Resource.Error -> UiState.Error(resource.message ?: "Error")
                }
            }
        }
    }
    
    /**
     * Create new worker
     */
    fun createWorker(
        name: String,
        phone: String,
        address: String,
        idProofType: IdProofType,
        idProofNumber: String,
        specialization: WorkerSpecialization,
        dailyWage: Double,
        paymentType: PaymentType,
        emergencyContact: String,
        photoUri: Uri?
    ) {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _saveWorkerState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                if (name.isBlank()) {
                    _saveWorkerState.value = UiState.Error("Worker name is required")
                    return@launch
                }
                
                if (phone.isBlank()) {
                    _saveWorkerState.value = UiState.Error("Phone number is required")
                    return@launch
                }
                
                if (dailyWage <= 0) {
                    _saveWorkerState.value = UiState.Error("Valid daily wage is required")
                    return@launch
                }
                
                val worker = Worker(
                    // CRITICAL: contractorId links this worker to the contractor
                    contractorId = userId,
                    userId = userId, // Keep for backward compatibility
                    name = name,
                    phone = phone,
                    address = address,
                    idProofType = idProofType,
                    idProofNumber = idProofNumber,
                    specialization = specialization,
                    dailyWage = dailyWage,
                    paymentType = paymentType,
                    emergencyContact = emergencyContact,
                    status = WorkerStatus.ACTIVE
                )

                // Optimistic UI Update
                val tempWorker = worker.copy(
                    workerId = "temp_${System.currentTimeMillis()}",
                    name = "$name (Adding...)"
                )
                val currentList = (_workersState.value as? UiState.Success)?.data ?: emptyList()
                _workersState.value = UiState.Success(currentList + tempWorker)

                workerRepository.addWorker(worker, photoUri).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _saveWorkerState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            val savedWorker = resource.data
                            if (savedWorker != null) {
                                _saveWorkerState.value = UiState.Success(savedWorker.workerId)
                                // Listener in loadWorkers() will pick up the real worker
                            }
                        }
                        is Resource.Error -> {
                            // Rollback
                            _workersState.value = UiState.Success(currentList)
                            _saveWorkerState.value = UiState.Error(
                                resource.message ?: "Failed to create worker"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _saveWorkerState.value = UiState.Error(e.message ?: "Failed to create worker")
            }
        }
    }
    
    /**
     * Update existing worker
     */
    fun updateWorker(worker: Worker, photoUri: Uri? = null) {
        viewModelScope.launch {
            try {
                workerRepository.updateWorker(worker, photoUri).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _saveWorkerState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            _saveWorkerState.value = UiState.Success(worker.workerId)
                            // Real-time listener will update lists and details
                        }
                        is Resource.Error -> {
                            _saveWorkerState.value = UiState.Error(
                                resource.message ?: "Failed to update worker"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _saveWorkerState.value = UiState.Error(e.message ?: "Failed to update worker")
            }
        }
    }
    
    /**
     * Delete worker
     */
    fun deleteWorker(workerId: String) {
        viewModelScope.launch {
            try {
                workerRepository.deleteWorker(workerId).collect { resource ->
                    when (resource) {
                        is Resource.Success -> {
                            // Real-time listener handles UI update
                        }
                        is Resource.Error -> {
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
        _saveWorkerState.value = UiState.Empty
    }
    
    /**
     * Add companion (simplified version for AddCompanionScreen)
     * Creates a basic worker/companion with minimal required fields
     */
    fun addWorker(
        name: String,
        phone: String,
        skills: List<String> = emptyList(),
        dailyWage: Double = 0.0
    ) {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _saveWorkerState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                if (name.isBlank()) {
                    _saveWorkerState.value = UiState.Error("Name is required")
                    return@launch
                }
                
                if (phone.length != 10) {
                    _saveWorkerState.value = UiState.Error("Valid 10-digit phone number is required")
                    return@launch
                }
                
                _saveWorkerState.value = UiState.Loading
                
                // Map skills to specialization if provided
                val specialization = if (skills.isNotEmpty()) {
                    when (skills.first().lowercase()) {
                        "mason", "rajmistri" -> WorkerSpecialization.MASON
                        "carpenter", "badhai" -> WorkerSpecialization.CARPENTER
                        "electrician", "bijli" -> WorkerSpecialization.ELECTRICIAN
                        "plumber" -> WorkerSpecialization.PLUMBER
                        "painter" -> WorkerSpecialization.PAINTER
                        "supervisor" -> WorkerSpecialization.SUPERVISOR
                        "driver" -> WorkerSpecialization.DRIVER
                        else -> WorkerSpecialization.HELPER
                    }
                } else {
                    WorkerSpecialization.HELPER
                }
                
                val worker = Worker(
                    contractorId = userId,
                    userId = userId,
                    name = name,
                    phone = phone,
                    dailyWage = if (dailyWage > 0) dailyWage else 500.0, // Default wage
                    status = WorkerStatus.ACTIVE,
                    specialization = specialization
                )
                
                workerRepository.addWorker(worker, null).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _saveWorkerState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            val savedWorker = resource.data
                            if (savedWorker != null) {
                                _saveWorkerState.value = UiState.Success(savedWorker.workerId)
                                // Refresh workers list
                                loadWorkers()
                            }
                        }
                        is Resource.Error -> {
                            _saveWorkerState.value = UiState.Error(
                                resource.message ?: "Failed to add companion"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _saveWorkerState.value = UiState.Error(e.message ?: "Failed to add companion")
            }
        }
    }
    
    // Alias for AddCompanionScreen compatibility
    val addWorkerState: StateFlow<UiState<String>> = saveWorkerState
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // OPTIMIZATION: Search with debouncing
    // ═══════════════════════════════════════════════════════════════════════════════
    
    private var allWorkers: List<Worker> = emptyList()
    
    /**
     * Search workers by name, phone, or skill
     * OPTIMIZATION: Debounced to prevent rapid filtering
     */
    fun searchWorkers(query: String) {
        searchDebouncer.debounce(viewModelScope) {
            val currentState = _workersState.value
            if (currentState is UiState.Success) {
                // Cache full list on first search
                if (allWorkers.isEmpty()) {
                    allWorkers = currentState.data
                }
                
                if (query.isBlank()) {
                    _workersState.value = UiState.Success(allWorkers)
                } else {
                    val filtered = allWorkers.filter { worker ->
                        worker.name.contains(query, ignoreCase = true) ||
                        worker.phone.contains(query) ||
                        worker.specialization.name.contains(query, ignoreCase = true)
                    }
                    _workersState.value = if (filtered.isEmpty()) {
                        UiState.Empty
                    } else {
                        UiState.Success(filtered)
                    }
                }
            }
        }
    }
    
    /**
     * Clear search and restore full list
     */
    fun clearSearch() {
        if (allWorkers.isNotEmpty()) {
            _workersState.value = UiState.Success(allWorkers)
        }
    }
}
