package com.relo.appie.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.relo.appie.domain.model.BookingRequest
import com.relo.appie.domain.model.BookingStatus
import com.relo.appie.domain.model.Companion as WorkerCompanion
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.WorkerAvailability
import com.relo.appie.domain.repository.EarningsSummary
import com.relo.appie.domain.repository.WorkerDashboardRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of WorkerDashboardRepository
 * Uses Firestore with real-time snapshot listeners for instant updates
 */
@Singleton
class WorkerDashboardRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : WorkerDashboardRepository {
    
    companion object {
        private const val TAG = "WorkerDashboardRepo"
        private const val WORKER_PROFILES = "worker_profiles"
        private const val BOOKING_REQUESTS = "booking_requests"
        private const val COMPANIONS = "companions"
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // AVAILABILITY & LOCATION
    // ═══════════════════════════════════════════════════════════════════
    
    override suspend fun updateAvailability(
        workerId: String,
        availability: WorkerAvailability
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            // Update in worker_profiles collection
            firestore.collection(WORKER_PROFILES)
                .document(workerId)
                .update(
                    mapOf(
                        "availability" to availability.name,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                .await()
            
            // Also update in companions collection if exists
            firestore.collection(COMPANIONS)
                .document(workerId)
                .update(
                    mapOf(
                        "availability" to availability.name,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                .await()
            
            Log.d(TAG, "Updated availability to ${availability.name} for worker $workerId")
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update availability", e)
            emit(Resource.Error(e.message ?: "Failed to update availability"))
        }
    }
    
    override suspend fun updateLocation(
        workerId: String,
        location: Location
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val locationMap = mapOf(
                "latitude" to location.latitude,
                "longitude" to location.longitude,
                "area" to location.area,
                "city" to location.city,
                "valid" to true,
                "updatedAt" to System.currentTimeMillis()
            )
            
            // Update in worker_profiles collection
            firestore.collection(WORKER_PROFILES)
                .document(workerId)
                .update("location", locationMap)
                .await()
            
            Log.d(TAG, "Updated location for worker $workerId: ${location.latitude}, ${location.longitude}")
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update location", e)
            emit(Resource.Error(e.message ?: "Failed to update location"))
        }
    }
    
    override fun getWorkerProfile(workerId: String): Flow<Resource<WorkerCompanion?>> = callbackFlow {
        trySend(Resource.Loading())
        
        val listener = firestore.collection(WORKER_PROFILES)
            .document(workerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Failed to get worker profile"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null && snapshot.exists()) {
                    val companion = parseCompanionFromSnapshot(snapshot.data ?: emptyMap(), workerId)
                    trySend(Resource.Success(companion))
                } else {
                    trySend(Resource.Success(null))
                }
            }
        
        awaitClose { listener.remove() }
    }
    
    override fun getWorkerByPhone(phoneNumber: String): Flow<Resource<WorkerCompanion?>> = flow {
        emit(Resource.Loading())
        try {
            // Query worker_profiles collection by phone number
            val snapshot = firestore.collection(WORKER_PROFILES)
                .whereEqualTo("phone", phoneNumber)
                .limit(1)
                .get()
                .await()
            
            if (!snapshot.isEmpty) {
                val doc = snapshot.documents.first()
                val worker = parseCompanionFromSnapshot(doc.data ?: emptyMap(), doc.id)
                Log.d(TAG, "Found worker profile for phone $phoneNumber: ${worker.companionId}")
                emit(Resource.Success(worker))
            } else {
                Log.d(TAG, "No worker profile found for phone $phoneNumber")
                emit(Resource.Success(null))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get worker by phone", e)
            emit(Resource.Error(e.message ?: "Failed to find worker profile"))
        }
    }
    
    override fun getWorkerByLoginCode(loginCode: String): Flow<Resource<WorkerCompanion?>> = flow {
        emit(Resource.Loading())
        try {
            // Query worker_profiles collection by login code
            val snapshot = firestore.collection(WORKER_PROFILES)
                .whereEqualTo("loginCode", loginCode)
                .limit(1)
                .get()
                .await()
            
            if (!snapshot.isEmpty) {
                val doc = snapshot.documents.first()
                val worker = parseCompanionFromSnapshot(doc.data ?: emptyMap(), doc.id)
                Log.d(TAG, "Found worker profile for code $loginCode: ${worker.companionId}")
                emit(Resource.Success(worker))
            } else {
                Log.d(TAG, "No worker profile found for code $loginCode")
                emit(Resource.Success(null))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get worker by login code", e)
            emit(Resource.Error(e.message ?: "Failed to find worker profile"))
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // BOOKING REQUESTS - REAL-TIME LISTENERS
    // ═══════════════════════════════════════════════════════════════════
    
    override fun listenForBookingRequests(workerId: String): Flow<BookingRequest?> = callbackFlow {
        Log.d(TAG, "Starting booking request listener for worker $workerId")
        
        val listener = firestore.collection(BOOKING_REQUESTS)
            .whereEqualTo("workerId", workerId)
            .whereEqualTo("status", BookingStatus.PENDING.name)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(1)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Booking request listener error", error)
                    trySend(null)
                    return@addSnapshotListener
                }
                
                if (snapshot != null && !snapshot.isEmpty) {
                    val doc = snapshot.documents.first()
                    val request = parseBookingRequestFromSnapshot(doc.data ?: emptyMap(), doc.id)
                    
                    // Only emit if request is still actionable (not expired)
                    if (request.isActionable()) {
                        Log.d(TAG, "New booking request received: ${request.requestId}")
                        trySend(request)
                    } else {
                        trySend(null)
                    }
                } else {
                    trySend(null)
                }
            }
        
        awaitClose { 
            Log.d(TAG, "Stopping booking request listener")
            listener.remove() 
        }
    }
    
    override fun getActiveBooking(workerId: String): Flow<BookingRequest?> = callbackFlow {
        val activeStatuses = listOf(
            BookingStatus.ACCEPTED.name,
            BookingStatus.EN_ROUTE.name,
            BookingStatus.ARRIVED.name,
            BookingStatus.IN_PROGRESS.name
        )
        
        val listener = firestore.collection(BOOKING_REQUESTS)
            .whereEqualTo("workerId", workerId)
            .whereIn("status", activeStatuses)
            .limit(1)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Active booking listener error", error)
                    trySend(null)
                    return@addSnapshotListener
                }
                
                if (snapshot != null && !snapshot.isEmpty) {
                    val doc = snapshot.documents.first()
                    val request = parseBookingRequestFromSnapshot(doc.data ?: emptyMap(), doc.id)
                    trySend(request)
                } else {
                    trySend(null)
                }
            }
        
        awaitClose { listener.remove() }
    }
    
    override suspend fun acceptBooking(requestId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            firestore.collection(BOOKING_REQUESTS)
                .document(requestId)
                .update(
                    mapOf(
                        "status" to BookingStatus.ACCEPTED.name,
                        "acceptedAt" to System.currentTimeMillis()
                    )
                )
                .await()
            
            Log.d(TAG, "Accepted booking $requestId")
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to accept booking", e)
            emit(Resource.Error(e.message ?: "Failed to accept booking"))
        }
    }
    
    override suspend fun rejectBooking(requestId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            firestore.collection(BOOKING_REQUESTS)
                .document(requestId)
                .update("status", BookingStatus.REJECTED.name)
                .await()
            
            Log.d(TAG, "Rejected booking $requestId")
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to reject booking", e)
            emit(Resource.Error(e.message ?: "Failed to reject booking"))
        }
    }
    
