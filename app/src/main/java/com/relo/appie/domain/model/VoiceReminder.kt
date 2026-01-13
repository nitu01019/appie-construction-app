package com.relo.appie.domain.model

/**
 * Voice Reminder - Created from voice commands
 * Example: "Raju se 500 lene hain" → Person: Raju, Amount: 500, Action: RECEIVE
 */
data class VoiceReminder(
    val id: String = "",
    val userId: String = "",
    val personName: String,
    val amount: Double,
    val action: ReminderAction,
    val displayMessage: String,    // "Raju से ₹500 लेने हैं"
    val rawVoiceInput: String,     // Original transcribed text
    val language: String = "hi",   // hi, en, doi
    val reminderTimeMillis: Long,  // When to remind
    val createdAt: Long = System.currentTimeMillis(),
    val isCompleted: Boolean = false,
    val isNotified: Boolean = false
)

/**
 * Action type - Give or Receive money
 */
enum class ReminderAction {
    GIVE,      // दें / dena / give
    RECEIVE    // लेने / lena / take
}
