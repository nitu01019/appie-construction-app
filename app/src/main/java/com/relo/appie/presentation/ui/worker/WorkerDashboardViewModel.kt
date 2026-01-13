package com.relo.appie.presentation.ui.worker

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.relo.appie.domain.model.BookingRequest
import com.relo.appie.domain.model.BookingStatus
import com.relo.appie.domain.model.Companion as WorkerCompanion
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.WorkerAvailability
import com.relo.appie.domain.repository.EarningsSummary
import com.relo.appie.domain.repository.WorkerDashboardRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/**
 * ViewModel for Worker Dashboard
 * Manages availability, location broadcasting, booking requests, and earnings
 */
@HiltViewModel
class WorkerDashboardViewModel @Inject constructor(
    application: Application,
    private val repository: WorkerDashboardRepository
) : AndroidViewModel(application) {
    
    companion object {
        private const val TAG = "WorkerDashboardVM"
        private const val LOCATION_UPDATE_INTERVAL = 30_000L // 30 seconds
        private const val REQUEST_AUTO_DISMISS_TIME = 30_000L // 30 seconds
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // STATE FLOWS
    // ═══════════════════════════════════════════════════════════════════
    
    // Worker profile
    private val _workerProfile = MutableStateFlow<WorkerCompanion?>(null)
    val workerProfile: StateFlow<WorkerCompanion?> = _workerProfile.asStateFlow()
    
    // Current worker ID
    private val _workerId = MutableStateFlow("")
    val workerId: StateFlow<String> = _workerId.asStateFlow()
    
    // Online/Offline status
    private val _isOnline = MutableStateFlow(false)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()
    
    // Current location
    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation.asStateFlow()
    
    // Incoming booking request (for popup display)
    private val _incomingRequest = MutableStateFlow<BookingRequest?>(null)
    val incomingRequest: StateFlow<BookingRequest?> = _incomingRequest.asStateFlow()
    
    // Request countdown timer (seconds remaining)
    private val _requestCountdown = MutableStateFlow(30)
    val requestCountdown: StateFlow<Int> = _requestCountdown.asStateFlow()
    
    // Active booking (job in progress)
    private val _activeBooking = MutableStateFlow<BookingRequest?>(null)
    val activeBooking: StateFlow<BookingRequest?> = _activeBooking.asStateFlow()
    
    // Earnings summary
    private val _earnings = MutableStateFlow(EarningsSummary())
    val earnings: StateFlow<EarningsSummary> = _earnings.asStateFlow()
    
    // Job history
    private val _jobHistory = MutableStateFlow<List<BookingRequest>>(emptyList())
    val jobHistory: StateFlow<List<BookingRequest>> = _jobHistory.asStateFlow()
    
    // Loading states
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    // Error messages
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    // OTP verification state
    private val _otpAttempts = MutableStateFlow(0)
    val otpAttempts: StateFlow<Int> = _otpAttempts.asStateFlow()
    
    private val _otpError = MutableStateFlow<String?>(null)
    val otpError: StateFlow<String?> = _otpError.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════════
    // PRIVATE VARS
    // ═══════════════════════════════════════════════════════════════════
    
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(application)
    
    private var locationCallback: LocationCallback? = null
    private var locationBroadcastJob: Job? = null
    private var requestCountdownJob: Job? = null
    private var bookingRequestListenerJob: Job? = null
    private var activeBookingListenerJob: Job? = null
    
    // ═══════════════════════════════════════════════════════════════════
    // INITIALIZATION
    // ═══════════════════════════════════════════════════════════════════
    
    /**
     * Initialize dashboard with worker ID
     */
    fun initialize(workerId: String) {
        if (_workerId.value == workerId && workerId.isNotEmpty()) {
            return // Already initialized
        }
        
        _workerId.value = workerId
        Log.d(TAG, "Initializing dashboard for worker: $workerId")
        
        // Start listening for worker profile updates
        viewModelScope.launch {
            repository.getWorkerProfile(workerId).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _workerProfile.value = resource.data
                        _isOnline.value = resource.data?.availability == WorkerAvailability.AVAILABLE
                    }
                    is Resource.Error -> {
                        _error.value = resource.message
                    }
                    is Resource.Loading -> {}
                }
            }
        }
        
        // Load earnings
        loadEarnings()
        
        // Start active booking listener
        startActiveBookingListener()
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // AVAILABILITY TOGGLE
    // ═══════════════════════════════════════════════════════════════════
    
    /**
     * Toggle worker availability (online/offline)
     */
    fun toggleAvailability() {
        val currentlyOnline = _isOnline.value
        val newStatus = if (currentlyOnline) WorkerAvailability.OFFLINE else WorkerAvailability.AVAILABLE
        
        viewModelScope.launch {
            _isLoading.value = true
            
            repository.updateAvailability(_workerId.value, newStatus).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _isOnline.value = !currentlyOnline
                        
                        if (!currentlyOnline) {
                            // Going online - start location broadcasting and booking listener
                            startLocationBroadcasting()
                            startBookingRequestListener()
                        } else {
                            // Going offline - stop everything
                            stopLocationBroadcasting()
                            stopBookingRequestListener()
                        }
                    }
                    is Resource.Error -> {
                        _error.value = resource.message
                    }
                    is Resource.Loading -> {}
                }
                _isLoading.value = false
            }
        }
    }
    
    /**
     * Set specific availability status
     */
    fun setAvailability(availability: WorkerAvailability) {
        viewModelScope.launch {
            repository.updateAvailability(_workerId.value, availability).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _isOnline.value = availability == WorkerAvailability.AVAILABLE
                        
                        when (availability) {
                            WorkerAvailability.AVAILABLE -> {
                                startLocationBroadcasting()
                                startBookingRequestListener()
                            }
                            else -> {
                                stopLocationBroadcasting()
                                stopBookingRequestListener()
                            }
                        }
                    }
                    is Resource.Error -> {
                        _error.value = resource.message
                    }
                    is Resource.Loading -> {}
                }
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // LOCATION BROADCASTING
    // ═══════════════════════════════════════════════════════════════════
    
    private fun startLocationBroadcasting() {
        Log.d(TAG, "Starting location broadcasting")
        
        val context = getApplication<Application>()
        
        // Check permission
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) 
            != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Location permission not granted")
            return
        }
        
        // Create location request
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, LOCATION_UPDATE_INTERVAL)
            .setMinUpdateIntervalMillis(LOCATION_UPDATE_INTERVAL / 2)
            .build()
        
        // Create callback
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { androidLocation ->
                    val location = Location(
                        latitude = androidLocation.latitude,
                        longitude = androidLocation.longitude,
                        valid = true,
                        updatedAt = System.currentTimeMillis()
                    )
                    
                    // Reverse geocode to get area/city
                    viewModelScope.launch {
                        val geocodedLocation = reverseGeocode(context, location)
                        _currentLocation.value = geocodedLocation
                        
                        // Broadcast to Firestore
                        broadcastLocation(geocodedLocation)
                    }
                }
            }
        }
        
        // Start updates
        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "Location permission denied", e)
        }
    }
    
    private fun stopLocationBroadcasting() {
        Log.d(TAG, "Stopping location broadcasting")
        
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
        }
        locationCallback = null
        locationBroadcastJob?.cancel()
    }
    
    private fun broadcastLocation(location: Location) {
        viewModelScope.launch {
            repository.updateLocation(_workerId.value, location).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        Log.d(TAG, "Location broadcasted: ${location.latitude}, ${location.longitude}")
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to broadcast location: ${resource.message}")
                    }
                    is Resource.Loading -> {}
                }
            }
        }
    }
    
    private suspend fun reverseGeocode(context: Context, location: Location): Location {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
            
            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]
                location.copy(
                    area = address.subLocality ?: address.locality ?: "",
                    city = address.locality ?: address.adminArea ?: ""
                )
            } else {
                location
            }
        } catch (e: Exception) {
            Log.e(TAG, "Reverse geocoding failed", e)
            location
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // BOOKING REQUESTS
    // ═══════════════════════════════════════════════════════════════════
    
    private fun startBookingRequestListener() {
        Log.d(TAG, "Starting booking request listener")
        
        bookingRequestListenerJob?.cancel()
        bookingRequestListenerJob = viewModelScope.launch {
            repository.listenForBookingRequests(_workerId.value).collectLatest { request ->
                if (request != null && request.isActionable()) {
                    Log.d(TAG, "New booking request: ${request.requestId}")
                    showIncomingRequest(request)
                }
            }
        }
    }
    
    private fun stopBookingRequestListener() {
        Log.d(TAG, "Stopping booking request listener")
        bookingRequestListenerJob?.cancel()
        bookingRequestListenerJob = null
    }
    
    private fun startActiveBookingListener() {
        activeBookingListenerJob?.cancel()
        activeBookingListenerJob = viewModelScope.launch {
            repository.getActiveBooking(_workerId.value).collectLatest { booking ->
                _activeBooking.value = booking
                
                // If there's an active booking, worker is busy
                if (booking != null && _isOnline.value) {
                    setAvailability(WorkerAvailability.BUSY)
                }
            }
        }
    }
    
    private fun showIncomingRequest(request: BookingRequest) {
        _incomingRequest.value = request
        _requestCountdown.value = 30
        
        // Start countdown timer
        requestCountdownJob?.cancel()
        requestCountdownJob = viewModelScope.launch {
            repeat(30) {
                delay(1000)
                _requestCountdown.value = 29 - it
            }
            
            // Auto-reject after 30 seconds
            if (_incomingRequest.value?.requestId == request.requestId) {
                rejectBooking()
            }
        }
    }
    
    /**
     * Accept incoming booking request
     */
    fun acceptBooking() {
        val request = _incomingRequest.value ?: return
        
        viewModelScope.launch {
            _isLoading.value = true
            
            repository.acceptBooking(request.requestId).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _incomingRequest.value = null
                        requestCountdownJob?.cancel()
                        
                        // Set worker as busy
                        setAvailability(WorkerAvailability.BUSY)
                        
                        Log.d(TAG, "Accepted booking: ${request.requestId}")
                    }
                    is Resource.Error -> {
                        _error.value = resource.message
                    }
                    is Resource.Loading -> {}
                }
                _isLoading.value = false
            }
        }
    }
    
    /**
     * Reject incoming booking request
     */
    fun rejectBooking() {
        val request = _incomingRequest.value ?: return
        
        viewModelScope.launch {
            repository.rejectBooking(request.requestId).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _incomingRequest.value = null
                        requestCountdownJob?.cancel()
                        Log.d(TAG, "Rejected booking: ${request.requestId}")
                    }
                    is Resource.Error -> {
                        _error.value = resource.message
                    }
                    is Resource.Loading -> {}
                }
            }
        }
    }
    
    /**
     * Dismiss incoming request popup (auto-reject)
     */
    fun dismissIncomingRequest() {
        rejectBooking()
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // ACTIVE JOB MANAGEMENT
    // ═══════════════════════════════════════════════════════════════════
    
    /**
     * Update booking status - "I'm on the way"
     */
    fun setEnRoute() {
        val booking = _activeBooking.value ?: return
        updateBookingStatus(booking.requestId, BookingStatus.EN_ROUTE)
    }
    
    /**
     * Update booking status - "I've arrived"
     */
    fun setArrived() {
        val booking = _activeBooking.value ?: return
        updateBookingStatus(booking.requestId, BookingStatus.ARRIVED)
    }
    
    /**
     * Verify OTP entered by worker
     */
    fun verifyOtp(enteredOtp: String) {
        val booking = _activeBooking.value ?: return
        
        if (_otpAttempts.value >= 3) {
            _otpError.value = "Maximum attempts reached. Contact support."
            return
        }
        
        viewModelScope.launch {
            _isLoading.value = true
            
            repository.verifyOtp(booking.requestId, enteredOtp).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        if (resource.data == true) {
                            // OTP verified - work started automatically
                            _otpError.value = null
                            _otpAttempts.value = 0
                            Log.d(TAG, "OTP verified, work started")
                        } else {
                            // Wrong OTP
                            _otpAttempts.value = _otpAttempts.value + 1
                            _otpError.value = "Wrong OTP. ${3 - _otpAttempts.value} attempts remaining."
                        }
                    }
                    is Resource.Error -> {
                        _otpError.value = resource.message
                    }
                    is Resource.Loading -> {}
                }
                _isLoading.value = false
            }
        }
    }
    
    /**
     * Clear OTP error
     */
    fun clearOtpError() {
        _otpError.value = null
    }
    
    /**
     * Complete the job
     */
    fun completeJob() {
        val booking = _activeBooking.value ?: return
        
        viewModelScope.launch {
            _isLoading.value = true
            
            repository.completeJob(booking.requestId).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        // Job completed - set worker back to available
                        setAvailability(WorkerAvailability.AVAILABLE)
                        
                        // Refresh earnings
                        loadEarnings()
                        
                        Log.d(TAG, "Job completed: ${booking.requestId}")
                    }
                    is Resource.Error -> {
                        _error.value = resource.message
                    }
                    is Resource.Loading -> {}
                }
                _isLoading.value = false
            }
        }
    }
    
    private fun updateBookingStatus(requestId: String, status: BookingStatus) {
        viewModelScope.launch {
            _isLoading.value = true
            
            repository.updateBookingStatus(requestId, status).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        Log.d(TAG, "Updated booking status to $status")
                    }
                    is Resource.Error -> {
                        _error.value = resource.message
                    }
                    is Resource.Loading -> {}
                }
                _isLoading.value = false
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // EARNINGS
    // ═══════════════════════════════════════════════════════════════════
    
    private fun loadEarnings() {
        viewModelScope.launch {
            repository.getEarnings(_workerId.value).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        resource.data?.let { _earnings.value = it }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to load earnings: ${resource.message}")
                    }
                    is Resource.Loading -> {}
                }
            }
        }
    }
    
    /**
     * Refresh earnings manually
     */
    fun refreshEarnings() {
        loadEarnings()
    }
    
    /**
     * Load job history
     */
    fun loadJobHistory() {
        viewModelScope.launch {
            repository.getJobHistory(_workerId.value).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        resource.data?.let { _jobHistory.value = it }
                    }
                    is Resource.Error -> {
                        _error.value = resource.message
                    }
                    is Resource.Loading -> {}
                }
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // ERROR HANDLING
    // ═══════════════════════════════════════════════════════════════════
    
    fun clearError() {
        _error.value = null
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // CLEANUP
    // ═══════════════════════════════════════════════════════════════════
    
    override fun onCleared() {
        super.onCleared()
        stopLocationBroadcasting()
        stopBookingRequestListener()
        activeBookingListenerJob?.cancel()
        requestCountdownJob?.cancel()
    }
}
