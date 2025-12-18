package com.relo.appie.domain.repository

import com.relo.appie.domain.model.UserProfile
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun getUserProfile(): Flow<UserProfile>
    suspend fun updateUserProfile(name: String, email: String)
    suspend fun logout()
    fun getContractorsByCity(city: String): Flow<Resource<List<UserProfile>>>
}

