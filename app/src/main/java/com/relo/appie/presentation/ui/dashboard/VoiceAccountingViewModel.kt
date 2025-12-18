package com.relo.appie.presentation.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.DailyAccounting
import com.relo.appie.domain.model.MonthlyAccounting
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.DailyAccountingRepository
import com.relo.appie.util.Resource
import com.relo.appie.util.VoiceCommand
import com.relo.appie.util.VoiceRecognitionHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/**
 * ViewModel for voice-based accounting
 */
@HiltViewModel
class VoiceAccountingViewModel @Inject constructor(
    private val accountingRepository: DailyAccountingRepository,
    private val auth: FirebaseAuth,
    @ApplicationContext private val context: Context
) : ViewModel() {
    
    private val _todayAccounting = MutableStateFlow<UiState<DailyAccounting>>(UiState.Loading)
    val todayAccounting: StateFlow<UiState<DailyAccounting>> = _todayAccounting.asStateFlow()
    
    private val _monthlyAccounting = MutableStateFlow<UiState<MonthlyAccounting>>(UiState.Loading)
    val monthlyAccounting: StateFlow<UiState<MonthlyAccounting>> = _monthlyAccounting.asStateFlow()
    
    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()
    
    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()
    
    private var voiceHelper: VoiceRecognitionHelper? = null
    
    init {
        loadTodayAccounting()
        loadMonthlyAccounting()
    }
    
    private val userId: String?
        get() = auth.currentUser?.uid
    
    fun loadTodayAccounting() {
        viewModelScope.launch {
            val uid = userId ?: return@launch
            accountingRepository.getTodayAccounting(uid).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _todayAccounting.value = UiState.Loading
                    is Resource.Success -> {
                        resource.data?.let { _todayAccounting.value = UiState.Success(it) }
                    }
                    is Resource.Error -> _todayAccounting.value = UiState.Error(resource.message ?: "Error")
                }
            }
        }
    }
    
    fun loadMonthlyAccounting() {
        viewModelScope.launch {
            val uid = userId ?: return@launch
            val calendar = Calendar.getInstance()
            val month = calendar.get(Calendar.MONTH) + 1
            val year = calendar.get(Calendar.YEAR)
            
            accountingRepository.getMonthlyTotals(uid, month, year).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _monthlyAccounting.value = UiState.Loading
                    is Resource.Success -> {
                        resource.data?.let { _monthlyAccounting.value = UiState.Success(it) }
                    }
                    is Resource.Error -> _monthlyAccounting.value = UiState.Error(resource.message ?: "Error")
                }
            }
        }
    }
    
    /**
     * Start voice recognition
     */
    fun startVoiceRecognition() {
        voiceHelper = VoiceRecognitionHelper(
            context = context,
            onResult = { command -> processVoiceCommand(command) },
            onError = { error -> 
                _feedbackMessage.value = error
                _isListening.value = false
            },
            onListening = { listening -> _isListening.value = listening }
        )
        voiceHelper?.startListening()
    }
    
    /**
     * Stop voice recognition
     */
    fun stopVoiceRecognition() {
        voiceHelper?.stopListening()
        voiceHelper = null
    }
    
    /**
     * Process parsed voice command
     */
    private fun processVoiceCommand(command: VoiceCommand) {
        val uid = userId ?: return
        
        viewModelScope.launch {
            when (command) {
                is VoiceCommand.AddExpense -> {
                    accountingRepository.addExpense(uid, command.amount).collect { resource ->
                        when (resource) {
                            is Resource.Success -> {
                                _feedbackMessage.value = "Added ₹${command.amount.toInt()} to today's expenses"
                                resource.data?.let { _todayAccounting.value = UiState.Success(it) }
                                loadMonthlyAccounting()
                            }
                            is Resource.Error -> {
                                _feedbackMessage.value = "Failed to add expense"
                            }
                            else -> {}
                        }
                    }
                }
                
                is VoiceCommand.AddIncome -> {
                    accountingRepository.addIncome(uid, command.amount).collect { resource ->
                        when (resource) {
                            is Resource.Success -> {
                                _feedbackMessage.value = "Added ₹${command.amount.toInt()} to today's income"
                                resource.data?.let { _todayAccounting.value = UiState.Success(it) }
                                loadMonthlyAccounting()
                            }
                            is Resource.Error -> {
                                _feedbackMessage.value = "Failed to add income"
                            }
                            else -> {}
                        }
                    }
                }
                
                is VoiceCommand.Unclear -> {
                    _feedbackMessage.value = command.message
                }
                
                is VoiceCommand.Unknown -> {
                    _feedbackMessage.value = "Unknown command: ${command.rawInput}\nTry: 'today expenses 100' or 'today income 500'"
                }
            }
        }
    }
    
    fun clearFeedback() {
        _feedbackMessage.value = null
    }
    
    override fun onCleared() {
        super.onCleared()
        voiceHelper?.destroy()
    }
}
