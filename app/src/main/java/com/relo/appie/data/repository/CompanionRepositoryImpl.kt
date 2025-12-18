package com.relo.appie.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.domain.model.Companion
import com.relo.appie.domain.repository.CompanionRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class CompanionRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : CompanionRepository {

    private val collection = "companions"

    override suspend fun createCompanion(companion: Companion): Flow<Resource<Companion>> = flow {
        emit(Resource.Loading())
        
        try {
            val docRef = firestore.collection(collection).document()
            val companionWithId = companion.copy(
                companionId = docRef.id,
                createdAt = System.currentTimeMillis()
            )
            
            docRef.set(companionWithId).await()
            emit(Resource.Success(companionWithId))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to create companion profile"))
        }
    }

    override fun getCompanionByUserId(userId: String): Flow<Resource<Companion?>> = flow {
        emit(Resource.Loading())
        
        try {
            val snapshot = firestore.collection(collection)
                .whereEqualTo("userId", userId)
                .limit(1)
                .get()
                .await()
            
            if (snapshot.documents.isNotEmpty()) {
                val companion = snapshot.documents[0].toObject(Companion::class.java)
                emit(Resource.Success(companion))
            } else {
                emit(Resource.Success(null))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to get companion"))
        }
    }

    override fun getCompanionsByContractor(contractorId: String): Flow<Resource<List<Companion>>> = flow {
        emit(Resource.Loading())
        
        try {
            val snapshot = firestore.collection(collection)
                .whereEqualTo("contractorId", contractorId)
                .get()
                .await()
            
            val companions = snapshot.documents.mapNotNull { 
                it.toObject(Companion::class.java) 
            }
            emit(Resource.Success(companions))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to get companions"))
        }
    }

    override suspend fun updateCompanion(companion: Companion): Flow<Resource<Companion>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore.collection(collection)
                .document(companion.companionId)
                .set(companion)
                .await()
            emit(Resource.Success(companion))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update companion"))
        }
    }

    override suspend fun hasCompanionProfile(userId: String): Boolean {
        return try {
            val snapshot = firestore.collection(collection)
                .whereEqualTo("userId", userId)
                .limit(1)
                .get()
                .await()
            snapshot.documents.isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }
}
