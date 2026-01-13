package com.relo.appie.domain.repository

import android.net.Uri
import com.relo.appie.domain.model.Contractor
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    
    // Validation - Check uniqueness
    suspend fun checkEmailExists(email: String): Flow<Resource<Boolean>>
    suspend fun checkPhoneExists(phone: String): Flow<Resource<Boolean>>
    
    // Registration
    suspend fun registerContractor(
        name: String,
        email: String,
        phone: String,
        password: String,
        profilePhoto: Uri? = null
    ): Flow<Resource<Contractor>>
    
    // Registration with phone (Password based)
    suspend fun registerWithPhone(
        name: String,
        phone: String,
        password: String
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
    suspend fun logout()
    fun isLoggedIn(): Boolean
    
    // Profile
    suspend fun updateProfilePhoto(uri: Uri): Flow<Resource<String>>
    suspend fun updateContractorProfile(contractor: Contractor): Flow<Resource<Contractor>>
    
    // Password Reset
    suspend fun sendPasswordResetEmail(email: String): Flow<Resource<Boolean>>
    
    // Account Deletion
    suspend fun deleteAccount(): Flow<Resource<Boolean>>
}

