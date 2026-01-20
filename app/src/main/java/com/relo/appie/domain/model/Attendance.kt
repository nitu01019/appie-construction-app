package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * Attendance model as per PRD Feature 4.3: Mark Attendance
 * @Immutable - Compose stability optimization for attendance lists
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@Immutable
data class Attendance(
    val attendanceId: String = "",
    val workerId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val workerName: String = "",
    @ServerTimestamp val date: Timestamp? = null,
    val status: AttendanceStatus = AttendanceStatus.PRESENT,
    val regularHours: Double = 8.0,
    val overtimeHours: Double = 0.0,
    val dailyWage: Double = 0.0,
    val wageForDay: Double = 0.0, // Calculated
    val notes: String = "",
    @ServerTimestamp val markedAt: Timestamp? = null,
    val markedBy: String = "",
    // New fields for detailed check-in/out info
    val checkInTime: Timestamp? = null,
    val checkOutTime: Timestamp? = null,
    val checkInPhotoUrl: String = "",
    val checkOutPhotoUrl: String = "",
    val checkInAddress: String = "",
    val checkOutAddress: String = "",
    // Location coordinates for check-in
    val checkInLatitude: Double = 0.0,
    val checkInLongitude: Double = 0.0,
    // Location coordinates for check-out
    val checkOutLatitude: Double = 0.0,
    val checkOutLongitude: Double = 0.0
)

enum class AttendanceStatus {
    PRESENT,
    ABSENT,
    HALF_DAY,
    CHECKED_IN,
    CHECKED_OUT
}
