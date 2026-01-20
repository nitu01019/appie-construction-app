package com.relo.appie.domain.model.notification

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION ACTIONS - Quick Action System
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Defines all possible quick actions that can be performed on notifications:
 * - Mark as done/read
 * - Reply (for chat notifications)
 * - Navigate to relevant screen
 * - Snooze for later
 * - Dismiss/Delete
 * ═══════════════════════════════════════════════════════════════════════════════
 */

/**
 * Sealed class representing notification action types
 * Using sealed class for type-safe exhaustive handling
 */
sealed class NotificationActionType(
    val id: String,
    val displayName: String,
    val displayNameHindi: String,
    val iconName: String
) {
    /**
     * Mark notification as done/completed
     */
    object MarkDone : NotificationActionType(
        id = "mark_done",
        displayName = "Done",
        displayNameHindi = "पूर्ण",
        iconName = "check_circle"
    )
    
    /**
     * Mark notification as read
     */
    object MarkRead : NotificationActionType(
        id = "mark_read",
        displayName = "Mark Read",
        displayNameHindi = "पढ़ा हुआ",
        iconName = "done"
    )
    
    /**
     * Reply to a chat message
     */
    data class Reply(
        val chatId: String,
        val chatType: ChatType = ChatType.DIRECT
    ) : NotificationActionType(
        id = "reply",
        displayName = "Reply",
        displayNameHindi = "जवाब दें",
        iconName = "reply"
    )
    
    /**
     * Navigate to a specific screen
     */
    data class Navigate(
        val destination: NavigationDestination,
        val params: Map<String, String> = emptyMap()
    ) : NotificationActionType(
        id = "navigate",
        displayName = "Open",
        displayNameHindi = "खोलें",
        iconName = "open_in_new"
    )
    
    /**
     * Snooze notification for later
     */
    data class Snooze(
        val duration: SnoozeDuration = SnoozeDuration.ONE_HOUR
    ) : NotificationActionType(
        id = "snooze",
        displayName = "Snooze",
        displayNameHindi = "स्नूज़",
        iconName = "snooze"
    )
    
    /**
     * Dismiss/delete the notification
     */
    object Dismiss : NotificationActionType(
        id = "dismiss",
        displayName = "Dismiss",
        displayNameHindi = "खारिज करें",
        iconName = "close"
    )
    
    /**
     * View worker details
     */
    data class ViewWorker(
        val workerId: String,
        val workerName: String = ""
    ) : NotificationActionType(
        id = "view_worker",
        displayName = "View Worker",
        displayNameHindi = "श्रमिक देखें",
        iconName = "person"
    )
    
    /**
     * View project details
     */
    data class ViewProject(
        val projectId: String,
        val projectName: String = ""
    ) : NotificationActionType(
        id = "view_project",
        displayName = "View Project",
        displayNameHindi = "प्रोजेक्ट देखें",
        iconName = "business"
    )
    
    /**
     * Approve OTP request
     */
    data class ApproveOtp(
        val requestId: String,
        val workerId: String
    ) : NotificationActionType(
        id = "approve_otp",
        displayName = "Approve",
        displayNameHindi = "स्वीकृत करें",
        iconName = "check"
    )
    
    /**
     * Reject OTP request
     */
    data class RejectOtp(
        val requestId: String,
        val workerId: String
    ) : NotificationActionType(
        id = "reject_otp",
        displayName = "Reject",
        displayNameHindi = "अस्वीकार करें",
        iconName = "close"
    )
    
    /**
     * Call worker
     */
    data class CallWorker(
        val phoneNumber: String,
        val workerName: String = ""
    ) : NotificationActionType(
        id = "call",
        displayName = "Call",
        displayNameHindi = "कॉल करें",
        iconName = "call"
    )
}

/**
 * Chat types for reply action
 */
enum class ChatType {
    // GLOBAL removed - only project chat is needed
    PROJECT,
    DIRECT
}

/**
 * Navigation destinations for navigate action
 */
enum class NavigationDestination(val route: String) {
    GLOBAL_CHAT("global_chat"),
    PROJECT_CHAT("project_chat/{projectId}/{projectName}"),
    WORKER_DETAIL("worker_detail/{workerId}"),
    PROJECT_DETAIL("project_detail/{projectId}"),
    ATTENDANCE_SCREEN("attendance"),
    OTP_REQUESTS("otp_requests"),
    DASHBOARD("dashboard"),
    SETTINGS("settings");
    
