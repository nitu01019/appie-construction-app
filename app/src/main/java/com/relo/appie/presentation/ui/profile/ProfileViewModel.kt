package com.relo.appie.presentation.ui.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.domain.model.UserType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage
) : ViewModel() {

    private val _profileState = MutableStateFlow<UiState<UserProfile>>(UiState.Loading)
    val profileState: StateFlow<UiState<UserProfile>> = _profileState.asStateFlow()
    
    private val _updateState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val updateState: StateFlow<UiState<Unit>> = _updateState.asStateFlow()
    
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
                val doc = firestore.collection("users").document(uid).get().await()
                
                if (doc.exists()) {
                    val profile = doc.toObject(UserProfile::class.java)?.copy(
                        userId = uid,
                        email = userEmail ?: ""
                    )
                    if (profile != null) {
                        _profileState.value = UiState.Success(profile)
                        // Profile is complete if name and phone are filled
                        _isProfileComplete.value = profile.name.isNotBlank() && profile.phone.isNotBlank()
                    } else {
                        // Create default profile
                        createDefaultProfile(uid)
                        _isProfileComplete.value = false
                    }
                } else {
                    // Create default profile
                    createDefaultProfile(uid)
                    _isProfileComplete.value = false
                }
            } catch (e: Exception) {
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
            role = UserType.CONTRACTOR
        )
        
        try {
            firestore.collection("users").document(uid).set(defaultProfile).await()
            _profileState.value = UiState.Success(defaultProfile)
        } catch (e: Exception) {
            _profileState.value = UiState.Error(e.message ?: "Failed to create profile")
        }
    }
    
    fun updateProfile(name: String, phone: String, photoUri: Uri?) {
        viewModelScope.launch {
            _updateState.value = UiState.Loading
            
            val uid = userId ?: run {
                _updateState.value = UiState.Error("Not authenticated. Please login again.")
                return@launch
            }
            
            try {
                var photoUrl = ""
                
                // Upload photo if selected (non-fatal if fails)
                if (photoUri != null) {
                    try {
                        val photoRef = storage.reference.child("profile_photos/$uid.jpg")
                        photoRef.putFile(photoUri).await()
                        photoUrl = photoRef.downloadUrl.await().toString()
                    } catch (photoError: Exception) {
                        // Log but continue - photo upload is not critical
                        android.util.Log.e("ProfileViewModel", "Photo upload failed: ${photoError.message}")
                    }
                }
                
                // Update Firestore
                val updates = mutableMapOf<String, Any>(
                    "name" to name,
                    "phone" to phone
                )
                
                if (photoUrl.isNotBlank()) {
                    updates["profilePhoto"] = photoUrl
                }
                
                // Use set with merge to handle both new and existing documents
                firestore.collection("users").document(uid)
                    .set(updates, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                
                _updateState.value = UiState.Success(Unit)
                loadProfile() // Reload
                
            } catch (e: Exception) {
                android.util.Log.e("ProfileViewModel", "Profile save failed: ${e.message}", e)
                val errorMessage = when {
                    e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true -> 
                        "Permission denied. Check Firebase rules."
                    e.message?.contains("UNAVAILABLE", ignoreCase = true) == true || 
                    e.message?.contains("network", ignoreCase = true) == true -> 
                        "Network error. Please check your connection."
                    e.message?.contains("NOT_FOUND", ignoreCase = true) == true ->
                        "User not found. Please login again."
                    else -> "Save failed: ${e.message ?: "Unknown error"}"
                }
                _updateState.value = UiState.Error(errorMessage)
            }
        }
    }
    
    fun resetUpdateState() {
        _updateState.value = UiState.Empty
    }
}
