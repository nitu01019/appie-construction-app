package com.relo.appie.presentation.ui.hirer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.hire.HireProfile
import com.relo.appie.domain.model.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import com.relo.appie.domain.repository.HirerRepository
import com.relo.appie.domain.model.RequirementPosting
import com.relo.appie.domain.model.SkillCategory
import com.relo.appie.util.Resource

/**
 * HirerAuthViewModel
 * 
 * Handles Hirer login and registration using Firebase Auth.
 * Uses phone-based dummy email (phone@hirer.appie.local) for auth.
 */
@HiltViewModel
class HirerAuthViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val repository: HirerRepository
) : ViewModel() {

    private val _loginState = MutableStateFlow<UiState<HireProfile>>(UiState.Empty)
    val loginState: StateFlow<UiState<HireProfile>> = _loginState.asStateFlow()

    private val _registerState = MutableStateFlow<UiState<HireProfile>>(UiState.Empty)
    val registerState: StateFlow<UiState<HireProfile>> = _registerState.asStateFlow()

    /**
     * Login for LOCAL BUSINESS users via Phone Number
     * Auth email format: {phone}@hirer.appie.local
     */
    fun loginWithPhone(phone: String, password: String) {
        val cleanPhone = phone.trim()
        
        if (cleanPhone.length != 10) {
            _loginState.value = UiState.Error("Please enter a valid 10-digit phone number")
            return
        }
        if (password.length < 6) {
            _loginState.value = UiState.Error("Password must be at least 6 characters")
            return
        }

        val authEmail = "${cleanPhone}@hirer.appie.local"
        
        viewModelScope.launch {
            _loginState.value = UiState.Loading
            try {
                val result = auth.signInWithEmailAndPassword(authEmail, password).await()
                val userId = result.user?.uid ?: throw Exception("Login failed")
                fetchHirerProfile(userId)
            } catch (e: Exception) {
                _loginState.value = UiState.Error("Invalid phone number or password")
            }
        }
    }
    
    private suspend fun fetchHirerProfile(userId: String) {
        repository.getHirerProfile(userId).collect { resource ->
            if (resource is Resource.Success && resource.data != null) {
                _loginState.value = UiState.Success(resource.data)
            } else if (resource is Resource.Error) {
                _loginState.value = UiState.Error("Profile not found. Please register first.")
                auth.signOut()
            }
        }
    }

    /**
     * Register new hirer and post first job
     */
    fun register(
        name: String,
        phone: String,
        password: String,
        businessName: String,
        // Job Details
        skillCategory: SkillCategory,
        wage: Double,
        locationCity: String,
        locationArea: String,
        isImmediate: Boolean
    ) {
        if (name.isBlank()) {
            _registerState.value = UiState.Error("Please enter your name")
            return
        }
        if (phone.length != 10) {
            _registerState.value = UiState.Error("Please enter a valid 10-digit phone number")
            return
        }
        if (password.length < 6) {
            _registerState.value = UiState.Error("Password must be at least 6 characters")
            return
        }

        val email = "${phone}@hirer.appie.local"

        viewModelScope.launch {
            _registerState.value = UiState.Loading
            try {
                // 1. Create Firebase Auth user
                val result = auth.createUserWithEmailAndPassword(email, password).await()
                val userId = result.user?.uid ?: throw Exception("Registration failed")

                // 2. Create hirer profile
                val profile = HireProfile(
                    hirerId = userId,
                    name = name,
                    phone = phone,
                    businessName = businessName
                )
                
                // Use repository to create profile
                repository.createHirerProfile(profile).collect { profileResult ->
                    if (profileResult is Resource.Success) {
                        // 3. Create first job posting
                        val posting = RequirementPosting(
                            requirementId = java.util.UUID.randomUUID().toString(),
                            hirerId = userId,
                            hirerName = businessName.ifBlank { name },
                            hirerPhone = phone,
                            hireType = com.relo.appie.domain.model.HireType.fromSkillCategory(skillCategory),
                            title = skillCategory.displayName(), // e.g. "Helper Needed"
                            description = "Looking for ${skillCategory.displayName()} for daily work",
                            location = com.relo.appie.domain.model.Location(city = locationCity, area = locationArea),
                            payAmount = wage,
                            payType = com.relo.appie.domain.model.PayType.DAILY,
                            immediate = isImmediate,
                            status = com.relo.appie.domain.model.RequirementStatus.OPEN
                        )
                        
                        repository.createPosting(posting).collect { jobResult ->
                             if (jobResult is Resource.Success) {
                                 _registerState.value = UiState.Success(profile)
                             } else if (jobResult is Resource.Error) {
                                 // Profile created but job failed - still success for user
                                 _registerState.value = UiState.Success(profile)
                             }
                        }
                    } else if (profileResult is Resource.Error) {
                        _registerState.value = UiState.Error(profileResult.message ?: "Profile creation failed")
                    }
                }

            } catch (e: Exception) {
                val message = when {
                    e.message?.contains("email address is already in use") == true -> 
                        "This phone is already registered. Please login."
                    else -> e.message ?: "Registration failed"
                }
                _registerState.value = UiState.Error(message)
            }
        }
    }

    fun resetState() {
        _loginState.value = UiState.Empty
        _registerState.value = UiState.Empty
    }
}
