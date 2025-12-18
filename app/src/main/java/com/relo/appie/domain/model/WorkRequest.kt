package com.relo.appie.domain.model

/**
 * Work Request (Ping) from Companion to Contractor
 * Used for the ping system where companions request work
 */
data class WorkRequest(
    val requestId: String = "",
    val companionId: String = "",
    val companionName: String = "",
    val companionPhone: String = "",
    val contractorId: String = "",
    val status: RequestStatus = RequestStatus.PENDING,
    val message: String = "Sir, I want to work",
    val companionLocation: Location = Location(),
    val assignedProjectId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val respondedAt: Long? = null
)

/**
 * Status of a work request ping
 */
enum class RequestStatus {
    PENDING,    // Waiting for contractor response
    ACCEPTED,   // Contractor accepted, companion linked to project
    REJECTED,   // Contractor declined
    EXPIRED     // No response within time limit
}
