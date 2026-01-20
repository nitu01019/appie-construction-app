package com.relo.appie.domain.model

/**
 * Work request from companion to contractor for job assignment.
 */
data class WorkRequest(
    val requestId: String = "",
    val companionId: String = "",
    val companionName: String = "",
    val contractorId: String = "",
    val assignedProjectId: String = "",
    val message: String = "Sir, I want to work",
    val status: RequestStatus = RequestStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Status lifecycle for work requests.
 */
enum class RequestStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    EXPIRED
}
