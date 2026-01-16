package com.relo.appie.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.relo.appie.domain.model.DailyWorkerCount
import com.relo.appie.domain.model.MonthlyWorkerSummary
import com.relo.appie.domain.repository.DailyWorkerCountRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * DAILY WORKER COUNT REPOSITORY IMPLEMENTATION
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Firestore implementation for daily worker count operations.
 * 
 * COLLECTION STRUCTURE:
 * projects/{projectId}/daily_worker_counts/{countId}
 * 
 * SCALABILITY:
 * - Subcollection per project for automatic sharding
 * - Date-indexed for efficient range queries
 * - Real-time listeners for live updates
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class DailyWorkerCountRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : DailyWorkerCountRepository {
    
    companion object {
        private const val TAG = "DailyWorkerCountRepo"
        private const val PROJECTS_COLLECTION = "projects"
        private const val DAILY_COUNTS_SUBCOLLECTION = "daily_worker_counts"
        private const val MONTHLY_SUMMARIES_SUBCOLLECTION = "monthly_summaries"
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SUBMIT / UPDATE OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override suspend fun submitDailyCount(workerCount: DailyWorkerCount): Flow<Resource<DailyWorkerCount>> = flow {
        emit(Resource.Loading())
        
        try {
            // Calculate totals before saving
            val countWithTotals = workerCount.calculateTotals()
            
            // Generate document ID if empty
            val docId = countWithTotals.id.ifEmpty {
                "${countWithTotals.projectId}_${countWithTotals.dateString}_${countWithTotals.companionId}"
            }
            
            val countToSave = countWithTotals.copy(
                id = docId,
                submittedAt = Timestamp.now()
            )
            
            // Save to Firestore
            firestore
                .collection(PROJECTS_COLLECTION)
                .document(countToSave.projectId)
                .collection(DAILY_COUNTS_SUBCOLLECTION)
                .document(docId)
                .set(countToSave)
                .await()
            
            android.util.Log.d(TAG, "✅ Daily worker count submitted: $docId")
            emit(Resource.Success(countToSave))
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to submit daily count: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to submit daily count"))
        }
    }
    
    override suspend fun updateDailyCount(workerCount: DailyWorkerCount): Flow<Resource<DailyWorkerCount>> = flow {
        emit(Resource.Loading())
        
        try {
            val countWithTotals = workerCount.calculateTotals()
            
            firestore
                .collection(PROJECTS_COLLECTION)
                .document(countWithTotals.projectId)
                .collection(DAILY_COUNTS_SUBCOLLECTION)
                .document(countWithTotals.id)
                .set(countWithTotals)
                .await()
            
            android.util.Log.d(TAG, "✅ Daily worker count updated: ${countWithTotals.id}")
            emit(Resource.Success(countWithTotals))
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to update daily count: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to update daily count"))
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // QUERY OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override fun getDailyCountByDate(projectId: String, dateString: String): Flow<Resource<DailyWorkerCount?>> = flow {
        emit(Resource.Loading())
        
        try {
            val snapshot = firestore
                .collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(DAILY_COUNTS_SUBCOLLECTION)
                .whereEqualTo("dateString", dateString)
                .limit(1)
                .get()
                .await()
            
            val count = snapshot.documents.firstOrNull()?.toObject(DailyWorkerCount::class.java)
            emit(Resource.Success(count))
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to get daily count: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to get daily count"))
        }
    }
    
    override fun getDailyCountsByDateRange(
        projectId: String,
        startDate: String,
        endDate: String
    ): Flow<Resource<List<DailyWorkerCount>>> = flow {
        emit(Resource.Loading())
        
        try {
            val snapshot = firestore
                .collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(DAILY_COUNTS_SUBCOLLECTION)
                .whereGreaterThanOrEqualTo("dateString", startDate)
                .whereLessThanOrEqualTo("dateString", endDate)
                .orderBy("dateString", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val counts = snapshot.documents.mapNotNull { 
                it.toObject(DailyWorkerCount::class.java) 
            }
            
            android.util.Log.d(TAG, "✅ Retrieved ${counts.size} counts for range $startDate to $endDate")
            emit(Resource.Success(counts))
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to get counts by range: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to get counts"))
        }
    }
    
    override fun getDailyCountsForProject(projectId: String): Flow<Resource<List<DailyWorkerCount>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val listener = firestore
            .collection(PROJECTS_COLLECTION)
            .document(projectId)
            .collection(DAILY_COUNTS_SUBCOLLECTION)
            .orderBy("dateString", Query.Direction.DESCENDING)
            .limit(100) // Last 100 entries
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val counts = snapshot.documents.mapNotNull { 
                        it.toObject(DailyWorkerCount::class.java) 
                    }
                    trySend(Resource.Success(counts))
                }
            }
        
        awaitClose { listener.remove() }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // AGGREGATION OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override fun getMonthlyAggregates(
        projectId: String,
        month: Int,
        year: Int
    ): Flow<Resource<MonthlyWorkerSummary>> = flow {
        emit(Resource.Loading())
        
        try {
            // Calculate date range for the month
            val startDate = String.format("%04d-%02d-01", year, month)
            val endDate = String.format("%04d-%02d-31", year, month)
            
            val snapshot = firestore
                .collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(DAILY_COUNTS_SUBCOLLECTION)
                .whereGreaterThanOrEqualTo("dateString", startDate)
                .whereLessThanOrEqualTo("dateString", endDate)
                .get()
                .await()
            
            val counts = snapshot.documents.mapNotNull { 
                it.toObject(DailyWorkerCount::class.java) 
            }
            
            // Aggregate the data
            val summary = aggregateMonthlyData(projectId, month, year, counts)
            
            android.util.Log.d(TAG, "✅ Monthly summary: ${summary.grandTotalWorkerDays} workers, ₹${summary.grandTotalWages}")
            emit(Resource.Success(summary))
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to get monthly aggregates: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to get monthly summary"))
        }
    }
    
    override fun getYearlySummaries(projectId: String, year: Int): Flow<Resource<List<MonthlyWorkerSummary>>> = flow {
        emit(Resource.Loading())
        
        try {
            val summaries = mutableListOf<MonthlyWorkerSummary>()
            
            for (month in 1..12) {
                val startDate = String.format("%04d-%02d-01", year, month)
                val endDate = String.format("%04d-%02d-31", year, month)
                
                val snapshot = firestore
                    .collection(PROJECTS_COLLECTION)
                    .document(projectId)
                    .collection(DAILY_COUNTS_SUBCOLLECTION)
                    .whereGreaterThanOrEqualTo("dateString", startDate)
                    .whereLessThanOrEqualTo("dateString", endDate)
                    .get()
                    .await()
                
                val counts = snapshot.documents.mapNotNull { 
                    it.toObject(DailyWorkerCount::class.java) 
                }
                
                if (counts.isNotEmpty()) {
                    summaries.add(aggregateMonthlyData(projectId, month, year, counts))
                }
            }
            
            emit(Resource.Success(summaries))
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to get yearly summaries: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to get yearly summaries"))
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // DELETE OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override suspend fun deleteDailyCount(projectId: String, countId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore
                .collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(DAILY_COUNTS_SUBCOLLECTION)
                .document(countId)
                .delete()
                .await()
            
            android.util.Log.d(TAG, "✅ Daily count deleted: $countId")
            emit(Resource.Success(Unit))
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to delete count: ${e.message}")
            emit(Resource.Error(e.message ?: "Failed to delete count"))
        }
    }
    
    override suspend fun hasCountForToday(
        projectId: String,
        companionId: String,
        dateString: String
    ): Boolean {
        return try {
            val snapshot = firestore
                .collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(DAILY_COUNTS_SUBCOLLECTION)
                .whereEqualTo("dateString", dateString)
                .whereEqualTo("companionId", companionId)
                .limit(1)
                .get()
                .await()
            
            !snapshot.isEmpty
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to check existing count: ${e.message}")
            false
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // HELPER METHODS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private fun aggregateMonthlyData(
        projectId: String,
        month: Int,
        year: Int,
        counts: List<DailyWorkerCount>
    ): MonthlyWorkerSummary {
        var totalMaleDays = 0
        var totalFemaleDays = 0
        var totalMasonDays = 0
        var totalMaleWages = 0.0
        var totalFemaleWages = 0.0
        var totalMasonWages = 0.0
        
        counts.forEach { count ->
            totalMaleDays += count.maleWorkerCount
            totalFemaleDays += count.femaleWorkerCount
            totalMasonDays += count.masonCount
            totalMaleWages += count.maleWorkerTotalWage
            totalFemaleWages += count.femaleWorkerTotalWage
            totalMasonWages += count.masonTotalWage
        }
        
        return MonthlyWorkerSummary(
            projectId = projectId,
            projectName = counts.firstOrNull()?.projectName ?: "",
            month = month,
            year = year,
            totalMaleWorkerDays = totalMaleDays,
            totalFemaleWorkerDays = totalFemaleDays,
            totalMasonDays = totalMasonDays,
            totalMaleWages = totalMaleWages,
            totalFemaleWages = totalFemaleWages,
            totalMasonWages = totalMasonWages,
            grandTotalWorkerDays = totalMaleDays + totalFemaleDays + totalMasonDays,
            grandTotalWages = totalMaleWages + totalFemaleWages + totalMasonWages,
            dailyBreakdown = counts,
            lastUpdated = Timestamp.now()
        )
    }
}
