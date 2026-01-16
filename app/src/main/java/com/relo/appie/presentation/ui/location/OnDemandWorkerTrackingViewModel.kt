package com.relo.appie.presentation.ui.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.data.location.LiveTrackingData
import com.relo.appie.data.location.OnDemandLocationManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ON-DEMAND WORKER TRACKING VIEWMODEL
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Manages the on-demand location tracking session for a SPECIFIC worker.
 * 
 * KEY BEHAVIOR:
 * - Triggers location request via OnDemandLocationManager
 * - Observes live_tracking/{workerId} for location updates
 * - Counts down 3-minute session timer
 * - Auto-expires session after 3 minutes
 * - Cleans up on dispose (stops tracking, deletes data)
 * 
 * FIRESTORE WRITES: Only ~6 per session (30 sec interval × 3 min)
 * MEMORY: O(1) - Only current location displayed
 */
@HiltViewModel
class OnDemandWorkerTrackingViewModel @Inject constructor(
    private val onDemandLocationManager: OnDemandLocationManager,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(OnDemandTrackingUiState())
    val uiState: StateFlow<OnDemandTrackingUiState> = _uiState.asStateFlow()
    
    private var countdownJob: Job? = null
    private var locationObserverJob: Job? = null
    private var currentWorkerId: String? = null
    
    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    
    /**
     * Start tracking a specific worker
     * Called when manager opens tracking screen
     */
    fun startTrackingWorker(workerId: String) {
        val managerId = auth.currentUser?.uid ?: return
        
        currentWorkerId = workerId
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            error = null,
            sessionExpired = false,
            remainingTimeSeconds = (OnDemandLocationManager.SESSION_TIMEOUT_MS / 1000).toInt()
        )
        
        viewModelScope.launch {
            // Step 1: Send tracking request to worker
            android.util.Log.d(TAG, "📡 Sending tracking request for worker: $workerId")
            val requestSent = onDemandLocationManager.requestWorkerLocation(workerId, managerId)
            
            if (!requestSent) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Failed to send location request. Please try again."
                )
                return@launch
            }
            
            // Step 2: Start observing live_tracking for this worker
            observeWorkerLocation(workerId)
            
            // Step 3: Start countdown timer
            startCountdownTimer()
        }
    }
    
    /**
     * Observe live location updates from worker
     */
    private fun observeWorkerLocation(workerId: String) {
        locationObserverJob?.cancel()
        locationObserverJob = viewModelScope.launch {
            onDemandLocationManager.observeWorkerLiveLocation(workerId)
                .collect { liveData ->
                    if (liveData != null && !liveData.isExpired) {
                        android.util.Log.d(TAG, "📍 Received location: ${liveData.latitude}, ${liveData.longitude}")
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            workerLocation = LatLng(liveData.latitude, liveData.longitude),
                            accuracy = liveData.accuracy,
                            address = liveData.address,
                            lastUpdateTime = timeFormatter.format(Date(liveData.timestamp)),
                            error = null
                        )
                    } else if (liveData?.isExpired == true) {
                        // Session expired from server side
                        android.util.Log.d(TAG, "⏰ Session expired (server)")
                        handleSessionExpired()
                    }
                }
        }
    }
    
    /**
     * Start 3-minute countdown timer
     * When timer reaches 0, session auto-closes
     */
    private fun startCountdownTimer() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            val endTime = startTime + OnDemandLocationManager.SESSION_TIMEOUT_MS
            
            while (System.currentTimeMillis() < endTime) {
                val remaining = ((endTime - System.currentTimeMillis()) / 1000).toInt()
                _uiState.value = _uiState.value.copy(remainingTimeSeconds = remaining)
                delay(1000) // Update every second
            }
            
            // Timer expired
            android.util.Log.d(TAG, "⏰ Session timeout (3 minutes)")
            handleSessionExpired()
        }
    }
    
    /**
     * Handle session expiration
     * - Stop tracking
     * - Clean up data
     * - Update UI to show expired state
     */
    private fun handleSessionExpired() {
        currentWorkerId?.let { workerId ->
            viewModelScope.launch {
                onDemandLocationManager.stopTrackingWorker(workerId)
            }
        }
        
        countdownJob?.cancel()
        locationObserverJob?.cancel()
        
        _uiState.value = _uiState.value.copy(
            sessionExpired = true,
            remainingTimeSeconds = 0
        )
    }
    
    /**
     * Stop tracking worker
     * Called when manager leaves the screen or manually stops
     */
    fun stopTrackingWorker(workerId: String) {
        android.util.Log.d(TAG, "🛑 Stopping tracking for worker: $workerId")
        
        countdownJob?.cancel()
        locationObserverJob?.cancel()
        
        viewModelScope.launch {
            onDemandLocationManager.stopTrackingWorker(workerId)
        }
        
        currentWorkerId = null
    }
    
    override fun onCleared() {
        super.onCleared()
        // Cleanup when ViewModel is destroyed
        currentWorkerId?.let { workerId ->
            // Note: This runs in a coroutine that may outlive the ViewModel
            // but it's important to clean up Firestore data
            viewModelScope.launch {
                onDemandLocationManager.stopTrackingWorker(workerId)
            }
        }
        countdownJob?.cancel()
        locationObserverJob?.cancel()
    }
    
    companion object {
        private const val TAG = "OnDemandTrackingVM"
    }
}

/**
 * UI State for On-Demand Worker Tracking
 */
data class OnDemandTrackingUiState(
    val isLoading: Boolean = false,
    val workerLocation: LatLng? = null,
    val accuracy: Float = 0f,
    val address: String = "",
    val lastUpdateTime: String = "",
    val remainingTimeSeconds: Int = 180, // 3 minutes default
    val sessionExpired: Boolean = false,
    val error: String? = null
)
