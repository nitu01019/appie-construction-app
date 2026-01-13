package com.relo.appie.presentation.ui.expense

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.model.ExpenseCategory
import com.relo.appie.domain.model.PaymentMethod
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.ExpenseRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ExpenseViewModel - Manages expense operations
 * As per PRD Feature 5: Expense Management
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@HiltViewModel
class ExpenseViewModel @Inject constructor(
    private val expenseRepository: ExpenseRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    // Expenses List State
    private val _expensesState = MutableStateFlow<UiState<List<Expense>>>(UiState.Loading)
    val expensesState: StateFlow<UiState<List<Expense>>> = _expensesState.asStateFlow()
    
    // Save Expense State
    private val _saveExpenseState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val saveExpenseState: StateFlow<UiState<String>> = _saveExpenseState.asStateFlow()
    
    // Delete Expense State
    private val _deleteExpenseState = MutableStateFlow<UiState<Boolean>>(UiState.Empty)
    val deleteExpenseState: StateFlow<UiState<Boolean>> = _deleteExpenseState.asStateFlow()
    
    init {
        loadExpenses()
    }
    
    /**
     * Load all expenses for current user
     */
    fun loadExpenses() {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _expensesState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                _expensesState.value = UiState.Loading
                
                expenseRepository.getAllExpenses(userId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _expensesState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            val expenses = resource.data ?: emptyList()
                            _expensesState.value = if (expenses.isEmpty()) {
                                UiState.Empty
                            } else {
                                UiState.Success(expenses)
                            }
                        }
                        is Resource.Error -> {
                            _expensesState.value = UiState.Error(
                                resource.message ?: "Failed to load expenses"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _expensesState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }
    
    /**
     * Create new expense
     */
    fun createExpense(
        category: ExpenseCategory,
        amount: Double,
        vendorName: String,
        description: String,
        paymentMethod: PaymentMethod,
        invoiceNumber: String,
        receiptUri: Uri?
    ) {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _saveExpenseState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                if (amount <= 0) {
                    _saveExpenseState.value = UiState.Error("Valid amount is required")
                    return@launch
                }
                
                _saveExpenseState.value = UiState.Loading
                
                val expense = Expense(
                    userId = userId,
                    category = category,
                    amount = amount,
                    vendorName = vendorName,
                    description = description,
                    paymentMethod = paymentMethod,
                    invoiceNumber = invoiceNumber
                )
                
                expenseRepository.addExpense(expense, receiptUri).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Keep loading
                        }
                        is Resource.Success -> {
                            val savedExpense = resource.data
                            if (savedExpense != null) {
                                _saveExpenseState.value = UiState.Success(savedExpense.expenseId)
                                loadExpenses()
                            }
                        }
                        is Resource.Error -> {
                            _saveExpenseState.value = UiState.Error(
                                resource.message ?: "Failed to create expense"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _saveExpenseState.value = UiState.Error(e.message ?: "Failed to create expense")
            }
        }
    }
    
    /**
     * Reset save state
     */
    fun resetSaveState() {
        _saveExpenseState.value = UiState.Empty
    }
    
    /**
     * Create new expense for a specific project
     */
    fun createExpenseForProject(
        projectId: String,
        category: ExpenseCategory,
        amount: Double,
        description: String,
        paymentMethod: PaymentMethod,
        companionId: String = "",
        companionName: String = ""
    ) {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _saveExpenseState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                if (amount <= 0) {
                    _saveExpenseState.value = UiState.Error("Valid amount is required")
                    return@launch
                }
                
                _saveExpenseState.value = UiState.Loading
                
                val expense = Expense(
                    userId = userId,
                    projectId = projectId,
                    category = category,
                    amount = amount,
                    description = description,
                    paymentMethod = paymentMethod,
                    companionId = companionId,
                    companionName = companionName
                )
                
                expenseRepository.addExpense(expense, null).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Keep loading
                        }
                        is Resource.Success -> {
                            val savedExpense = resource.data
                            if (savedExpense != null) {
                                _saveExpenseState.value = UiState.Success(savedExpense.expenseId)
                            }
                        }
                        is Resource.Error -> {
                            _saveExpenseState.value = UiState.Error(
                                resource.message ?: "Failed to create expense"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _saveExpenseState.value = UiState.Error(e.message ?: "Failed to create expense")
            }
        }
    }
    /**
     * Delete expense
     */
    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            try {
                _deleteExpenseState.value = UiState.Loading
                
                expenseRepository.deleteExpense(expenseId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            _deleteExpenseState.value = UiState.Loading
                        }
                        is Resource.Success -> {
                            _deleteExpenseState.value = UiState.Success(true)
                            loadExpenses()
                        }
                        is Resource.Error -> {
                            _deleteExpenseState.value = UiState.Error(
                                resource.message ?: "Failed to delete expense"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _deleteExpenseState.value = UiState.Error(e.message ?: "Failed to delete expense")
            }
        }
    }
    
    /**
     * Reset delete state
     */
    fun resetDeleteState() {
        _deleteExpenseState.value = UiState.Empty
    }
}
