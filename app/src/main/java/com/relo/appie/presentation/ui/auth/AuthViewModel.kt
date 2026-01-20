package com.relo.appie.presentation.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.domain.model.Contractor
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.AuthRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Validation state for email/phone uniqueness checks
 */
sealed class ValidationState {
    object Idle : ValidationState()
    object Validating : ValidationState()
    object Valid : ValidationState()  // Field is unique, can proceed
    data class Invalid(val message: String) : ValidationState()  // Field is invalid format
    data class Error(val message: String) : ValidationState()  // Network/server error
    data class AccountFound(val message: String) : ValidationState() // User exists, should login
}

/**
 * AuthViewModel - Handles all authentication logic
 * As per PRD Feature 1: User Authentication
 * Follows RULE #1.4 & #1.5 (Coroutines & State Management)
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val globalUserProfileStore: com.relo.appie.data.cache.GlobalUserProfileStore,
    private val appPreloader: com.relo.appie.data.cache.AppPreloader,
    private val locationService: com.relo.appie.features.contractor_location.LocationService,
    private val locationPersistenceService: com.relo.appie.features.contractor_location.LocationPersistenceService,
    private val appSessionManager: com.relo.appie.data.session.AppSessionManager
) : ViewModel() {
    
    // Login State
    private val _loginState = MutableStateFlow<UiState<Contractor>>(UiState.Empty)
    val loginState: StateFlow<UiState<Contractor>> = _loginState.asStateFlow()
    
    // Register State
    private val _registerState = MutableStateFlow<UiState<Contractor>>(UiState.Empty)
    val registerState: StateFlow<UiState<Contractor>> = _registerState.asStateFlow()
    
    // Password Reset State
    private val _resetPasswordState = MutableStateFlow<UiState<Boolean>>(UiState.Empty)
    val resetPasswordState: StateFlow<UiState<Boolean>> = _resetPasswordState.asStateFlow()
    
    // Current User State
    private val _currentUserState = MutableStateFlow<UiState<Contractor>>(UiState.Loading)
    val currentUserState: StateFlow<UiState<Contractor>> = _currentUserState.asStateFlow()
    
    // Email Validation State
    private val _emailValidationState = MutableStateFlow<ValidationState>(ValidationState.Idle)
    val emailValidationState: StateFlow<ValidationState> = _emailValidationState.asStateFlow()
    
    // Phone Validation State
    private val _phoneValidationState = MutableStateFlow<ValidationState>(ValidationState.Idle)
    val phoneValidationState: StateFlow<ValidationState> = _phoneValidationState.asStateFlow()
    
    // Debounce jobs
    private var emailValidationJob: Job? = null
    private var phoneValidationJob: Job? = null
    
    init {
        checkCurrentUser()
    }

    /**
     * Validate email uniqueness with debounce (300ms)
     */
    fun validateEmail(email: String) {
        emailValidationJob?.cancel()
        
        if (email.isBlank() || !isValidEmail(email)) {
            _emailValidationState.value = ValidationState.Idle
            return
        }
        
        emailValidationJob = viewModelScope.launch {
            _emailValidationState.value = ValidationState.Validating
            delay(300) // Debounce 300ms
            
            authRepository.checkEmailExists(email).collect { resource ->
                _emailValidationState.value = when (resource) {
                    is Resource.Loading -> ValidationState.Validating
                    is Resource.Success -> {
                        if (resource.data == true) {
                            ValidationState.AccountFound("Account exists! Login instead.")
                        } else {
                            ValidationState.Valid
                        }
                    }
                    is Resource.Error -> ValidationState.Error(resource.message ?: "Validation failed")
                }
            }
        }
    }
    
    /**
     * Validate phone uniqueness with debounce (300ms)
     */
    fun validatePhone(phone: String) {
        phoneValidationJob?.cancel()
        
        if (phone.length < 10) {
            _phoneValidationState.value = ValidationState.Idle
            return
        }
        
        phoneValidationJob = viewModelScope.launch {
            _phoneValidationState.value = ValidationState.Validating
            delay(300) // Debounce 300ms
            
            authRepository.checkPhoneExists(phone).collect { resource ->
                _phoneValidationState.value = when (resource) {
                    is Resource.Loading -> ValidationState.Validating
                    is Resource.Success -> {
                        if (resource.data == true) {
                            ValidationState.AccountFound("Account found! Login to continue.")
                        } else {
                            ValidationState.Valid
                        }
                    }
                    is Resource.Error -> ValidationState.Error(resource.message ?: "Validation failed")
                }
            }
        }
    }
    
    /**
     * Register with phone (triggers OTP flow)
     */
    /**
     * Register with phone number and password
     */
    fun registerWithPhone(name: String, phone: String, password: String) {
        if (name.isBlank()) {
            _registerState.value = UiState.Error("Please enter your name")
            return
        }
        
        if (phone.length < 10) {
            _registerState.value = UiState.Error("Please enter a valid phone number")
            return
        }
        
        if (password.length < 6) {
            _registerState.value = UiState.Error("Password must be at least 6 characters")
            return
        }
        
        viewModelScope.launch {
            try {
                _registerState.value = UiState.Loading
                
                authRepository.registerWithPhone(name, phone, password).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> _registerState.value = UiState.Loading
                        is Resource.Success -> {
                            _registerState.value = UiState.Success(resource.data!!)
                            // Registration successful, redirection handled by UI
                        }
                        is Resource.Error -> {
                            _registerState.value = UiState.Error(resource.message ?: "Registration failed")
                        }
                    }
                }
            } catch (e: Exception) {
                _registerState.value = UiState.Error(e.message ?: "Registration failed")
            }
        }
    }
    
    /**
     * Reset validation states
     */
    fun resetEmailValidation() {
        _emailValidationState.value = ValidationState.Idle
    }
    
    fun resetPhoneValidation() {
        _phoneValidationState.value = ValidationState.Idle
    }
    
    /**
     * Check if user is already logged in
     */
    private fun checkCurrentUser() {
        viewModelScope.launch {
            try {
                if (authRepository.isLoggedIn()) {
                    authRepository.getCurrentContractor().collect { contractor ->
                        if (contractor != null) {
                            _currentUserState.value = UiState.Success(contractor)
                        } else {
                            _currentUserState.value = UiState.Empty
                        }
                    }
                } else {
                    _currentUserState.value = UiState.Empty
                }
            } catch (e: Exception) {
                _currentUserState.value = UiState.Empty
            }
        }
    }
    
    /**
     * Login with email OR phone number and password
     */
    fun login(input: String, password: String) {
        val cleanInput = input.trim()
        
        // Determine if input is email or phone
        val emailToUse = if (cleanInput.contains("@")) {
            cleanInput
        } else {
            // Assume phone number -> convert to dummy email
            // Keep only digits and plus sign to ensure valid email format
            val normalized = cleanInput.filter { it.isDigit() || it == '+' }
            "$normalized@appie.local"
        }
        
        android.util.Log.d("AuthViewModel", "Attempting login with: $emailToUse")
        
        // Validate inputs
        if (!isValidEmail(emailToUse)) {
            _loginState.value = UiState.Error("Please enter a valid email or phone number")
            return
        }
        
        if (password.length < 6) {
            _loginState.value = UiState.Error("Password must be at least 6 characters")
            return
        }
        
        viewModelScope.launch {
            try {
                _loginState.value = UiState.Loading
                
                authRepository.loginWithEmail(emailToUse, password).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _loginState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            _loginState.value = UiState.Success(resource.data!!)
                            _currentUserState.value = UiState.Success(resource.data)
                            
                            // CRITICAL: Ensure data isolation - clear any previous user's data
                            appSessionManager.onUserLogin(resource.data.uid)
                            
                            // Populate global store with minimal data immediately
                            val minimalProfile = com.relo.appie.domain.model.UserProfile(
                                userId = resource.data.uid,
                                name = resource.data.name,
                                email = resource.data.email,
                                phone = resource.data.phone,
                                profilePhoto = resource.data.profilePhoto,
                                role = resource.data.role
                            )
                            globalUserProfileStore.updateProfile(minimalProfile)
                            // Preload all data in background for instant access
                            appPreloader.preloadAllData()
                        }
                        is Resource.Error -> {
                            _loginState.value = UiState.Error(resource.message ?: "Login failed")
                        }
                    }
                }
            } catch (e: Exception) {
                _loginState.value = UiState.Error(e.message ?: "Login failed")
            }
        }
    }
    
    /**
     * Register with email, password, and name
     */
    fun registerWithEmail(email: String, password: String, name: String, phone: String = "", location: String = "") {
        // Validate inputs
        if (name.isBlank()) {
            _registerState.value = UiState.Error("Please enter your name")
            return
        }
        
        if (!isValidEmail(email)) {
            _registerState.value = UiState.Error("Please enter a valid email address")
            return
        }
        
        if (password.length < 6) {
            _registerState.value = UiState.Error("Password must be at least 6 characters")
            return
        }
        
        viewModelScope.launch {
            try {
                _registerState.value = UiState.Loading
                
                authRepository.registerContractor(
                    name = name,
                    email = email,
                    phone = phone,
                    password = password,
                    profilePhoto = null
                ).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _registerState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            _registerState.value = UiState.Success(resource.data!!)
                            _currentUserState.value = UiState.Success(resource.data)
                            
                            // CRITICAL: Ensure data isolation - clear any previous user's data
                            appSessionManager.onUserLogin(resource.data.uid)
                            
                            // Populate global store with minimal data immediately
                            val minimalProfile = com.relo.appie.domain.model.UserProfile(
                                userId = resource.data.uid,
                                name = resource.data.name,
                                email = resource.data.email,
                                phone = resource.data.phone,
                                profilePhoto = resource.data.profilePhoto,
                                role = resource.data.role
                            )
                            globalUserProfileStore.updateProfile(minimalProfile)
                            // Preload all data in background for instant access
                            appPreloader.preloadAllData()
                            
                            // Save contractor's location to Firestore
                            if (location.isNotBlank()) {
                                val locationObj = com.relo.appie.domain.model.Location(
                                    city = location,
                                    area = "",
                                    latitude = 0.0,
                                    longitude = 0.0,
                                    updatedAt = System.currentTimeMillis()
                                )
                                locationPersistenceService.saveContractorLocation(resource.data.uid, locationObj).collect { /* fire and forget */ }
                                android.util.Log.d("AuthViewModel", "📍 Saved registration location: $location")
                            }
                        }
                        is Resource.Error -> {
                            _registerState.value = UiState.Error(resource.message ?: "Registration failed")
                        }
                    }
                }
            } catch (e: Exception) {
                _registerState.value = UiState.Error(e.message ?: "Registration failed")
            }
        }
    }
    
    /**
     * Sign in with Google
     * Note: This requires Google Sign-In activity setup
     */
    /**
     * Sign in with Google Credential (ID Token)
     */
    fun signInWithGoogleCredential(idToken: String) {
        viewModelScope.launch {
            try {
                _loginState.value = UiState.Loading
                
                authRepository.loginWithGoogle(idToken).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> _loginState.value = UiState.Loading
                        is Resource.Success -> {
                            _loginState.value = UiState.Success(resource.data!!)
                            _currentUserState.value = UiState.Success(resource.data)
                            
                            // CRITICAL: Ensure data isolation - clear any previous user's data
                            appSessionManager.onUserLogin(resource.data.uid)
                            
                            // Populate global store with minimal data immediately
                            val minimalProfile = com.relo.appie.domain.model.UserProfile(
                                userId = resource.data.uid,
                                name = resource.data.name,
                                email = resource.data.email,
                                phone = resource.data.phone,
                                profilePhoto = resource.data.profilePhoto,
                                role = resource.data.role
                            )
                            globalUserProfileStore.updateProfile(minimalProfile)
                            // Preload all data in background for instant access
                            appPreloader.preloadAllData()
                        }
                        is Resource.Error -> {
                            _loginState.value = UiState.Error(resource.message ?: "Google Sign-In failed")
                        }
                    }
                }
            } catch (e: Exception) {
                _loginState.value = UiState.Error(e.message ?: "Google Sign-In error")
            }
        }
    }
    
    // Removed old placeholder
    // fun signInWithGoogle() { ... }
    
    /**
     * Send password reset email
     */
    fun sendPasswordResetEmail(email: String) {
        if (!isValidEmail(email)) {
            _resetPasswordState.value = UiState.Error("Please enter a valid email address")
            return
        }
        
        viewModelScope.launch {
            try {
                _resetPasswordState.value = UiState.Loading
                
                authRepository.sendPasswordResetEmail(email).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _resetPasswordState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            _resetPasswordState.value = UiState.Success(resource.data ?: true)
                        }
                        is Resource.Error -> {
                            _resetPasswordState.value = UiState.Error(
                                resource.message ?: "Failed to send reset email"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _resetPasswordState.value = UiState.Error(
                    e.message ?: "Failed to send reset email"
                )
            }
        }
    }
    
    /**
     * Sign out current user - COMPLETE DATA ISOLATION
     * 
     * Clears ALL user data:
     * - All in-memory caches
     * - All DataStore preferences
     * - All Room database tables
     * - All SharedPreferences
     * - Companion session
     * - Firebase Auth
     * 
     * After logout, app is like a FRESH INSTALL for the next user.
     */
    fun signOut() {
        viewModelScope.launch {
            // Use AppSessionManager for COMPLETE cleanup
            appSessionManager.onUserLogout()
            
            android.util.Log.d("AuthViewModel", "✅ COMPLETE LOGOUT - All user data cleared")
        }
        _currentUserState.value = UiState.Empty
        _loginState.value = UiState.Empty
    }
    
    /**
     * Update user profile
     */
    fun updateUserProfile(contractor: Contractor) {
        viewModelScope.launch {
            try {
                _currentUserState.value = UiState.Loading
                
                authRepository.updateContractorProfile(contractor).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _currentUserState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            _currentUserState.value = UiState.Success(resource.data!!)
                        }
                        is Resource.Error -> {
                            _currentUserState.value = UiState.Error(
                                resource.message ?: "Failed to update profile"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _currentUserState.value = UiState.Error(
                    e.message ?: "Failed to update profile"
                )
            }
        }
    }
    
    /**
     * Email validation helper
     */
    private fun isValidEmail(email: String): Boolean {
        return email.endsWith("@appie.local") || 
            (android.util.Patterns.EMAIL_ADDRESS?.matcher(email)?.matches() ?: email.contains("@"))
    }
    
    /**
     * Reset states
     */
    fun resetLoginState() {
        _loginState.value = UiState.Empty
    }
    
    fun resetRegisterState() {
        _registerState.value = UiState.Empty
    }
    
    fun resetPasswordResetState() {
        _resetPasswordState.value = UiState.Empty
    }
    
    /**
     * Capture current location and save to Firestore
     * Called after successful contractor login
     */
    fun captureAndSaveContractorLocation() {
        viewModelScope.launch {
            try {
                val contractorId = (_loginState.value as? UiState.Success)?.data?.uid ?: return@launch
                
                android.util.Log.d("AuthViewModel", "📍 Capturing location for contractor: $contractorId")
                
                if (!locationService.hasLocationPermission()) {
                    android.util.Log.w("AuthViewModel", "⚠️ Location permission not granted")
                    return@launch
                }
                
                val result = locationService.getCurrentLocation()
                result.onSuccess { location ->
                    android.util.Log.d("AuthViewModel", "📍 Got location: ${location.city}, ${location.area}")
                    
                    // Save to Firestore
                    locationPersistenceService.saveContractorLocation(contractorId, location).collect { resource ->
                        when (resource) {
                            is Resource.Success -> {
                                android.util.Log.d("AuthViewModel", "✅ Location saved successfully")
                            }
                            is Resource.Error -> {
                                android.util.Log.e("AuthViewModel", "❌ Failed to save location: ${resource.message}")
                            }
                            else -> {}
                        }
                    }
                }.onFailure { e ->
                    android.util.Log.e("AuthViewModel", "❌ Failed to get location: ${e.message}")
                }
            } catch (e: Exception) {
                android.util.Log.e("AuthViewModel", "❌ Location capture error: ${e.message}")
            }
        }
    }
}
