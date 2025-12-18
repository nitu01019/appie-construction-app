package com.relo.appie.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.RequestStatus
import com.relo.appie.domain.model.WorkRequest
import com.relo.appie.domain.repository.WorkRequestRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkRequestRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : WorkRequestRepository {
    
    private val collection = "work_requests"
    
    override suspend fun sendWorkRequest(
        companionId: String,
        companionName: String,
        companionPhone: String,
        contractorId: String,
        companionLocation: Location
    ): Flow<Resource<WorkRequest>> = flow {
        emit(Resource.Loading())
        try {
            val requestId = UUID.randomUUID().toString()
            val request = WorkRequest(
                requestId = requestId,
                companionId = companionId,
                companionName = companionName,
                companionPhone = companionPhone,
                contractorId = contractorId,
                status = RequestStatus.PENDING,
                message = "Sir, I want to work",
                companionLocation = companionLocation,
                createdAt = System.currentTimeMillis()
            )
            
            firestore.collection(collection)
                .document(requestId)
                .set(request)
                .await()
            
            emit(Resource.Success(request))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to send work request"))
        }
    }
    
    override fun getRequestsForContractor(contractorId: String): Flow<Resource<List<WorkRequest>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val listener = firestore.collection(collection)
            .whereEqualTo("contractorId", contractorId)
            .whereEqualTo("status", RequestStatus.PENDING.name)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Error fetching requests"))
                    return@addSnapshotListener
                }
                
                val requests = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(WorkRequest::class.java)
                } ?: emptyList()
                
                trySend(Resource.Success(requests.sortedByDescending { it.createdAt }))
            }
        
        awaitClose { listener.remove() }
    }
    
    override fun getRequestsByCompanion(companionId: String): Flow<Resource<List<WorkRequest>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val listener = firestore.collection(collection)
            .whereEqualTo("companionId", companionId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Error fetching requests"))
                    return@addSnapshotListener
                }
                
                val requests = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(WorkRequest::class.java)
                } ?: emptyList()
                
                trySend(Resource.Success(requests.sortedByDescending { it.createdAt }))
            }
        
        awaitClose { listener.remove() }
    }
    
    override suspend fun acceptRequest(requestId: String, projectId: String): Flow<Resource<WorkRequest>> = flow {
        emit(Resource.Loading())
        try {
            val docRef = firestore.collection(collection).document(requestId)
            
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                val request = snapshot.toObject(WorkRequest::class.java)
                    ?: throw Exception("Request not found")
                
                val updatedRequest = request.copy(
                    status = RequestStatus.ACCEPTED,
                    assignedProjectId = projectId,
                    respondedAt = System.currentTimeMillis()
                )
                
                transaction.set(docRef, updatedRequest)
                updatedRequest
            }.await().let { emit(Resource.Success(it)) }
            
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to accept request"))
        }
    }
    
    override suspend fun rejectRequest(requestId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            firestore.collection(collection)
                .document(requestId)
                .update(
                    mapOf(
                        "status" to RequestStatus.REJECTED.name,
                        "respondedAt" to System.currentTimeMillis()
                    )
                )
                .await()
            
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to reject request"))
        }
    }
}
