package com.relo.appie.presentation.ui.income

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.Income
import com.relo.appie.domain.model.IncomeSource
import com.relo.appie.domain.model.PaymentMethod
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.IncomeRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * IncomeViewModel - Manages income/cash received operations
 * 
 * Handles creating, updating, and tracking income entries with full
 * date/time tracking for comprehensive project accounting.
 */
@HiltViewModel
class IncomeViewModel @Inject constructor(
    private val incomeRepository: IncomeRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    private val _saveIncomeState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val saveIncomeState: StateFlow<UiState<String>> = _saveIncomeState.asStateFlow()
    
    private val _incomesState = MutableStateFlow<UiState<List<Income>>>(UiState.Empty)
    val incomesState: StateFlow<UiState<List<Income>>> = _incomesState.asStateFlow()
    
    private val _deleteIncomeState = MutableStateFlow<UiState<Boolean>>(UiState.Empty)
    val deleteIncomeState: StateFlow<UiState<Boolean>> = _deleteIncomeState.asStateFlow()
    
    /**
     * Load all income entries for current user
     */
    fun loadAllIncome() {
        viewModelScope.launch {
            val userId = auth.currentUser?.uid ?: return@launch
            incomeRepository.getAllIncome(userId).collect { resource ->
                _incomesState.value = when (resource) {
                    is Resource.Loading -> UiState.Loading
                    is Resource.Success -> {
                        val data = resource.data ?: emptyList()
                        if (data.isEmpty()) UiState.Empty else UiState.Success(data)
                    }
                    is Resource.Error -> UiState.Error(resource.message ?: "Failed to load income")
                }
            }
        }
    }
    
    /**
     * Load income entries for a specific project
     */
    fun loadIncomeByProject(projectId: String) {
        viewModelScope.launch {
            incomeRepository.getIncomeByProject(projectId).collect { resource ->
                _incomesState.value = when (resource) {
                    is Resource.Loading -> UiState.Loading
                    is Resource.Success -> {
                        val data = resource.data ?: emptyList()
                        if (data.isEmpty()) UiState.Empty else UiState.Success(data)
                    }
                    is Resource.Error -> UiState.Error(resource.message ?: "Failed to load income")
                }
            }
        }
    }
    
    /**
     * Create income entry (general - not linked to specific project)
     */
    fun createIncome(
        source: IncomeSource,
        amount: Double,
        clientName: String,
        description: String,
        paymentMethod: PaymentMethod,
        referenceNumber: String,
        proofUri: Uri?
    ) {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _saveIncomeState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                if (amount <= 0) {
                    _saveIncomeState.value = UiState.Error("Valid amount is required")
                    return@launch
                }
                
                _saveIncomeState.value = UiState.Loading
                
                // Create income with auto-populated date/time fields
                val income = Income.createWithCurrentDateTime(
                    userId = userId,
                    projectId = "",
                    projectName = "",
                    source = source,
                    amount = amount,
                    clientName = clientName,
                    paymentMethod = paymentMethod,
                    description = description,
                    referenceNumber = referenceNumber
                )
                
                incomeRepository.addIncome(income, proofUri).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> _saveIncomeState.value = UiState.Loading
                        is Resource.Success -> {
                            _saveIncomeState.value = UiState.Success(resource.data?.incomeId ?: "")
                            android.util.Log.d("IncomeVM", "Income created: ${resource.data?.incomeId}")
                        }
                        is Resource.Error -> {
                            _saveIncomeState.value = UiState.Error(resource.message ?: "Failed to save income")
                        }
                    }
                }
                
            } catch (e: Exception) {
                _saveIncomeState.value = UiState.Error(e.message ?: "Failed to create income")
            }
        }
    }
    
    /**
     * Create income for a specific project - Voice-assisted flow
     * 
     * This is the main method for recording cash received from clients
     * for a specific construction project.
     */
    fun createIncomeForProject(
        projectId: String,
        projectName: String = "",
        amount: Double,
        clientName: String,
        description: String,
        paymentMethod: PaymentMethod,
        source: IncomeSource = IncomeSource.PROJECT_PAYMENT,
        referenceNumber: String = "",
        proofUri: Uri? = null
    ) {
        viewModelScope.launch {
            try {
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    _saveIncomeState.value = UiState.Error("User not logged in")
                    return@launch
                }
                
                if (amount <= 0) {
                    _saveIncomeState.value = UiState.Error("Valid amount is required")
                    return@launch
                }
                
                _saveIncomeState.value = UiState.Loading
                
                // Create income with auto-populated date/time fields
                val income = Income.createWithCurrentDateTime(
                    userId = userId,
                    projectId = projectId,
                    projectName = projectName,
                    source = source,
                    amount = amount,
                    clientName = clientName,
                    paymentMethod = paymentMethod,
                    description = description,
                    referenceNumber = referenceNumber
                )
                
                incomeRepository.addIncome(income, proofUri).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> _saveIncomeState.value = UiState.Loading
                        is Resource.Success -> {
                            val savedIncome = resource.data
                            _saveIncomeState.value = UiState.Success(savedIncome?.incomeId ?: "")
                            
                            // Log with full details
                            android.util.Log.d("IncomeVM", """
                                Income created successfully:
                                - ID: ${savedIncome?.incomeId}
                                - Project: $projectName ($projectId)
                                - Amount: ₹$amount
                                - Client: $clientName
                                - Date: ${savedIncome?.dateFormatted}
                                - Time: ${savedIncome?.timeFormatted}
                                - Day: ${savedIncome?.dayOfWeek} (${savedIncome?.dayOfWeekHindi})
                            """.trimIndent())
                        }
                        is Resource.Error -> {
                            _saveIncomeState.value = UiState.Error(resource.message ?: "Failed to save income")
                        }
                    }
                }
                
            } catch (e: Exception) {
                _saveIncomeState.value = UiState.Error(e.message ?: "Failed to create income")
            }
        }
    }
    
    /**
     * Delete an income entry
     */
    fun deleteIncome(incomeId: String) {
        viewModelScope.launch {
            try {
                incomeRepository.deleteIncome(incomeId).collect { resource ->
                    _deleteIncomeState.value = when (resource) {
                        is Resource.Loading -> UiState.Loading
                        is Resource.Success -> UiState.Success(true)
                        is Resource.Error -> UiState.Error(resource.message ?: "Failed to delete")
                    }
                }
            } catch (e: Exception) {
                _deleteIncomeState.value = UiState.Error(e.message ?: "Failed to delete income")
            }
        }
    }
    
    /**
     * Reset save state after navigation
     */
    fun resetSaveState() {
        _saveIncomeState.value = UiState.Empty
    }
    
    /**
     * Reset delete state
     */
    fun resetDeleteState() {
        _deleteIncomeState.value = UiState.Empty
    }
    
    /**
     * Add project income - Simplified method for Voice Income Screen
     * 
     * Wrapper method that provides a cleaner API for the voice-first
     * cash received recording screen.
     */
    fun addProjectIncome(
        projectId: String,
        amount: Double,
        source: IncomeSource,
        clientName: String,
        paymentMethod: PaymentMethod,
        description: String,
        referenceNumber: String = ""
    ) {
        createIncomeForProject(
            projectId = projectId,
            projectName = "", // Will be populated from project details if needed
            amount = amount,
            clientName = clientName,
            description = description,
            paymentMethod = paymentMethod,
            source = source,
            referenceNumber = referenceNumber,
            proofUri = null
        )
    }
}
