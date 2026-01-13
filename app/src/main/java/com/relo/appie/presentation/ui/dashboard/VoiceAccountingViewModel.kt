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
import com.relo.appie.util.MultiLanguageNLPParser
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
 * Uses on-device NLP - no external API needed!
 */
@HiltViewModel
class VoiceAccountingViewModel @Inject constructor(
    private val accountingRepository: DailyAccountingRepository,
    private val auth: FirebaseAuth,
    private val appDatabase: com.relo.appie.data.local.database.AppDatabase,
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
    
    private val _showTimePickerDialog = MutableStateFlow(false)
    val showTimePickerDialog: StateFlow<Boolean> = _showTimePickerDialog.asStateFlow()
    
    private val _pendingReminder = MutableStateFlow<MultiLanguageNLPParser.ParsedReminder?>(null)
    val pendingReminder: StateFlow<MultiLanguageNLPParser.ParsedReminder?> = _pendingReminder.asStateFlow()
    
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
     * Process parsed voice command - all parsing done on-device!
     */
    private fun processVoiceCommand(command: VoiceCommand) {
        val uid = userId ?: return
        
        viewModelScope.launch {
            when (command) {
                is VoiceCommand.CreateReminder -> {
                    _pendingReminder.value = command.reminderData
                    _showTimePickerDialog.value = true
                    _feedbackMessage.value = "✅ ${command.reminderData.displayMessage}"
                }
                
                is VoiceCommand.AddExpense -> {
                    handleAddExpense(uid, command.amount, command.description)
                }
                
                is VoiceCommand.AddIncome -> {
                    handleAddIncome(uid, command.amount, command.description)
                }
                
                is VoiceCommand.Unclear -> {
                    _feedbackMessage.value = "❓ ${command.message}. Say again?"
                }
                
                is VoiceCommand.Unknown -> {
                    _feedbackMessage.value = "🤔 Didn't understand: \"${command.rawInput}\"\nTry: \"500 kharch\" or \"Raju ko 500 dene hain\""
                }
            }
        }
    }

    private suspend fun handleAddExpense(uid: String, amount: Double, description: String?) {
        accountingRepository.addExpense(uid, amount).collect { resource ->
            when (resource) {
                is Resource.Success -> {
                    val msg = if (description != null) {
                        "💸 Added ₹${amount.toInt()} expense for $description"
                    } else {
                        "💸 Added ₹${amount.toInt()} to expenses"
                    }
                    _feedbackMessage.value = msg
                    resource.data?.let { _todayAccounting.value = UiState.Success(it) }
                    loadMonthlyAccounting()
                }
                is Resource.Error -> _feedbackMessage.value = "❌ Failed to add expense"
                else -> {}
            }
        }
    }
    
    private suspend fun handleAddIncome(uid: String, amount: Double, description: String?) {
        accountingRepository.addIncome(uid, amount).collect { resource ->
            when (resource) {
                is Resource.Success -> {
                    val msg = if (description != null) {
                        "💰 Added ₹${amount.toInt()} income from $description"
                    } else {
                        "💰 Added ₹${amount.toInt()} to income"
                    }
                    _feedbackMessage.value = msg
                    resource.data?.let { _todayAccounting.value = UiState.Success(it) }
                    loadMonthlyAccounting()
                }
                is Resource.Error -> _feedbackMessage.value = "❌ Failed to add income"
                else -> {}
            }
        }
    }
    
    fun scheduleReminder(timeMillis: Long) {
        val reminderData = _pendingReminder.value ?: return
        val uid = userId ?: return
        
        viewModelScope.launch {
            try {
                val reminderId = java.util.UUID.randomUUID().toString()
                val reminder = com.relo.appie.data.local.entity.VoiceReminderEntity(
                    id = reminderId,
                    userId = uid,
                    personName = reminderData.personName,
                    amount = reminderData.amount,
                    action = reminderData.action.name,
                    displayMessage = reminderData.displayMessage,
                    rawVoiceInput = "",
                    language = reminderData.language,
                    reminderTimeMillis = timeMillis,
                    createdAt = System.currentTimeMillis(),
                    isCompleted = false,
                    isNotified = false
                )
                
                appDatabase.voiceReminderDao().insert(reminder)
                scheduleAlarm(reminderId, timeMillis, reminderData.displayMessage)
                
                _feedbackMessage.value = "⏰ Reminder set for ${java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(timeMillis))}"
            } catch (e: Exception) {
                _feedbackMessage.value = "❌ Failed to set reminder"
                e.printStackTrace()
            } finally {
                _showTimePickerDialog.value = false
                _pendingReminder.value = null
            }
        }
    }
    
    private fun scheduleAlarm(reminderId: String, timeMillis: Long, message: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        
        val intent = android.content.Intent(context, com.relo.appie.worker.VoiceReminderReceiver::class.java).apply {
            putExtra("reminder_id", reminderId)
            putExtra("message", message)
        }
        
        val pendingIntent = android.app.PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    timeMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    timeMillis,
                    pendingIntent
                )
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                android.app.AlarmManager.RTC_WAKEUP,
                timeMillis,
                pendingIntent
            )
        }
    }
    
    fun dismissTimePicker() {
        _showTimePickerDialog.value = false
        _pendingReminder.value = null
    }
    
    fun clearFeedback() {
        _feedbackMessage.value = null
    }
    
    override fun onCleared() {
        super.onCleared()
        voiceHelper?.destroy()
    }
}
