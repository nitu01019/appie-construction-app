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
import com.relo.appie.domain.model.*
import com.relo.appie.domain.repository.FindWorkRepository
import com.relo.appie.domain.usecase.JobMatchingEngine
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * FIND WORK VIEW MODEL - OPTIMIZED WITH DEBOUNCING & CACHING
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * OPTIMIZATIONS:
 * 1. Debounced filter changes (300ms) - prevents API spam
 * 2. Location caching (5 minutes) - reduces GPS calls
 * 3. Job results caching - instant display on revisit
 * 4. Throttled scroll pagination - smooth infinite scroll
 * 
 * Backend devs: Filter changes are debounced, so rapid UI interactions
 * won't cause multiple API calls.
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@HiltViewModel
class FindWorkViewModel @Inject constructor(
    application: Application,
    private val findWorkRepository: FindWorkRepository,
    private val matchingEngine: JobMatchingEngine
) : AndroidViewModel(application) {
    
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(application)
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // OPTIMIZATION: Debouncer for filter/search changes
    // ═══════════════════════════════════════════════════════════════════════════════
    private val searchDebouncer = com.relo.appie.util.Debouncer(
        com.relo.appie.util.DebounceConfig.SEARCH_DELAY
    )
    private val filterDebouncer = com.relo.appie.util.Debouncer(
        com.relo.appie.util.DebounceConfig.FILTER_DELAY
    )
    
    // OPTIMIZATION: Location cache (5 minutes TTL)
    private var cachedLocation: Location? = null
    private var locationCacheTime: Long = 0L
    private val LOCATION_CACHE_TTL = 5 * 60 * 1000L // 5 minutes
    
    // Location state
    private val _locationState = MutableStateFlow<UiState<Location>>(UiState.Empty)
    val locationState: StateFlow<UiState<Location>> = _locationState.asStateFlow()
    
    // Job listings with match scores
    private val _jobListings = MutableStateFlow<UiState<List<RankedJob>>>(UiState.Empty)
    val jobListings: StateFlow<UiState<List<RankedJob>>> = _jobListings.asStateFlow()
    
    // Selected job for detail view
    private val _selectedJob = MutableStateFlow<JobListing?>(null)
    val selectedJob: StateFlow<JobListing?> = _selectedJob.asStateFlow()
    
    // Filters
    private val _filters = MutableStateFlow(JobFilters())
    val filters: StateFlow<JobFilters> = _filters.asStateFlow()
    
    // Filter UI state
    private val _showFilters = MutableStateFlow(false)
    val showFilters: StateFlow<Boolean> = _showFilters.asStateFlow()
    
    // Apply state
    private val _applyState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val applyState: StateFlow<UiState<Unit>> = _applyState.asStateFlow()
    
    // Grouped jobs by category for MVP display
    private val _groupedJobs = MutableStateFlow<Map<String, List<JobListing>>>(emptyMap())
    val groupedJobs: StateFlow<Map<String, List<JobListing>>> = _groupedJobs.asStateFlow()
    
    private val _dailyJobs = MutableStateFlow<List<JobListing>>(emptyList())
    val dailyJobs: StateFlow<List<JobListing>> = _dailyJobs.asStateFlow()

    // Loading state for partial pre-rendering
    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    // Worker profile for matching (default to HELPER, can be updated from worker profile)
    private var workerSkill: SkillCategory = SkillCategory.HELPER
    private var currentLocation: Location? = null
    
    // Search radius
    private val searchRadiusKm = 50.0
    
    /**
     * Check if we have valid location for search
     */
    fun hasValidLocation(): Boolean = currentLocation?.hasValidCoordinates() == true
    
    /**
     * OPTIMIZATION: Check if cached location is still valid
     */
    private fun getCachedLocationIfValid(): Location? {
        val now = System.currentTimeMillis()
        return if (cachedLocation != null && now - locationCacheTime < LOCATION_CACHE_TTL) {
            cachedLocation
        } else {
            null
        }
    }
    
    /**
     * Request current location using GPS
     * OPTIMIZATION: Uses cached location if available (5 min TTL)
     */
    @SuppressLint("MissingPermission")
    fun requestLocation() {
        // OPTIMIZATION: Return cached location if valid
        getCachedLocationIfValid()?.let { cached ->
            currentLocation = cached
            _locationState.value = UiState.Success(cached)
            return
        }
        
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
                    
                    // OPTIMIZATION: Cache the location
                    cachedLocation = location
                    locationCacheTime = System.currentTimeMillis()
                    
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
    
    /**
     * Reverse geocode coordinates to city/area names
     */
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
    
    /**
     * Set location manually from user input
     */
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
    
    /**
     * Search for jobs using the matching engine
     */
    fun searchJobs() {
        val location = currentLocation ?: return
        
        viewModelScope.launch {
            _jobListings.value = UiState.Loading
            _isLoading.value = true
            
            findWorkRepository.getAllJobListings(location, searchRadiusKm)
                .collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _jobListings.value = UiState.Loading
                            _isLoading.value = true
                        }
                        is Resource.Success -> {
                            val jobs = resource.data ?: emptyList()
                            
                            // Apply matching engine
                            val rankedJobs = matchingEngine.rankJobs(
                                jobs = jobs,
                                workerLocation = location,
                                workerSkill = workerSkill,
                                filters = _filters.value
                            ).map { (job, score) ->
                                RankedJob(job, score)
                            }
                            
                            _jobListings.value = UiState.Success(rankedJobs)
                            
                            // Store all jobs as daily jobs now
                            _dailyJobs.value = jobs
                            
                            // Group jobs by category for MVP display (legacy support)
                            _groupedJobs.value = jobs.groupBy { it.requiredSkill.displayName() }
                            
                            _isLoading.value = false
                        }
                        is Resource.Error -> {
                            _jobListings.value = UiState.Error(resource.message ?: "Search failed")
                            _isLoading.value = false
                        }
                    }
                }
        }
    }
    
    /**
     * MVP: Fetch ALL jobs without filtering (for early stage)
     * Orders by createdAt DESC, no location/skill/distance filtering
     * Uses caching to avoid repeated network calls
     */
    fun fetchAllJobs(forceRefresh: Boolean = false) {
        // Skip if already loaded and not forcing refresh
        if (!forceRefresh && _dailyJobs.value.isNotEmpty()) {
            android.util.Log.d("FindWorkVM", "📦 Using cached jobs (${_dailyJobs.value.size} jobs)")
            return
        }
        
        viewModelScope.launch {
            _jobListings.value = UiState.Loading
            _isLoading.value = true
            
            findWorkRepository.getAllJobListings(
                location = Location(0.0, 0.0, "", ""), // No location filtering
                radiusKm = 99999.0 // Effectively no distance limit
            ).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _jobListings.value = UiState.Loading
                        _isLoading.value = true
                    }
                    is Resource.Success -> {
                        val jobs = resource.data ?: emptyList()
                        
                        // No scoring/filtering for MVP - just show all jobs
                        val rankedJobs = jobs.map { job ->
                            RankedJob(job, MatchScore.default())
                        }
                        
                        _jobListings.value = UiState.Success(rankedJobs)
                        
                        // Store all jobs as daily jobs now
                        _dailyJobs.value = jobs
                        
                        // Group jobs by category for MVP display (keep for compatibility)
                        _groupedJobs.value = jobs.groupBy { it.requiredSkill.displayName() }
                        
                        _isLoading.value = false
                    }
                    is Resource.Error -> {
                        _jobListings.value = UiState.Error(resource.message ?: "Failed to load jobs")
                        _isLoading.value = false
                    }
                }
            }
        }
    }
    
    /**
     * MVP: Refresh jobs (pull-to-refresh or manual refresh)
     * Always forces a fresh fetch
     */
    fun refreshJobs() {
        if (currentLocation != null) {
            searchJobs()
        } else {
            fetchAllJobs(forceRefresh = true)
        }
    }
    
    /**
     * MVP: Request location and then fetch jobs
     */
    fun requestLocationAndFetchJobs() {
        viewModelScope.launch {
            _locationState.value = UiState.Loading
            _jobListings.value = UiState.Loading
            
            try {
                val cancellationToken = CancellationTokenSource()
                @SuppressLint("MissingPermission")
                val locationResult = fusedLocationClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    cancellationToken.token
                ).await()
                
                if (locationResult != null) {
                    val lat = locationResult.latitude
                    val lng = locationResult.longitude
                    val (city, area) = getCityFromCoordinates(lat, lng)
                    
                    val location = Location(
                        latitude = lat,
                        longitude = lng,
                        city = city,
                        area = area
                    )
                    currentLocation = location
                    _locationState.value = UiState.Success(location)
                    
                    // Now fetch jobs with location
                    searchJobs()
                } else {
                    // Location failed, fetch all anyway
                    _locationState.value = UiState.Error("Could not get location")
                    fetchAllJobs()
                }
            } catch (e: Exception) {
                // Location failed, fetch all anyway
                _locationState.value = UiState.Error(e.message ?: "Location error")
                fetchAllJobs()
            }
        }
    }
    
    /**
     * Update filters and re-search
     * OPTIMIZATION: Debounced to prevent rapid API calls
     */
    fun updateFilters(newFilters: JobFilters) {
        _filters.value = newFilters
        _showFilters.value = false
        
        // OPTIMIZATION: Debounce filter changes
        filterDebouncer.debounce(viewModelScope) {
            val currentState = _jobListings.value
            if (currentState is UiState.Success) {
                searchJobs()
            }
        }
    }
    
    /**
     * Toggle filter bottom sheet
     */
    fun toggleFilters() {
        _showFilters.value = !_showFilters.value
    }
    
    /**
     * Clear all filters
     * OPTIMIZATION: Debounced search
     */
    fun clearFilters() {
        _filters.value = JobFilters()
        filterDebouncer.debounce(viewModelScope) {
            searchJobs()
        }
    }
    
    /**
     * Quick filter by distance
     * OPTIMIZATION: Debounced to prevent rapid API calls during slider drag
     */
    fun setDistanceFilter(distanceKm: Double?) {
        _filters.value = _filters.value.copy(maxDistanceKm = distanceKm)
        filterDebouncer.debounce(viewModelScope) {
            searchJobs()
        }
    }
    
    /**
     * Quick filter by job type
     * OPTIMIZATION: Debounced for multi-select scenarios
     */
    fun setJobTypeFilter(skillCategories: List<SkillCategory>) {
        _filters.value = _filters.value.copy(skillCategories = skillCategories)
        filterDebouncer.debounce(viewModelScope) {
            searchJobs()
        }
    }
    
    /**
     * Quick filter by pay range
     * OPTIMIZATION: Debounced for slider interactions
     */
    fun setPayFilter(minPay: Double?, maxPay: Double?) {
        _filters.value = _filters.value.copy(minPay = minPay, maxPay = maxPay)
        filterDebouncer.debounce(viewModelScope) {
            searchJobs()
        }
    }
    
    /**
     * Select a job for detail view
     */
    fun selectJob(job: JobListing) {
        _selectedJob.value = job
    }
    
    /**
     * Clear selected job
     */
    fun clearSelectedJob() {
        _selectedJob.value = null
    }
    
    /**
     * Apply for a job
     */
    fun applyForJob(job: JobListing, workerName: String, workerPhone: String) {
        val location = currentLocation ?: return
        
        viewModelScope.launch {
            _applyState.value = UiState.Loading
            
            findWorkRepository.applyForJob(
                jobId = job.id,
                sourceType = job.sourceType,
                workerId = "", // Will be filled from auth
                workerName = workerName,
                workerPhone = workerPhone,
                workerLocation = location
            ).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _applyState.value = UiState.Loading
                    is Resource.Success -> {
                        _applyState.value = UiState.Success(Unit)
                        // Reset apply state after short delay
                        kotlinx.coroutines.delay(2000)
                        _applyState.value = UiState.Empty
                    }
                    is Resource.Error -> {
                        _applyState.value = UiState.Error(resource.message ?: "Failed to apply")
                    }
                }
            }
        }
    }
    
    /**
     * Set worker's skill for better matching
     */
    fun setWorkerSkill(skill: SkillCategory) {
        workerSkill = skill
        // Re-rank if we already have results
        if (_jobListings.value is UiState.Success) {
            searchJobs()
        }
    }
}

/**
 * Job listing paired with its match score
 */
data class RankedJob(
    val job: JobListing,
    val score: MatchScore
)
