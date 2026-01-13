package com.relo.appie.data.cache

import com.relo.appie.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Global singleton store for user profile data.
 * 
 * This ensures a SINGLE source of truth for profile data across all screens.
 * When profile is updated anywhere, all observers (header, drawer, etc.) 
 * automatically receive the update.
 * 
 * Usage:
 * - Inject this store wherever profile data is needed
 * - Collect [userProfile] flow to reactively update UI
 * - Call [updateProfile] after any profile change
 */
@Singleton
class GlobalUserProfileStore @Inject constructor() {

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()
    
    // Convenience accessor for photo URL
    val profilePhotoUrl: String?
        get() = _userProfile.value?.profilePhoto
    
    /**
     * Update the global user profile.
     * This will trigger recomposition in all observing composables.
     */
    fun updateProfile(profile: UserProfile?) {
        _userProfile.value = profile
    }
    
    /**
     * Update only the photo URL without replacing the entire profile.
     * Useful for optimistic UI updates during upload.
     */
    fun updatePhotoUrl(photoUrl: String) {
        _userProfile.value?.let { currentProfile ->
            _userProfile.value = currentProfile.copy(profilePhoto = photoUrl)
        }
    }
    
    /**
     * Update profile fields without replacing the entire object.
     */
    fun updateProfileFields(name: String? = null, phone: String? = null, photoUrl: String? = null) {
        _userProfile.value?.let { currentProfile ->
            _userProfile.value = currentProfile.copy(
                name = name ?: currentProfile.name,
                phone = phone ?: currentProfile.phone,
                profilePhoto = photoUrl ?: currentProfile.profilePhoto
            )
        }
    }
    
    /**
     * Clear the profile (on logout).
     */
    fun clearProfile() {
        _userProfile.value = null
    }
    
    /**
     * Check if profile is loaded.
     */
    fun isProfileLoaded(): Boolean = _userProfile.value != null
}
