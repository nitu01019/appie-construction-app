package com.relo.appie.data.repository

import android.content.Context
import android.net.Uri
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.SkillCategory
import com.relo.appie.domain.model.worker.*
import com.relo.appie.domain.repository.WorkerNetworkRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of WorkerNetworkRepository
 * Uses Firestore for all data operations
 */
@Singleton
class WorkerNetworkRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    @ApplicationContext private val context: Context
) : WorkerNetworkRepository {
    
    companion object {
        private const val WORKER_PROFILES = "worker_profiles"
        private const val WORK_INSTANCES = "work_instances"
        private const val WORKER_REVIEWS = "worker_reviews"
    }
    
    // ═══════════════════════════════════════════════════════════════
    // WORKER PROFILE
    // ═══════════════════════════════════════════════════════════════
    
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override suspend fun saveWorkerProfile(profile: WorkerProfile): Resource<WorkerProfile> {
        return try {
            android.util.Log.d("WorkerRepo", "📝 Starting profile save for: ${profile.name}")
            android.util.Log.d("WorkerRepo", "📷 Original photo URI: ${profile.photo.take(100)}")
            
            // Step 1: Upload photo if it's a local URI
            val photoUrl = if (profile.photo.isNotBlank() && !profile.photo.startsWith("http")) {
                android.util.Log.d("WorkerRepo", "📷 Photo is local URI, uploading to Firebase Storage...")
                val uploadedUrl = uploadWorkerPhoto(profile.photo)
                if (uploadedUrl.isNotBlank()) {
                    android.util.Log.d("WorkerRepo", "✅ Photo uploaded successfully!")
                    uploadedUrl
                } else {
                    android.util.Log.w("WorkerRepo", "⚠️ Photo upload failed, keeping original URI")
                    profile.photo // Keep original if upload fails
                }
            } else {
                android.util.Log.d("WorkerRepo", "📷 Photo is already a URL or empty")
                profile.photo
            }
            
            android.util.Log.d("WorkerRepo", "📷 Final photo URL to save: ${photoUrl.take(100)}")
            
            val docRef = if (profile.workerId.isBlank()) {
                firestore.collection(WORKER_PROFILES).document()
            } else {
                firestore.collection(WORKER_PROFILES).document(profile.workerId)
            }
            
            // Step 2: Save profile with uploaded photo URL
            val updatedProfile = profile.copy(
                workerId = docRef.id,
                photo = photoUrl
            )
            
            // Use callback-based approach for better offline handling
            kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
                var hasResumed = false
                
                docRef.set(updatedProfile)
                    .addOnSuccessListener {
                        android.util.Log.d("WorkerRepo", "✅ Profile saved successfully: ${updatedProfile.workerId}")
                        if (!hasResumed && continuation.isActive) {
                            hasResumed = true
                            continuation.resume(Resource.Success(updatedProfile)) {}
                        }
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("WorkerRepo", "❌ Profile save failed: ${e.message}")
                        if (!hasResumed && continuation.isActive) {
                            hasResumed = true
                            continuation.resume(Resource.Error(e.message ?: "Failed to save profile")) {}
                        }
                    }
                
                // Timeout fallback using Handler (no coroutine needed)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    if (!hasResumed && continuation.isActive) {
                        hasResumed = true
                        android.util.Log.w("WorkerRepo", "⚠️ Save pending (may complete when online)")
                        // Still return success - Firestore will sync when online
                        continuation.resume(Resource.Success(updatedProfile)) {}
                    }
                }, 10000)
            }
        } catch (e: Exception) {
            android.util.Log.e("WorkerRepo", "❌ Profile save exception: ${e.message}")
            Resource.Error(e.message ?: "Failed to save profile")
        }
    }
    /**
     * Upload worker photo to Firebase Storage
     * Returns the download URL or empty string on failure
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private suspend fun uploadWorkerPhoto(uriString: String): String {
        android.util.Log.d("WorkerRepo", "🚀 uploadWorkerPhoto called with: ${uriString.take(80)}")
        
        if (uriString.isBlank()) {
            android.util.Log.e("WorkerRepo", "❌ URI is blank!")
            return ""
        }
        if (uriString.startsWith("http")) {
            android.util.Log.d("WorkerRepo", "✅ Already HTTP URL, returning as-is")
            return uriString
        }
        
        return withContext(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "📷 Starting photo upload...", android.widget.Toast.LENGTH_SHORT).show()
                }
                
                val uri = Uri.parse(uriString)
                android.util.Log.d("WorkerRepo", "📷 Step 1: Parsed URI - scheme: ${uri.scheme}")
                
                // Use putFile directly with URI - more reliable than putBytes
                val fileName = "worker_photos/${System.currentTimeMillis()}_${java.util.UUID.randomUUID()}.jpg"
                android.util.Log.d("WorkerRepo", "📷 Step 2: Target path: $fileName")
                android.util.Log.d("WorkerRepo", "📷 Step 2b: Storage bucket: ${storage.reference.bucket}")
                
                val ref = storage.reference.child(fileName)
                
                android.util.Log.d("WorkerRepo", "📷 Step 3: Starting upload with putFile (no metadata)...")
                
                // Use putFile directly - simpler without metadata
                val uploadResult = kotlinx.coroutines.suspendCancellableCoroutine<String> { continuation ->
                    ref.putFile(uri)
                        .addOnSuccessListener { _ ->
                            android.util.Log.d("WorkerRepo", "📷 Step 4: Upload success! Getting URL...")
                            
                            ref.downloadUrl
                                .addOnSuccessListener { downloadUri ->
                                    val url = downloadUri.toString()
                                    android.util.Log.d("WorkerRepo", "✅ Step 5: Got URL: ${url.take(80)}")
                                    if (continuation.isActive) {
                                        continuation.resume(url) {}
                                    }
                                }
                                .addOnFailureListener { urlError ->
                                    android.util.Log.e("WorkerRepo", "❌ Failed to get URL: ${urlError.message}")
                                    if (continuation.isActive) {
                                        continuation.resume("") {}
                                    }
                                }
                        }
                        .addOnFailureListener { uploadError ->
                            android.util.Log.e("WorkerRepo", "❌ Upload failed!")
                            android.util.Log.e("WorkerRepo", "   Type: ${uploadError.javaClass.name}")
                            android.util.Log.e("WorkerRepo", "   Message: ${uploadError.message}")
                            
                            if (uploadError is com.google.firebase.storage.StorageException) {
                                android.util.Log.e("WorkerRepo", "   Error code: ${uploadError.errorCode}")
                                android.util.Log.e("WorkerRepo", "   HTTP code: ${uploadError.httpResultCode}")
                                android.util.Log.e("WorkerRepo", "   Cause: ${uploadError.cause?.message}")
                            }
                            
                            uploadError.printStackTrace()
                            if (continuation.isActive) {
                                continuation.resume("") {}
                            }
                        }
                        .addOnProgressListener { snapshot ->
                            val progress = (100.0 * snapshot.bytesTransferred / snapshot.totalByteCount).toInt()
                            android.util.Log.d("WorkerRepo", "📤 Upload progress: $progress%")
                        }
                }
                
                if (uploadResult.isNotBlank()) {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "✅ Photo uploaded!", android.widget.Toast.LENGTH_SHORT).show()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "❌ Upload failed - check Logcat", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
                
                uploadResult
                
            } catch (e: Exception) {
                android.util.Log.e("WorkerRepo", "❌ UPLOAD EXCEPTION: ${e.javaClass.simpleName}: ${e.message}")
                e.printStackTrace()
                
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "❌ Error: ${e.message?.take(80)}", android.widget.Toast.LENGTH_LONG).show()
                }
                ""
            }
        }
    }
    
    override suspend fun getWorkerProfile(workerId: String): Resource<WorkerProfile> {
        return try {
            val doc = firestore.collection(WORKER_PROFILES)
                .document(workerId)
                .get()
                .await()
            
            val profile = doc.toObject(WorkerProfile::class.java)
            if (profile != null) {
                Resource.Success(profile)
            } else {
                Resource.Error("Profile not found")
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to get profile")
        }
    }
    
    override suspend fun getWorkerProfileByPhone(phone: String): Resource<WorkerProfile> {
        return try {
            val snapshot = firestore.collection(WORKER_PROFILES)
                .whereEqualTo("phone", phone)
                .limit(1)
                .get()
                .await()
            
            val profile = snapshot.documents.firstOrNull()?.toObject(WorkerProfile::class.java)
            if (profile != null) {
                Resource.Success(profile)
            } else {
                Resource.Error("Profile not found")
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to get profile")
        }
    }
    
    override suspend fun updateAvailability(
        workerId: String, 
        availability: AvailabilityStatus
    ): Resource<Unit> {
        return try {
            firestore.collection(WORKER_PROFILES)
                .document(workerId)
                .update("availability", availability.name)
                .await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to update availability")
        }
    }
    
    // ═══════════════════════════════════════════════════════════════
    // WORKER DISCOVERY
    // ═══════════════════════════════════════════════════════════════
    
    override fun findWorkers(
        skill: SkillCategory?,
        location: Location?,
        availableOnly: Boolean
    ): Flow<Resource<List<WorkerProfile>>> = callbackFlow {
        var query: Query = firestore.collection(WORKER_PROFILES)
        
        // Filter by availability
        if (availableOnly) {
            query = query.whereEqualTo("availability", AvailabilityStatus.AVAILABLE.name)
        }
        
        // Filter by skill if provided
        if (skill != null) {
            query = query.whereEqualTo("skill", skill.name)
        }
        
        // Order by rating
        query = query.orderBy("rating", Query.Direction.DESCENDING)
        
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(Resource.Error(error.message ?: "Failed to find workers"))
                return@addSnapshotListener
            }
            
            val workers = snapshot?.documents?.mapNotNull {
                it.toObject(WorkerProfile::class.java)
            } ?: emptyList()
            
            // Filter by location city if provided (in-memory, simple for MVP)
            val filtered = if (location?.city?.isNotBlank() == true) {
                workers.filter { it.location.city.equals(location.city, ignoreCase = true) }
            } else {
                workers
            }
            
            trySend(Resource.Success(filtered))
        }
        
        awaitClose { listener.remove() }
    }
    
    override fun getTopRatedWorkers(limit: Int): Flow<Resource<List<WorkerProfile>>> = callbackFlow {
        // Simple query without compound index requirement
        val listener = firestore.collection(WORKER_PROFILES)
            .limit(50) // Fetch more, filter in-memory
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("WorkerNetwork", "Error fetching workers: ${error.message}")
                    trySend(Resource.Error(error.message ?: "Failed to get workers"))
                    return@addSnapshotListener
                }
                
                val allWorkers = snapshot?.documents?.mapNotNull {
                    try {
                        it.toObject(WorkerProfile::class.java)
                    } catch (e: Exception) {
                        android.util.Log.e("WorkerNetwork", "Error parsing worker: ${e.message}")
                        null
                    }
                } ?: emptyList()
                
                // Sort by rating in-memory, show all workers (regardless of availability)
                val sortedWorkers = allWorkers
                    .sortedByDescending { it.rating }
                    .take(limit)
                
                android.util.Log.d("WorkerNetwork", "Loaded ${sortedWorkers.size} workers")
                trySend(Resource.Success(sortedWorkers))
            }
        
        awaitClose { listener.remove() }
    }
    
    // ═══════════════════════════════════════════════════════════════
    // WORK INSTANCES
    // ═══════════════════════════════════════════════════════════════
    
    override suspend fun createWorkRequest(workInstance: WorkInstance): Resource<WorkInstance> {
        return try {
            val docRef = firestore.collection(WORK_INSTANCES).document()
            val savedInstance = workInstance.copy(
                workId = docRef.id,
                status = WorkStatus.PENDING
            )
            docRef.set(savedInstance).await()
            Resource.Success(savedInstance)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to create work request")
        }
    }
    
    override suspend fun respondToWorkRequest(
        workId: String, 
        accepted: Boolean
    ): Resource<WorkInstance> {
        return try {
            val newStatus = if (accepted) WorkStatus.ACCEPTED else WorkStatus.DECLINED
            
            firestore.collection(WORK_INSTANCES)
                .document(workId)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "acceptedAt" to com.google.firebase.Timestamp.now()
                    )
                )
                .await()
            
            // Fetch updated instance
            val doc = firestore.collection(WORK_INSTANCES).document(workId).get().await()
            val instance = doc.toObject(WorkInstance::class.java)
            if (instance != null) {
                Resource.Success(instance)
            } else {
                Resource.Error("Work instance not found")
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to respond to request")
        }
    }
    
    override suspend fun completeWork(workId: String): Resource<WorkInstance> {
        return try {
            firestore.collection(WORK_INSTANCES)
                .document(workId)
                .update(
                    mapOf(
                        "status" to WorkStatus.COMPLETED.name,
                        "completedAt" to com.google.firebase.Timestamp.now()
                    )
                )
                .await()
            
            val doc = firestore.collection(WORK_INSTANCES).document(workId).get().await()
            val instance = doc.toObject(WorkInstance::class.java)
            if (instance != null) {
                Resource.Success(instance)
            } else {
                Resource.Error("Work instance not found")
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to complete work")
        }
    }
    
    override fun getWorkerWorkRequests(workerId: String): Flow<Resource<List<WorkInstance>>> = callbackFlow {
        val listener = firestore.collection(WORK_INSTANCES)
            .whereEqualTo("workerId", workerId)
            .whereEqualTo("status", WorkStatus.PENDING.name)
            .orderBy("requestedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Failed to get requests"))
                    return@addSnapshotListener
                }
                
                val requests = snapshot?.documents?.mapNotNull {
                    it.toObject(WorkInstance::class.java)
                } ?: emptyList()
                
                trySend(Resource.Success(requests))
            }
        
        awaitClose { listener.remove() }
    }
    
    override fun getWorkerWorkHistory(workerId: String): Flow<Resource<List<WorkInstance>>> = callbackFlow {
        val listener = firestore.collection(WORK_INSTANCES)
            .whereEqualTo("workerId", workerId)
            .orderBy("requestedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Failed to get history"))
                    return@addSnapshotListener
                }
                
                val requests = snapshot?.documents?.mapNotNull {
                    it.toObject(WorkInstance::class.java)
                } ?: emptyList()
                
                trySend(Resource.Success(requests))
            }
        
        awaitClose { listener.remove() }
    }
    
    override fun getHirerWorkRequests(hirerId: String): Flow<Resource<List<WorkInstance>>> = callbackFlow {
        val listener = firestore.collection(WORK_INSTANCES)
            .whereEqualTo("hirerId", hirerId)
            .orderBy("requestedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Failed to get requests"))
                    return@addSnapshotListener
                }
                
                val requests = snapshot?.documents?.mapNotNull {
                    it.toObject(WorkInstance::class.java)
                } ?: emptyList()
                
                trySend(Resource.Success(requests))
            }
        
        awaitClose { listener.remove() }
    }
    
    // ═══════════════════════════════════════════════════════════════
    // REVIEWS
    // ═══════════════════════════════════════════════════════════════
    
    override suspend fun submitReview(review: WorkerReview): Resource<WorkerReview> {
        return try {
            // Verify work is completed and not already reviewed
            val workDoc = firestore.collection(WORK_INSTANCES).document(review.workId).get().await()
            val work = workDoc.toObject(WorkInstance::class.java)
            
            if (work == null) {
                return Resource.Error("Work instance not found")
            }
            if (work.status != WorkStatus.COMPLETED) {
                return Resource.Error("Work must be completed before review")
            }
            if (work.hasReview) {
                return Resource.Error("Work has already been reviewed")
            }
            
            // Save review
            val docRef = firestore.collection(WORKER_REVIEWS).document()
            val savedReview = review.copy(reviewId = docRef.id)
            docRef.set(savedReview).await()
            
            // Mark work as reviewed
            firestore.collection(WORK_INSTANCES)
                .document(review.workId)
                .update("hasReview", true)
                .await()
            
            // Update worker's average rating
            updateWorkerRating(review.workerId)
            
            Resource.Success(savedReview)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to submit review")
        }
    }
    
    private suspend fun updateWorkerRating(workerId: String) {
        try {
            val reviews = firestore.collection(WORKER_REVIEWS)
                .whereEqualTo("workerId", workerId)
                .get()
                .await()
            
            if (reviews.isEmpty) return
            
            val allReviews = reviews.documents.mapNotNull { 
                it.toObject(WorkerReview::class.java) 
            }
            
            val avgRating = allReviews.map { it.rating }.average()
            val totalReviews = allReviews.size
            val totalJobs = firestore.collection(WORK_INSTANCES)
                .whereEqualTo("workerId", workerId)
                .whereEqualTo("status", WorkStatus.COMPLETED.name)
                .get()
                .await()
                .size()
            
            firestore.collection(WORKER_PROFILES)
                .document(workerId)
                .update(
                    mapOf(
                        "rating" to avgRating,
                        "totalReviews" to totalReviews,
                        "totalJobsCompleted" to totalJobs
                    )
                )
                .await()
        } catch (e: Exception) {
            // Log but don't fail the review submission
            android.util.Log.e("WorkerNetwork", "Failed to update rating: ${e.message}")
        }
    }
    
    override fun getWorkerReviews(workerId: String): Flow<Resource<List<WorkerReview>>> = callbackFlow {
        val listener = firestore.collection(WORKER_REVIEWS)
            .whereEqualTo("workerId", workerId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Failed to get reviews"))
                    return@addSnapshotListener
                }
                
                val reviews = snapshot?.documents?.mapNotNull {
                    it.toObject(WorkerReview::class.java)
                } ?: emptyList()
                
                trySend(Resource.Success(reviews))
            }
        
        awaitClose { listener.remove() }
    }
    
    override suspend fun hasReview(workId: String): Boolean {
        return try {
            val snapshot = firestore.collection(WORKER_REVIEWS)
                .whereEqualTo("workId", workId)
                .limit(1)
                .get()
                .await()
            
            !snapshot.isEmpty
        } catch (e: Exception) {
            false
        }
    }
}
