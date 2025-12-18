package com.relo.appie.domain.repository

import android.net.Uri
import com.relo.appie.domain.model.Expense
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun getAllExpenses(contractorId: String): Flow<Resource<List<Expense>>>
    fun getExpensesByProject(projectId: String): Flow<Resource<List<Expense>>>
    fun getExpensesByCategory(categoryId: String): Flow<Resource<List<Expense>>>
    fun getExpensesByMonth(contractorId: String, month: Int, year: Int): Flow<Resource<List<Expense>>>
    suspend fun addExpense(expense: Expense, receiptUri: Uri? = null): Flow<Resource<Expense>>
    suspend fun updateExpense(expense: Expense, receiptUri: Uri? = null): Flow<Resource<Expense>>
    suspend fun deleteExpense(expenseId: String): Flow<Resource<Boolean>>
    suspend fun getTotalExpenses(contractorId: String): Flow<Resource<Double>>
}
