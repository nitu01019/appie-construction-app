package com.relo.appie.features.contractor_location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Step 1: ViewModel for Contractor Location
 * Manages location state locally (no DB writes in this step)
 */
@HiltViewModel
class ContractorLocationViewModel @Inject constructor(
    private val locationService: LocationService
) : ViewModel() {
    
    private val _locationState = MutableStateFlow<UiState<Location>>(UiState.Empty)
    val locationState: StateFlow<UiState<Location>> = _locationState.asStateFlow()
    
    private val _permissionNeeded = MutableStateFlow(false)
    val permissionNeeded: StateFlow<Boolean> = _permissionNeeded.asStateFlow()
    
    // Current captured location (local state only)
    private var _capturedLocation: Location? = null
    val capturedLocation: Location? get() = _capturedLocation
    
    /**
     * Check if we have location permission
     */
    fun checkPermission(): Boolean {
        val hasPermission = locationService.hasLocationPermission()
        _permissionNeeded.value = !hasPermission
        return hasPermission
    }
    
    /**
     * Request device location after permission granted
     */
    fun captureLocation() {
        viewModelScope.launch {
            _locationState.value = UiState.Loading
            
            val result = locationService.getCurrentLocation()
            
            result.fold(
                onSuccess = { location ->
                    _capturedLocation = location
                    _locationState.value = UiState.Success(location)
                },
                onFailure = { error ->
                    _locationState.value = UiState.Error(error.message ?: "Failed to get location")
                }
            )
        }
    }
    
    /**
     * Set location manually (fallback when permission denied)
     */
    fun setManualLocation(city: String, area: String) {
        val location = locationService.createManualLocation(city, area)
        _capturedLocation = location
        _locationState.value = UiState.Success(location)
        _permissionNeeded.value = false
    }
    
    /**
     * Clear permission needed flag after user action
     */
    fun onPermissionResult(granted: Boolean) {
        _permissionNeeded.value = false
        if (granted) {
            captureLocation()
        }
    }
}
