package com.relo.appie.presentation.ui.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.relo.appie.data.cache.GlobalUserProfileStore
import com.relo.appie.data.cache.ProfilePhotoCache
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.domain.model.UserType
import com.relo.appie.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * ProfileViewModel with OPTIMISTIC UI pattern.
 * 
 * Like Instagram/WhatsApp:
 * - UI updates IMMEDIATELY (no waiting for network)
 * - Upload happens in BACKGROUND
 * - User never sees blocking spinner
 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val authRepository: AuthRepository,
    private val profilePhotoCache: ProfilePhotoCache,
    private val globalUserProfileStore: GlobalUserProfileStore
) : ViewModel() {

    private val _profileState = MutableStateFlow<UiState<UserProfile>>(UiState.Loading)
    val profileState: StateFlow<UiState<UserProfile>> = _profileState.asStateFlow()
    
    private val _updateState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val updateState: StateFlow<UiState<Unit>> = _updateState.asStateFlow()
    
    // Pending photo upload URI for optimistic display
    private val _pendingPhotoUri = MutableStateFlow<Uri?>(null)
    val pendingPhotoUri: StateFlow<Uri?> = _pendingPhotoUri.asStateFlow()
    
    // Background upload status (not blocking UI)
    private val _uploadProgress = MutableStateFlow<UploadStatus>(UploadStatus.Idle)
    val uploadProgress: StateFlow<UploadStatus> = _uploadProgress.asStateFlow()
    
    // Profile completion check
    private val _isProfileComplete = MutableStateFlow<Boolean?>(null)
    val isProfileComplete: StateFlow<Boolean?> = _isProfileComplete.asStateFlow()
    
    private val userId: String?
        get() = auth.currentUser?.uid
        
    private val userEmail: String?
        get() = auth.currentUser?.email
    
    init {
        loadProfile()
    }
    
    fun loadProfile() {
        viewModelScope.launch {
            _profileState.value = UiState.Loading
            
            val uid = userId ?: run {
                _profileState.value = UiState.Error("Not authenticated")
                _isProfileComplete.value = false
                return@launch
            }
            
            try {
                // Try users collection first
                val userDoc = firestore.collection("users").document(uid).get().await()
                if (userDoc.exists()) {
                    val profile = userDoc.toObject(UserProfile::class.java)?.copy(
                        userId = uid,
                        email = userEmail ?: ""
                    )
                if (profile != null) {
                        _profileState.value = UiState.Success(profile)
                        // Profile complete if: has name AND (has email OR has phone)
                        // Email login: already has email, needs name + phone
                        // Phone login: already has phone, needs name + email
                        val hasRequiredFields = profile.name.isNotBlank() && 
                            (profile.email.isNotBlank() || profile.phone.isNotBlank())
                        _isProfileComplete.value = hasRequiredFields
                        if (profile.profilePhoto.isNotBlank()) {
                            profilePhotoCache.cachePhotoUrl(uid, profile.profilePhoto)
                        }
                        globalUserProfileStore.updateProfile(profile)
                        return@launch
                    }
                }
                // Fallback to contractors collection
                val contractorDoc = firestore.collection("contractors").document(uid).get().await()
                if (contractorDoc.exists()) {
                    val contractor = contractorDoc.toObject(UserProfile::class.java)?.copy(
                        userId = uid,
                        email = userEmail ?: ""
                    )
                    if (contractor != null) {
                        _profileState.value = UiState.Success(contractor)
                        // Profile complete if: has name AND (has email OR has phone)
                        val hasRequiredFields = contractor.name.isNotBlank() && 
                            (contractor.email.isNotBlank() || contractor.phone.isNotBlank())
                        _isProfileComplete.value = hasRequiredFields
                        if (contractor.profilePhoto.isNotBlank()) {
                            profilePhotoCache.cachePhotoUrl(uid, contractor.profilePhoto)
                        }
                        globalUserProfileStore.updateProfile(contractor)
                        return@launch
                    }
                }
                // If neither exists, create default profile
                createDefaultProfile(uid)
                _isProfileComplete.value = false
            } catch (e: Exception) {
                e.printStackTrace()
                _profileState.value = UiState.Error(e.message ?: "Failed to load profile")
                _isProfileComplete.value = false
            }
        }
    }
    
    private suspend fun createDefaultProfile(uid: String) {
        val defaultProfile = UserProfile(
            id = uid,
            userId = uid,
            email = userEmail ?: "",
            name = "",
            phone = "",
            role = "contractor"
        )
        
        try {
            firestore.collection("users").document(uid).set(defaultProfile).await()
            _profileState.value = UiState.Success(defaultProfile)
            globalUserProfileStore.updateProfile(defaultProfile)
        } catch (e: Exception) {
            _profileState.value = UiState.Error(e.message ?: "Failed to create profile")
        }
    }
    
    /**
     * OPTIMISTIC UI UPDATE - Instagram/WhatsApp style
     * 
     * 1. Update UI IMMEDIATELY with local data
     * 2. Return success to close edit mode
     * 3. Upload photo in BACKGROUND (non-blocking)
     * 4. Update database silently
     */
    fun updateProfile(name: String, email: String, phone: String, photoUri: Uri?) {
        viewModelScope.launch {
            val uid = userId ?: run {
                _updateState.value = UiState.Error("Not authenticated. Please login again.")
                return@launch
            }
            
            // STEP 1: OPTIMISTIC UPDATE - Update UI immediately (AJAX style)
            _pendingPhotoUri.value = photoUri
            globalUserProfileStore.updateProfileFields(
                name = name, 
                phone = phone,
                photoUrl = photoUri?.toString() // Instant display everywhere
            )
            
            // STEP 2: Update local profile state immediately with ALL changes including photo
            val currentProfile = (_profileState.value as? UiState.Success)?.data
            if (currentProfile != null) {
                _profileState.value = UiState.Success(
                    currentProfile.copy(
                        name = name, 
                        email = email, 
                        phone = phone,
                        // AJAX: Set local Uri as profilePhoto for instant display
                        profilePhoto = photoUri?.toString() ?: currentProfile.profilePhoto
                    )
                )
            }
            
            // STEP 3: Return SUCCESS immediately - no waiting!
            _updateState.value = UiState.Success(Unit)
            
            // STEP 4: Background upload (non-blocking)
            if (photoUri != null) {
                uploadPhotoInBackground(uid, photoUri, name, email, phone)
            } else {
                // No photo, just update text fields in Firestore
                updateFirestoreFields(uid, name, email, phone, null)
            }
        }
    }
    
    /**
     * Background photo upload - UI never waits for this
     */
    private fun uploadPhotoInBackground(uid: String, photoUri: Uri, name: String, email: String, phone: String) {
        viewModelScope.launch {
            _uploadProgress.value = UploadStatus.Uploading
            
            try {
                val photoRef = storage.reference.child("profile_photos/$uid.jpg")
                photoRef.putFile(photoUri).await()
                val photoUrl = photoRef.downloadUrl.await().toString()
                
                // Update Firestore with the URL
                updateFirestoreFields(uid, name, email, phone, photoUrl)
                
                // Update caches with new URL
                profilePhotoCache.cachePhotoUrl(uid, photoUrl)
                globalUserProfileStore.updatePhotoUrl(photoUrl)
                
                // Update local profile state with actual URL
                val currentProfile = (_profileState.value as? UiState.Success)?.data
                if (currentProfile != null) {
                    _profileState.value = UiState.Success(
                        currentProfile.copy(profilePhoto = photoUrl)
                    )
                }
                
                _pendingPhotoUri.value = null
                _uploadProgress.value = UploadStatus.Success
                
            } catch (e: Exception) {
                android.util.Log.e("ProfileViewModel", "Background upload failed: ${e.message}")
                _uploadProgress.value = UploadStatus.Failed(e.message ?: "Upload failed")
                // Don't show error to user - they already see their local preview
                // Could implement retry logic here
            }
        }
    }
    
    /**
     * Update Firestore fields (runs in background)
     */
    private suspend fun updateFirestoreFields(uid: String, name: String, email: String, phone: String, photoUrl: String?) {
        try {
            val updates = mutableMapOf<String, Any>(
                "name" to name,
                "phone" to phone
            )
            
            // Only update email if provided (for phone login users adding email)
            if (email.isNotBlank()) {
                updates["email"] = email
            }
            
            if (photoUrl != null) {
                updates["profilePhoto"] = photoUrl
            }
            
            // Update both collections
            firestore.collection("users").document(uid)
                .set(updates, com.google.firebase.firestore.SetOptions.merge())
                .await()
            firestore.collection("contractors").document(uid)
                .set(updates, com.google.firebase.firestore.SetOptions.merge())
                .await()
                
        } catch (e: Exception) {
            android.util.Log.e("ProfileViewModel", "Firestore update failed: ${e.message}")
            // Silent failure - user already sees their local preview
        }
    }
    
    fun resetUpdateState() {
        _updateState.value = UiState.Empty
    }

    fun deleteAccount(onSuccess: () -> Unit) {
        viewModelScope.launch {
            _updateState.value = UiState.Loading
            try {
                auth.currentUser?.delete()?.await()
                firestore.collection("users").document(userId!!).delete().await()
                globalUserProfileStore.clearProfile()
                _updateState.value = UiState.Success(Unit)
                onSuccess()
            } catch (e: Exception) {
                _updateState.value = UiState.Error("Delete failed: ${e.message}. Re-login and try again.")
            }
        }
    }
}

/**
 * Background upload status (not blocking UI)
 */
sealed class UploadStatus {
    object Idle : UploadStatus()
    object Uploading : UploadStatus()
    object Success : UploadStatus()
    data class Failed(val message: String) : UploadStatus()
}
