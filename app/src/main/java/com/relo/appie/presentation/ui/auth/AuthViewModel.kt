package com.relo.appie.presentation.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.domain.model.Contractor
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.AuthRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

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
    private val authRepository: AuthRepository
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
    
    init {
        checkCurrentUser()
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
     * Login with email and password
     * Follows RULE #1.3: Always use try-catch
     */
    fun loginWithEmail(email: String, password: String) {
        // Validate inputs
        if (!isValidEmail(email)) {
            _loginState.value = UiState.Error("Please enter a valid email address")
            return
        }
        
        if (password.length < 6) {
            _loginState.value = UiState.Error("Password must be at least 6 characters")
            return
        }
        
        viewModelScope.launch {
            try {
                _loginState.value = UiState.Loading
                
                authRepository.loginWithEmail(email, password).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _loginState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            _loginState.value = UiState.Success(resource.data!!)
                            _currentUserState.value = UiState.Success(resource.data)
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
    fun registerWithEmail(email: String, password: String, name: String, phone: String = "") {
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
    fun signInWithGoogle() {
        // This will be implemented with Google Sign-In activity result
        _loginState.value = UiState.Error("Google Sign-In coming soon")
    }
    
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
     * Sign out current user
     */
    fun signOut() {
        viewModelScope.launch {
            authRepository.logout()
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
        return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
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
}
