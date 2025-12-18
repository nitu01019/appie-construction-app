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
import kotlin.random.Random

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
            // Check if phone number is unique
            val existing = firestore.collection(workersCollection)
                .whereEqualTo("phone", worker.phone)
                .get()
                .await()
                
            if (!existing.isEmpty) {
                emit(Resource.Error("Worker with phone ${worker.phone} already exists"))
                return@flow
            }

            val docRef = firestore.collection(workersCollection).document()
            
            val photoUrl = if (photoUri != null) {
                uploadWorkerPhoto(docRef.id, photoUri)
            } else {
                ""
            }
            
            // Generate initial OTP
            val otp = String.format("%06d", Random.nextInt(999999))
            val expiresAt = System.currentTimeMillis() + (15 * 60 * 1000) // 15 mins
            
            val workerWithId = worker.copy(
                workerId = docRef.id,
                photo = photoUrl,
                otp = otp,
                otpExpiresAt = expiresAt,
                isVerified = false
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
            val docRef = firestore.collection(workersCollection).document(workerId)
            
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                val currentEarnings = snapshot.getDouble("totalEarnings") ?: 0.0
                val currentOutstanding = snapshot.getDouble("outstandingPayment") ?: 0.0
                
                transaction.update(docRef, "totalEarnings", currentEarnings + amount)
                transaction.update(docRef, "outstandingPayment", currentOutstanding + amount)
            }.await()

            // Invalidate cache
            cacheManager.invalidatePrefix(CacheManager.KEY_WORKERS)
            
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update worker total"))
        }
    }
    
    // Auth Implementation
    
    override suspend fun generateOtp(workerId: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading())
        try {
            val otp = String.format("%06d", Random.nextInt(999999))
            val expiresAt = System.currentTimeMillis() + (15 * 60 * 1000) // 15 mins
            
            firestore.collection(workersCollection)
                .document(workerId)
                .update(
                    mapOf(
                        "otp" to otp,
                        "otpExpiresAt" to expiresAt
                    )
                ).await()
                
            emit(Resource.Success(otp))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to generate OTP"))
        }
    }

    override suspend fun verifyOtp(phone: String, otp: String): Flow<Resource<Worker>> = flow {
        emit(Resource.Loading())
        try {
            // Find worker by phone
            val snapshot = firestore.collection(workersCollection)
                .whereEqualTo("phone", phone)
                .get()
                .await()
                
            if (snapshot.isEmpty) {
                emit(Resource.Error("Worker not found with phone: $phone"))
                return@flow
            }
            
            val doc = snapshot.documents[0]
            val worker = doc.toObject(Worker::class.java)
            
            if (worker == null) {
                emit(Resource.Error("Data error"))
                return@flow
            }
            
            // Verify OTP
            val savedOtp = worker.otp
            val expiresAt = worker.otpExpiresAt ?: 0
            
            if (savedOtp != otp) {
                emit(Resource.Error("Invalid OTP"))
                return@flow
            }
            
            if (System.currentTimeMillis() > expiresAt) {
                emit(Resource.Error("OTP Expired"))
                return@flow
            }
            
            // Update verified status and clear OTP
            firestore.collection(workersCollection)
                .document(worker.workerId)
                .update(
                    mapOf(
                        "isVerified" to true,
                        // "otp" to null, // Keep OTP for now or clear it? Keeping for debugging
                        "status" to "ACTIVE"
                    )
                ).await()
                
            // Return updated worker
            emit(Resource.Success(worker.copy(isVerified = true)))
            
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Verification failed"))
        }
    }

    override suspend fun getWorkerByPhone(phone: String): Flow<Resource<Worker>> = flow {
        emit(Resource.Loading())
        try {
            val snapshot = firestore.collection(workersCollection)
                .whereEqualTo("phone", phone)
                .get()
                .await()
                
            if (snapshot.isEmpty) {
                emit(Resource.Error("Worker not found"))
                return@flow
            }
            
            val worker = snapshot.documents[0].toObject(Worker::class.java)
            if (worker != null) {
                emit(Resource.Success(worker))
            } else {
                emit(Resource.Error("Worker data invalid"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Find failed"))
        }
    }

    private suspend fun uploadWorkerPhoto(workerId: String, uri: Uri): String {
        return try {
            val ref = storage.reference.child("$workerPhotosPath/$workerId.jpg")
            ref.putFile(uri).await()
            ref.downloadUrl.await().toString()
        } catch (e: Exception) {
            throw e
        }
    }
}
