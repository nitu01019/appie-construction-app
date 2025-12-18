package com.relo.appie.data.repository

import com.relo.appie.data.local.preferences.UserPreferences
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class UserRepositoryImpl @Inject constructor(
    private val userPreferences: UserPreferences
) : UserRepository {

    override fun getUserProfile(): Flow<UserProfile> = flow {
        emit(userPreferences.getUserProfile())
    }

    override suspend fun updateUserProfile(name: String, email: String) {
        userPreferences.updateUserProfile(name, email)
    }

    override suspend fun logout() {
        userPreferences.clearUserData()
    }
}
