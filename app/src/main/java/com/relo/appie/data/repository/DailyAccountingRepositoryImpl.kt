package com.relo.appie.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.domain.model.AccountingEntry
import com.relo.appie.domain.model.DailyAccounting
import com.relo.appie.domain.model.MonthlyAccounting
import com.relo.appie.domain.repository.DailyAccountingRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

class DailyAccountingRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : DailyAccountingRepository {

    private val collection = "daily_accounting"
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    
    private fun getTodayDate(): String = dateFormat.format(Date())
    
    private fun getDocId(userId: String, date: String) = "${userId}_$date"

    override fun getTodayAccounting(userId: String): Flow<Resource<DailyAccounting>> = flow {
        emit(Resource.Loading())
        
        try {
            val today = getTodayDate()
            val docId = getDocId(userId, today)
            
            val doc = firestore.collection(collection)
                .document(docId)
                .get()
                .await()
            
            if (doc.exists()) {
                val accounting = doc.toObject(DailyAccounting::class.java)
                    ?.copy(id = doc.id)
                if (accounting != null) {
                    emit(Resource.Success(accounting))
                } else {
                    emit(Resource.Success(createEmptyAccounting(userId, today, docId)))
                }
            } else {
                // Create new record for today
                val newAccounting = createEmptyAccounting(userId, today, docId)
                firestore.collection(collection)
                    .document(docId)
                    .set(newAccounting)
                    .await()
                emit(Resource.Success(newAccounting))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to get today's accounting"))
        }
    }
    
    private fun createEmptyAccounting(userId: String, date: String, docId: String) = DailyAccounting(
        id = docId,
        userId = userId,
        date = date,
        totalExpenses = 0.0,
        totalIncome = 0.0,
        expenseEntries = emptyList(),
        incomeEntries = emptyList()
    )

    override suspend fun addExpense(userId: String, amount: Double): Flow<Resource<DailyAccounting>> = flow {
        emit(Resource.Loading())
        
        try {
            val today = getTodayDate()
            val docId = getDocId(userId, today)
            val docRef = firestore.collection(collection).document(docId)
            
            // Check if doc exists
            val doc = docRef.get().await()
            
            val entry = mapOf(
                "amount" to amount,
                "timestamp" to System.currentTimeMillis(),
                "source" to "voice"
            )
            
            if (doc.exists()) {
                // Atomic increment
                docRef.update(
                    mapOf(
                        "totalExpenses" to FieldValue.increment(amount),
                        "expenseEntries" to FieldValue.arrayUnion(entry),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                // Create new doc
                val newAccounting = DailyAccounting(
                    id = docId,
                    userId = userId,
                    date = today,
                    totalExpenses = amount,
                    totalIncome = 0.0,
                    expenseEntries = listOf(AccountingEntry(amount, System.currentTimeMillis(), "voice")),
                    incomeEntries = emptyList()
                )
                docRef.set(newAccounting).await()
            }
            
            // Fetch updated record
            val updated = docRef.get().await().toObject(DailyAccounting::class.java)
            if (updated != null) {
                emit(Resource.Success(updated.copy(id = docId)))
            } else {
                emit(Resource.Error("Failed to update"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to add expense"))
        }
    }

    override suspend fun addIncome(userId: String, amount: Double): Flow<Resource<DailyAccounting>> = flow {
        emit(Resource.Loading())
        
        try {
            val today = getTodayDate()
            val docId = getDocId(userId, today)
            val docRef = firestore.collection(collection).document(docId)
            
            val doc = docRef.get().await()
            
            val entry = mapOf(
                "amount" to amount,
                "timestamp" to System.currentTimeMillis(),
                "source" to "voice"
            )
            
            if (doc.exists()) {
                docRef.update(
                    mapOf(
                        "totalIncome" to FieldValue.increment(amount),
                        "incomeEntries" to FieldValue.arrayUnion(entry),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val newAccounting = DailyAccounting(
                    id = docId,
                    userId = userId,
                    date = today,
                    totalExpenses = 0.0,
                    totalIncome = amount,
                    expenseEntries = emptyList(),
                    incomeEntries = listOf(AccountingEntry(amount, System.currentTimeMillis(), "voice"))
                )
                docRef.set(newAccounting).await()
            }
            
            val updated = docRef.get().await().toObject(DailyAccounting::class.java)
            if (updated != null) {
                emit(Resource.Success(updated.copy(id = docId)))
            } else {
                emit(Resource.Error("Failed to update"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to add income"))
        }
    }

    override fun getMonthlyTotals(userId: String, month: Int, year: Int): Flow<Resource<MonthlyAccounting>> = flow {
        emit(Resource.Loading())
        
        try {
            // Query all docs for this month
            val monthPrefix = String.format("%04d-%02d", year, month)
            
            val snapshot = firestore.collection(collection)
                .whereEqualTo("userId", userId)
                .whereGreaterThanOrEqualTo("date", "$monthPrefix-01")
                .whereLessThan("date", "$monthPrefix-32")
                .get()
                .await()
            
            var totalExpenses = 0.0
            var totalIncome = 0.0
            var daysWithData = 0
            
            snapshot.documents.forEach { doc ->
                val accounting = doc.toObject(DailyAccounting::class.java)
                if (accounting != null) {
                    totalExpenses += accounting.totalExpenses
                    totalIncome += accounting.totalIncome
                    daysWithData++
                }
            }
            
            emit(Resource.Success(MonthlyAccounting(
                month = month,
                year = year,
                totalExpenses = totalExpenses,
                totalIncome = totalIncome,
                daysWithData = daysWithData
            )))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to get monthly totals"))
        }
    }

    override fun getAccountingByDate(userId: String, date: String): Flow<Resource<DailyAccounting>> = flow {
        emit(Resource.Loading())
        
        try {
            val docId = getDocId(userId, date)
            val doc = firestore.collection(collection)
                .document(docId)
                .get()
                .await()
            
            if (doc.exists()) {
                val accounting = doc.toObject(DailyAccounting::class.java)
                if (accounting != null) {
                    emit(Resource.Success(accounting.copy(id = doc.id)))
                } else {
                    emit(Resource.Error("No data for this date"))
                }
            } else {
                emit(Resource.Error("No data for this date"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to get accounting"))
        }
    }
}
