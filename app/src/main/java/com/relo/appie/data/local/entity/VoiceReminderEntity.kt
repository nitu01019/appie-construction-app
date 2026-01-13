package com.relo.appie.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room Entity for Voice Reminders
 * Stored locally for offline support
 */
@Entity(tableName = "voice_reminders")
data class VoiceReminderEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val personName: String,
    val amount: Double,
    val action: String,           // "GIVE" or "RECEIVE"
    val displayMessage: String,
    val rawVoiceInput: String,
    val language: String,
    val reminderTimeMillis: Long,
    val createdAt: Long,
    val isCompleted: Boolean,
    val isNotified: Boolean
)
