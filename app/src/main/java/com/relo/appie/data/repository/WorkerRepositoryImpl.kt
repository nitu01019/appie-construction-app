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
        
        // Combined workers from both queries
        val workersByContractorId = mutableMapOf<String, Worker>()
        val workersByUserId = mutableMapOf<String, Worker>()
        
        // Helper function to parse worker document safely
        fun parseWorkerDoc(doc: com.google.firebase.firestore.DocumentSnapshot): Worker? {
            return try {
                doc.toObject(Worker::class.java)?.copy(
                    workerId = doc.getString("workerId")?.takeIf { it.isNotBlank() } ?: doc.id
                )
            } catch (e: Exception) {
                android.util.Log.e("WorkerRepository", "Deserialization error: ${e.message}")
                try {
                    val data = doc.data ?: return null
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
        
        // Helper to emit combined results
        fun emitCombinedResults() {
            val allWorkers = (workersByContractorId + workersByUserId).values.toList()
            android.util.Log.d("WorkerRepository", "Total workers: ${allWorkers.size} (contractorId: ${workersByContractorId.size}, userId: ${workersByUserId.size})")
            trySend(Resource.Success(allWorkers))
        }
        
        // Query 1: Workers by contractorId (primary/new field)
        val registration1 = firestore.collection(workersCollection)
            .whereEqualTo("contractorId", contractorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("WorkerRepository", "contractorId query error: ${error.message}")
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    workersByContractorId.clear()
                    snapshot.documents.forEach { doc ->
                        parseWorkerDoc(doc)?.let { worker ->
                            workersByContractorId[worker.workerId] = worker
                        }
                    }
                    emitCombinedResults()
                }
            }
        
        // Query 2: Workers by userId (legacy/fallback field)
        val registration2 = firestore.collection(workersCollection)
            .whereEqualTo("userId", contractorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("WorkerRepository", "userId query error: ${error.message}")
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    workersByUserId.clear()
                    snapshot.documents.forEach { doc ->
                        parseWorkerDoc(doc)?.let { worker ->
                            // Only add if not already in contractorId results (avoid duplicates)
                            if (!workersByContractorId.containsKey(worker.workerId)) {
                                workersByUserId[worker.workerId] = worker
                            }
                        }
                    }
                    emitCombinedResults()
                }
            }
            
        awaitClose { 
            registration1.remove()
            registration2.remove()
        }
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
            // CRITICAL: contractorId must be the manager's ID, NOT the worker's own ID
            // If contractorId is empty, that's a data issue - don't fall back to worker.userId
            val resolvedContractorId = if (worker.contractorId.isNotEmpty()) {
                worker.contractorId
            } else {
                android.util.Log.w("OTP", "⚠️ Worker ${worker.workerId} has no contractorId! Chat features may not work.")
                "" // Use empty string, don't fall back to userId which would break chat
            }
            
            sessionManager.setCompanionSession(
                workerId = worker.workerId,
                phone = worker.phone,
                name = worker.name,
                contractorId = resolvedContractorId
            )
            android.util.Log.d("OTP", "Session stored for worker: ${worker.workerId}, contractorId: $resolvedContractorId")
            
            // Step 5: Subscribe to FCM topics for push notifications
            // CRITICAL: This enables companions to receive chat notifications
            if (resolvedContractorId.isNotEmpty()) {
                com.relo.appie.data.service.MessagingService.subscribeToTopics(
                    userId = worker.workerId,
                    managerId = resolvedContractorId,
                    projectIds = emptyList() // Projects will be subscribed separately when assigned
                )
                android.util.Log.d("OTP", "✅ Subscribed to FCM topics for manager: $resolvedContractorId")
            } else {
                android.util.Log.w("OTP", "⚠️ Cannot subscribe to FCM topics - no contractorId")
            }
                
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
        
        android.util.Log.d("OTP_DEBUG", "═══════════════════════════════════════════════════")
        android.util.Log.d("OTP_DEBUG", "📱 sendOtpToPhone START")
        android.util.Log.d("OTP_DEBUG", "   - phone: $phone")
        android.util.Log.d("OTP_DEBUG", "   - workersCollection: $workersCollection")
        
        try {
            // Step 1: Find worker by phone (validates companion exists)
            // TRY MULTIPLE PHONE FORMATS to handle inconsistent storage
            android.util.Log.d("OTP_DEBUG", "🔍 Step 1: Querying workers collection...")
            
            // Prepare phone formats to try
            val phonesToTry = mutableListOf<String>()
            phonesToTry.add(phone) // Original input
            
            // Normalize with country code
            val normalizedPhone = com.relo.appie.data.remote.otp.OtpUtils.normalizePhoneNumber(phone)
            phonesToTry.add(normalizedPhone)
            
            // Raw 10-digit format
            val rawPhone = phone.replace(Regex("^\\+91|^91"), "").replace(Regex("[\\s-()]"), "")
            if (rawPhone.length == 10 && rawPhone.all { it.isDigit() }) {
                phonesToTry.add(rawPhone)
            }
            
            val uniquePhones = phonesToTry.distinct()
            android.util.Log.d("OTP_DEBUG", "   - Trying phone formats: $uniquePhones")
            
            var workerSnapshot: com.google.firebase.firestore.QuerySnapshot? = null
            
            for (phoneFormat in uniquePhones) {
                val snapshot = firestore.collection(workersCollection)
                    .whereEqualTo("phone", phoneFormat)
                    .get()
                    .await()
                
                if (!snapshot.isEmpty) {
                    workerSnapshot = snapshot
                    android.util.Log.d("OTP_DEBUG", "   ✅ Found with format: $phoneFormat")
                    break
                }
            }
            
            android.util.Log.d("OTP_DEBUG", "   - Query result: ${workerSnapshot?.documents?.size ?: 0} documents found")
            
            if (workerSnapshot == null || workerSnapshot.isEmpty) {
                android.util.Log.w("OTP_DEBUG", "❌ No worker found with phone: $phone (tried formats: $uniquePhones)")
                emit(Resource.Success(OtpResult(
                    status = OtpStatus.INVALID_COMPANION,
                    message = "This phone number is not registered by any contractor. Please contact your contractor to add you."
                )))
                return@flow
            }
            
            val workerDoc = workerSnapshot.documents[0]
            val workerId = workerDoc.id
            
            android.util.Log.d("OTP_DEBUG", "✅ Worker found: $workerId")
            android.util.Log.d("OTP_DEBUG", "   - Doc data: ${workerDoc.data}")
            
            // Get contractorId - try new field first, fallback to userId for backward compatibility
            val contractorId = workerDoc.getString("contractorId")?.takeIf { it.isNotEmpty() }
                ?: workerDoc.getString("userId") 
                ?: ""
            
            val workerName = workerDoc.getString("name") ?: "Companion"
            val lastOtpTime = workerDoc.getLong("lastOtpSentAt") ?: 0
            
            android.util.Log.d("OTP_DEBUG", "   - contractorId: $contractorId")
            android.util.Log.d("OTP_DEBUG", "   - workerName: $workerName")
            android.util.Log.d("OTP_DEBUG", "   - lastOtpTime: $lastOtpTime")
            
            if (contractorId.isEmpty()) {
                android.util.Log.e("OTP_DEBUG", "❌ Worker ${workerDoc.id} has no contractorId!")
                emit(Resource.Success(OtpResult(
                    status = OtpStatus.INVALID_COMPANION,
                    message = "Contractor mapping not found for this number. Please ask your contractor to re-add you."
                )))
                return@flow
            }
            
            // Step 2: Rate limiting check (1 OTP per 60 seconds)
            android.util.Log.d("OTP_DEBUG", "🔍 Step 2: Rate limiting check...")
            val timeSinceLastOtp = System.currentTimeMillis() - lastOtpTime
            android.util.Log.d("OTP_DEBUG", "   - timeSinceLastOtp: ${timeSinceLastOtp}ms")
            if (timeSinceLastOtp < 60_000) {
                val waitSeconds = ((60_000 - timeSinceLastOtp) / 1000).toInt()
                android.util.Log.w("OTP_DEBUG", "⏱️ Rate limited: wait $waitSeconds seconds")
                emit(Resource.Success(OtpResult(
                    status = OtpStatus.RATE_LIMITED,
                    message = "Please wait $waitSeconds seconds before requesting a new OTP"
                )))
                return@flow
            }
            
            // Step 3: Get contractor details to send OTP to them
            android.util.Log.d("OTP_DEBUG", "🔍 Step 3: Getting contractor details...")
            // Try 'contractors' collection first, then fallback to 'users'
            var contractorSnapshot = firestore.collection("contractors")
                .document(contractorId)
                .get()
                .await()
            
            android.util.Log.d("OTP_DEBUG", "   - contractors collection: ${contractorSnapshot.exists()}")
            
            if (!contractorSnapshot.exists()) {
                // Fallback to users collection
                android.util.Log.d("OTP_DEBUG", "   - Trying users collection...")
                contractorSnapshot = firestore.collection("users")
                    .document(contractorId)
                    .get()
                    .await()
                android.util.Log.d("OTP_DEBUG", "   - users collection: ${contractorSnapshot.exists()}")
            }
            
            if (!contractorSnapshot.exists()) {
                android.util.Log.e("OTP_DEBUG", "❌ Contractor $contractorId not found!")
                emit(Resource.Success(OtpResult(
                    status = OtpStatus.DELIVERY_FAILED,
                    message = "Contractor not found. Please contact support."
                )))
                return@flow
            }
            
            val contractorPhone = contractorSnapshot.getString("phone") ?: ""
            val contractorEmail = contractorSnapshot.getString("email") ?: ""
            val contractorName = contractorSnapshot.getString("name") ?: "Contractor"
            
            android.util.Log.d("OTP_DEBUG", "✅ Contractor found:")
            android.util.Log.d("OTP_DEBUG", "   - contractorName: $contractorName")
            android.util.Log.d("OTP_DEBUG", "   - contractorPhone: $contractorPhone")
            android.util.Log.d("OTP_DEBUG", "   - contractorEmail: $contractorEmail")
            
            // Update last OTP time for rate limiting (with timeout)
            android.util.Log.d("OTP_DEBUG", "🔍 Step 4: Updating lastOtpSentAt...")
            try {
                kotlinx.coroutines.withTimeout(10000L) { // 10 second timeout
                    firestore.collection(workersCollection)
                        .document(workerId)
                        .update("lastOtpSentAt", System.currentTimeMillis())
                        .await()
                }
                android.util.Log.d("OTP_DEBUG", "   ✅ lastOtpSentAt updated")
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                android.util.Log.w("OTP_DEBUG", "   ⚠️ lastOtpSentAt update timed out, continuing anyway...")
                // Continue with OTP sending even if rate limit update fails
            }
            
            // Use OtpDeliveryService for GUARANTEED delivery (SMS / Email / Fallback)
            android.util.Log.d("OTP_DEBUG", "🔍 Step 5: Calling OtpDeliveryService...")
            val deliveryResult = otpDeliveryService.sendOtp(
                phoneNumber = phone,
                contractorId = contractorId,
                contractorName = contractorName,
                contractorPhone = contractorPhone,
                contractorEmail = contractorEmail,
                workerName = workerName
            )
            
            android.util.Log.d("OTP_DEBUG", "✅ OtpDeliveryService result:")
            android.util.Log.d("OTP_DEBUG", "   - status: ${deliveryResult.status}")
            android.util.Log.d("OTP_DEBUG", "   - message: ${deliveryResult.message}")
            android.util.Log.d("OTP_DEBUG", "   - otp: ${deliveryResult.otp}")
            
            // Map delivery result to OtpResult
            val status = when (deliveryResult.status) {
                OtpDeliveryStatus.DELIVERED_SMS -> OtpStatus.OTP_SENT
                OtpDeliveryStatus.DELIVERED_EMAIL -> OtpStatus.OTP_SENT
                OtpDeliveryStatus.DELIVERED_MANUAL -> OtpStatus.OTP_SENT
                OtpDeliveryStatus.FAILED -> OtpStatus.DELIVERY_FAILED
                OtpDeliveryStatus.RATE_LIMITED -> OtpStatus.RATE_LIMITED
            }
            
            android.util.Log.d("OTP_DEBUG", "✅ sendOtpToPhone COMPLETE - status: $status")
            android.util.Log.d("OTP_DEBUG", "═══════════════════════════════════════════════════")
            
            emit(Resource.Success(OtpResult(
                status = status,
                message = deliveryResult.message,
                expiresInSeconds = 300
            )))
            
        } catch (e: Exception) {
            android.util.Log.e("OTP_DEBUG", "❌ EXCEPTION in sendOtpToPhone: ${e.message}")
            android.util.Log.e("OTP_DEBUG", "   - Stack trace: ${e.stackTraceToString()}")
            android.util.Log.d("OTP_DEBUG", "═══════════════════════════════════════════════════")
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
