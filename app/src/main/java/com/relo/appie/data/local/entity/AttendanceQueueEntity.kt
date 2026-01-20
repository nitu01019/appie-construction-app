package com.relo.appie.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ATTENDANCE QUEUE ENTITY - Room Database Entity for Offline Attendance Storage
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * SCALABILITY: Designed for millions of concurrent check-ins
 * 
 * Used for:
 * - Offline-first attendance (store before syncing to Firestore)
 * - Queue management for batch processing
 * - Retry mechanism for failed syncs
 * - Idempotency (one check-in per worker per day)
 * 
 * QUEUE LIFECYCLE:
 * ┌─────────────────────────────────────────────────────────────────────────────┐
 * │  PENDING → PROCESSING → SYNCED                                             │
 * │    🕐         ⏳          ✓                                                 │
 * │              ↓                                                              │
 * │           FAILED → (retry) → PROCESSING                                    │
 * │              ❌                                                             │
 * └─────────────────────────────────────────────────────────────────────────────┘
 * 
 * Backend devs: This entity stores attendance records locally before syncing.
 * The AttendanceQueueManager processes these in batches for efficiency.
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Entity(tableName = "attendance_queue")
data class AttendanceQueueEntity(
    @PrimaryKey val queueId: String,  // Unique ID: {companionId}_{dateString}_{type}
    
    // ═══════════════════════════════════════════════════════════════════════════
    // ATTENDANCE TYPE
    // ═══════════════════════════════════════════════════════════════════════════
    val type: AttendanceType,  // CHECK_IN or CHECK_OUT
    
    // ═══════════════════════════════════════════════════════════════════════════
    // WORKER INFO
    // ═══════════════════════════════════════════════════════════════════════════
    val companionId: String,
    val companionName: String,
    val contractorId: String,  // Manager who receives notification
    val dailyWage: Double = 500.0,
    val phone: String = "",
    
    // ═══════════════════════════════════════════════════════════════════════════
    // LOCATION DATA
    // ═══════════════════════════════════════════════════════════════════════════
    val latitude: Double,
    val longitude: Double,
    val address: String = "",
    
    // ═══════════════════════════════════════════════════════════════════════════
    // PHOTO DATA
    // ═══════════════════════════════════════════════════════════════════════════
    val localPhotoUri: String = "",   // Local file path (before upload)
    val uploadedPhotoUrl: String = "", // Firebase Storage URL (after upload)
    
    // ═══════════════════════════════════════════════════════════════════════════
    // TIMESTAMPS
    // ═══════════════════════════════════════════════════════════════════════════
    val timestamp: Long,              // When the action occurred
    val dateString: String,           // YYYY-MM-DD format for idempotency
    val formattedTime: String = "",   // Human readable: "09:30 AM"
    
    // ═══════════════════════════════════════════════════════════════════════════
    // CHECK-OUT SPECIFIC (only for CHECK_OUT type)
    // ═══════════════════════════════════════════════════════════════════════════
    val checkInTime: Long = 0L,       // Original check-in timestamp
    val hoursWorked: Double = 0.0,
    val todayEarnings: Double = 0.0,
    val classification: String = "",   // FULL_DAY, HALF_DAY, ABSENT
    
    // ═══════════════════════════════════════════════════════════════════════════
    // QUEUE STATUS
    // ═══════════════════════════════════════════════════════════════════════════
    val status: QueueStatus = QueueStatus.PENDING,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val processedAt: Long? = null,
    
    // ═══════════════════════════════════════════════════════════════════════════
    // FIRESTORE REFERENCES (populated after sync)
    // ═══════════════════════════════════════════════════════════════════════════
    val firestoreAttendanceId: String? = null,
    val firestoreNotificationId: String? = null
)

/**
 * Attendance action type
 */
enum class AttendanceType {
    CHECK_IN,
    CHECK_OUT
}

/**
 * Queue processing status
 */
enum class QueueStatus {
    PENDING,      // Waiting to be processed
    PROCESSING,   // Currently being processed
    SYNCED,       // Successfully synced to Firestore
    FAILED        // Failed (will retry)
}
