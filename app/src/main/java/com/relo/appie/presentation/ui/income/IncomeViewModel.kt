package com.relo.appie.presentation.ui.income

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.Income
import com.relo.appie.domain.model.IncomeSource
import com.relo.appie.domain.model.PaymentMethod
import com.relo.appie.domain.model.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * IncomeViewModel - Manages income operations
 */
@HiltViewModel
class IncomeViewModel @Inject constructor(
    private val auth: FirebaseAuth
) : ViewModel() {
    
    private val _saveIncomeState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val saveIncomeState: StateFlow<UiState<String>> = _saveIncomeState.asStateFlow()
    
    fun createIncome(
        @Suppress("UNUSED_PARAMETER") source: IncomeSource,
        amount: Double,
        @Suppress("UNUSED_PARAMETER") clientName: String,
        @Suppress("UNUSED_PARAMETER") description: String,
        @Suppress("UNUSED_PARAMETER") paymentMethod: PaymentMethod,
        @Suppress("UNUSED_PARAMETER") referenceNumber: String,
        @Suppress("UNUSED_PARAMETER") proofUri: Uri?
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
                
                // Simulate save (would use repository in production)
                kotlinx.coroutines.delay(500)
                _saveIncomeState.value = UiState.Success("income_${System.currentTimeMillis()}")
                
            } catch (e: Exception) {
                _saveIncomeState.value = UiState.Error(e.message ?: "Failed to create income")
            }
        }
    }
    
    /**
     * Create income for a specific project - Voice-assisted flow
     */
    fun createIncomeForProject(
        projectId: String,
        amount: Double,
        clientName: String,
        description: String,
        paymentMethod: PaymentMethod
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
                
                // Create income entry with voice data
                // TODO: Replace with actual repository call when integrated with Firebase
                val incomeData = mapOf(
                    "userId" to userId,
                    "projectId" to projectId,
                    "amount" to amount,
                    "clientName" to clientName,
                    "description" to description,
                    "paymentMethod" to paymentMethod.name,
                    "source" to IncomeSource.PROJECT_PAYMENT.name,
                    "timestamp" to System.currentTimeMillis()
                )
                
                // Simulate save operation
                kotlinx.coroutines.delay(500)
                
                // Log for debugging
                android.util.Log.d("VoiceIncome", "Income created: $incomeData")
                
                _saveIncomeState.value = UiState.Success("income_${System.currentTimeMillis()}")
                
            } catch (e: Exception) {
                _saveIncomeState.value = UiState.Error(e.message ?: "Failed to create income")
            }
        }
    }
}
