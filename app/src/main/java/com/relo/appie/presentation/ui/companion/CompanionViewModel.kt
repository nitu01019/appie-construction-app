package com.relo.appie.presentation.ui.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.Companion
import com.relo.appie.domain.model.CompanionStatus
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.CompanionRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CompanionViewModel @Inject constructor(
    private val companionRepository: CompanionRepository,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _createState = MutableStateFlow<UiState<Companion>>(UiState.Empty)
    val createState: StateFlow<UiState<Companion>> = _createState.asStateFlow()
    
    private val _profileState = MutableStateFlow<UiState<Companion?>>(UiState.Loading)
    val profileState: StateFlow<UiState<Companion?>> = _profileState.asStateFlow()
    
    private val _updateState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val updateState: StateFlow<UiState<Unit>> = _updateState.asStateFlow()
    
    private val userId: String?
        get() = auth.currentUser?.uid
    
    // Track if we're in "skip auth" mode (no authenticated user but still use real DB)
    private val _isSkipMode = MutableStateFlow(false)
    val isSkipMode: StateFlow<Boolean> = _isSkipMode.asStateFlow()
    
    init {
        checkExistingProfile()
    }
    
    fun checkExistingProfile() {
        viewModelScope.launch {
            val uid = userId
            
            if (uid == null) {
                // No authenticated user - set empty state, not mock data
                _isSkipMode.value = true
                _profileState.value = UiState.Empty
                return@launch
            }
            
            companionRepository.getCompanionByUserId(uid).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _profileState.value = UiState.Loading
                    is Resource.Success -> _profileState.value = UiState.Success(resource.data)
                    is Resource.Error -> {
                        // Error loading - show error state, not mock data
                        _profileState.value = UiState.Error(resource.message ?: "Failed to load profile")
                    }
                }
            }
        }
    }
    
    /**
     * Load a specific Companion by ID (for Skip Auth mode)
     * This fetches real data from the database
     */
    fun loadCompanionById(companionId: String) {
        viewModelScope.launch {
            _profileState.value = UiState.Loading
            
            try {
                // Fetch real companion from database by ID
                companionRepository.getCompanionByUserId(companionId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> _profileState.value = UiState.Loading
                        is Resource.Success -> {
                            if (resource.data != null) {
                                _profileState.value = UiState.Success(resource.data)
                            } else {
                                _profileState.value = UiState.Error("Companion not found")
                            }
                        }
                        is Resource.Error -> _profileState.value = UiState.Error(resource.message ?: "Error")
                    }
                }
            } catch (e: Exception) {
                _profileState.value = UiState.Error(e.message ?: "Failed to load companion")
            }
        }
    }
    
    fun createProfile(
        name: String,
        phone: String,
        contractorId: String,
        identifier: String
    ) {
        // Prevent writes in test mode
        if (_isTestMode.value) {
            _createState.value = UiState.Error("Cannot create profile in Test Mode")
            return
        }
        
        viewModelScope.launch {
            val uid = userId ?: run {
                _createState.value = UiState.Error("Not authenticated")
                return@launch
            }
            
            val companion = Companion(
                userId = uid,
                contractorId = contractorId,
                name = name,
                phone = phone,
                identifier = identifier,
                status = CompanionStatus.ACTIVE
            )
            
            companionRepository.createCompanion(companion).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _createState.value = UiState.Loading
                    is Resource.Success -> {
                        resource.data?.let { _createState.value = UiState.Success(it) }
                    }
                    is Resource.Error -> {
                        val message = resource.message
                        val errorMessage = when {
                            message?.contains("permission", ignoreCase = true) == true -> 
                                "Permission denied. Please check your connection."
                            message?.contains("network", ignoreCase = true) == true -> 
                                "Network error. Please try again."
                            else -> message ?: "Unable to create profile. Please try again."
                        }
                        _createState.value = UiState.Error(errorMessage)
                    }
                }
            }
        }
    }
    
    // Attendance State
    private val _attendanceState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val attendanceState: StateFlow<UiState<Unit>> = _attendanceState.asStateFlow()
    
    fun checkIn() {
        viewModelScope.launch {
            val companion = (_profileState.value as? UiState.Success)?.data ?: run {
                // No companion loaded - update local state only (skip mode)
                updateCheckedInState(true)
                return@launch
            }
            
            companionRepository.checkIn(companion.companionId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _attendanceState.value = UiState.Loading
                    is Resource.Success -> {
                        _attendanceState.value = UiState.Success(Unit)
                        updateCheckedInState(true, resource.data)
                    }
                    is Resource.Error -> _attendanceState.value = UiState.Error(resource.message ?: "Check-in failed")
                }
            }
        }
    }
    
    fun checkOut() {
        viewModelScope.launch {
            val companion = (_profileState.value as? UiState.Success)?.data ?: run {
                // No companion loaded - update local state only (skip mode)
                updateCheckedInState(false)
                return@launch
            }
            
            companionRepository.checkOut(companion.companionId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _attendanceState.value = UiState.Loading
                    is Resource.Success -> {
                        _attendanceState.value = UiState.Success(Unit)
                        updateCheckedInState(false, resource.data)
                    }
                    is Resource.Error -> _attendanceState.value = UiState.Error(resource.message ?: "Check-out failed")
                }
            }
        }
    }
    
    private fun updateCheckedInState(isCheckedIn: Boolean, timestamp: Long? = null) {
        val currentState = _profileState.value
        if (currentState is UiState.Success && currentState.data != null) {
            val updatedCompanion = currentState.data.copy(
                isCheckedIn = isCheckedIn,
                lastCheckIn = if (isCheckedIn) (timestamp ?: System.currentTimeMillis()) else currentState.data.lastCheckIn,
                lastCheckOut = if (!isCheckedIn) (timestamp ?: System.currentTimeMillis()) else currentState.data.lastCheckOut,
                totalDaysWorked = if (!isCheckedIn) currentState.data.totalDaysWorked + 1 else currentState.data.totalDaysWorked
            )
            _profileState.value = UiState.Success(updatedCompanion)
        }
    }
    
    fun hasProfile(): Boolean {
        val state = _profileState.value
        return state is UiState.Success && state.data != null
    }
}
