package com.relo.appie.presentation.ui.worker

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.*
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * WorkerViewModel - Manages worker operations
 * As per PRD Feature 4: Worker Management
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@HiltViewModel
class WorkerViewModel @Inject constructor(
    private val workerRepository: WorkerRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    // Workers List State
    private val _workersState = MutableStateFlow<UiState<List<Worker>>>(UiState.Loading)
    val workersState: StateFlow<UiState<List<Worker>>> = _workersState.asStateFlow()
    
    // Single Worker State
    private val _workerDetailState = MutableStateFlow<UiState<Worker>>(UiState.Loading)
    val workerDetailState: StateFlow<UiState<Worker>> = _workerDetailState.asStateFlow()
    
    // Save Worker State
    private val _saveWorkerState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val saveWorkerState: StateFlow<UiState<String>> = _saveWorkerState.asStateFlow()
    
    init {
        loadWorkers()
    }
    
    /**
     * Load all workers for current user
     */
    fun loadWorkers() {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _workersState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                _workersState.value = UiState.Loading
                
                workerRepository.getAllWorkers(userId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _workersState.value = UiState.Loading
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
                                UiState.Success(worker)
                            } else {
                                UiState.Error("Worker not found")
                            }
                        }
                        is Resource.Error -> {
                            _workerDetailState.value = UiState.Error(
                                resource.message ?: "Failed to load worker"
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
                
                _saveWorkerState.value = UiState.Loading
                
                val worker = Worker(
                    userId = userId,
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
                
                workerRepository.addWorker(worker, photoUri).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Keep loading state
                        }
                        is Resource.Success -> {
                            val savedWorker = resource.data
                            if (savedWorker != null) {
                                _saveWorkerState.value = UiState.Success(savedWorker.workerId)
                                loadWorkers()
                            }
                        }
                        is Resource.Error -> {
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
                _saveWorkerState.value = UiState.Loading
                
                workerRepository.updateWorker(worker, photoUri).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _saveWorkerState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            _saveWorkerState.value = UiState.Success(worker.workerId)
                            loadWorkers()
                            loadWorkerDetail(worker.workerId)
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
                            loadWorkers()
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
     * Reset save state
     */
    fun resetSaveState() {
        _saveWorkerState.value = UiState.Empty
    }
}
