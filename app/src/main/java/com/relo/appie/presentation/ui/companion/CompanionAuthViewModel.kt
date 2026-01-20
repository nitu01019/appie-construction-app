package com.relo.appie.presentation.ui.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.remote.otp.OtpRequestResult
import com.relo.appie.data.remote.otp.OtpSessionService
import com.relo.appie.data.remote.otp.OtpSessionVerifyResult
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * COMPANION AUTH VIEW MODEL - FIRESTORE-ONLY OTP FLOW
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * FLOW:
 * 1. Companion enters phone number
 * 2. Companion clicks "Get OTP" → OTP session created in Firestore
 * 3. Manager sees OTP on their screen (real-time listener)
 * 4. Manager tells OTP verbally to Companion
 * 5. Companion enters OTP → Verified via Firestore transaction
 * 6. Login successful
 * 
 * NO SMS, NO Firebase Phone Auth - Pure Firestore-based OTP
 * 
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@HiltViewModel
class CompanionAuthViewModel @Inject constructor(
    private val workerRepository: WorkerRepository,
    private val otpSessionService: OtpSessionService,
    private val sessionManager: com.relo.appie.data.session.CompanionSessionManager
) : ViewModel() {

    // Login state
    private val _loginState = MutableStateFlow<UiState<Worker>>(UiState.Empty)
    val loginState: StateFlow<UiState<Worker>> = _loginState.asStateFlow()
    
    // OTP flow state
    private val _otpState = MutableStateFlow<CompanionOtpUiState>(CompanionOtpUiState.Idle)
    val otpState: StateFlow<CompanionOtpUiState> = _otpState.asStateFlow()
    
    // Current phone being verified
    private var currentPhone: String = ""
    
    /**
     * Request OTP for companion login
     * Creates OTP session in Firestore → Manager sees it on their app
     */
    fun requestOtp(phone: String) {
        android.util.Log.d("CompanionAuth", "═══════════════════════════════════════════════════")
        android.util.Log.d("CompanionAuth", "📱 Requesting OTP for: $phone")
        android.util.Log.d("CompanionAuth", "═══════════════════════════════════════════════════")
        
        currentPhone = phone
        _otpState.value = CompanionOtpUiState.Loading
        
        viewModelScope.launch {
            val result = otpSessionService.requestOtp(phone)
            
            when (result) {
                is OtpRequestResult.Success -> {
                    android.util.Log.d("CompanionAuth", "✅ OTP sent to ${result.managerName}")
                    _otpState.value = CompanionOtpUiState.OtpSent(
                        message = "OTP sent to ${result.managerName}'s app. Ask them for the code.",
                        managerName = result.managerName,
                        expiresInSeconds = result.expiresInSeconds
                    )
                }
                
                is OtpRequestResult.WorkerNotFound -> {
                    android.util.Log.w("CompanionAuth", "❌ Worker not found")
                    _otpState.value = CompanionOtpUiState.Error(result.message)
                }
                
                is OtpRequestResult.NoManagerLinked -> {
                    android.util.Log.w("CompanionAuth", "❌ No manager linked")
                    _otpState.value = CompanionOtpUiState.Error(result.message)
                }
                
                is OtpRequestResult.RateLimited -> {
                    android.util.Log.w("CompanionAuth", "⏳ Rate limited")
                    _otpState.value = CompanionOtpUiState.Error(result.message)
                }
                
                is OtpRequestResult.Error -> {
                    android.util.Log.e("CompanionAuth", "❌ Error: ${result.message}")
                    _otpState.value = CompanionOtpUiState.Error(result.message)
                }
            }
        }
    }
    
    /**
     * Verify OTP entered by companion
     * Uses Firestore transaction for atomic verification
     */
    fun verifyOtp(otp: String) {
        android.util.Log.d("CompanionAuth", "═══════════════════════════════════════════════════")
        android.util.Log.d("CompanionAuth", "🔐 Verifying OTP: $otp")
        android.util.Log.d("CompanionAuth", "═══════════════════════════════════════════════════")
        
        _otpState.value = CompanionOtpUiState.Verifying
        _loginState.value = UiState.Loading
        
        viewModelScope.launch {
            val result = otpSessionService.verifyOtp(otp)
            
            when (result) {
                is OtpSessionVerifyResult.Success -> {
                    android.util.Log.d("CompanionAuth", "✅ OTP Verified!")
                    completeLogin()
                }
                
                is OtpSessionVerifyResult.InvalidFormat -> {
                    android.util.Log.w("CompanionAuth", "❌ Invalid format")
                    _otpState.value = CompanionOtpUiState.Error(result.message)
                    _loginState.value = UiState.Empty
                }
                
                is OtpSessionVerifyResult.NoActiveSession -> {
                    android.util.Log.w("CompanionAuth", "❌ No active session")
                    _otpState.value = CompanionOtpUiState.Error(result.message)
                    _loginState.value = UiState.Empty
                }
                
                is OtpSessionVerifyResult.WrongOtp -> {
                    android.util.Log.w("CompanionAuth", "❌ Wrong OTP")
                    _otpState.value = CompanionOtpUiState.WrongOtp(result.message)
                    _loginState.value = UiState.Empty
                }
                
                is OtpSessionVerifyResult.AlreadyUsed -> {
                    android.util.Log.w("CompanionAuth", "❌ Already used")
                    _otpState.value = CompanionOtpUiState.Error(result.message)
                    _loginState.value = UiState.Empty
                }
                
                is OtpSessionVerifyResult.Expired -> {
                    android.util.Log.w("CompanionAuth", "❌ Expired")
                    _otpState.value = CompanionOtpUiState.Expired(result.message)
                    _loginState.value = UiState.Empty
                }
                
                is OtpSessionVerifyResult.MaxAttemptsReached -> {
                    android.util.Log.w("CompanionAuth", "❌ Max attempts")
                    _otpState.value = CompanionOtpUiState.MaxAttempts(result.message)
                    _loginState.value = UiState.Empty
                }
                
                is OtpSessionVerifyResult.Error -> {
                    android.util.Log.e("CompanionAuth", "❌ Error: ${result.message}")
                    _otpState.value = CompanionOtpUiState.Error(result.message)
                    _loginState.value = UiState.Empty
                }
            }
        }
    }
    
    /**
     * Complete login after OTP verification
     */
    private fun completeLogin() {
        viewModelScope.launch {
            android.util.Log.d("CompanionAuth", "📱 Completing login for: $currentPhone")
            
            workerRepository.getWorkerByPhone(currentPhone).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        resource.data?.let { worker ->
                            saveSessionAndComplete(worker)
                        } ?: run {
                            _otpState.value = CompanionOtpUiState.Error("Worker profile not found")
                            _loginState.value = UiState.Error("Worker profile not found")
                        }
                    }
                    is Resource.Error -> {
                        _otpState.value = CompanionOtpUiState.Error(resource.message ?: "Failed to get profile")
                        _loginState.value = UiState.Error(resource.message ?: "Failed to get profile")
                    }
                    is Resource.Loading -> {
                        // Already showing loading
                    }
                }
            }
        }
    }
    
    /**
     * Save session and emit success
     */
    private fun saveSessionAndComplete(worker: Worker) {
        android.util.Log.d("CompanionAuth", "💾 Saving session for: ${worker.name}")
        
        sessionManager.setCompanionSession(
            workerId = worker.workerId,
            phone = worker.phone,
            name = worker.name,
            contractorId = worker.contractorId
        )
        
        // Subscribe to FCM topics
        if (worker.contractorId.isNotEmpty()) {
            try {
                com.relo.appie.data.service.MessagingService.subscribeToTopics(
                    userId = worker.workerId,
                    managerId = worker.contractorId,
                    projectIds = emptyList()
                )
            } catch (e: Exception) {
                android.util.Log.w("CompanionAuth", "FCM subscription failed: ${e.message}")
            }
            
            // 🔔 SEND LOGIN SUCCESS NOTIFICATION TO MANAGER
            sendLoginNotificationToManager(worker)
        }
        
        android.util.Log.d("CompanionAuth", "✅ Login complete: ${worker.name}")
        _otpState.value = CompanionOtpUiState.Success
        _loginState.value = UiState.Success(worker)
    }
    
    /**
     * Send notification to manager when companion successfully logs in
     */
    private fun sendLoginNotificationToManager(worker: Worker) {
        viewModelScope.launch {
            try {
                val contractorId = worker.contractorId
                if (contractorId.isEmpty()) {
                    android.util.Log.w("CompanionAuth", "⚠️ No contractorId - skipping login notification")
                    return@launch
                }
                
                val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                    .format(java.util.Date())
                val timeString = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                    .format(java.util.Date())
                val notificationId = "login_${worker.workerId}_${today}_${System.currentTimeMillis()}"
                
                val notification = hashMapOf(
                    "type" to "INFO",  // General info notification
                    "priority" to "normal",
                    "title" to "🟢 ${worker.name} is Online",
                    "message" to "${worker.name} logged in at $timeString",
                    "read" to false,
                    "timestamp" to com.google.firebase.Timestamp.now(),
                    "companionId" to worker.workerId,
                    "companionName" to worker.name,
                    "actionPayload" to hashMapOf(
                        "companionId" to worker.workerId,
                        "companionName" to worker.name,
                        "loginTime" to System.currentTimeMillis().toString(),
                        "action" to "COMPANION_LOGIN"
                    )
                )
                
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(contractorId)
                    .collection("notifications")
                    .document(notificationId)
                    .set(notification)
                    .addOnSuccessListener {
                        android.util.Log.d("CompanionAuth", "✅ Login notification sent to manager: $contractorId")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("CompanionAuth", "❌ Failed to send login notification: ${e.message}")
                    }
                    
            } catch (e: Exception) {
                android.util.Log.e("CompanionAuth", "❌ Login notification error: ${e.message}")
            }
        }
    }
    
    /**
     * Reset all state
     */
    fun resetState() {
        _loginState.value = UiState.Empty
        _otpState.value = CompanionOtpUiState.Idle
        currentPhone = ""
        otpSessionService.clearSession()
    }
    
    /**
     * Go back to phone entry (from OTP screen)
     */
    fun goBackToPhoneEntry() {
        _otpState.value = CompanionOtpUiState.Idle
        otpSessionService.clearSession()
    }
}

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * UI STATE FOR COMPANION OTP FLOW
 * ═══════════════════════════════════════════════════════════════════════════════
 */
sealed class CompanionOtpUiState {
    /** Initial state - show phone input */
    object Idle : CompanionOtpUiState()
    
    /** Requesting OTP from server */
    object Loading : CompanionOtpUiState()
    
    /** OTP sent to manager's app - show OTP input field */
    data class OtpSent(
        val message: String,
        val managerName: String,
        val expiresInSeconds: Int
    ) : CompanionOtpUiState()
    
    /** Verifying entered OTP */
    object Verifying : CompanionOtpUiState()
    
    /** Wrong OTP entered - allow retry */
    data class WrongOtp(val message: String) : CompanionOtpUiState()
    
    /** OTP expired - need to request new one */
    data class Expired(val message: String) : CompanionOtpUiState()
    
    /** Max attempts reached - need to request new OTP */
    data class MaxAttempts(val message: String) : CompanionOtpUiState()
    
    /** Generic error */
    data class Error(val message: String) : CompanionOtpUiState()
    
    /** Login successful */
    object Success : CompanionOtpUiState()
}
