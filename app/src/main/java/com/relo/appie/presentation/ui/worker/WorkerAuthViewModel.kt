package com.relo.appie.presentation.ui.worker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.session.WorkerSessionManager
import com.relo.appie.domain.model.Companion as WorkerCompanion
import com.relo.appie.domain.repository.WorkerDashboardRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Authentication state for Worker Login
 */
sealed class WorkerAuthState {
    object Idle : WorkerAuthState()
    object Loading : WorkerAuthState()
    data class ProfileFound(val workerId: String, val profile: WorkerCompanion) : WorkerAuthState()
    object ProfileNotFound : WorkerAuthState()
    data class Error(val message: String) : WorkerAuthState()
}

/**
 * ViewModel for Worker Login Authentication
 * Handles code verification and profile lookup
 */
@HiltViewModel
class WorkerAuthViewModel @Inject constructor(
    private val repository: WorkerDashboardRepository,
    private val sessionManager: WorkerSessionManager
) : ViewModel() {
    
    private val _loginState = MutableStateFlow<WorkerAuthState>(WorkerAuthState.Idle)
    val loginState: StateFlow<WorkerAuthState> = _loginState.asStateFlow()
    
    private val _workerProfile = MutableStateFlow<WorkerCompanion?>(null)
    val workerProfile: StateFlow<WorkerCompanion?> = _workerProfile.asStateFlow()
    
    /**
     * Check if a worker profile exists for given phone number
     * Called after OTP verification is successful
     */
    fun checkWorkerProfile(phoneNumber: String) {
        viewModelScope.launch {
            _loginState.value = WorkerAuthState.Loading
            
            repository.getWorkerByPhone(phoneNumber).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val profile = resource.data
                        if (profile != null) {
                            _workerProfile.value = profile
                            _loginState.value = WorkerAuthState.ProfileFound(
                                workerId = profile.companionId,
                                profile = profile
                            )
                        } else {
                            _loginState.value = WorkerAuthState.ProfileNotFound
                        }
                    }
                    is Resource.Error -> {
                        _loginState.value = WorkerAuthState.Error(
                            resource.message ?: "Failed to check profile"
                        )
                    }
                    is Resource.Loading -> {
                        _loginState.value = WorkerAuthState.Loading
                    }
                }
            }
        }
    }
    
    /**
     * Check if a worker profile exists for given login code
     * Used for code-based login (simpler than OTP)
     */
    fun checkWorkerByCode(loginCode: String) {
        viewModelScope.launch {
            _loginState.value = WorkerAuthState.Loading
            
            repository.getWorkerByLoginCode(loginCode).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val profile = resource.data
                        if (profile != null) {
                            // Save session for auto-login next time
                            sessionManager.setSession(
                                workerId = profile.companionId,
                                loginCode = loginCode,
                                name = profile.name
                            )
                            _workerProfile.value = profile
                            _loginState.value = WorkerAuthState.ProfileFound(
                                workerId = profile.companionId,
                                profile = profile
                            )
                        } else {
                            _loginState.value = WorkerAuthState.ProfileNotFound
                        }
                    }
                    is Resource.Error -> {
                        _loginState.value = WorkerAuthState.Error(
                            resource.message ?: "Invalid login code"
                        )
                    }
                    is Resource.Loading -> {
                        _loginState.value = WorkerAuthState.Loading
                    }
                }
            }
        }
    }
    
    /**
     * Check if already logged in (has saved session)
     */
    fun isLoggedIn(): Boolean = sessionManager.isLoggedIn()
    
    /**
     * Get saved worker ID from session
     */
    fun getSavedWorkerId(): String? = sessionManager.getWorkerId()
    
    /**
     * Logout - clear session
     */
    fun logout() {
        sessionManager.logout()
        resetState()
    }
    
    /**
     * Reset login state
     */
    fun resetState() {
        _loginState.value = WorkerAuthState.Idle
        _workerProfile.value = null
    }
}
