package com.relo.appie.domain.model.notification

import java.util.UUID

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ENHANCED NOTIFICATION MODELS - Industry-Level Notification System
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Comprehensive notification data models supporting:
 * - Grouping by type (Chat, Attendance, OTP, Project, etc.)
 * - Snooze functionality with multiple duration options
 * - Priority levels for importance sorting
 * - Quick action support
 * - Sound/Vibration pattern configuration
 * ═══════════════════════════════════════════════════════════════════════════════
 */

/**
 * Enhanced notification with all advanced features
 */
data class EnhancedNotification(
    val id: String = UUID.randomUUID().toString(),
    val type: NotificationCategory,
    val title: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val priority: NotificationPriority = NotificationPriority.NORMAL,
    val snoozeState: SnoozeState = SnoozeState.None,
    val data: Map<String, String> = emptyMap(),
    val actions: List<NotificationActionType> = emptyList(),
    val groupKey: String? = null, // For stacking similar notifications
    val soundPattern: SoundPattern = SoundPattern.DEFAULT,
    val vibrationPattern: VibrationPattern = VibrationPattern.DEFAULT
)

/**
 * Notification categories for grouping
 * Each category has its own visual styling and behavior
 */
enum class NotificationCategory(
    val displayName: String,
    val displayNameHindi: String,
    val groupTitle: String
) {
    // Attendance related
    ATTENDANCE_CHECK_IN("Check In", "चेक इन", "Attendance"),
    ATTENDANCE_CHECK_OUT("Check Out", "चेक आउट", "Attendance"),
    ATTENDANCE_ABSENT("Absent", "अनुपस्थित", "Attendance"),
    
    // Chat related
    CHAT_GLOBAL("Global Chat", "ग्लोबल चैट", "Chat"),
    CHAT_PROJECT("Project Chat", "प्रोजेक्ट चैट", "Chat"),
    CHAT_DIRECT("Direct Message", "डायरेक्ट मैसेज", "Chat"),
    
    // OTP related
    OTP_REQUEST("OTP Request", "OTP अनुरोध", "OTP"),
    OTP_VERIFIED("OTP Verified", "OTP सत्यापित", "OTP"),
    
    // Project related
    PROJECT_UPDATE("Project Update", "प्रोजेक्ट अपडेट", "Project"),
    PROJECT_DEADLINE("Deadline", "समय सीमा", "Project"),
    PROJECT_MILESTONE("Milestone", "माइलस्टोन", "Project"),
    
    // Worker related
    WORKER_COUNT("Worker Count", "श्रमिक गणना", "Workers"),
    WORKER_REQUEST("Work Request", "कार्य अनुरोध", "Workers"),
    WORKER_ASSIGNMENT("Assignment", "असाइनमेंट", "Workers"),
    
    // System
    SYSTEM_ALERT("Alert", "अलर्ट", "System"),
    SYSTEM_INFO("Info", "जानकारी", "System"),
    SYSTEM_REMINDER("Reminder", "रिमाइंडर", "System");
    
    companion object {
        /**
         * Get group name for a category
         */
        fun getGroupForCategory(category: NotificationCategory): NotificationGroupType {
            return when (category) {
                ATTENDANCE_CHECK_IN, ATTENDANCE_CHECK_OUT, ATTENDANCE_ABSENT -> NotificationGroupType.ATTENDANCE
                CHAT_GLOBAL, CHAT_PROJECT, CHAT_DIRECT -> NotificationGroupType.CHAT
                OTP_REQUEST, OTP_VERIFIED -> NotificationGroupType.OTP
                PROJECT_UPDATE, PROJECT_DEADLINE, PROJECT_MILESTONE -> NotificationGroupType.PROJECT
                WORKER_COUNT, WORKER_REQUEST, WORKER_ASSIGNMENT -> NotificationGroupType.WORKER
                SYSTEM_ALERT, SYSTEM_INFO, SYSTEM_REMINDER -> NotificationGroupType.SYSTEM
            }
        }
    }
}

/**
 * High-level notification groups for UI display
 */
enum class NotificationGroupType(
    val displayName: String,
    val displayNameHindi: String,
    val iconName: String
) {
    ATTENDANCE("Attendance", "उपस्थिति", "login"),
    CHAT("Chat", "चैट", "chat"),
    OTP("OTP", "OTP", "key"),
    PROJECT("Project", "प्रोजेक्ट", "business"),
    WORKER("Workers", "श्रमिक", "people"),
    SYSTEM("System", "सिस्टम", "notifications");
    
    companion object {
        fun fromCategory(category: NotificationCategory): NotificationGroupType {
            return NotificationCategory.getGroupForCategory(category)
        }
    }
}

/**
 * Priority levels for notification importance
 */
enum class NotificationPriority(val weight: Int) {
    LOW(0),
    NORMAL(1),
    HIGH(2),
    URGENT(3);
    
