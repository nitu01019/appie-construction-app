package com.relo.appie.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.data.local.preferences.UserPreferences
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.domain.model.UserType
import com.relo.appie.domain.repository.UserRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class UserRepositoryImpl @Inject constructor(
    private val userPreferences: UserPreferences,
    private val firestore: FirebaseFirestore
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
    
    override fun getContractorsByCity(city: String): Flow<Resource<List<UserProfile>>> = flow {
        emit(Resource.Loading())
        try {
            val snapshot = firestore.collection("users")
                .whereEqualTo("role", UserType.CONTRACTOR.name)
                .get()
                .await()
            
            val contractors = snapshot.documents.mapNotNull { doc ->
                doc.toObject(UserProfile::class.java)
            }.filter { 
                city.isBlank() || it.locationObj.city.equals(city, ignoreCase = true)
            }
            
            emit(Resource.Success(contractors))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to fetch contractors"))
        }
    }
}

