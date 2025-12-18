package com.relo.appie.features.pings

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.relo.appie.domain.model.RequestStatus
import com.relo.appie.domain.model.WorkRequest
import com.relo.appie.util.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Step 6: Ping Listener Service
 * Real-time subscription to incoming work request pings for contractors
 */
@Singleton
class PingListenerService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val collection = "work_requests"
    
    /**
     * Subscribe to pending pings for a contractor (real-time)
     */
    fun subscribeToPendingPings(contractorId: String): Flow<Resource<List<WorkRequest>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val listener = firestore.collection(collection)
            .whereEqualTo("contractorId", contractorId)
            .whereEqualTo("status", RequestStatus.PENDING.name)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Error listening to pings"))
                    return@addSnapshotListener
                }
                
                val pings = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        WorkRequest(
                            requestId = doc.getString("requestId") ?: doc.id,
                            companionId = doc.getString("companionId") ?: "",
                            companionName = doc.getString("companionName") ?: "Unknown",
                            companionPhone = doc.getString("companionPhone") ?: "",
                            contractorId = doc.getString("contractorId") ?: "",
                            status = RequestStatus.valueOf(doc.getString("status") ?: "PENDING"),
                            message = doc.getString("message") ?: "",
                            createdAt = doc.getLong("createdAt") ?: 0L
                        )
                    } catch (e: Exception) {
                        null
                    }
                } ?: emptyList()
                
                trySend(Resource.Success(pings.sortedByDescending { it.createdAt }))
            }
        
        awaitClose { listener.remove() }
    }
    
    /**
     * Accept a work request ping
     */
    suspend fun acceptPing(requestId: String, projectId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore.collection(collection)
                .document(requestId)
                .update(mapOf(
                    "status" to RequestStatus.ACCEPTED.name,
                    "assignedProjectId" to projectId,
                    "respondedAt" to System.currentTimeMillis()
                ))
                .await()
            
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to accept ping"))
        }
    }
    
    /**
     * Reject a work request ping
     */
    suspend fun rejectPing(requestId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore.collection(collection)
                .document(requestId)
                .update(mapOf(
                    "status" to RequestStatus.REJECTED.name,
                    "respondedAt" to System.currentTimeMillis()
                ))
                .await()
            
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to reject ping"))
        }
    }
}
