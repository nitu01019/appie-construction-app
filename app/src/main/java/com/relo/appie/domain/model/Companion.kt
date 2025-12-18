package com.relo.appie.domain.model

/**
 * Companion - Worker-level entity linked to a contractor
 * Companions log in independently and auto-appear in contractor's worker list
 */
data class Companion(
    val companionId: String = "",
    val contractorId: String = "",      // Linked contractor's userId
    val userId: String = "",            // Firebase Auth UID of companion
    val name: String = "",
    val phone: String = "",
    val identifier: String = "",        // Optional identifier (Aadhar, etc.)
    val status: CompanionStatus = CompanionStatus.ACTIVE,
    val profilePhoto: String = "",
    val location: Location = Location(),
    // Financial fields
    val dailyWage: Double = 0.0,
    val totalEarnings: Double = 0.0,
    val outstandingPayment: Double = 0.0,
    // Attendance fields
    val totalDaysWorked: Int = 0,
    val lastCheckIn: Long? = null,
    val lastCheckOut: Long? = null,
    val isCheckedIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

enum class CompanionStatus {
    ACTIVE,
    INACTIVE,
    SUSPENDED
}

/**
 * User type for authentication routing
 */
enum class UserType {
    CONTRACTOR,
    COMPANION
}
