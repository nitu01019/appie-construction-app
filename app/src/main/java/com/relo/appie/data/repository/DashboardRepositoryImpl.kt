package com.relo.appie.data.repository

import com.relo.appie.domain.model.DashboardData
import com.relo.appie.domain.repository.DashboardRepository
import com.relo.appie.util.Resource
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class DashboardRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : DashboardRepository {

    override fun getDashboardData(contractorId: String): Flow<Resource<DashboardData>> = flow {
        emit(Resource.Loading())
        
        try {
            // Fetch dashboard data from Firestore
            val dashboardDoc = firestore.collection("dashboard")
                .document(contractorId)
                .get()
                .await()

            if (dashboardDoc.exists()) {
                val data = dashboardDoc.toObject(DashboardData::class.java)
                if (data != null) {
                    emit(Resource.Success(data))
                } else {
                    emit(Resource.Error("Failed to parse dashboard data"))
                }
            } else {
                // Return empty dashboard data for new users
                emit(Resource.Success(DashboardData()))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load dashboard data"))
        }
    }

    override fun getMonthlyExpenses(contractorId: String, month: Int, year: Int): Flow<Resource<Double>> = flow {
        emit(Resource.Loading())
        
        try {
            // Query expenses for the given month
            val expenses = firestore.collection("expenses")
                .whereEqualTo("contractorId", contractorId)
                .whereEqualTo("month", month)
                .whereEqualTo("year", year)
                .get()
                .await()

            var total = 0.0
            expenses.documents.forEach { doc ->
                total += doc.getDouble("amount") ?: 0.0
            }
            
            emit(Resource.Success(total))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to calculate expenses"))
        }
    }

    override fun getExpensesByCategory(contractorId: String): Flow<Resource<Map<String, Double>>> = flow {
        emit(Resource.Loading())
        
        try {
            val expenses = firestore.collection("expenses")
                .whereEqualTo("contractorId", contractorId)
                .get()
                .await()

            val categoryMap = mutableMapOf<String, Double>()
            expenses.documents.forEach { doc ->
                val category = doc.getString("category") ?: "Other"
                val amount = doc.getDouble("amount") ?: 0.0
                categoryMap[category] = (categoryMap[category] ?: 0.0) + amount
            }
            
            emit(Resource.Success(categoryMap))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load expenses by category"))
        }
    }
}
