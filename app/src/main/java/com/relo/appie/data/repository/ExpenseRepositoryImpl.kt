package com.relo.appie.data.repository

import android.net.Uri
import com.relo.appie.data.cache.CacheManager
import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.repository.ExpenseRepository
import com.relo.appie.util.Resource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class ExpenseRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val cacheManager: CacheManager
) : ExpenseRepository {

    private val expensesCollection = "expenses"
    private val receiptsPath = "expense_receipts"

    override fun getAllExpenses(contractorId: String): Flow<Resource<List<Expense>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(expensesCollection)
            .whereEqualTo("userId", contractorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val expenses = snapshot.documents.mapNotNull { 
                        it.toObject(Expense::class.java) 
                    }
                    trySend(Resource.Success(expenses))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override fun getExpensesByProject(projectId: String): Flow<Resource<List<Expense>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(expensesCollection)
            .whereEqualTo("projectId", projectId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val expenses = snapshot.documents.mapNotNull { 
                        it.toObject(Expense::class.java) 
                    }
                    trySend(Resource.Success(expenses))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override fun getExpensesByCategory(categoryId: String): Flow<Resource<List<Expense>>> = flow {
        emit(Resource.Loading())
        
        try {
            val snapshot = firestore.collection(expensesCollection)
                .whereEqualTo("categoryId", categoryId)
                .get()
                .await()

            val expenses = snapshot.documents.mapNotNull { 
                it.toObject(Expense::class.java) 
            }
            
            emit(Resource.Success(expenses))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load expenses"))
        }
    }

    override fun getExpensesByMonth(contractorId: String, month: Int, year: Int): Flow<Resource<List<Expense>>> = flow {
        emit(Resource.Loading())
        
        try {
            val snapshot = firestore.collection(expensesCollection)
                .whereEqualTo("userId", contractorId)
                .whereEqualTo("month", month)
                .whereEqualTo("year", year)
                .get()
                .await()

            val expenses = snapshot.documents.mapNotNull { 
                it.toObject(Expense::class.java) 
            }
            
            emit(Resource.Success(expenses))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load expenses"))
        }
    }

    override suspend fun addExpense(expense: Expense, receiptUri: Uri?): Flow<Resource<Expense>> = flow {
        emit(Resource.Loading())
        
        try {
            val docRef = firestore.collection(expensesCollection).document()
            
            val receiptUrl = if (receiptUri != null) {
                uploadReceipt(docRef.id, receiptUri)
            } else {
                ""
            }
            
            val expenseWithId = expense.copy(
                expenseId = docRef.id,
                receiptPhoto = receiptUrl
            )
            
            docRef.set(expenseWithId).await()
            
            // Invalidate all expense caches
            cacheManager.invalidatePrefix(CacheManager.KEY_EXPENSES)
            cacheManager.invalidatePrefix(CacheManager.KEY_PROJECT_EXPENSES_PREFIX)
            
            emit(Resource.Success(expenseWithId))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to add expense"))
        }
    }

    override suspend fun updateExpense(expense: Expense, receiptUri: Uri?): Flow<Resource<Expense>> = flow {
        emit(Resource.Loading())
        
        try {
            val receiptUrl = if (receiptUri != null) {
                uploadReceipt(expense.expenseId, receiptUri)
            } else {
                expense.receiptPhoto
            }
            
            val updatedExpense = expense.copy(receiptPhoto = receiptUrl)
            
            firestore.collection(expensesCollection)
                .document(expense.expenseId)
                .set(updatedExpense)
                .await()
            
            // Invalidate caches
            cacheManager.invalidatePrefix(CacheManager.KEY_EXPENSES)
            cacheManager.invalidatePrefix(CacheManager.KEY_PROJECT_EXPENSES_PREFIX)
            
            emit(Resource.Success(updatedExpense))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update expense"))
        }
    }

    override suspend fun deleteExpense(expenseId: String): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore.collection(expensesCollection)
                .document(expenseId)
                .delete()
                .await()
            
            // Invalidate caches
            cacheManager.invalidatePrefix(CacheManager.KEY_EXPENSES)
            cacheManager.invalidatePrefix(CacheManager.KEY_PROJECT_EXPENSES_PREFIX)
            
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to delete expense"))
        }
    }

    override suspend fun getTotalExpenses(contractorId: String): Flow<Resource<Double>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(expensesCollection)
            .whereEqualTo("userId", contractorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    var total = 0.0
                    snapshot.documents.forEach { doc ->
                        total += doc.getDouble("amount") ?: 0.0
                    }
                    trySend(Resource.Success(total))
                }
            }
            
        awaitClose { registration.remove() }
    }

    private suspend fun uploadReceipt(expenseId: String, uri: Uri): String {
        val fileName = "$expenseId-${System.currentTimeMillis()}.jpg"
        val storageRef = storage.reference
            .child(receiptsPath)
            .child(fileName)

        storageRef.putFile(uri).await()
        return storageRef.downloadUrl.await().toString()
    }
}
