package com.relo.appie.data.repository

import android.net.Uri
import com.relo.appie.data.cache.CacheManager
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Resource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class WorkerRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val cacheManager: CacheManager
) : WorkerRepository {

    private val workersCollection = "workers"
    private val workerPhotosPath = "worker_photos"

    override fun getAllWorkers(contractorId: String): Flow<Resource<List<Worker>>> = flow {
        emit(Resource.Loading())
        
        try {
            // Check cache first
            val cacheKey = "${CacheManager.KEY_WORKERS}_$contractorId"
            val cached = cacheManager.get<List<Worker>>(cacheKey)
            
            if (cached != null) {
                emit(Resource.Success(cached))
                return@flow
            }
            
            val snapshot = firestore.collection(workersCollection)
                .whereEqualTo("userId", contractorId)
                .get()
                .await()

            val workers = snapshot.documents.mapNotNull { 
                it.toObject(Worker::class.java) 
            }
            
            // Store in cache
            cacheManager.put(cacheKey, workers)
            
            emit(Resource.Success(workers))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load workers"))
        }
    }

    override fun getWorkerById(workerId: String): Flow<Resource<Worker>> = flow {
        emit(Resource.Loading())
        
        try {
            val doc = firestore.collection(workersCollection)
                .document(workerId)
                .get()
                .await()

            val worker = doc.toObject(Worker::class.java)
            if (worker != null) {
                emit(Resource.Success(worker))
            } else {
                emit(Resource.Error("Worker not found"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load worker"))
        }
    }

    override suspend fun addWorker(worker: Worker, photoUri: Uri?): Flow<Resource<Worker>> = flow {
        emit(Resource.Loading())
        
        try {
            val docRef = firestore.collection(workersCollection).document()
            
            val photoUrl = if (photoUri != null) {
                uploadWorkerPhoto(docRef.id, photoUri)
            } else {
                ""
            }
            
            val workerWithId = worker.copy(
                workerId = docRef.id,
                photo = photoUrl
            )
            
            docRef.set(workerWithId).await()
            
            // Invalidate cache
            cacheManager.invalidatePrefix(CacheManager.KEY_WORKERS)
            
            emit(Resource.Success(workerWithId))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to add worker"))
        }
    }

    override suspend fun updateWorker(worker: Worker, photoUri: Uri?): Flow<Resource<Worker>> = flow {
        emit(Resource.Loading())
        
        try {
            val photoUrl = if (photoUri != null) {
                uploadWorkerPhoto(worker.workerId, photoUri)
            } else {
                worker.photo
            }
            
            val updatedWorker = worker.copy(photo = photoUrl)
            
            firestore.collection(workersCollection)
                .document(worker.workerId)
                .set(updatedWorker)
                .await()
            
            // Invalidate cache
            cacheManager.invalidatePrefix(CacheManager.KEY_WORKERS)
            
            emit(Resource.Success(updatedWorker))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update worker"))
        }
    }

    override suspend fun deleteWorker(workerId: String): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore.collection(workersCollection)
                .document(workerId)
                .delete()
                .await()
            
            // Invalidate cache
            cacheManager.invalidatePrefix(CacheManager.KEY_WORKERS)
            
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to delete worker"))
        }
    }

    override suspend fun updateWorkerExpenses(workerId: String, amount: Double): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        
        try {
            val workerDoc = firestore.collection(workersCollection)
                .document(workerId)
                .get()
                .await()

            val currentExpenses = workerDoc.getDouble("totalExpenses") ?: 0.0
            val newTotal = currentExpenses + amount

            firestore.collection(workersCollection)
                .document(workerId)
                .update("totalExpenses", newTotal)
                .await()
            
            // Invalidate cache
            cacheManager.invalidatePrefix(CacheManager.KEY_WORKERS)
            
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update worker expenses"))
        }
    }

    private suspend fun uploadWorkerPhoto(workerId: String, uri: Uri): String {
        val fileName = "$workerId-${System.currentTimeMillis()}.jpg"
        val storageRef = storage.reference
            .child(workerPhotosPath)
            .child(fileName)

        storageRef.putFile(uri).await()
        return storageRef.downloadUrl.await().toString()
    }
}
