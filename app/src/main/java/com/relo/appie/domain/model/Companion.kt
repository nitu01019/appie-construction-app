package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable

/**
 * Companion - Worker-level entity linked to a contractor
 * Companions log in independently and auto-appear in contractor's worker list
 * @Immutable - Compose stability optimization for companion lists
 */
@Immutable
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
    val dailyWage: Double = 500.0,      // Default ₹500
    val totalEarnings: Double = 0.0,
    val outstandingPayment: Double = 0.0,
    // Attendance fields
    val totalDaysWorked: Int = 0,
    val lastCheckIn: Long = 0L,
    val lastCheckOut: Long = 0L,
    val isCheckedIn: Boolean = false,
    // Today's attendance state
    val todayAttendanceState: AttendanceState = AttendanceState.NOT_STARTED,
    val todayAttendanceType: AttendanceType = AttendanceType.ABSENT,
    val todayEarnings: Double = 0.0,
    // Weekly/Monthly summaries (calculated from attendance records)
    val thisWeekDays: Int = 0,
    val thisWeekEarnings: Double = 0.0,
    val thisMonthDays: Int = 0,
    val thisMonthEarnings: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    // Worker availability for booking system
    val availability: WorkerAvailability = WorkerAvailability.OFFLINE,
    // Skill for matching with customer requests
    val skill: String = "HELPER",
    // Rating from completed jobs
    val rating: Double = 0.0,
    val totalJobsCompleted: Int = 0,
    val totalReviews: Int = 0,
    // Verification status
    val verified: Boolean = false
)

/**
 * Worker Availability Status
 * Controls whether worker receives booking requests
 */
enum class WorkerAvailability {
    AVAILABLE,  // Online - Ready for bookings
    OFFLINE,    // Offline - Not accepting jobs
    BUSY        // Currently on a job
}

enum class CompanionStatus {
    ACTIVE,
    INACTIVE,
    SUSPENDED
}

/**
 * Attendance state for the current day
 */
enum class AttendanceState {
    NOT_STARTED,    // Not checked in yet
    CHECKED_IN,     // Checked in, not checked out
    CHECKED_OUT     // Day completed
}

/**
 * Attendance classification based on working hours
 */
enum class AttendanceType {
    FULL_DAY,   // >= 6 hours
    HALF_DAY,   // < 6 hours but > 0
    ABSENT      // No attendance
}

/**
 * User type for authentication routing
 */
enum class UserType {
    CONTRACTOR,
    COMPANION
}