    override suspend fun updateBookingStatus(
        requestId: String,
        status: BookingStatus
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val updates = mutableMapOf<String, Any>(
                "status" to status.name
            )
            
            // Add timestamp based on status
            when (status) {
                BookingStatus.ARRIVED -> updates["arrivedAt"] = System.currentTimeMillis()
                BookingStatus.IN_PROGRESS -> updates["workStartedAt"] = System.currentTimeMillis()
                BookingStatus.COMPLETED -> updates["completedAt"] = System.currentTimeMillis()
                else -> {}
            }
            
            firestore.collection(BOOKING_REQUESTS)
                .document(requestId)
                .update(updates)
                .await()
            
            Log.d(TAG, "Updated booking $requestId status to ${status.name}")
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update booking status", e)
            emit(Resource.Error(e.message ?: "Failed to update status"))
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // OTP VERIFICATION
    // ═══════════════════════════════════════════════════════════════════
    
    override suspend fun verifyOtp(
        requestId: String,
        enteredOtp: String
    ): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        try {
            val doc = firestore.collection(BOOKING_REQUESTS)
                .document(requestId)
                .get()
                .await()
            
            if (!doc.exists()) {
                emit(Resource.Error("Booking not found"))
                return@flow
            }
            
            val storedOtp = doc.getString("otp") ?: ""
            
            if (storedOtp == enteredOtp) {
                // OTP matches - update verification status
                firestore.collection(BOOKING_REQUESTS)
                    .document(requestId)
                    .update(
                        mapOf(
                            "otpVerified" to true,
                            "status" to BookingStatus.IN_PROGRESS.name,
                            "workStartedAt" to System.currentTimeMillis()
                        )
                    )
                    .await()
                
                Log.d(TAG, "OTP verified for booking $requestId")
                emit(Resource.Success(true))
            } else {
                Log.d(TAG, "OTP mismatch for booking $requestId")
                emit(Resource.Success(false))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to verify OTP", e)
            emit(Resource.Error(e.message ?: "Failed to verify OTP"))
        }
    }
    
    override suspend fun startWork(requestId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            firestore.collection(BOOKING_REQUESTS)
                .document(requestId)
                .update(
                    mapOf(
                        "status" to BookingStatus.IN_PROGRESS.name,
                        "workStartedAt" to System.currentTimeMillis()
                    )
                )
                .await()
            
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to start work"))
        }
    }
    
