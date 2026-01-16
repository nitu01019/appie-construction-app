package com.relo.appie.data.repository

import android.net.Uri
import com.relo.appie.data.cache.CacheManager
import com.relo.appie.domain.model.Income
import com.relo.appie.domain.repository.IncomeRepository
import com.relo.appie.util.Resource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * IncomeRepositoryImpl - Firebase implementation for income/cash received tracking
 * 
 * Stores income entries with real-time sync for project accounting
 */
class IncomeRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val cacheManager: CacheManager
) : IncomeRepository {

    private val incomesCollection = "incomes"
    private val proofsPath = "income_proofs"

    override fun getAllIncome(contractorId: String): Flow<Resource<List<Income>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(incomesCollection)
            .whereEqualTo("userId", contractorId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val incomes = snapshot.documents.mapNotNull { 
                        it.toObject(Income::class.java) 
                    }
                    trySend(Resource.Success(incomes))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override fun getIncomeByProject(projectId: String): Flow<Resource<List<Income>>> = callbackFlow {
        trySend(Resource.Loading())
        
        // 🔧 FIX: First try with orderBy, if it fails (missing index or null createdAt), fallback to simple query
        val registration = firestore.collection(incomesCollection)
            .whereEqualTo("projectId", projectId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("IncomeRepo", "Income query error: ${error.message}")
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val incomes = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(Income::class.java)
                        } catch (e: Exception) {
                            android.util.Log.e("IncomeRepo", "Failed to parse income: ${e.message}")
                            null
                        }
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                    
                    android.util.Log.d("IncomeRepo", "Loaded ${incomes.size} incomes for project $projectId")
                    trySend(Resource.Success(incomes))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override fun getIncomeByDateRange(
        contractorId: String,
        startDate: Long,
        endDate: Long
    ): Flow<Resource<List<Income>>> = flow {
        emit(Resource.Loading())
        
        try {
            val startTimestamp = com.google.firebase.Timestamp(startDate / 1000, 0)
            val endTimestamp = com.google.firebase.Timestamp(endDate / 1000, 0)
            
            val snapshot = firestore.collection(incomesCollection)
                .whereEqualTo("userId", contractorId)
                .whereGreaterThanOrEqualTo("createdAt", startTimestamp)
                .whereLessThanOrEqualTo("createdAt", endTimestamp)
                .get()
                .await()

            val incomes = snapshot.documents.mapNotNull { 
                it.toObject(Income::class.java) 
            }
            
            emit(Resource.Success(incomes))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load income"))
        }
    }

    override suspend fun addIncome(income: Income, proofUri: Uri?): Flow<Resource<Income>> = flow {
        emit(Resource.Loading())
        
        try {
            val docRef = firestore.collection(incomesCollection).document()
            
            val proofUrl = if (proofUri != null) {
                uploadProof(docRef.id, proofUri)
            } else {
                ""
            }
            
            // 🔧 FIX: Set createdAt explicitly to ensure orderBy works
            val now = com.google.firebase.Timestamp.now()
            val incomeWithId = income.copy(
                incomeId = docRef.id,
                proofPhoto = proofUrl,
                createdAt = now,
                updatedAt = now,
                date = income.date ?: now // Ensure date is also set
            )
            
            docRef.set(incomeWithId).await()
            
            // Invalidate income caches
            cacheManager.invalidatePrefix("income_")
            
            emit(Resource.Success(incomeWithId))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to add income"))
        }
    }

    override suspend fun updateIncome(income: Income, proofUri: Uri?): Flow<Resource<Income>> = flow {
        emit(Resource.Loading())
        
        try {
            val proofUrl = if (proofUri != null) {
                uploadProof(income.incomeId, proofUri)
            } else {
                income.proofPhoto
            }
            
            val updatedIncome = income.copy(proofPhoto = proofUrl)
            
            firestore.collection(incomesCollection)
                .document(income.incomeId)
                .set(updatedIncome)
                .await()
            
            // Invalidate caches
            cacheManager.invalidatePrefix("income_")
            
            emit(Resource.Success(updatedIncome))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update income"))
        }
    }

    override suspend fun deleteIncome(incomeId: String): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore.collection(incomesCollection)
                .document(incomeId)
                .delete()
                .await()
            
            // Invalidate caches
            cacheManager.invalidatePrefix("income_")
            
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to delete income"))
        }
    }

    override suspend fun getTotalIncome(contractorId: String): Flow<Resource<Double>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(incomesCollection)
            .whereEqualTo("userId", contractorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    var total = 0.0
                    snapshot.documents.forEach { doc ->
                        total += doc.getDouble("amount") ?: 0.0
                    }
                    trySend(Resource.Success(total))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override fun getTotalIncomeByProject(projectId: String): Flow<Resource<Double>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(incomesCollection)
            .whereEqualTo("projectId", projectId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    var total = 0.0
                    snapshot.documents.forEach { doc ->
                        total += doc.getDouble("amount") ?: 0.0
                    }
                    trySend(Resource.Success(total))
                }
            }
            
        awaitClose { registration.remove() }
    }

    private suspend fun uploadProof(incomeId: String, uri: Uri): String {
        val fileName = "$incomeId-${System.currentTimeMillis()}.jpg"
        val storageRef = storage.reference
            .child(proofsPath)
            .child(fileName)

        storageRef.putFile(uri).await()
        return storageRef.downloadUrl.await().toString()
    }
}
