package com.relo.appie.presentation.ui.hirer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.*
import com.relo.appie.domain.model.hire.HireProfile
import com.relo.appie.domain.repository.HirerRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HirerViewModel @Inject constructor(
    private val hirerRepository: HirerRepository,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _hirerProfile = MutableStateFlow<UiState<HireProfile>>(UiState.Loading)
    val hirerProfile: StateFlow<UiState<HireProfile>> = _hirerProfile.asStateFlow()

    private val _myPostings = MutableStateFlow<UiState<List<RequirementPosting>>>(UiState.Loading)
    val myPostings: StateFlow<UiState<List<RequirementPosting>>> = _myPostings.asStateFlow()

    private val _applications = MutableStateFlow<UiState<List<JobApplication>>>(UiState.Empty)
    val applications: StateFlow<UiState<List<JobApplication>>> = _applications.asStateFlow()

    private val _stats = MutableStateFlow<UiState<Map<String, Int>>>(UiState.Loading)
    val stats: StateFlow<UiState<Map<String, Int>>> = _stats.asStateFlow()
    
    // Operation status for one-off events
    private val _operationStatus = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val operationStatus: StateFlow<UiState<Unit>> = _operationStatus.asStateFlow()

    init {
        fetchHirerProfile()
    }

    private fun getCurrentUserId(): String? = auth.currentUser?.uid

    fun fetchHirerProfile() {
        val userId = getCurrentUserId()
        
        // If no user logged in, use mock data for MVP testing
        if (userId == null) {
            _hirerProfile.value = UiState.Success(
                HireProfile(
                    hirerId = "mock_hirer",
                    name = "Guest Hirer",
                    phone = "",
                    businessName = "My Business"
                )
            )
            // Set empty postings so empty state shows
            _myPostings.value = UiState.Success(emptyList())
            _stats.value = UiState.Success(mapOf(
                "activePosts" to 0,
                "totalViews" to 0,
                "applicants" to 0
            ))
            return
        }
        
        viewModelScope.launch {
            hirerRepository.getHirerProfile(userId).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _hirerProfile.value = UiState.Success(resource.data!!)
                        fetchMyPostings()
                        fetchStats()
                    }
                    is Resource.Error -> {
                        // On error (like profile not found), still show empty state
                        _hirerProfile.value = UiState.Success(
                            HireProfile(
                                hirerId = userId,
                                name = "New Hirer",
                                phone = "",
                                businessName = ""
                            )
                        )
                        _myPostings.value = UiState.Success(emptyList())
                        _stats.value = UiState.Success(mapOf(
                            "activePosts" to 0,
                            "totalViews" to 0,
                            "applicants" to 0
                        ))
                    }
                    is Resource.Loading -> _hirerProfile.value = UiState.Loading
                }
            }
        }
    }

    fun fetchMyPostings() {
        val userId = getCurrentUserId() ?: return
        viewModelScope.launch {
            hirerRepository.getMyPostings(userId).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> _myPostings.value = UiState.Success(resource.data ?: emptyList())
                    is Resource.Error -> _myPostings.value = UiState.Error(resource.message ?: "Failed to load postings")
                    is Resource.Loading -> _myPostings.value = UiState.Loading
                }
            }
        }
    }
    
    fun fetchStats() {
        val userId = getCurrentUserId() ?: return
        viewModelScope.launch {
            hirerRepository.getHirerStats(userId).collectLatest { resource ->
                if (resource is Resource.Success) {
                    _stats.value = UiState.Success(resource.data!!)
                }
            }
        }
    }

    fun createPosting(
        title: String,
        description: String,
        skillsCount: Map<SkillCategory, Int>,
        dailyWage: Double,
        location: Location,
        address: String,
        startDate: Long,
        endDate: Long? = null,
        isImmediate: Boolean = false,
        durationDays: Int? = null
    ) {
        // Use mock user ID if not logged in
        val userId = getCurrentUserId() ?: "mock_hirer"
        val profile = (_hirerProfile.value as? UiState.Success)?.data ?: HireProfile(
            hirerId = userId,
            name = "Guest Hirer",
            phone = "",
            businessName = "My Business"
        )

        viewModelScope.launch {
            _operationStatus.value = UiState.Loading
            
            val primarySkill = skillsCount.keys.firstOrNull() ?: SkillCategory.GENERAL
            val count = skillsCount[primarySkill] ?: 1

            // Calculate end date if duration is provided
            val calculatedEndDate = if (durationDays != null && durationDays > 0) {
                startDate + (durationDays * 24 * 60 * 60 * 1000L)
            } else {
                endDate
            }

            // Map SkillCategory to HireType explicitly or use default
            // Since we don't have a direct map in HireType companion (only toSkillCategory),
            // we will default to DAILY_WAGE_WORKER or CUSTOM.
            // For now, let's use DAILY_WAGE_WORKER as default for MVP.
            val hireType = com.relo.appie.domain.model.HireType.DAILY_WAGE_WORKER

            val posting = RequirementPosting(
                requirementId = java.util.UUID.randomUUID().toString(),
                hirerId = userId,
                hirerName = profile.name,
                hirerPhone = profile.phone,
                hireType = hireType, 
                title = title,
                description = description,
                location = location,
                workAddress = address,
                numberOfWorkers = count,
                payAmount = dailyWage,
                payType = com.relo.appie.domain.model.PayType.DAILY,
                startDate = startDate,
                endDate = calculatedEndDate,
                immediate = isImmediate
            )

            hirerRepository.createPosting(posting).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _operationStatus.value = UiState.Success(Unit)
                        fetchMyPostings() // Refresh list
                    }
                    is Resource.Error -> _operationStatus.value = UiState.Error(resource.message ?: "Failed to create posting")
                    is Resource.Loading -> _operationStatus.value = UiState.Loading
                }
            }
        }
    }

    fun fetchApplications(postingId: String) {
        viewModelScope.launch {
            hirerRepository.getApplicationsForPosting(postingId).collectLatest { resource ->
                when (resource) {
                    is Resource.Success -> _applications.value = UiState.Success(resource.data ?: emptyList())
                    is Resource.Error -> _applications.value = UiState.Error(resource.message ?: "Failed to fetch applications")
                    is Resource.Loading -> _applications.value = UiState.Loading
                }
            }
        }
    }
    
    fun updateApplicationStatus(applicationId: String, status: ApplicationStatus) {
        viewModelScope.launch {
            hirerRepository.updateApplicationStatus(applicationId, status).collectLatest {
                if (it is Resource.Success) {
                    // Ideally refresh the list
                     val currentApps = (_applications.value as? UiState.Success)?.data
                     if (currentApps != null) {
                         val updatedList = currentApps.map { app ->
                             if (app.applicationId == applicationId) app.copy(status = status) else app
                         }
                         _applications.value = UiState.Success(updatedList)
                     }
                }
            }
        }
    }
    
    fun resetOperationStatus() {
        _operationStatus.value = UiState.Empty
    }
    
    fun updatePostingStatus(postingId: String, isActive: Boolean) {
        viewModelScope.launch {
            hirerRepository.updatePostingStatus(postingId, isActive).collectLatest {
                 if (it is Resource.Success) {
                     fetchMyPostings()
                 }
            }
        }
    }
}