    override suspend fun completeJob(requestId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            firestore.collection(BOOKING_REQUESTS)
                .document(requestId)
                .update(
                    mapOf(
                        "status" to BookingStatus.COMPLETED.name,
                        "completedAt" to System.currentTimeMillis()
                    )
                )
                .await()
            
            Log.d(TAG, "Completed job $requestId")
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to complete job"))
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // EARNINGS & HISTORY
    // ═══════════════════════════════════════════════════════════════════
    
    override fun getEarnings(workerId: String): Flow<Resource<EarningsSummary>> = flow {
        emit(Resource.Loading())
        try {
            // Get calendar instances for time ranges
            @Suppress("UNUSED_VARIABLE")
            val todayStart = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            
            val weekStart = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            
            val monthStart = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            
            // Fetch completed bookings for this worker
            val snapshot = firestore.collection(BOOKING_REQUESTS)
                .whereEqualTo("workerId", workerId)
                .whereEqualTo("status", BookingStatus.COMPLETED.name)
                .orderBy("completedAt", Query.Direction.DESCENDING)
                .get()
                .await()
            
            var todayEarnings = 0.0
            var todayJobs = 0
            var weekEarnings = 0.0
            var weekJobs = 0
            var monthEarnings = 0.0
            var monthJobs = 0
            var totalEarnings = 0.0
            var totalJobs = 0
            
            for (doc in snapshot.documents) {
                val completedAt = doc.getLong("completedAt") ?: continue
                val wage = doc.getDouble("estimatedWage") ?: 0.0
                
                totalEarnings += wage
                totalJobs++
                
                if (completedAt >= monthStart.timeInMillis) {
                    monthEarnings += wage
                    monthJobs++
                }
                
                if (completedAt >= weekStart.timeInMillis) {
                    weekEarnings += wage
                    weekJobs++
                }
                
                if (completedAt >= todayStart.timeInMillis) {
                    todayEarnings += wage
                    todayJobs++
                }
            }
            
            emit(Resource.Success(
                EarningsSummary(
                    todayEarnings = todayEarnings,
                    todayJobs = todayJobs,
                    weekEarnings = weekEarnings,
                    weekJobs = weekJobs,
                    monthEarnings = monthEarnings,
                    monthJobs = monthJobs,
                    totalEarnings = totalEarnings,
                    totalJobs = totalJobs
                )
            ))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get earnings", e)
            emit(Resource.Error(e.message ?: "Failed to get earnings"))
        }
    }
    
    override fun getJobHistory(
        workerId: String,
        limit: Int
    ): Flow<Resource<List<BookingRequest>>> = flow {
        emit(Resource.Loading())
        try {
            val snapshot = firestore.collection(BOOKING_REQUESTS)
                .whereEqualTo("workerId", workerId)
                .whereEqualTo("status", BookingStatus.COMPLETED.name)
                .orderBy("completedAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get()
                .await()
            
            val history = snapshot.documents.mapNotNull { doc ->
                parseBookingRequestFromSnapshot(doc.data ?: emptyMap(), doc.id)
            }
            
            emit(Resource.Success(history))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get job history", e)
            emit(Resource.Error(e.message ?: "Failed to get job history"))
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // HELPER FUNCTIONS
    // ═══════════════════════════════════════════════════════════════════
    
    @Suppress("UNCHECKED_CAST")
    private fun parseCompanionFromSnapshot(data: Map<String, Any>, id: String): WorkerCompanion {
        val locationData = (data["location"] as? Map<String, Any>) ?: emptyMap()
        
        return WorkerCompanion(
            companionId = id,
            contractorId = data["contractorId"] as? String ?: "",
            userId = data["userId"] as? String ?: "",
            name = data["name"] as? String ?: "",
            phone = data["phone"] as? String ?: "",
            // Use identifier field to store loginCode from worker_profiles
            identifier = data["loginCode"] as? String ?: data["identifier"] as? String ?: "",
            profilePhoto = data["photo"] as? String ?: data["profilePhoto"] as? String ?: "",
            dailyWage = (data["dailyWage"] as? Number)?.toDouble() ?: 500.0,
            location = Location(
                latitude = (locationData["latitude"] as? Number)?.toDouble() ?: 0.0,
                longitude = (locationData["longitude"] as? Number)?.toDouble() ?: 0.0,
                area = locationData["area"] as? String ?: "",
                city = locationData["city"] as? String ?: "",
                valid = locationData["valid"] as? Boolean ?: false
            ),
            availability = try {
                WorkerAvailability.valueOf(data["availability"] as? String ?: "OFFLINE")
            } catch (_: Exception) {
                WorkerAvailability.OFFLINE
            },
            skill = data["skill"] as? String ?: "HELPER",
            rating = (data["rating"] as? Number)?.toDouble() ?: 0.0,
            totalJobsCompleted = (data["totalJobsCompleted"] as? Number)?.toInt() ?: 0,
            totalReviews = (data["totalReviews"] as? Number)?.toInt() ?: 0,
            verified = data["verified"] as? Boolean ?: false,
            totalEarnings = (data["totalEarnings"] as? Number)?.toDouble() ?: 0.0
        )
    }
    
    @Suppress("UNCHECKED_CAST")
    private fun parseBookingRequestFromSnapshot(data: Map<String, Any>, id: String): BookingRequest {
        val locationData = (data["pickupLocation"] as? Map<String, Any>) ?: emptyMap()
        
        return BookingRequest(
            requestId = id,
            workerId = data["workerId"] as? String ?: "",
            customerId = data["customerId"] as? String ?: "",
            customerName = data["customerName"] as? String ?: "",
            customerPhone = data["customerPhone"] as? String ?: "",
            skill = data["skill"] as? String ?: "",
            pickupLocation = Location(
                latitude = (locationData["latitude"] as? Number)?.toDouble() ?: 0.0,
                longitude = (locationData["longitude"] as? Number)?.toDouble() ?: 0.0,
                area = locationData["area"] as? String ?: "",
                city = locationData["city"] as? String ?: ""
            ),
            address = data["address"] as? String ?: locationData["address"] as? String ?: "",
            status = try {
                BookingStatus.valueOf(data["status"] as? String ?: "PENDING")
            } catch (_: Exception) {
                BookingStatus.PENDING
            },
            otp = data["otp"] as? String,
            otpVerified = data["otpVerified"] as? Boolean ?: false,
            estimatedWage = (data["estimatedWage"] as? Number)?.toDouble() ?: 0.0,
            createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            acceptedAt = (data["acceptedAt"] as? Number)?.toLong(),
            arrivedAt = (data["arrivedAt"] as? Number)?.toLong(),
            workStartedAt = (data["workStartedAt"] as? Number)?.toLong(),
            completedAt = (data["completedAt"] as? Number)?.toLong()
        )
    }
}
