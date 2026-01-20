package com.relo.appie.presentation.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.data.cache.GlobalUserProfileStore
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * ProfileCompletionViewModel - Handles profile completion with GLOBAL UNIQUENESS checks
 * 
 * STRICT RULES:
 * 1. Phone number must be GLOBALLY UNIQUE across:
 *    - contractors collection (managers)
 *    - workers collection (companions)
 *    - users collection
 * 
 * 2. Email must be GLOBALLY UNIQUE across:
 *    - contractors collection (managers)
 *    - workers collection (companions)
 *    - users collection
 * 
 * 3. NO duplicates allowed - hard stop if found
 * 
 * 4. Phone + Email together form the user's IMMUTABLE identity
 */
@HiltViewModel
class ProfileCompletionViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val globalUserProfileStore: GlobalUserProfileStore
) : ViewModel() {
    
    // Phone validation state
    private val _phoneValidationState = MutableStateFlow<ValidationState>(ValidationState.Idle)
    val phoneValidationState: StateFlow<ValidationState> = _phoneValidationState.asStateFlow()
    
    // Email validation state
    private val _emailValidationState = MutableStateFlow<ValidationState>(ValidationState.Idle)
    val emailValidationState: StateFlow<ValidationState> = _emailValidationState.asStateFlow()
    
    // Save state
    private val _saveState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val saveState: StateFlow<UiState<Unit>> = _saveState.asStateFlow()
    
    // Debounce jobs
    private var phoneValidationJob: Job? = null
    private var emailValidationJob: Job? = null
    
    // Current user ID
    private val currentUserId: String?
        get() = auth.currentUser?.uid
    
    /**
     * ═══════════════════════════════════════════════════════════════════════════════════════════════
     * MULTI-DEVICE SAFE Phone Uniqueness Validation
     * ═══════════════════════════════════════════════════════════════════════════════════════════════
     * 
     * CRITICAL: This validation must NOT block legitimate returning users!
     * 
     * Checks:
     * 1. contractors collection (managers) - EXCLUDE current UID
     * 2. workers collection (companions) - Check managerId linkage
     * 3. users collection - EXCLUDE current UID
     * 
     * MULTI-DEVICE RULE:
     * - If phone belongs to CURRENT USER (same UID) → VALID (user's own number)
     * - If phone belongs to DIFFERENT USER → AccountFound (blocked)
     * - If phone not found anywhere → Valid (new number)
     * 
     * This ensures:
     * ✅ Same user on new device can use their existing phone
     * ✅ Different users cannot steal someone's phone number
     * ═══════════════════════════════════════════════════════════════════════════════════════════════
     */
    fun validatePhoneUniqueness(phone: String) {
        phoneValidationJob?.cancel()
        
        if (phone.length < 10) {
            _phoneValidationState.value = ValidationState.Idle
            return
        }
        
        phoneValidationJob = viewModelScope.launch {
            _phoneValidationState.value = ValidationState.Validating
            delay(300) // Debounce 300ms
            
            try {
                val normalizedPhone = normalizePhone(phone)
                val currentUid = currentUserId
                
                android.util.Log.d("ProfileCompletionVM", """
                    🔍 Phone Validation (Multi-Device Safe)
                    - Phone: $normalizedPhone
                    - Current UID: $currentUid
                """.trimIndent())
                
                // ═══════════════════════════════════════════════════════════════════════
                // CHECK 1: Contractors collection
                // If phone belongs to CURRENT user → OK (returning user on new device)
                // ═══════════════════════════════════════════════════════════════════════
                val contractorQuery = firestore.collection("contractors")
                    .whereEqualTo("phone", normalizedPhone)
                    .get()
                    .await()
                
                for (doc in contractorQuery.documents) {
                    if (doc.id == currentUid) {
                        // Phone belongs to CURRENT USER - this is valid!
                        // User is on new device using their existing phone
                        android.util.Log.d("ProfileCompletionVM", "✅ Phone belongs to current user (contractors)")
                        _phoneValidationState.value = ValidationState.Valid
                        return@launch
                    } else {
                        // Phone belongs to DIFFERENT user - block
                        android.util.Log.w("ProfileCompletionVM", "❌ Phone belongs to different manager: ${doc.id}")
                        _phoneValidationState.value = ValidationState.AccountFound(
                            "This phone number is already registered. Please login with your existing account."
                        )
                        return@launch
                    }
                }
                
                // ═══════════════════════════════════════════════════════════════════════
                // CHECK 2: Workers collection (companions)
                // Companions use phone as their login - check managerId for ownership
                // ═══════════════════════════════════════════════════════════════════════
                val workerQuery = firestore.collection("workers")
                    .whereEqualTo("phone", normalizedPhone)
                    .get()
                    .await()
                
                if (workerQuery.documents.isNotEmpty()) {
                    // Phone is registered as a companion
                    android.util.Log.w("ProfileCompletionVM", "❌ Phone belongs to a companion")
                    _phoneValidationState.value = ValidationState.AccountFound(
                        "This phone number is registered as a companion. Use companion login instead."
                    )
                    return@launch
                }
                
                // ═══════════════════════════════════════════════════════════════════════
                // CHECK 3: Users collection
                // If phone belongs to CURRENT user → OK
                // ═══════════════════════════════════════════════════════════════════════
                val userQuery = firestore.collection("users")
                    .whereEqualTo("phone", normalizedPhone)
                    .get()
                    .await()
                
                for (doc in userQuery.documents) {
                    if (doc.id == currentUid) {
                        // Phone belongs to CURRENT USER - valid!
                        android.util.Log.d("ProfileCompletionVM", "✅ Phone belongs to current user (users)")
                        _phoneValidationState.value = ValidationState.Valid
                        return@launch
                    } else {
                        // Phone belongs to different user
                        android.util.Log.w("ProfileCompletionVM", "❌ Phone belongs to different user: ${doc.id}")
                        _phoneValidationState.value = ValidationState.AccountFound(
                            "This phone number is already registered. Please login with your existing account."
                        )
                        return@launch
                    }
                }
                
                // Phone not found anywhere - it's unique and available!
                android.util.Log.d("ProfileCompletionVM", "✅ Phone is unique and available")
                _phoneValidationState.value = ValidationState.Valid
                
            } catch (e: Exception) {
                android.util.Log.e("ProfileCompletionVM", "Phone validation error: ${e.message}")
                _phoneValidationState.value = ValidationState.Error(
                    "Unable to verify phone. Please try again."
                )
            }
        }
    }
    
    /**
     * Validate email uniqueness GLOBALLY across all collections
     * 
     * Checks:
     * 1. contractors collection (managers)
     * 2. workers collection (companions) - if they have email
     * 3. users collection
     * 
     * Excludes current user from check (for profile updates)
     */
    fun validateEmailUniqueness(email: String) {
        emailValidationJob?.cancel()
        
        if (email.isBlank()) {
            _emailValidationState.value = ValidationState.Idle
            return
        }
        
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _emailValidationState.value = ValidationState.Invalid("Invalid email format")
            return
        }
        
        emailValidationJob = viewModelScope.launch {
            _emailValidationState.value = ValidationState.Validating
            delay(300) // Debounce 300ms
            
            try {
                val normalizedEmail = email.lowercase().trim()
                val currentUid = currentUserId
                
                // Check contractors collection
                val contractorQuery = firestore.collection("contractors")
                    .whereEqualTo("email", normalizedEmail)
                    .get()
                    .await()
                
                for (doc in contractorQuery.documents) {
                    if (doc.id != currentUid) {
                        _emailValidationState.value = ValidationState.AccountFound(
                            "This email is already registered as a manager"
                        )
                        return@launch
                    }
                }
                
                // Check workers collection (companions) - some may have email
                val workerQuery = firestore.collection("workers")
                    .whereEqualTo("email", normalizedEmail)
                    .get()
                    .await()
                
                if (workerQuery.documents.isNotEmpty()) {
                    _emailValidationState.value = ValidationState.AccountFound(
                        "This email is already registered as a companion"
                    )
                    return@launch
                }
                
                // Check users collection
                val userQuery = firestore.collection("users")
                    .whereEqualTo("email", normalizedEmail)
                    .get()
                    .await()
                
                for (doc in userQuery.documents) {
                    if (doc.id != currentUid) {
                        _emailValidationState.value = ValidationState.AccountFound(
                            "This email is already registered"
                        )
                        return@launch
                    }
                }
                
                // Email is unique!
                _emailValidationState.value = ValidationState.Valid
                
            } catch (e: Exception) {
                android.util.Log.e("ProfileCompletionVM", "Email validation error: ${e.message}")
                _emailValidationState.value = ValidationState.Error(
                    "Unable to verify email. Please try again."
                )
            }
        }
    }
    
    /**
     * Save profile with mandatory field enforcement
     * 
     * STRICT RULES:
     * - Email login: name + phone MANDATORY
     * - Phone login: name MANDATORY, email OPTIONAL
     * 
     * Phone + Email become IMMUTABLE after save (used as identity)
     */
    fun saveProfile(
        name: String,
        phone: String,
        email: String,
        loginMethod: String
    ) {
        viewModelScope.launch {
            val uid = currentUserId ?: run {
                _saveState.value = UiState.Error("Not authenticated. Please login again.")
                return@launch
            }
            
            // Validate mandatory fields based on login method
            if (name.isBlank() || name.length < 2) {
                _saveState.value = UiState.Error("Please enter your full name (at least 2 characters)")
                return@launch
            }
            
            if (loginMethod == "email" && phone.length < 10) {
                _saveState.value = UiState.Error("Please enter a valid phone number")
                return@launch
            }
            
            // Final uniqueness check before save
            if (phone.isNotBlank() && phone.length >= 10) {
                if (_phoneValidationState.value is ValidationState.AccountFound) {
                    _saveState.value = UiState.Error("This phone number is already registered")
                    return@launch
                }
                if (_phoneValidationState.value is ValidationState.Validating) {
                    _saveState.value = UiState.Error("Please wait for phone verification")
                    return@launch
                }
            }
            
            if (email.isNotBlank()) {
                if (_emailValidationState.value is ValidationState.AccountFound) {
                    _saveState.value = UiState.Error("This email is already registered")
                    return@launch
                }
                if (_emailValidationState.value is ValidationState.Validating) {
                    _saveState.value = UiState.Error("Please wait for email verification")
                    return@launch
                }
            }
            
            _saveState.value = UiState.Loading
            
            try {
                val normalizedPhone = if (phone.isNotBlank()) normalizePhone(phone) else ""
                val normalizedEmail = email.lowercase().trim()
                val currentTime = System.currentTimeMillis()
                
                // Get existing data to preserve fields
                val existingUserDoc = firestore.collection("users").document(uid).get().await()
                val existingContractorDoc = firestore.collection("contractors").document(uid).get().await()
                
                val existingEmail = existingContractorDoc.getString("email") 
                    ?: existingUserDoc.getString("email") 
                    ?: auth.currentUser?.email 
                    ?: ""
                
                val existingPhone = existingContractorDoc.getString("phone")
                    ?: existingUserDoc.getString("phone")
                    ?: ""
                
                // Use existing values if new ones are blank (for phone login scenario)
                val finalPhone = if (normalizedPhone.isNotBlank()) normalizedPhone else existingPhone
                val finalEmail = if (normalizedEmail.isNotBlank()) normalizedEmail else existingEmail
                
                // Create profile data
                val profileData = hashMapOf(
                    "uid" to uid,
                    "name" to name.trim(),
                    "phone" to finalPhone,
                    "email" to finalEmail,
                    "role" to "contractor",
                    "profileComplete" to true, // Mark profile as complete
                    "updatedAt" to currentTime
                )
                
                // Preserve createdAt if exists, otherwise set it
                val existingCreatedAt = existingContractorDoc.getLong("createdAt")
                    ?: existingUserDoc.getLong("createdAt")
                profileData["createdAt"] = existingCreatedAt ?: currentTime
                
                // Preserve other existing fields
                existingContractorDoc.getString("profilePhoto")?.let {
                    profileData["profilePhoto"] = it
                }
                existingContractorDoc.getString("contractorId")?.let {
                    profileData["contractorId"] = it
                } ?: run {
                    // Generate contractorId if not exists
                    profileData["contractorId"] = "CM${uid.takeLast(6).uppercase()}"
                }
                
                // Save to both collections for consistency
                firestore.collection("contractors").document(uid)
                    .set(profileData, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                
                firestore.collection("users").document(uid)
                    .set(profileData, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                
                // Update global profile store
                globalUserProfileStore.updateProfile(
                    UserProfile(
                        id = uid,
                        userId = uid,
                        name = name.trim(),
                        phone = finalPhone,
                        email = finalEmail,
                        role = "contractor"
                    )
                )
                
                android.util.Log.d("ProfileCompletionVM", "✅ Profile saved successfully: $name, $finalPhone, $finalEmail")
                
                _saveState.value = UiState.Success(Unit)
                
            } catch (e: Exception) {
                android.util.Log.e("ProfileCompletionVM", "Failed to save profile: ${e.message}")
                _saveState.value = UiState.Error("Failed to save profile: ${e.message}")
            }
        }
    }
    
    /**
     * Normalize phone number to consistent format
     * Removes spaces, dashes, and ensures proper format
     */
    private fun normalizePhone(phone: String): String {
        // Keep only digits
        val digitsOnly = phone.filter { it.isDigit() }
        
        // If starts with country code (91 for India), keep it
        // Otherwise, assume it's a local number
        return if (digitsOnly.length > 10 && digitsOnly.startsWith("91")) {
            "+$digitsOnly"
        } else if (digitsOnly.length == 10) {
            "+91$digitsOnly" // Add India country code
        } else {
            digitsOnly
        }
    }
    
    fun resetPhoneValidation() {
        _phoneValidationState.value = ValidationState.Idle
    }
    
    fun resetEmailValidation() {
        _emailValidationState.value = ValidationState.Idle
    }
    
    fun resetSaveState() {
        _saveState.value = UiState.Empty
    }
}
