package com.relo.appie.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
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

class CompanionRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    @ApplicationContext private val context: Context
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
    
    override suspend fun checkIn(
        companionId: String,
        photoUri: String,
        latitude: Double,
        longitude: Double
    ): Flow<Resource<Long>> = flow {
        emit(Resource.Loading())
        
        try {
            val timestamp = System.currentTimeMillis()
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(java.util.Date())
            val formattedTime = java.text.SimpleDateFormat("hh:mm a", Locale.getDefault()).format(java.util.Date())
            
            android.util.Log.d("CompanionRepo", "🔍 checkIn called with companionId: $companionId")
            android.util.Log.d("CompanionRepo", "📷 Received photoUri: ${photoUri.take(100)}")
            android.util.Log.d("CompanionRepo", "📍 Received location: ($latitude, $longitude)")
            
            // CRITICAL FIX: Workers logged in via OTP are in 'workers' collection, not 'companions'
            // Try workers collection first (OTP login flow), then fallback to companions
            var contractorId = ""
            var companionName = "Companion"
            var dailyWage = 500.0
            var phone = ""
            var storedLat = 0.0
            var storedLon = 0.0
            
            // First try: workers collection (OTP login stores workerId here)
            val workerDoc = firestore.collection("workers")
                .document(companionId)
                .get()
                .await()
            
            if (workerDoc.exists()) {
                android.util.Log.d("CompanionRepo", "✅ Found worker in 'workers' collection")
                contractorId = workerDoc.getString("contractorId") ?: workerDoc.getString("userId") ?: ""
                companionName = workerDoc.getString("name") ?: "Companion"
                dailyWage = workerDoc.getDouble("dailyWage") ?: 500.0
                phone = workerDoc.getString("phone") ?: ""
                storedLat = workerDoc.getDouble("latitude") ?: 0.0
                storedLon = workerDoc.getDouble("longitude") ?: 0.0
            } else {
                // Fallback: companions collection (legacy or contractor-created companions)
                android.util.Log.d("CompanionRepo", "⚠️ Not found in 'workers', trying 'companions' collection")
                val companionDoc = firestore.collection(collection)
                    .document(companionId)
                    .get()
                    .await()
                
                if (companionDoc.exists()) {
                    android.util.Log.d("CompanionRepo", "✅ Found in 'companions' collection")
                    contractorId = companionDoc.getString("contractorId") ?: ""
                    companionName = companionDoc.getString("name") ?: "Companion"
                    dailyWage = companionDoc.getDouble("dailyWage") ?: 500.0
                    phone = companionDoc.getString("phone") ?: ""
                    storedLat = companionDoc.getDouble("latitude") ?: 0.0
                    storedLon = companionDoc.getDouble("longitude") ?: 0.0
                } else {
                    android.util.Log.e("CompanionRepo", "❌ Worker not found in either 'workers' or 'companions' collection!")
                }
            }
            
            android.util.Log.d("CompanionRepo", "📋 Worker details: name=$companionName, contractorId=$contractorId, wage=$dailyWage")
            
            // Use passed location, or fall back to saved location
            val lat = if (latitude != 0.0) latitude else storedLat
            val lon = if (longitude != 0.0) longitude else storedLon
            
            // Upload photo and get URL
            val checkInPhotoUrl = uploadPhoto(photoUri)
            val checkInAddress = getAddress(lat, lon)
            
            // Check if already checked in today (idempotent - one per day)
            val existingAttendance = firestore.collection("attendance")
                .whereEqualTo("workerId", companionId)
                .whereEqualTo("dateString", today)
                .get()
                .await()
            
            var attendanceId: String
            
            if (existingAttendance.isEmpty) {
                // Create attendance record
                val serverTimestamp = com.google.firebase.Timestamp.now()
                val attendanceDoc = hashMapOf(
                    "workerId" to companionId,
                    "companionId" to companionId,  // FCM Cloud Function expects this
                    "userId" to contractorId,
                    "contractorId" to contractorId,
                    "companionName" to companionName,
                    "projectId" to "",
                    "date" to serverTimestamp,
                    "dateString" to today,
                    "type" to "CHECKIN",  // FCM Cloud Function expects this for notifications
                    "status" to "CHECKED_IN",
                    "checkInTime" to serverTimestamp,
                    "checkOutTime" to null,
                    "dailyWage" to dailyWage,
                    "wageForDay" to 0.0,
                    "hoursWorked" to 0.0,
                    "attendanceType" to "",
                    "regularHours" to 0.0,
                    "overtimeHours" to 0.0,
                    // Location fields - IMPORTANT: Store with proper field names for model mapping
                    "latitude" to lat,
                    "longitude" to lon,
                    "checkInLatitude" to lat,
                    "checkInLongitude" to lon,
                    "checkInLocation" to hashMapOf("lat" to lat, "lon" to lon),
                    "checkInAddress" to checkInAddress,
                    // Initialize checkout location fields
                    "checkOutLatitude" to 0.0,
                    "checkOutLongitude" to 0.0,
                    "checkOutAddress" to "",
                    // Photo fields
                    "photoUrl" to checkInPhotoUrl,
                    "checkInPhotoUrl" to checkInPhotoUrl,
                    "checkOutPhotoUrl" to ""
                )
                val docRef = firestore.collection("attendance").add(attendanceDoc).await()
                attendanceId = docRef.id
                
                android.util.Log.d("CompanionRepo", "✅ Attendance CHECKED_IN for $companionName at $checkInAddress (${lat}, ${lon})")
            } else {
                attendanceId = existingAttendance.documents[0].id
                android.util.Log.d("CompanionRepo", "Attendance already exists for today, skipping")
            }
            
            // CRITICAL FIX: Update workers collection directly (where OTP workers are stored)
            // Also save location data for real-time map tracking
            val locationData = mapOf(
                "latitude" to lat,
                "longitude" to lon,
                "city" to checkInAddress.substringAfterLast(",").trim(),
                "area" to checkInAddress.substringBeforeLast(",").trim(),
                "updatedAt" to timestamp
            )
            
            try {
                firestore.collection("workers")
                    .document(companionId)
                    .update(mapOf(
                        "lastCheckIn" to timestamp,
                        "isCheckedIn" to true,
                        "location" to locationData
                    )).await()
                android.util.Log.d("CompanionRepo", "✅ Updated workers collection for check-in with location")
            } catch (e: Exception) {
                android.util.Log.w("CompanionRepo", "⚠️ Could not update workers doc: ${e.message}, trying companions")
                // Fallback: Update companions collection
                try {
                    firestore.collection(collection)
                        .document(companionId)
                        .update(mapOf(
                            "lastCheckIn" to timestamp,
                            "isCheckedIn" to true,
                            "location" to locationData
                        )).await()
                    android.util.Log.d("CompanionRepo", "✅ Updated companions collection for check-in with location")
                } catch (e2: Exception) {
                    android.util.Log.e("CompanionRepo", "❌ Could not update either collection for check-in: ${e2.message}")
                }
            }
            
            // Send notification ONLY if we created a NEW attendance record (not if it already existed)
            // IDEMPOTENCY: Use date-based notification ID - only one check-in notification per day per companion
            val notificationId = "checkin_${companionId}_${today}"
            
            if (contractorId.isNotEmpty() && existingAttendance.isEmpty) {
                // Only send notification if this is a NEW check-in (attendance didn't exist before)
                android.util.Log.d("CompanionRepo", "📤 Sending check-in notification to contractor: $contractorId")
                val notification = hashMapOf(
                    "type" to "CHECKIN",
                    "priority" to "high",
                    "title" to "✅ Check-In: $companionName",
                    "message" to "$companionName checked in at $formattedTime • $checkInAddress",
                    "read" to false,
                    "timestamp" to com.google.firebase.Timestamp.now(),
                    "attendanceId" to attendanceId,
                    "actionPayload" to hashMapOf(
                        "companionId" to companionId,
                        "companionName" to companionName,
                        "phone" to phone,
                        "attendanceId" to attendanceId,
                        "checkInTime" to timestamp.toString(),
                        "checkInTimeFormatted" to formattedTime,
                        "latitude" to lat.toString(),
                        "longitude" to lon.toString(),
                        "address" to checkInAddress,
                        "dailyWage" to dailyWage.toString(),
                        "photoUrl" to checkInPhotoUrl
                    )
                )
                try {
                    // Use document ID for idempotency - same ID = same notification (one per day)
                    firestore.collection("users")
                        .document(contractorId)
                        .collection("notifications")
                        .document(notificationId)
                        .set(notification)
                        .await()
                    android.util.Log.d("CompanionRepo", "✅ Check-in notification sent successfully!")
                } catch (e: Exception) {
                    android.util.Log.e("CompanionRepo", "⚠️ Failed to send notification: ${e.message}")
                }
            } else if (contractorId.isEmpty()) {
                android.util.Log.w("CompanionRepo", "⚠️ No contractorId - skipping notification")
            } else {
                android.util.Log.d("CompanionRepo", "⚠️ Attendance already existed - skipping duplicate notification")
            }
            
            android.util.Log.d("CompanionRepo", "🎉 CHECK-IN COMPLETE - returning success")
            emit(Resource.Success(timestamp))
        } catch (e: Exception) {
            android.util.Log.e("CompanionRepo", "Check-in failed: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to check in"))
        }
    }
    
    override suspend fun checkOut(
        companionId: String,
        photoUri: String,
        latitude: Double,
        longitude: Double
    ): Flow<Resource<Long>> = flow {
        emit(Resource.Loading())
        
        try {
            val timestamp = System.currentTimeMillis()
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(java.util.Date())
            
            android.util.Log.d("CompanionRepo", "🔴 checkOut called with companionId: $companionId")
            
            // Upload photo and get URL
            val checkOutPhotoUrl = uploadPhoto(photoUri)
            val checkOutAddress = getAddress(latitude, longitude)
            
            // CRITICAL FIX: Workers logged in via OTP are in 'workers' collection, not 'companions'
            // Try workers collection first (OTP login flow), then fallback to companions
            var contractorId = ""
            var companionName = "Companion"
            var dailyWage = 500.0
            var currentDays = 0L
            var currentEarnings = 0.0
            
            // First try: workers collection (OTP login stores workerId here)
            val workerDoc = firestore.collection("workers")
                .document(companionId)
                .get()
                .await()
            
            if (workerDoc.exists()) {
                android.util.Log.d("CompanionRepo", "✅ Found worker in 'workers' for checkout")
                contractorId = workerDoc.getString("contractorId") ?: workerDoc.getString("userId") ?: ""
                companionName = workerDoc.getString("name") ?: "Companion"
                dailyWage = workerDoc.getDouble("dailyWage") ?: 500.0
                currentDays = workerDoc.getLong("totalDaysWorked") ?: 0
                currentEarnings = workerDoc.getDouble("totalEarnings") ?: 0.0
            } else {
                // Fallback: companions collection
                android.util.Log.d("CompanionRepo", "⚠️ Not found in 'workers', trying 'companions' for checkout")
                val companionDoc = firestore.collection(collection)
                    .document(companionId)
                    .get()
                    .await()
                
                if (companionDoc.exists()) {
                    android.util.Log.d("CompanionRepo", "✅ Found in 'companions' for checkout")
                    contractorId = companionDoc.getString("contractorId") ?: ""
                    companionName = companionDoc.getString("name") ?: "Companion"
                    dailyWage = companionDoc.getDouble("dailyWage") ?: 500.0
                    currentDays = companionDoc.getLong("totalDaysWorked") ?: 0
                    currentEarnings = companionDoc.getDouble("totalEarnings") ?: 0.0
                } else {
                    android.util.Log.e("CompanionRepo", "❌ Worker not found in either collection for checkout!")
                }
            }
            
            // Step 1: Get today's attendance record and calculate hours
            val attendanceQuery = firestore.collection("attendance")
                .whereEqualTo("workerId", companionId)
                .whereEqualTo("dateString", today)
                .get()
                .await()
            
            var hoursWorked = 0.0
            var isFullDay = false
            var todayEarnings = 0.0
            
            if (!attendanceQuery.isEmpty) {
                val attendanceDoc = attendanceQuery.documents[0]
                val checkInTime = attendanceDoc.getTimestamp("checkInTime")
                val checkOutTime = com.google.firebase.Timestamp.now()
                @Suppress("UNUSED_VARIABLE") val checkInAddr = attendanceDoc.getString("checkInAddress") ?: ""
                
                // Calculate hours worked
                if (checkInTime != null) {
                    hoursWorked = (checkOutTime.seconds - checkInTime.seconds) / 3600.0
                }
                
                // Classify: >= 6 hours = FULL_DAY, < 6 hours = HALF_DAY
                isFullDay = hoursWorked >= 6.0
                val attendanceType = if (isFullDay) "FULL_DAY" else "HALF_DAY"
                todayEarnings = if (isFullDay) dailyWage else dailyWage / 2
                
                // Update attendance record with location
                firestore.collection("attendance")
                    .document(attendanceDoc.id)
                    .update(mapOf(
                        "checkOutTime" to checkOutTime,
                        "type" to "CHECKOUT",  // Update type for FCM Cloud Function
                        "status" to "CHECKED_OUT",
                        "attendanceType" to attendanceType,
                        "hoursWorked" to hoursWorked,
                        "wageForDay" to todayEarnings,
                        "checkOutPhotoUrl" to checkOutPhotoUrl,
                        "checkOutAddress" to checkOutAddress,
                        // IMPORTANT: Save checkout location coordinates
                        "checkOutLatitude" to latitude,
                        "checkOutLongitude" to longitude,
                        "checkOutLocation" to hashMapOf("lat" to latitude, "lon" to longitude)
                    )).await()
                    
                android.util.Log.d("CompanionRepo", "Attendance classified: $attendanceType, hours: $hoursWorked, location: ($latitude, $longitude)")
            }
            
            // Step 2: Update worker/companion with new totals
            val newDaysWorked = currentDays + 1
            val newTotalEarnings = currentEarnings + todayEarnings
            
            // CRITICAL FIX: Update workers collection directly (where OTP workers are stored)
            try {
                firestore.collection("workers")
                    .document(companionId)
                    .update(mapOf(
                        "lastCheckOut" to timestamp,
                        "isCheckedIn" to false,
                        "totalDaysWorked" to newDaysWorked,
                        "totalEarnings" to newTotalEarnings
                    )).await()
                android.util.Log.d("CompanionRepo", "✅ Updated workers collection for checkout")
            } catch (e: Exception) {
                android.util.Log.w("CompanionRepo", "⚠️ Could not update workers doc: ${e.message}, trying companions")
                // Fallback: Update companions collection
                try {
                    firestore.collection(collection)
                        .document(companionId)
                        .update(mapOf(
                            "lastCheckOut" to timestamp,
                            "isCheckedIn" to false,
                            "totalDaysWorked" to newDaysWorked,
                            "totalEarnings" to newTotalEarnings
                        )).await()
                    android.util.Log.d("CompanionRepo", "✅ Updated companions collection for checkout")
                } catch (e2: Exception) {
                    android.util.Log.e("CompanionRepo", "❌ Could not update either collection: ${e2.message}")
                }
            }
            
            // Step 4: Send check-out notification ONLY if attendance was actually updated
            // IDEMPOTENCY: Use date-based notification ID - only one check-out notification per day per companion
            val checkoutNotificationId = "checkout_${companionId}_${today}"
            val formattedTime = java.text.SimpleDateFormat("hh:mm a", Locale.getDefault()).format(java.util.Date())
            val classification = if (isFullDay) "FULL_DAY" else "HALF_DAY"
            val hoursFormatted = String.format("%.1f", hoursWorked)
            
            // Check if attendance record existed and was in CHECKED_IN status (not already CHECKED_OUT)
            val wasActuallyCheckedIn = !attendanceQuery.isEmpty && 
                attendanceQuery.documents[0].getString("status") == "CHECKED_IN"
            
            if (contractorId.isNotEmpty() && wasActuallyCheckedIn) {
                // Only send notification if this is a genuine new checkout (was checked in before)
                android.util.Log.d("CompanionRepo", "📤 Sending checkout notification to contractor: $contractorId")
                val notification = hashMapOf(
                    "type" to "CHECKOUT",
                    "priority" to "high",
                    "title" to "🏁 Check-Out: $companionName",
                    "message" to "$companionName completed $hoursFormatted hrs ($classification) - ₹${todayEarnings.toInt()}",
                    "read" to false,
                    "timestamp" to com.google.firebase.Timestamp.now(),
                    "actionPayload" to hashMapOf(
                        "companionId" to companionId,
                        "companionName" to companionName,
                        "checkOutTime" to timestamp.toString(),
                        "checkOutTimeFormatted" to formattedTime,
                        "hoursWorked" to hoursFormatted,
                        "classification" to classification,
                        "todayEarnings" to todayEarnings.toString(),
                        "daysWorked" to newDaysWorked.toString(),
                        "totalEarnings" to newTotalEarnings.toString(),
                        "dailyWage" to dailyWage.toString(),
                        "photoUrl" to checkOutPhotoUrl,
                        "address" to checkOutAddress
                    )
                )
                try {
                    // Use document ID for idempotency - same ID = same notification (one per day)
                    firestore.collection("users")
                        .document(contractorId)
                        .collection("notifications")
                        .document(checkoutNotificationId)
                        .set(notification)
                        .await()
                    android.util.Log.d("CompanionRepo", "✅ Checkout notification sent successfully!")
                } catch (e: Exception) {
                    android.util.Log.e("CompanionRepo", "⚠️ Failed to send checkout notification: ${e.message}")
                }
            } else if (contractorId.isEmpty()) {
                android.util.Log.w("CompanionRepo", "⚠️ No contractorId - skipping checkout notification")
            } else {
                android.util.Log.d("CompanionRepo", "⚠️ Already checked out or not checked in - skipping duplicate notification")
            }
            
            android.util.Log.d("CompanionRepo", "🎉 CHECK-OUT COMPLETE - returning success")
            emit(Resource.Success(timestamp))
        } catch (e: Exception) {
            android.util.Log.e("CompanionRepo", "Check-out failed: ${e.message}")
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

