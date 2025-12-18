package com.relo.appie.domain.repository

import android.net.Uri
import com.relo.appie.domain.model.Contractor
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    
    // Registration
    suspend fun registerContractor(
        name: String,
        email: String,
        phone: String,
        password: String,
        profilePhoto: Uri? = null
    ): Flow<Resource<Contractor>>
    
    // Login
    suspend fun loginWithEmail(
        email: String,
        password: String
    ): Flow<Resource<Contractor>>
    
    suspend fun loginWithContractorId(
        contractorId: String,
        password: String
    ): Flow<Resource<Contractor>>
    
    // Google Sign-In
    suspend fun loginWithGoogle(
        idToken: String
    ): Flow<Resource<Contractor>>
    
    // Session Management
    fun getCurrentContractor(): Flow<Contractor?>
    // Removed: getCurrentTeacher() - use getCurrentContractor() instead
    suspend fun logout()
    fun isLoggedIn(): Boolean
    
    // Profile
    suspend fun updateProfilePhoto(uri: Uri): Flow<Resource<String>>
    suspend fun updateContractorProfile(contractor: Contractor): Flow<Resource<Contractor>>
    
    // Password Reset
    suspend fun sendPasswordResetEmail(email: String): Flow<Resource<Boolean>>
}
