package com.relo.appie.data.notification

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.relo.appie.domain.model.notification.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION ACTION HANDLER - Quick Action Execution
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Handles all notification quick actions:
 * - Mark as done/read
 * - Reply to chat
 * - Navigate to screens
 * - Snooze notifications
 * - Dismiss notifications
 * - OTP approval/rejection
 * - Call worker
 * ═══════════════════════════════════════════════════════════════════════════════
 */

@Singleton
class NotificationActionHandler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val snoozeManager: NotificationSnoozeManager,
    private val soundManager: NotificationSoundManager
) {
    
    // Navigation events to be observed by UI
    private val _navigationEvents = MutableSharedFlow<NavigationEvent>(replay = 0)
    val navigationEvents: SharedFlow<NavigationEvent> = _navigationEvents.asSharedFlow()
    
    // Action result events
    private val _actionResults = MutableSharedFlow<ActionResultEvent>(replay = 0)
    val actionResults: SharedFlow<ActionResultEvent> = _actionResults.asSharedFlow()
    
    /**
     * Navigation event data class
     */
    data class NavigationEvent(
        val destination: NavigationDestination,
        val params: Map<String, String> = emptyMap(),
        val route: String = destination.buildRoute(params)
    )
    
    /**
     * Action result event
     */
    data class ActionResultEvent(
        val notificationId: String,
        val actionType: NotificationActionType,
        val result: NotificationActionResult,
        val message: String? = null
    )
    
    /**
     * Callback interface for action execution
     */
    interface ActionCallback {
        suspend fun onMarkAsRead(notificationId: String)
        suspend fun onMarkAsDone(notificationId: String)
        suspend fun onDelete(notificationId: String)
        suspend fun onRefresh()
    }
    
    private var actionCallback: ActionCallback? = null
    
    fun setActionCallback(callback: ActionCallback) {
        actionCallback = callback
    }
    
    /**
     * Execute an action on a notification
     */
    suspend fun executeAction(
        notification: EnhancedNotification,
        action: NotificationActionType
    ): NotificationActionResult {
        return when (action) {
            is NotificationActionType.MarkDone -> handleMarkDone(notification)
            is NotificationActionType.MarkRead -> handleMarkRead(notification)
            is NotificationActionType.Reply -> handleReply(notification, action)
            is NotificationActionType.Navigate -> handleNavigate(notification, action)
            is NotificationActionType.Snooze -> handleSnooze(notification, action)
            is NotificationActionType.Dismiss -> handleDismiss(notification)
            is NotificationActionType.ViewWorker -> handleViewWorker(notification, action)
            is NotificationActionType.ViewProject -> handleViewProject(notification, action)
            is NotificationActionType.ApproveOtp -> handleApproveOtp(notification, action)
            is NotificationActionType.RejectOtp -> handleRejectOtp(notification, action)
            is NotificationActionType.CallWorker -> handleCallWorker(action)
        }
    }
    
    /**
     * Execute primary action for a notification
     */
    suspend fun executePrimaryAction(notification: EnhancedNotification): NotificationActionResult {
        val primaryAction = NotificationActionConfig.getPrimaryAction(notification.type)
        return executeAction(notification, primaryAction)
    }
    
    // Individual action handlers
    
    private suspend fun handleMarkDone(notification: EnhancedNotification): NotificationActionResult {
        return try {
            actionCallback?.onMarkAsDone(notification.id)
            emitActionResult(notification.id, NotificationActionType.MarkDone, NotificationActionResult.Success)
            NotificationActionResult.Success
        } catch (e: Exception) {
            val error = NotificationActionResult.Error(e.message ?: "Failed to mark as done")
            emitActionResult(notification.id, NotificationActionType.MarkDone, error)
            error
        }
    }
    
    private suspend fun handleMarkRead(notification: EnhancedNotification): NotificationActionResult {
        return try {
            actionCallback?.onMarkAsRead(notification.id)
            emitActionResult(notification.id, NotificationActionType.MarkRead, NotificationActionResult.Success)
            NotificationActionResult.Success
        } catch (e: Exception) {
            val error = NotificationActionResult.Error(e.message ?: "Failed to mark as read")
            emitActionResult(notification.id, NotificationActionType.MarkRead, error)
            error
        }
    }
    
    private suspend fun handleReply(
        notification: EnhancedNotification,
        action: NotificationActionType.Reply
    ): NotificationActionResult {
        // Determine navigation destination based on chat type
        val destination = when (action.chatType) {
            com.relo.appie.domain.model.notification.ChatType.PROJECT -> NavigationDestination.PROJECT_CHAT
            com.relo.appie.domain.model.notification.ChatType.DIRECT -> NavigationDestination.PROJECT_CHAT // Fallback
        }
        
        val params = mutableMapOf<String, String>()
        notification.data["projectId"]?.let { params["projectId"] = it }
        notification.data["projectName"]?.let { params["projectName"] = it }
        notification.data["chatId"]?.let { params["chatId"] = it }
        
        _navigationEvents.emit(NavigationEvent(destination, params))
        
        // Mark as read
        actionCallback?.onMarkAsRead(notification.id)
        
        return NotificationActionResult.NavigateTo(destination.buildRoute(params))
    }
    
    private suspend fun handleNavigate(
        notification: EnhancedNotification,
        action: NotificationActionType.Navigate
    ): NotificationActionResult {
        val params = action.params.toMutableMap()
        
        // Add any relevant data from notification
        notification.data.forEach { (key, value) ->
            if (!params.containsKey(key)) {
                params[key] = value
            }
        }
        
        _navigationEvents.emit(NavigationEvent(action.destination, params))
        
        // Mark as read
        actionCallback?.onMarkAsRead(notification.id)
        
        return NotificationActionResult.NavigateTo(action.destination.buildRoute(params))
    }
    
    private suspend fun handleSnooze(
        notification: EnhancedNotification,
        action: NotificationActionType.Snooze
    ): NotificationActionResult {
        return try {
            snoozeManager.snoozeNotification(notification, action.duration)
            actionCallback?.onRefresh()
            
            emitActionResult(
                notification.id, 
                action, 
                NotificationActionResult.Success,
                "Snoozed for ${action.duration.displayName}"
            )
            NotificationActionResult.Success
        } catch (e: Exception) {
            val error = NotificationActionResult.Error(e.message ?: "Failed to snooze")
            emitActionResult(notification.id, action, error)
            error
        }
    }
    
    private suspend fun handleDismiss(notification: EnhancedNotification): NotificationActionResult {
        return try {
            actionCallback?.onDelete(notification.id)
            emitActionResult(notification.id, NotificationActionType.Dismiss, NotificationActionResult.Success)
            NotificationActionResult.Success
        } catch (e: Exception) {
            val error = NotificationActionResult.Error(e.message ?: "Failed to dismiss")
            emitActionResult(notification.id, NotificationActionType.Dismiss, error)
            error
        }
    }
    
    private suspend fun handleViewWorker(
        notification: EnhancedNotification,
        action: NotificationActionType.ViewWorker
    ): NotificationActionResult {
        val workerId = action.workerId.ifEmpty { notification.data["workerId"] ?: "" }
        
        if (workerId.isEmpty()) {
            return NotificationActionResult.Error("Worker ID not found")
        }
        
        val params = mapOf("workerId" to workerId)
        _navigationEvents.emit(NavigationEvent(NavigationDestination.WORKER_DETAIL, params))
        
        actionCallback?.onMarkAsRead(notification.id)
        
        return NotificationActionResult.NavigateTo(NavigationDestination.WORKER_DETAIL.buildRoute(params))
    }
    
    private suspend fun handleViewProject(
        notification: EnhancedNotification,
        action: NotificationActionType.ViewProject
    ): NotificationActionResult {
        val projectId = action.projectId.ifEmpty { notification.data["projectId"] ?: "" }
        
        if (projectId.isEmpty()) {
            return NotificationActionResult.Error("Project ID not found")
        }
        
        val params = mapOf("projectId" to projectId)
        _navigationEvents.emit(NavigationEvent(NavigationDestination.PROJECT_DETAIL, params))
        
        actionCallback?.onMarkAsRead(notification.id)
        
        return NotificationActionResult.NavigateTo(NavigationDestination.PROJECT_DETAIL.buildRoute(params))
    }
    
    private suspend fun handleApproveOtp(
        notification: EnhancedNotification,
        action: NotificationActionType.ApproveOtp
    ): NotificationActionResult {
        // This would integrate with OTP approval logic
        // For now, emit success and mark as done
        return try {
            actionCallback?.onMarkAsDone(notification.id)
            
            emitActionResult(
                notification.id,
                action,
                NotificationActionResult.Success,
                "OTP Approved"
            )
            NotificationActionResult.Success
        } catch (e: Exception) {
            NotificationActionResult.Error(e.message ?: "Failed to approve OTP")
        }
    }
    
    private suspend fun handleRejectOtp(
        notification: EnhancedNotification,
        action: NotificationActionType.RejectOtp
    ): NotificationActionResult {
        return try {
            actionCallback?.onMarkAsDone(notification.id)
            
            emitActionResult(
                notification.id,
                action,
                NotificationActionResult.Success,
                "OTP Rejected"
            )
            NotificationActionResult.Success
        } catch (e: Exception) {
            NotificationActionResult.Error(e.message ?: "Failed to reject OTP")
        }
    }
    
    private suspend fun handleCallWorker(action: NotificationActionType.CallWorker): NotificationActionResult {
        return try {
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:${action.phoneNumber}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            NotificationActionResult.Success
        } catch (e: Exception) {
            NotificationActionResult.Error("Cannot make call: ${e.message}")
        }
    }
    
    private suspend fun emitActionResult(
        notificationId: String,
        action: NotificationActionType,
        result: NotificationActionResult,
        message: String? = null
    ) {
        _actionResults.emit(ActionResultEvent(notificationId, action, result, message))
    }
}
