package com.relo.appie.domain.repository

import com.relo.appie.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun getUserProfile(): Flow<UserProfile>
    suspend fun updateUserProfile(name: String, email: String)
    suspend fun logout()
}
