package com.relo.appie.presentation.ui.companion

import android.annotation.SuppressLint
import android.app.Application
import android.location.Geocoder
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.domain.model.WorkRequest
import com.relo.appie.domain.repository.UserRepository
import com.relo.appie.domain.repository.WorkRequestRepository
import com.relo.appie.util.Resource
import com.relo.appie.domain.model.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class FindWorkViewModel @Inject constructor(
    application: Application,
    private val userRepository: UserRepository,
    private val workRequestRepository: WorkRequestRepository
) : AndroidViewModel(application) {
    
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(application)
    
    private val _locationState = MutableStateFlow<UiState<Location>>(UiState.Empty)
    val locationState: StateFlow<UiState<Location>> = _locationState.asStateFlow()
    
    private val _nearbyContractors = MutableStateFlow<UiState<List<UserProfile>>>(UiState.Empty)
    val nearbyContractors: StateFlow<UiState<List<UserProfile>>> = _nearbyContractors.asStateFlow()
    
    private val _pingState = MutableStateFlow<UiState<WorkRequest>>(UiState.Empty)
    val pingState: StateFlow<UiState<WorkRequest>> = _pingState.asStateFlow()
    
    // Module 6: Permission state tracking
    private val _permissionNeeded = MutableStateFlow(false)
    val permissionNeeded: StateFlow<Boolean> = _permissionNeeded.asStateFlow()
    
    private var currentLocation: Location? = null
    
    // Module 6: Check if we have valid location before search
    fun hasValidLocation(): Boolean = currentLocation != null && currentLocation!!.isValid()
    
    @SuppressLint("MissingPermission")
    fun requestLocation() {
        viewModelScope.launch {
            _locationState.value = UiState.Loading
            
            try {
                val cancellationToken = CancellationTokenSource()
                val locationResult = fusedLocationClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    cancellationToken.token
                ).await()
                
                if (locationResult != null) {
                    val lat = locationResult.latitude
                    val lng = locationResult.longitude
                    
                    // Try to get city/area from coordinates
                    val (city, area) = getCityFromCoordinates(lat, lng)
                    
                    val location = Location(
                        latitude = lat,
                        longitude = lng,
                        city = city,
                        area = area
                    )
                    currentLocation = location
                    _locationState.value = UiState.Success(location)
                } else {
                    _locationState.value = UiState.Error("Could not get location")
                }
            } catch (e: Exception) {
                _locationState.value = UiState.Error(e.message ?: "Location error")
            }
        }
    }
    
    private fun getCityFromCoordinates(lat: Double, lng: Double): Pair<String, String> {
        return try {
            val geocoder = Geocoder(getApplication(), Locale.getDefault())
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]
                Pair(
                    address.locality ?: address.subAdminArea ?: "",
                    address.subLocality ?: address.thoroughfare ?: ""
                )
            } else {
                Pair("", "")
            }
        } catch (e: Exception) {
            Pair("", "")
        }
    }
    
    fun setManualLocation(city: String, area: String) {
        val location = Location(
            latitude = 0.0,
            longitude = 0.0,
            city = city,
            area = area
        )
        currentLocation = location
        _locationState.value = UiState.Success(location)
    }
    
    fun searchNearbyContractors() {
        val location = currentLocation ?: return
        
        viewModelScope.launch {
            _nearbyContractors.value = UiState.Loading
            
            userRepository.getContractorsByCity(location.city).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _nearbyContractors.value = UiState.Loading
                    is Resource.Success -> {
                        val contractors = resource.data ?: emptyList()
                        
                        // Sort by distance if we have coordinates
                        val sorted = if (location.isValid()) {
                            contractors.sortedBy { it.location.distanceTo(location) }
                        } else {
                            contractors
                        }
                        
                        _nearbyContractors.value = UiState.Success(sorted)
                    }
                    is Resource.Error -> {
                        _nearbyContractors.value = UiState.Error(resource.message ?: "Search failed")
                    }
                }
            }
        }
    }
    
    fun sendPing(contractorId: String) {
        val location = currentLocation ?: return
        
        viewModelScope.launch {
            _pingState.value = UiState.Loading
            
            workRequestRepository.sendWorkRequest(
                companionId = "", // Will be filled from auth
                companionName = "Companion", // Will be filled from profile
                companionPhone = "",
                contractorId = contractorId,
                companionLocation = location
            ).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _pingState.value = UiState.Loading
                    is Resource.Success -> {
                        _pingState.value = UiState.Success(resource.data!!)
                    }
                    is Resource.Error -> {
                        _pingState.value = UiState.Error(resource.message ?: "Failed to send request")
                    }
                }
            }
        }
    }
}