    fun buildRoute(params: Map<String, String>): String {
        var result = route
        params.forEach { (key, value) ->
            result = result.replace("{$key}", value)
        }
        return result
    }
}

/**
 * Action result after executing an action
 */
sealed class NotificationActionResult {
    object Success : NotificationActionResult()
    data class Error(val message: String) : NotificationActionResult()
    data class NavigateTo(val route: String) : NotificationActionResult()
    object RequiresConfirmation : NotificationActionResult()
}

/**
 * Configuration for which actions are available per notification category
 */
object NotificationActionConfig {
    
    /**
     * Get available actions for a notification category
     */
    fun getActionsForCategory(category: NotificationCategory): List<NotificationActionType> {
        return when (category) {
            // Chat notifications - Reply, Navigate, Snooze
            NotificationCategory.CHAT_GLOBAL -> listOf(
                NotificationActionType.Navigate(NavigationDestination.GLOBAL_CHAT),
                NotificationActionType.Snooze(),
                NotificationActionType.Dismiss
            )
            
            NotificationCategory.CHAT_PROJECT -> listOf(
                NotificationActionType.Reply("", ChatType.PROJECT),
                NotificationActionType.Snooze(),
                NotificationActionType.Dismiss
            )
            
            NotificationCategory.CHAT_DIRECT -> listOf(
                NotificationActionType.Reply("", ChatType.DIRECT),
                NotificationActionType.Snooze(),
                NotificationActionType.Dismiss
            )
            
            // Attendance - View, Mark Done, Snooze
            NotificationCategory.ATTENDANCE_CHECK_IN,
            NotificationCategory.ATTENDANCE_CHECK_OUT,
            NotificationCategory.ATTENDANCE_ABSENT -> listOf(
                NotificationActionType.MarkDone,
                NotificationActionType.ViewWorker(""),
                NotificationActionType.Snooze(),
                NotificationActionType.Dismiss
            )
            
            // OTP - Approve, Reject
            NotificationCategory.OTP_REQUEST -> listOf(
                NotificationActionType.ApproveOtp("", ""),
                NotificationActionType.RejectOtp("", ""),
                NotificationActionType.Dismiss
            )
            
            NotificationCategory.OTP_VERIFIED -> listOf(
                NotificationActionType.MarkDone,
                NotificationActionType.Dismiss
            )
            
            // Project - View, Snooze
            NotificationCategory.PROJECT_UPDATE,
            NotificationCategory.PROJECT_DEADLINE,
            NotificationCategory.PROJECT_MILESTONE -> listOf(
                NotificationActionType.ViewProject(""),
                NotificationActionType.Snooze(),
                NotificationActionType.Dismiss
            )
            
            // Worker - View, Call, Snooze
            NotificationCategory.WORKER_COUNT,
            NotificationCategory.WORKER_REQUEST,
            NotificationCategory.WORKER_ASSIGNMENT -> listOf(
                NotificationActionType.ViewWorker(""),
                NotificationActionType.Snooze(),
                NotificationActionType.Dismiss
            )
            
            // System - Mark Read, Dismiss
            NotificationCategory.SYSTEM_ALERT,
            NotificationCategory.SYSTEM_INFO,
            NotificationCategory.SYSTEM_REMINDER -> listOf(
                NotificationActionType.MarkRead,
                NotificationActionType.Snooze(),
                NotificationActionType.Dismiss
            )
        }
    }
    
    /**
     * Get primary action for quick tap
     */
    fun getPrimaryAction(category: NotificationCategory): NotificationActionType {
        return when (category) {
            NotificationCategory.CHAT_GLOBAL -> NotificationActionType.Navigate(NavigationDestination.GLOBAL_CHAT)
            NotificationCategory.CHAT_PROJECT,
            NotificationCategory.CHAT_DIRECT -> NotificationActionType.Reply("", ChatType.DIRECT)
            NotificationCategory.OTP_REQUEST -> NotificationActionType.ApproveOtp("", "")
            else -> NotificationActionType.MarkDone
        }
    }
}
