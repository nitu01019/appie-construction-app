package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable

/**
 * @Immutable - Compose stability optimization for notification lists
 */
@Immutable
data class Notification(
    val notificationId: String = "",
    val contractorId: String = "",
    val type: NotificationType = NotificationType.EXPENSE,
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    val data: Map<String, String> = emptyMap(),
    val timestamp: Long = 0L
)

enum class NotificationType {
    EXPENSE,
    PROJECT,
    CHAT,
    REVIEW,
    LOGIN_REQUEST,
    WORK_UPDATE,
    INFO,
    ALERT,
    CHECKIN,
    CHECKOUT,
    WORKER_COUNT
}
