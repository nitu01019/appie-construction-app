package com.relo.appie.presentation.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.DashboardData
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.DashboardRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * DashboardViewModel - Manages dashboard data and state
 * As per PRD Feature: Dashboard with real-time metrics
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val dashboardRepository: DashboardRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    private val _dashboardState = MutableStateFlow<UiState<DashboardData>>(UiState.Loading)
    val dashboardState: StateFlow<UiState<DashboardData>> = _dashboardState.asStateFlow()
    
    init {
        loadDashboard()
    }
    
    /**
     * Load dashboard data from repository
     */
    private fun loadDashboard() {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _dashboardState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                _dashboardState.value = UiState.Loading
                
                dashboardRepository.getDashboardData(userId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _dashboardState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            _dashboardState.value = UiState.Success(resource.data ?: DashboardData())
                        }
                        is Resource.Error -> {
                            _dashboardState.value = UiState.Error(
                                resource.message ?: "Failed to load dashboard"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _dashboardState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }
    
    /**
     * Refresh dashboard data
     */
    fun refreshDashboard() {
        loadDashboard()
    }
}
