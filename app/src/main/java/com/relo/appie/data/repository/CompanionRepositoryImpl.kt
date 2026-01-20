package com.relo.appie.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.relo.appie.data.attendance.AttendanceHelper
import com.relo.appie.domain.model.Companion
import com.relo.appie.domain.repository.CompanionRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import android.net.Uri
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * COMPANION REPOSITORY IMPLEMENTATION
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Handles all companion/worker operations including:
 * - CRUD operations for companions
 * - Check-in/Check-out with QUEUE-BASED processing (scalable)
 * - Photo uploads
 * - Location tracking
 * 
 * SCALABILITY NOTE:
 * Check-in/Check-out operations now use AttendanceHelper which provides:
 * - Offline-first storage (Room DB)
 * - Batch Firestore writes (attendance + notification in one transaction)
 * - Queue-based processing with retry
 * - Idempotency (one check-in/check-out per day per worker)
 * 
 * Backend devs: The queue system handles concurrent check-ins from millions
 * of users efficiently. Worker count bottom sheet reads from 'attendance'
 * collection which is updated by the queue processor.
 * ═══════════════════════════════════════════════════════════════════════════════
 */
class CompanionRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    @ApplicationContext private val context: Context,
    private val attendanceHelper: AttendanceHelper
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
    
    private suspend fun uploadPhoto(uriString: String): String {
        android.util.Log.d("CompanionRepo", "📷 uploadPhoto START with: ${uriString.take(100)}")
        
        if (uriString.isBlank()) {
            android.util.Log.w("CompanionRepo", "⚠️ Photo URI is BLANK - nothing to upload")
            return ""
        }
        if (uriString.startsWith("http")) {
            android.util.Log.d("CompanionRepo", "📷 Photo is already a URL, returning as-is")
            return uriString
        }
        
        return withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(uriString)
                android.util.Log.d("CompanionRepo", "📷 Parsed URI - scheme: ${uri.scheme}, path: ${uri.path}")
                
                // Read raw bytes based on URI type
                val photoBytes: ByteArray = when (uri.scheme) {
                    "file" -> {
                        val file = java.io.File(uri.path!!)
                        android.util.Log.d("CompanionRepo", "📁 File path: ${file.absolutePath}")
                        android.util.Log.d("CompanionRepo", "📁 File exists: ${file.exists()}, size: ${file.length()} bytes")
                        if (!file.exists()) {
                            android.util.Log.e("CompanionRepo", "❌ File does NOT exist!")
                            return@withContext ""
                        }
                        file.readBytes()
                    }
                    "content" -> {
                        android.util.Log.d("CompanionRepo", "📱 Opening content URI via ContentResolver")
                        val inputStream = context.contentResolver.openInputStream(uri)
                        if (inputStream == null) {
                            android.util.Log.e("CompanionRepo", "❌ ContentResolver returned null InputStream!")
                            return@withContext ""
                        }
                        val bytes = inputStream.readBytes()
                        inputStream.close()
                        android.util.Log.d("CompanionRepo", "📱 Read ${bytes.size} bytes from content URI")
                        bytes
                    }
                    else -> {
                        android.util.Log.e("CompanionRepo", "❌ Unknown URI scheme: ${uri.scheme}")
                        return@withContext ""
                    }
                }
                
                if (photoBytes.isEmpty()) {
                    android.util.Log.e("CompanionRepo", "❌ Photo bytes are EMPTY!")
                    return@withContext ""
                }
                
                android.util.Log.d("CompanionRepo", "📦 Photo size: ${photoBytes.size / 1024} KB")
                
                // Upload to Firebase Storage with retry
                val fileName = "attendance_photos/${System.currentTimeMillis()}_${java.util.UUID.randomUUID()}.jpg"
                val ref = storage.reference.child(fileName)
                android.util.Log.d("CompanionRepo", "📤 Uploading to Firebase Storage: ${ref.path}")
                
                // Retry logic for transient errors (like 412)
                var lastException: Exception? = null
                for (attempt in 1..3) {
                    try {
                        android.util.Log.d("CompanionRepo", "📤 Upload attempt $attempt/3...")
                        
                        // Use putBytes with metadata
                        val metadata = com.google.firebase.storage.StorageMetadata.Builder()
                            .setContentType("image/jpeg")
                            .build()
                        
                        val uploadTask = ref.putBytes(photoBytes, metadata)
                        uploadTask.await()
                        
                        android.util.Log.d("CompanionRepo", "📤 Upload complete, getting download URL...")
                        val downloadUrl = ref.downloadUrl.await().toString()
                        
                        android.util.Log.d("CompanionRepo", "✅ SUCCESS! Photo URL: ${downloadUrl.take(80)}...")
                        return@withContext downloadUrl
                        
                    } catch (e: com.google.firebase.storage.StorageException) {
                        lastException = e
                        val httpCode = e.httpResultCode
                        android.util.Log.e("CompanionRepo", "❌ Attempt $attempt failed: HTTP $httpCode - ${e.message}")
                        
                        // 412 = Service account issue - retry won't help, but let's try once more
                        // 401/403 = Auth issue
                        // Other codes might be transient
                        if (attempt < 3) {
                            val delay = attempt * 1000L // 1s, 2s delays
                            android.util.Log.d("CompanionRepo", "⏳ Retrying in ${delay}ms...")
                            kotlinx.coroutines.delay(delay)
                        }
                    } catch (e: Exception) {
                        lastException = e
                        android.util.Log.e("CompanionRepo", "❌ Attempt $attempt failed: ${e.javaClass.simpleName}: ${e.message}")
                        if (attempt < 3) {
                            val delay = attempt * 1000L
                            android.util.Log.d("CompanionRepo", "⏳ Retrying in ${delay}ms...")
                            kotlinx.coroutines.delay(delay)
                        }
                    }
                }
                
                // All retries failed
                android.util.Log.e("CompanionRepo", "❌ UPLOAD FAILED after 3 attempts: ${lastException?.message}")
                android.util.Log.e("CompanionRepo", "⚠️ Firebase Storage 412 error = Service account permissions issue!")
                android.util.Log.e("CompanionRepo", "⚠️ Fix: Go to Firebase Console → Storage → Re-link bucket or fix service account permissions")
                lastException?.printStackTrace()
                ""
                
            } catch (e: Exception) {
                android.util.Log.e("CompanionRepo", "❌ UPLOAD FAILED: ${e.javaClass.simpleName}: ${e.message}")
                e.printStackTrace()
                ""
            }
        }
    }

    private suspend fun getAddress(lat: Double, lon: Double): String {
        if (lat == 0.0 && lon == 0.0) return ""
        return withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                // Using generic catch for API differences
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(lat, lon, 1)
                if (!addresses.isNullOrEmpty()) {
                    val address = addresses[0]
                    val sb = StringBuilder()
                    // Prioritize specific location details
                    if (address.featureName != null && address.featureName != address.subLocality) {
                        sb.append(address.featureName).append(", ")
                    }
                    if (address.subLocality != null) {
                        sb.append(address.subLocality).append(", ")
                    } else if (address.thoroughfare != null) {
                         sb.append(address.thoroughfare).append(", ")
                    }
                    if (address.locality != null) sb.append(address.locality)
                    
                    val result = sb.toString().trimEnd(',', ' ')
                    if (result.isEmpty()) "Unknown Location" else result
                } else {
                    ""
                }
            } catch (e: Exception) {
                android.util.Log.e("CompanionRepo", "Geocoding failed: ${e.message}")
                ""
            }
        }
    }
    
    /**
     * ═══════════════════════════════════════════════════════════════════════════
     * CHECK-IN - Queue-Based Implementation for Scalability
     * ═══════════════════════════════════════════════════════════════════════════
     * 
     * FLOW:
     * 1. User clicks check-in → AttendanceHelper queues the request
     * 2. Returns immediately with optimistic success (offline-first)
     * 3. Queue processor handles:
     *    - Photo upload to Firebase Storage
     *    - Batch write: attendance + notification + worker update
     *    - Retry with exponential backoff if fails
     * 
     * BENEFITS:
     * - Works offline (stores in Room DB first)
     * - Handles concurrent check-ins from millions of users
     * - Batch writes reduce Firestore costs
     * - Idempotent (one check-in per worker per day)
     * 
     * Backend devs: The 'attendance' collection is updated by the queue processor.
     * Worker count bottom sheet queries this collection - no changes needed there.
     * ═══════════════════════════════════════════════════════════════════════════
     */
    override suspend fun checkIn(
        companionId: String,
        photoUri: String,
        latitude: Double,
        longitude: Double
    ): Flow<Resource<Long>> = flow {
        emit(Resource.Loading())
        
        try {
            android.util.Log.d("CompanionRepo", "═══════════════════════════════════════")
            android.util.Log.d("CompanionRepo", "📥 CHECK-IN via Queue System")
            android.util.Log.d("CompanionRepo", "═══════════════════════════════════════")
            android.util.Log.d("CompanionRepo", "CompanionId: $companionId")
            android.util.Log.d("CompanionRepo", "Location: ($latitude, $longitude)")
            
            // Use AttendanceHelper for queue-based processing
            val result = attendanceHelper.queueCheckIn(
                companionId = companionId,
                photoUri = photoUri,
                latitude = latitude,
                longitude = longitude
            )
            
            if (result.success) {
                android.util.Log.d("CompanionRepo", "✅ Check-in queued successfully: ${result.queueId}")
                android.util.Log.d("CompanionRepo", "📝 Message: ${result.message}")
                emit(Resource.Success(result.timestamp))
            } else {
                android.util.Log.e("CompanionRepo", "❌ Check-in queue failed: ${result.message}")
                emit(Resource.Error(result.message))
            }
        } catch (e: Exception) {
            android.util.Log.e("CompanionRepo", "❌ Check-in exception: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to check in"))
        }
    }
    
    /**
     * ═══════════════════════════════════════════════════════════════════════════
     * CHECK-OUT - Queue-Based Implementation for Scalability
     * ═══════════════════════════════════════════════════════════════════════════
     * 
     * FLOW:
     * 1. User clicks check-out → AttendanceHelper queues the request
     * 2. Returns immediately with optimistic success (offline-first)
     * 3. Queue processor handles:
     *    - Photo upload to Firebase Storage
     *    - Hours calculation and classification (FULL_DAY/HALF_DAY)
     *    - Batch write: attendance update + notification + worker update
     *    - Retry with exponential backoff if fails
     * 
     * BENEFITS:
     * - Works offline (stores in Room DB first)
     * - Handles concurrent check-outs from millions of users
     * - Batch writes reduce Firestore costs
     * - Idempotent (one check-out per worker per day)
     * 
     * Backend devs: The 'attendance' collection is updated by the queue processor.
     * Worker count bottom sheet queries this collection - no changes needed there.
     * ═══════════════════════════════════════════════════════════════════════════
     */
    override suspend fun checkOut(
        companionId: String,
        photoUri: String,
        latitude: Double,
        longitude: Double
    ): Flow<Resource<Long>> = flow {
        emit(Resource.Loading())
        
        try {
            android.util.Log.d("CompanionRepo", "═══════════════════════════════════════")
            android.util.Log.d("CompanionRepo", "📤 CHECK-OUT via Queue System")
            android.util.Log.d("CompanionRepo", "═══════════════════════════════════════")
            android.util.Log.d("CompanionRepo", "CompanionId: $companionId")
            android.util.Log.d("CompanionRepo", "Location: ($latitude, $longitude)")
            
            // Use AttendanceHelper for queue-based processing
            val result = attendanceHelper.queueCheckOut(
                companionId = companionId,
                photoUri = photoUri,
                latitude = latitude,
                longitude = longitude
            )
            
            if (result.success) {
                android.util.Log.d("CompanionRepo", "✅ Check-out queued successfully: ${result.queueId}")
                android.util.Log.d("CompanionRepo", "📝 Message: ${result.message}")
                emit(Resource.Success(result.timestamp))
            } else {
                android.util.Log.e("CompanionRepo", "❌ Check-out queue failed: ${result.message}")
                emit(Resource.Error(result.message))
            }
        } catch (e: Exception) {
            android.util.Log.e("CompanionRepo", "❌ Check-out exception: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to check out"))
        }
    }
    
    /**
     * Remove companion from manager's team
     * Deletes companion from both 'companions' and 'workers' collections
     */
    override suspend fun removeCompanion(companionId: String, contractorId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        
        try {
            android.util.Log.d("CompanionRepo", "🗑️ Removing companion: $companionId for contractor: $contractorId")
            
            // Verify the companion belongs to this contractor before deletion
            var deleted = false
            
            // Try to delete from companions collection
            try {
                val companionDoc = firestore.collection(collection)
                    .document(companionId)
                    .get()
                    .await()
                
                if (companionDoc.exists()) {
                    val docContractorId = companionDoc.getString("contractorId") ?: ""
                    if (docContractorId == contractorId) {
                        companionDoc.reference.delete().await()
                        android.util.Log.d("CompanionRepo", "✅ Deleted from companions collection")
                        deleted = true
                    } else {
                        android.util.Log.w("CompanionRepo", "⚠️ Companion belongs to different contractor")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("CompanionRepo", "⚠️ Error deleting from companions: ${e.message}")
            }
            
            // Try to delete from workers collection (OTP-based companions)
            try {
                val workerDoc = firestore.collection("workers")
                    .document(companionId)
                    .get()
                    .await()
                
                if (workerDoc.exists()) {
                    val docContractorId = workerDoc.getString("contractorId") ?: ""
                    if (docContractorId == contractorId) {
                        workerDoc.reference.delete().await()
                        android.util.Log.d("CompanionRepo", "✅ Deleted from workers collection")
                        deleted = true
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("CompanionRepo", "⚠️ Error deleting from workers: ${e.message}")
            }
            
            // Also delete related attendance records (optional - keep for audit trail)
            // Uncomment below if you want to delete attendance history too
            /*
            try {
                val attendanceRecords = firestore.collection("attendance")
                    .whereEqualTo("companionId", companionId)
                    .whereEqualTo("contractorId", contractorId)
                    .get()
                    .await()
                
                attendanceRecords.documents.forEach { doc ->
                    doc.reference.delete().await()
                }
                android.util.Log.d("CompanionRepo", "✅ Deleted ${attendanceRecords.size()} attendance records")
            } catch (e: Exception) {
                android.util.Log.w("CompanionRepo", "⚠️ Error deleting attendance: ${e.message}")
            }
            */
            
            if (deleted) {
                android.util.Log.d("CompanionRepo", "🎉 Companion removed successfully")
                emit(Resource.Success(Unit))
            } else {
                emit(Resource.Error("Companion not found or doesn't belong to you"))
            }
            
        } catch (e: Exception) {
            android.util.Log.e("CompanionRepo", "❌ Remove companion failed: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to remove companion"))
        }
    }
}

