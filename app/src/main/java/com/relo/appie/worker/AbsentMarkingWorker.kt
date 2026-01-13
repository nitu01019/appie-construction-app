package com.relo.appie.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * End-of-day worker that marks companions as ABSENT if they didn't check in.
 * 
 * Runs at 11:59 PM daily to ensure accurate attendance records.
 * Creates attendance records with status=ABSENT and wageForDay=0 for workers
 * who didn't check in that day.
 * 
 * SCALABILITY: Optimized for millions of users using batch queries
 * - Uses single query to get all attendance records for today
 * - Uses single query to get all workers
 * - Processes in-memory using Sets for O(1) lookups
 * - Reduces Firestore reads from O(N*M) to O(N + M + 1)
 * 
 * Backend devs: This is scalable because:
 * 1. Only 2 Firestore queries regardless of user count
 * 2. In-memory Set operations are O(1)
 * 3. Batch writes for creating absent records
 */
@HiltWorker
class AbsentMarkingWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val firestore: FirebaseFirestore
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val WORK_NAME = "absent_marking_work"
        private const val TAG = "AbsentMarkingWorker"
        private const val BATCH_SIZE = 500 // Firestore batch write limit
    }

    override suspend fun doWork(): Result {
        return try {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            if (com.relo.appie.BuildConfig.DEBUG) {
                android.util.Log.d(TAG, "Starting ABSENT marking for date: $today")
            }
            
            // OPTIMIZATION: Single query to get ALL attendance records for today
            // This replaces N*M queries with just 1 query
            val allTodayAttendance = firestore.collection("attendance")
                .whereEqualTo("dateString", today)
                .get()
                .await()
            
            // Build a Set of workerIds who have attendance today (O(1) lookup)
            val workersWithAttendance = allTodayAttendance.documents
                .mapNotNull { it.getString("workerId") }
                .toSet()
            
            if (com.relo.appie.BuildConfig.DEBUG) {
                android.util.Log.d(TAG, "Found ${workersWithAttendance.size} workers with attendance today")
            }
            
            // OPTIMIZATION: Single query to get ALL workers
            val allWorkersSnapshot = firestore.collection("workers")
                .get()
                .await()
            
            // Find workers WITHOUT attendance and batch create absent records
            val workersToMarkAbsent = allWorkersSnapshot.documents.filter { workerDoc ->
                val workerId = workerDoc.getString("workerId") ?: workerDoc.id
                !workersWithAttendance.contains(workerId)
            }
            
            if (com.relo.appie.BuildConfig.DEBUG) {
                android.util.Log.d(TAG, "Marking ${workersToMarkAbsent.size} workers as ABSENT")
            }
            
            // OPTIMIZATION: Batch write absent records (max 500 per batch)
            workersToMarkAbsent.chunked(BATCH_SIZE).forEach { batch ->
                val writeBatch = firestore.batch()
                
                batch.forEach { workerDoc ->
                    val workerId = workerDoc.getString("workerId") ?: workerDoc.id
                    val workerName = workerDoc.getString("name") ?: "Unknown"
                    val contractorId = workerDoc.getString("contractorId") ?: ""
                    val dailyWage = workerDoc.getDouble("dailyWage") ?: 0.0
                    
                    val absentRecord = createAbsentRecordData(workerId, workerName, contractorId, dailyWage, today)
                    val newDocRef = firestore.collection("attendance").document()
                    writeBatch.set(newDocRef, absentRecord)
                }
                
                writeBatch.commit().await()
            }
            
            if (com.relo.appie.BuildConfig.DEBUG) {
                android.util.Log.d(TAG, "ABSENT marking completed for $today")
            }
            Result.success()
        } catch (e: Exception) {
            if (com.relo.appie.BuildConfig.DEBUG) {
                android.util.Log.e(TAG, "ABSENT marking failed: ${e.message}")
            }
            Result.retry()
        }
    }
    
    /**
     * Creates absent record data map (doesn't write to Firestore)
     * Used for batch operations
     */
    private fun createAbsentRecordData(
        workerId: String,
        workerName: String,
        contractorId: String,
        dailyWage: Double,
        dateString: String
    ): Map<String, Any?> {
        return hashMapOf(
            "workerId" to workerId,
            "userId" to contractorId,
            "contractorId" to contractorId,
            "companionName" to workerName,
            "projectId" to "",
            "date" to Timestamp.now(),
            "dateString" to dateString,
            "status" to "ABSENT",
            "attendanceType" to "ABSENT",
            "checkInTime" to null,
            "checkOutTime" to null,
            "dailyWage" to dailyWage,
            "wageForDay" to 0.0,
            "hoursWorked" to 0.0,
            "regularHours" to 0.0,
            "overtimeHours" to 0.0,
            "latitude" to 0.0,
            "longitude" to 0.0,
            "checkInAddress" to "",
            "checkOutAddress" to "",
            "photoUrl" to "",
            "checkInPhotoUrl" to "",
            "checkOutPhotoUrl" to "",
            "markedBy" to "system",
            "notes" to "Auto-marked absent - no check-in recorded"
        )
    }
}
