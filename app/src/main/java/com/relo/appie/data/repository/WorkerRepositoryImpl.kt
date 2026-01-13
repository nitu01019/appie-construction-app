package com.relo.appie.data.repository

import android.net.Uri
import com.relo.appie.data.cache.CacheManager
import com.relo.appie.data.remote.otp.OtpDeliveryService
import com.relo.appie.data.remote.otp.OtpDeliveryStatus
import com.relo.appie.data.session.CompanionSessionManager
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.domain.repository.OtpResult
import com.relo.appie.domain.repository.OtpStatus
import com.relo.appie.util.Resource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import kotlin.random.Random

class WorkerRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val cacheManager: CacheManager,
    private val otpDeliveryService: OtpDeliveryService,
    private val sessionManager: CompanionSessionManager
) : WorkerRepository {

    private val workersCollection = "workers"
    private val workerPhotosPath = "worker_photos"

    override fun getAllWorkers(contractorId: String): Flow<Resource<List<Worker>>> = callbackFlow {
        trySend(Resource.Loading())
        
        // Query workers by contractorId (primary) - this is the correct field
        val registration = firestore.collection(workersCollection)
            .whereEqualTo("contractorId", contractorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val workers = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(Worker::class.java)?.copy(
                                workerId = doc.getString("workerId")?.takeIf { it.isNotBlank() } ?: doc.id
                            )
                        } catch (e: Exception) {
                            // Safe fallback parsing for enum mismatches
                            android.util.Log.e("WorkerRepository", "Deserialization error: ${e.message}")
                            try {
                                val data = doc.data ?: return@mapNotNull null
                                Worker(
                                    workerId = data["workerId"] as? String ?: doc.id,
                                    contractorId = data["contractorId"] as? String ?: "",
                                    userId = data["userId"] as? String ?: "",
                                    name = data["name"] as? String ?: "Unknown",
                                    phone = data["phone"] as? String ?: "",
                                    address = data["address"] as? String ?: "",
                                    dailyWage = (data["dailyWage"] as? Number)?.toDouble() ?: 0.0,
                                    emergencyContact = data["emergencyContact"] as? String ?: ""
                                )
                            } catch (e2: Exception) {
                                null
                            }
                        }
                    }
                    trySend(Resource.Success(workers))
                }
            }
            
        awaitClose { registration.remove() }
    }


    override fun getWorkerById(workerId: String): Flow<Resource<Worker>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(workersCollection)
            .document(workerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null && snapshot.exists()) {
                    try {
                        val worker = snapshot.toObject(Worker::class.java)
                        if (worker != null) {
                            trySend(Resource.Success(worker))
                        } else {
                            trySend(Resource.Error("Worker data is empty"))
                        }
                    } catch (e: Exception) {
                        // Firestore deserialization can fail with enum mismatches
                        android.util.Log.e("WorkerRepository", "Deserialization failed for $workerId: ${e.message}")
                        
                        // Try manual/safe parsing as fallback
                        try {
                            val data = snapshot.data ?: mapOf()
                            val safeWorker = Worker(
                                workerId = data["workerId"] as? String ?: workerId,
                                contractorId = data["contractorId"] as? String ?: "",
                                userId = data["userId"] as? String ?: "",
                                name = data["name"] as? String ?: "Unknown",
                                phone = data["phone"] as? String ?: "",
                                address = data["address"] as? String ?: "",
                                dailyWage = (data["dailyWage"] as? Number)?.toDouble() ?: 0.0,
                                emergencyContact = data["emergencyContact"] as? String ?: ""
                            )
                            trySend(Resource.Success(safeWorker))
                        } catch (e2: Exception) {
                            trySend(Resource.Error("Failed to load worker: ${e.message}"))
                        }
                    }
                } else {
                    trySend(Resource.Error("Worker not found"))
                }
            }
            
        awaitClose { registration.remove() }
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
            // Step 1: Verify OTP using OtpDeliveryService (reads from otp_requests collection)
            val verifyResult = otpDeliveryService.verifyOtp(phone, otp)
            
            if (!verifyResult.success) {
                emit(Resource.Error(verifyResult.message))
                return@flow
            }
            
            // Step 2: OTP verified successfully - now get worker data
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
            
            // Step 3: Update worker status to ACTIVE
            firestore.collection(workersCollection)
                .document(worker.workerId)
                .update(
                    mapOf(
                        "isVerified" to true,
                        "status" to "ACTIVE"
                    )
                ).await()
            
            // Step 4: Store session for CompanionHomeScreen to load profile
            sessionManager.setCompanionSession(
                workerId = worker.workerId,
                phone = worker.phone,
                name = worker.name,
                contractorId = worker.contractorId.ifEmpty { worker.userId }
            )
            android.util.Log.d("OTP", "Session stored for worker: ${worker.workerId}, contractorId: ${worker.contractorId.ifEmpty { worker.userId }}")
                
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
    
    /**
     * Send OTP to CONTRACTOR (who owns the companion phone)
     * 
     * Flow:
     * 1. Companion enters their phone number
     * 2. System finds which contractor added this companion
     * 3. OTP is generated and sent to CONTRACTOR (not companion)
     * 4. Contractor gives OTP to companion
     * 5. Companion enters OTP and logs in
     * 
     * This ensures contractors control companion access.
     */
    override suspend fun sendOtpToPhone(phone: String): Flow<Resource<OtpResult>> = flow {
        emit(Resource.Loading())
        
        try {
            // Step 1: Find worker by phone (validates companion exists)
            val workerSnapshot = firestore.collection(workersCollection)
                .whereEqualTo("phone", phone)
                .get()
                .await()
            
            if (workerSnapshot.isEmpty) {
                emit(Resource.Success(OtpResult(
                    status = OtpStatus.INVALID_COMPANION,
                    message = "This phone number is not registered by any contractor. Please contact your contractor to add you."
                )))
                return@flow
            }
            
            val workerDoc = workerSnapshot.documents[0]
            val workerId = workerDoc.id
            
            // Get contractorId - try new field first, fallback to userId for backward compatibility
            val contractorId = workerDoc.getString("contractorId")?.takeIf { it.isNotEmpty() }
                ?: workerDoc.getString("userId") 
                ?: ""
            
            val workerName = workerDoc.getString("name") ?: "Companion"
            val lastOtpTime = workerDoc.getLong("lastOtpSentAt") ?: 0
            
            if (contractorId.isEmpty()) {
                android.util.Log.e("OTP_ERROR", "Worker ${workerDoc.id} has no contractorId! This is a data integrity issue.")
                emit(Resource.Success(OtpResult(
                    status = OtpStatus.INVALID_COMPANION,
                    message = "Contractor mapping not found for this number. Please ask your contractor to re-add you."
                )))
                return@flow
            }
            
            // Step 2: Rate limiting check (1 OTP per 60 seconds)
            val timeSinceLastOtp = System.currentTimeMillis() - lastOtpTime
            if (timeSinceLastOtp < 60_000) {
                val waitSeconds = ((60_000 - timeSinceLastOtp) / 1000).toInt()
                emit(Resource.Success(OtpResult(
                    status = OtpStatus.RATE_LIMITED,
                    message = "Please wait $waitSeconds seconds before requesting a new OTP"
                )))
                return@flow
            }
            
            // Step 3: Get contractor details to send OTP to them
            // Try 'contractors' collection first, then fallback to 'users'
            var contractorSnapshot = firestore.collection("contractors")
                .document(contractorId)
                .get()
                .await()
            
            if (!contractorSnapshot.exists()) {
                // Fallback to users collection
                contractorSnapshot = firestore.collection("users")
                    .document(contractorId)
                    .get()
                    .await()
            }
            
            if (!contractorSnapshot.exists()) {
                android.util.Log.e("OTP_ERROR", "Contractor $contractorId not found in 'contractors' or 'users' collection")
                emit(Resource.Success(OtpResult(
                    status = OtpStatus.DELIVERY_FAILED,
                    message = "Contractor not found. Please contact support."
                )))
                return@flow
            }
            
            val contractorPhone = contractorSnapshot.getString("phone") ?: ""
            val contractorEmail = contractorSnapshot.getString("email") ?: ""
            val contractorName = contractorSnapshot.getString("name") ?: "Contractor"
            
            // Update last OTP time for rate limiting
            firestore.collection(workersCollection)
                .document(workerId)
                .update("lastOtpSentAt", System.currentTimeMillis())
                .await()
            
            // Use OtpDeliveryService for GUARANTEED delivery (SMS / Email / Fallback)
            val deliveryResult = otpDeliveryService.sendOtp(
                phoneNumber = phone,
                contractorId = contractorId,
                contractorName = contractorName,
                contractorPhone = contractorPhone,
                contractorEmail = contractorEmail,
                workerName = workerName
            )
            
            // Map delivery result to OtpResult
            val status = when (deliveryResult.status) {
                OtpDeliveryStatus.DELIVERED_SMS -> OtpStatus.OTP_SENT
                OtpDeliveryStatus.DELIVERED_EMAIL -> OtpStatus.OTP_SENT
                OtpDeliveryStatus.DELIVERED_MANUAL -> OtpStatus.OTP_SENT
                OtpDeliveryStatus.FAILED -> OtpStatus.DELIVERY_FAILED
                OtpDeliveryStatus.RATE_LIMITED -> OtpStatus.RATE_LIMITED
            }
            
            emit(Resource.Success(OtpResult(
                status = status,
                message = deliveryResult.message,
                expiresInSeconds = 300
            )))
            
        } catch (e: Exception) {
            android.util.Log.e("OTP_ERROR", "Failed to send OTP: ${e.message}")
            emit(Resource.Success(OtpResult(
                status = OtpStatus.DELIVERY_FAILED,
                message = "Failed to send OTP: ${e.message ?: "Unknown error"}"
            )))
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