    companion object {
        fun fromString(value: String): NotificationPriority {
            return entries.find { it.name.equals(value, ignoreCase = true) } ?: NORMAL
        }
    }
}

/**
 * Snooze state management
 */
sealed class SnoozeState {
    object None : SnoozeState()
    
    data class Snoozed(
        val snoozeUntil: Long,
        val snoozeDuration: SnoozeDuration,
        val originalTimestamp: Long
    ) : SnoozeState()
    
    fun isSnoozed(): Boolean = this is Snoozed
    
    fun isSnoozeExpired(): Boolean {
        return when (this) {
            is Snoozed -> System.currentTimeMillis() >= snoozeUntil
            else -> false
        }
    }
}

/**
 * Predefined snooze duration options
 */
enum class SnoozeDuration(
    val displayName: String,
    val displayNameHindi: String,
    val durationMillis: Long
) {
    ONE_HOUR("1 Hour", "1 घंटा", 60 * 60 * 1000L),
    FOUR_HOURS("4 Hours", "4 घंटे", 4 * 60 * 60 * 1000L),
    TOMORROW_MORNING("Tomorrow 9 AM", "कल सुबह 9 बजे", -1L), // Calculated dynamically
    CUSTOM("Custom", "कस्टम", -1L);
    
    companion object {
        /**
         * Calculate actual snooze time for TOMORROW_MORNING
         */
        fun calculateTomorrowMorning(): Long {
            val calendar = java.util.Calendar.getInstance().apply {
                add(java.util.Calendar.DAY_OF_MONTH, 1)
                set(java.util.Calendar.HOUR_OF_DAY, 9)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            return calendar.timeInMillis
        }
        
        /**
         * Get snooze until timestamp for a duration
         */
        fun getSnoozeUntil(duration: SnoozeDuration): Long {
            return when (duration) {
                TOMORROW_MORNING -> calculateTomorrowMorning()
                CUSTOM -> System.currentTimeMillis() // Should be set manually
                else -> System.currentTimeMillis() + duration.durationMillis
            }
        }
    }
}

/**
 * Sound patterns for different notification types
 */
enum class SoundPattern(
    val resourceName: String,
    val description: String
) {
    DEFAULT("notification_default", "Default notification sound"),
    CHAT("notification_chat", "Chat message sound"),
    URGENT("notification_urgent", "Urgent alert sound"),
    ATTENDANCE("notification_attendance", "Attendance notification"),
    OTP("notification_otp", "OTP request sound"),
    SILENT("silent", "No sound"),
    SOFT("notification_soft", "Soft notification");
    
    companion object {
        fun forCategory(category: NotificationCategory): SoundPattern {
            return when (category) {
                NotificationCategory.CHAT_GLOBAL,
                NotificationCategory.CHAT_PROJECT,
                NotificationCategory.CHAT_DIRECT -> CHAT
                
                NotificationCategory.OTP_REQUEST,
                NotificationCategory.OTP_VERIFIED -> OTP
                
                NotificationCategory.ATTENDANCE_CHECK_IN,
                NotificationCategory.ATTENDANCE_CHECK_OUT,
                NotificationCategory.ATTENDANCE_ABSENT -> ATTENDANCE
                
                NotificationCategory.SYSTEM_ALERT,
                NotificationCategory.PROJECT_DEADLINE -> URGENT
                
                else -> DEFAULT
            }
        }
    }
}

/**
 * Vibration patterns for different notification types
 */
enum class VibrationPattern(
    val pattern: LongArray,
    val description: String
) {
    DEFAULT(longArrayOf(0, 250, 100, 250), "Default vibration"),
    SHORT(longArrayOf(0, 100), "Short buzz"),
    LONG(longArrayOf(0, 500), "Long buzz"),
    DOUBLE(longArrayOf(0, 200, 100, 200), "Double buzz"),
    URGENT(longArrayOf(0, 300, 100, 300, 100, 300), "Urgent triple buzz"),
    PATTERN_SOS(longArrayOf(0, 100, 100, 100, 100, 100, 300, 100, 300, 100, 300, 100, 100, 100, 100, 100, 100), "SOS pattern"),
    SILENT(longArrayOf(0), "No vibration");
    
    companion object {
        fun forCategory(category: NotificationCategory): VibrationPattern {
            return when (category) {
                NotificationCategory.CHAT_GLOBAL,
                NotificationCategory.CHAT_PROJECT,
                NotificationCategory.CHAT_DIRECT -> SHORT
                
                NotificationCategory.OTP_REQUEST -> DOUBLE
                
                NotificationCategory.SYSTEM_ALERT,
                NotificationCategory.PROJECT_DEADLINE -> URGENT
                
                NotificationCategory.ATTENDANCE_CHECK_IN,
                NotificationCategory.ATTENDANCE_CHECK_OUT -> DEFAULT
                
                else -> DEFAULT
            }
        }
    }
}
