@file:Suppress("USELESS_CAST")
package com.relo.appie.presentation.ui.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.relo.appie.data.location.DistanceCalculator
import com.relo.appie.data.location.DistanceResult
import com.relo.appie.data.location.ProjectLocation
import com.relo.appie.domain.model.CompanionLocation
import com.relo.appie.domain.repository.CompanionLocationRepository
import com.relo.appie.domain.repository.ProjectRepository
import com.relo.appie.util.Resource
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Companion with distance information
 */
data class CompanionWithDistance(
    val companion: CompanionLocation,
    val distanceToManager: DistanceResult? = null,
    val nearestProject: NearestProjectInfo? = null
)

/**
 * Nearest project info for a companion
 */
data class NearestProjectInfo(
    val projectId: String,
    val projectName: String,
    val distance: DistanceResult
)

/**
 * UI State for Companion Map Screen
 */
data class CompanionMapUiState(
    val isLoading: Boolean = true,
    val companions: List<CompanionLocation> = emptyList(),
    val companionsWithDistance: List<CompanionWithDistance> = emptyList(),
    val selectedCompanion: CompanionLocation? = null,
    val selectedCompanionDistance: DistanceResult? = null,
    val projects: List<ProjectLocation> = emptyList(),
    val managerLocation: LatLng? = null,
    val error: String? = null,
    val defaultLocation: LatLng = LatLng(20.5937, 78.9629) // India center
)

/**
 * ViewModel for Companion Location Tracking on Map
 * Manages real-time location updates from all companions
 * Calculates distances to projects and manager location
 */
@HiltViewModel
class CompanionMapViewModel @Inject constructor(
    private val companionLocationRepository: CompanionLocationRepository,
    private val projectRepository: ProjectRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(CompanionMapUiState())
    val uiState: StateFlow<CompanionMapUiState> = _uiState.asStateFlow()
    
    init {
        // 🚀 FAST LOAD - Start both in parallel for faster initial render
        loadCompanionLocations()
        loadProjects()
    }
    
    /**
     * Check if data is ready (for instant UI feedback)
     */
    fun isDataReady(): Boolean = !_uiState.value.isLoading && _uiState.value.companions.isNotEmpty()
    
    /**
     * Load all companion locations in real-time
     */
    private fun loadCompanionLocations() {
        val managerId = auth.currentUser?.uid ?: return
        
        viewModelScope.launch {
            companionLocationRepository.getCompanionLocationsRealtime(managerId)
                .collect { result ->
                    when (result) {
                        is Resource.Loading -> {
                            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                        }
                        is Resource.Success -> {
                            val companions = result.data ?: emptyList()
                            // Filter only companions with valid locations
                            val companionsWithLocation = companions.filter { it.hasValidLocation() }
                            
                            // Calculate center point if we have companions
                            val centerLocation = if (companionsWithLocation.isNotEmpty()) {
                                val avgLat = companionsWithLocation.map { it.latitude }.average()
                                val avgLng = companionsWithLocation.map { it.longitude }.average()
                                LatLng(avgLat, avgLng)
                            } else {
                                _uiState.value.defaultLocation
                            }
                            
                            // Calculate distances for each companion
                            val companionsWithDistance = calculateDistances(companions)
                            
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                companions = companions,
                                companionsWithDistance = companionsWithDistance,
                                defaultLocation = centerLocation,
                                error = null
                            )
                        }
                        is Resource.Error -> {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                error = result.message
                            )
                        }
                    }
                }
        }
    }
    
    /**
     * Load projects for distance calculation
     */
    private fun loadProjects() {
        val managerId = auth.currentUser?.uid ?: return
        
        viewModelScope.launch {
            try {
                projectRepository.getAllProjects(managerId).collect { result ->
                    if (result is Resource.Success<*>) {
                        @Suppress("UNCHECKED_CAST")
                        val projectList = result.data as? List<com.relo.appie.domain.model.Project> ?: emptyList()
                        val projects = projectList.mapNotNull { project ->
                            // Only include projects with valid coordinates
                            val coords = project.coordinates
                            if (coords != null) {
                                ProjectLocation(
                                    id = project.projectId,
                                    name = project.projectName,
                                    latitude = coords.latitude,
                                    longitude = coords.longitude
                                )
                            } else null
                        }
                        
                        _uiState.value = _uiState.value.copy(projects = projects)
                        
                        // Recalculate distances with new project data
                        val companionsWithDistance = calculateDistances(_uiState.value.companions)
                        _uiState.value = _uiState.value.copy(companionsWithDistance = companionsWithDistance)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("CompanionMapVM", "Error loading projects: ${e.message}")
            }
        }
    }
    
    /**
     * Calculate distances for all companions to projects and manager
     */
    private fun calculateDistances(companions: List<CompanionLocation>): List<CompanionWithDistance> {
        val projects = _uiState.value.projects
        val managerLocation = _uiState.value.managerLocation
        
        return companions.map { companion ->
            if (!companion.hasValidLocation()) {
                return@map CompanionWithDistance(companion = companion)
            }
            
            // Find nearest project
            val nearestProject = if (projects.isNotEmpty()) {
                val nearest = DistanceCalculator.findNearestProject(
                    companion.latitude,
                    companion.longitude,
                    projects
                )
                nearest?.let {
                    NearestProjectInfo(
                        projectId = it.project.id,
                        projectName = it.project.name,
                        distance = it.distance
                    )
                }
            } else null
            
            // Calculate distance to manager
            val distanceToManager = managerLocation?.let {
                DistanceCalculator.calculateDistance(
                    companion.latitude, companion.longitude,
                    it.latitude, it.longitude
                )
            }
            
            CompanionWithDistance(
                companion = companion,
                distanceToManager = distanceToManager,
                nearestProject = nearestProject
            )
        }
    }
    
    /**
     * Update manager's current location (for distance calculation)
     */
    fun updateManagerLocation(location: LatLng) {
        _uiState.value = _uiState.value.copy(managerLocation = location)
        // Recalculate distances
        val companionsWithDistance = calculateDistances(_uiState.value.companions)
        _uiState.value = _uiState.value.copy(companionsWithDistance = companionsWithDistance)
    }
    
    /**
     * Select a companion to view details
     */
    fun selectCompanion(companion: CompanionLocation?) {
        val distance = companion?.let { c ->
            _uiState.value.managerLocation?.let { managerLoc ->
                if (c.hasValidLocation()) {
                    DistanceCalculator.calculateDistance(
                        c.latitude, c.longitude,
                        managerLoc.latitude, managerLoc.longitude
                    )
                } else null
            }
        }
        _uiState.value = _uiState.value.copy(
            selectedCompanion = companion,
            selectedCompanionDistance = distance
        )
    }
    
    /**
     * Clear selected companion
     */
    fun clearSelection() {
        _uiState.value = _uiState.value.copy(
            selectedCompanion = null,
            selectedCompanionDistance = null
        )
    }
    
    /**
     * Refresh companion locations
     */
    fun refresh() {
        loadCompanionLocations()
        loadProjects()
    }
    
    /**
     * Get companions count with valid locations
     */
    fun getCompanionsWithLocationCount(): Int {
        return _uiState.value.companions.count { it.hasValidLocation() }
    }
    
    /**
     * Get online companions count
     */
    fun getOnlineCompanionsCount(): Int {
        return _uiState.value.companions.count { it.isOnline }
    }
    
    /**
     * Get companion with distance info by ID
     */
    fun getCompanionWithDistance(companionId: String): CompanionWithDistance? {
        return _uiState.value.companionsWithDistance.find { it.companion.companionId == companionId }
    }
}
