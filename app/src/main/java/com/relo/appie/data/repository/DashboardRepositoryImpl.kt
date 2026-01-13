package com.relo.appie.data.repository

import com.google.firebase.firestore.Source
import com.relo.appie.data.cache.CacheManager
import com.relo.appie.domain.model.DashboardData
import com.relo.appie.domain.repository.DashboardRepository
import com.relo.appie.util.Resource
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * DASHBOARD REPOSITORY - OPTIMIZED WITH CACHE-FIRST PATTERN
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * OPTIMIZATION:
 * 1. Uses Firestore Source.CACHE for instant initial load
 * 2. Falls back to network only when cache misses
 * 3. In-memory aggregation instead of multiple queries
 * 4. Batch expense calculations
 * 
 * Backend devs: Dashboard data is also available from ManagerDataCache
 * for even faster access (pre-computed).
 * ═══════════════════════════════════════════════════════════════════════════════
 */
class DashboardRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val cacheManager: CacheManager
) : DashboardRepository {

    companion object {
        private const val KEY_MONTHLY_EXPENSES = "monthly_expenses_"
        private const val KEY_CATEGORY_EXPENSES = "category_expenses_"
    }

    override fun getDashboardData(contractorId: String): Flow<Resource<DashboardData>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection("dashboard")
            .document(contractorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null && snapshot.exists()) {
                    val data = snapshot.toObject(DashboardData::class.java)
                    if (data != null) {
                        trySend(Resource.Success(data))
                    } else {
                        trySend(Resource.Error("Data parsing error"))
                    }
                } else {
                    trySend(Resource.Success(DashboardData()))
                }
            }
            
        awaitClose { registration.remove() }
    }

    /**
     * OPTIMIZED: Monthly expenses with caching
     * Uses in-memory cache to avoid repeated queries
     */
    override fun getMonthlyExpenses(contractorId: String, month: Int, year: Int): Flow<Resource<Double>> = flow {
        emit(Resource.Loading())
        
        val cacheKey = "${KEY_MONTHLY_EXPENSES}${contractorId}_${month}_$year"
        
        // Check cache first
        val cachedValue: Double? = cacheManager.get(cacheKey)
        if (cachedValue != null) {
            emit(Resource.Success(cachedValue))
            return@flow
        }
        
        try {
            // OPTIMIZATION: Use cache source first for instant response
            val expenses = try {
                firestore.collection("expenses")
                    .whereEqualTo("contractorId", contractorId)
                    .whereEqualTo("month", month)
                    .whereEqualTo("year", year)
                    .get(Source.CACHE)
                    .await()
            } catch (e: Exception) {
                // Cache miss - fetch from server
                firestore.collection("expenses")
                    .whereEqualTo("contractorId", contractorId)
                    .whereEqualTo("month", month)
                    .whereEqualTo("year", year)
                    .get(Source.SERVER)
                    .await()
            }

            // OPTIMIZATION: Use sumOf instead of forEach loop
            val total = expenses.documents.sumOf { doc ->
                doc.getDouble("amount") ?: 0.0
            }
            
            // Cache the result
            cacheManager.put(cacheKey, total, 5 * 60 * 1000L) // 5 minutes
            
            emit(Resource.Success(total))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to calculate expenses"))
        }
    }

    /**
     * OPTIMIZED: Expenses by category with caching
     * Single query, in-memory aggregation
     */
    override fun getExpensesByCategory(contractorId: String): Flow<Resource<Map<String, Double>>> = flow {
        emit(Resource.Loading())
        
        val cacheKey = "${KEY_CATEGORY_EXPENSES}$contractorId"
        
        // Check cache first
        val cachedValue: Map<String, Double>? = cacheManager.get(cacheKey)
        if (cachedValue != null) {
            emit(Resource.Success(cachedValue))
            return@flow
        }
        
        try {
            // OPTIMIZATION: Use cache source first
            val expenses = try {
                firestore.collection("expenses")
                    .whereEqualTo("contractorId", contractorId)
                    .get(Source.CACHE)
                    .await()
            } catch (e: Exception) {
                firestore.collection("expenses")
                    .whereEqualTo("contractorId", contractorId)
                    .get(Source.SERVER)
                    .await()
            }

            // OPTIMIZATION: Use groupingBy for cleaner aggregation
            val categoryMap = expenses.documents
                .groupingBy { doc -> doc.getString("category") ?: "Other" }
                .fold(0.0) { acc, doc -> acc + (doc.getDouble("amount") ?: 0.0) }
            
            // Cache the result
            cacheManager.put(cacheKey, categoryMap, 5 * 60 * 1000L) // 5 minutes
            
            emit(Resource.Success(categoryMap))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load expenses by category"))
        }
    }
}
