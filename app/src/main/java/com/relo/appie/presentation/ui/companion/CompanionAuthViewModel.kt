package com.relo.appie.presentation.ui.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.domain.repository.OtpResult
import com.relo.appie.domain.repository.OtpStatus
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CompanionAuthViewModel @Inject constructor(
    private val workerRepository: WorkerRepository,
    private val sessionManager: com.relo.appie.data.session.CompanionSessionManager
) : ViewModel() {

    private val _loginState = MutableStateFlow<UiState<Worker>>(UiState.Empty)
    val loginState: StateFlow<UiState<Worker>> = _loginState.asStateFlow()
    
    // Step 1: Check if phone number exists
    private val _phoneCheckState = MutableStateFlow<UiState<Boolean>>(UiState.Empty)
    val phoneCheckState: StateFlow<UiState<Boolean>> = _phoneCheckState.asStateFlow()
    
    // OTP Send State - explicit success/failure
    private val _otpSendState = MutableStateFlow<UiState<OtpResult>>(UiState.Empty)
    val otpSendState: StateFlow<UiState<OtpResult>> = _otpSendState.asStateFlow()

    fun checkPhoneNumber(phone: String) {
        viewModelScope.launch {
            _phoneCheckState.value = UiState.Loading
            workerRepository.getWorkerByPhone(phone).collect { resource ->
                when (resource) {
                    is Resource.Success -> _phoneCheckState.value = UiState.Success(true)
                    is Resource.Error -> _phoneCheckState.value = UiState.Error(resource.message ?: "Number not found")
                    is Resource.Loading -> _phoneCheckState.value = UiState.Loading
                }
            }
        }
    }
    
    /**
     * Send OTP to phone - The RELIABLE flow
     * 1. Validates phone exists (registered by contractor)
     * 2. Generates OTP server-side
     * 3. Returns explicit status (OTP_SENT, INVALID_COMPANION, RATE_LIMITED, DELIVERY_FAILED)
     * 
     * Does NOT depend on app reinstall or local cache
     */
    fun sendOtp(phone: String) {
        android.util.Log.d("OTP_DEBUG", "═══════════════════════════════════════════════════")
        android.util.Log.d("OTP_DEBUG", "📱 CompanionAuthViewModel.sendOtp() called")
        android.util.Log.d("OTP_DEBUG", "   - phone: $phone")
        
        viewModelScope.launch {
            _otpSendState.value = UiState.Loading
            android.util.Log.d("OTP_DEBUG", "📱 Calling workerRepository.sendOtpToPhone...")
            
            workerRepository.sendOtpToPhone(phone).collect { resource ->
                android.util.Log.d("OTP_DEBUG", "📱 Got resource: $resource")
                
                when (resource) {
                    is Resource.Success -> {
                        val result = resource.data
                        android.util.Log.d("OTP_DEBUG", "✅ Success: status=${result?.status}, message=${result?.message}")
                        if (result != null) {
                            _otpSendState.value = UiState.Success(result)
                        } else {
                            android.util.Log.e("OTP_DEBUG", "❌ Result is null!")
                            _otpSendState.value = UiState.Error("Unknown error")
                        }
                    }
                    is Resource.Error -> {
                        android.util.Log.e("OTP_DEBUG", "❌ Error: ${resource.message}")
                        _otpSendState.value = UiState.Error(resource.message ?: "Failed to send OTP")
                    }
                    is Resource.Loading -> {
                        android.util.Log.d("OTP_DEBUG", "⏳ Loading...")
                        _otpSendState.value = UiState.Loading
                    }
                }
            }
        }
    }
    
    fun verifyOtp(phone: String, otp: String) {
        viewModelScope.launch {
            _loginState.value = UiState.Loading
            workerRepository.verifyOtp(phone, otp).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        resource.data?.let { profile ->
                            // Save session with timestamp and contractorId for chat functionality
                            // CRITICAL: contractorId must be the manager's ID, NOT the worker's own ID
                            val resolvedContractorId = if (profile.contractorId.isNotEmpty()) {
                                profile.contractorId
                            } else {
                                // Log warning - this is a data issue that should be fixed
                                android.util.Log.w("CompanionAuth", "⚠️ Worker ${profile.workerId} has no contractorId! Chat features may not work.")
                                profile.contractorId // Use empty string, don't fall back to userId
                            }
                            
                            sessionManager.setCompanionSession(
                                workerId = profile.workerId,
                                phone = profile.phone,
                                name = profile.name,
                                contractorId = resolvedContractorId
                            )
                            android.util.Log.d("CompanionAuth", "✅ Session saved: workerId=${profile.workerId}, contractorId=$resolvedContractorId")
                            _loginState.value = UiState.Success(profile)
                        } ?: run {
                             _loginState.value = UiState.Error("Unknown error")
                        }
                    }
                    is Resource.Error -> {
                        _loginState.value = UiState.Error(resource.message ?: "Verification failed")
                    }
                    is Resource.Loading -> {
                         _loginState.value = UiState.Loading
                    }
                }
            }
        }
    }
    
    fun resetState() {
        _loginState.value = UiState.Empty
        _phoneCheckState.value = UiState.Empty
        _otpSendState.value = UiState.Empty
    }
}
