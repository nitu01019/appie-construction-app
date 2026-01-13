package com.relo.appie.presentation.ui.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.data.local.database.AppDatabase
import com.relo.appie.data.local.entity.VoiceReminderEntity
import com.relo.appie.worker.VoiceReminderReceiver
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for Reminders Screen
 * Manages voice reminders - list, complete, delete
 */
@HiltViewModel
class RemindersViewModel @Inject constructor(
    private val database: AppDatabase,
    private val auth: FirebaseAuth,
    @ApplicationContext private val context: Context
) : ViewModel() {
    
    private val _reminders = MutableStateFlow<List<VoiceReminderEntity>>(emptyList())
    val reminders: StateFlow<List<VoiceReminderEntity>> = _reminders.asStateFlow()
    
    init {
        loadReminders()
    }
    
    private fun loadReminders() {
        val userId = auth.currentUser?.uid ?: return
        
        viewModelScope.launch {
            database.voiceReminderDao().getAllByUser(userId).collect { list ->
                _reminders.value = list.sortedByDescending { it.reminderTimeMillis }
            }
        }
    }
    
    fun markComplete(reminderId: String) {
        viewModelScope.launch {
            database.voiceReminderDao().markComplete(reminderId)
            cancelAlarm(reminderId)
        }
    }
    
    fun delete(reminderId: String) {
        viewModelScope.launch {
            database.voiceReminderDao().delete(reminderId)
            cancelAlarm(reminderId)
        }
    }
    
    private fun cancelAlarm(reminderId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        
        val intent = Intent(context, VoiceReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        alarmManager.cancel(pendingIntent)
    }
}
