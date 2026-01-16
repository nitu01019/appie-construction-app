package com.relo.appie.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

/**
 * Realtime Notification Model for Contractor App
 * 
 * Used for instant updates when Companions perform actions.
 */
data class ContractorNotification(
    val id: String = UUID.randomUUID().toString(),
    val type: NotificationType = NotificationType.INFO,
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    val actionPayload: Map<String, String> = emptyMap(),
    @ServerTimestamp val timestamp: Timestamp? = null,
    val companionId: String? = null,
    val projectId: String? = null,
    val companionName: String? = null
)


