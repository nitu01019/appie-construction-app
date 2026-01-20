package com.relo.appie.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.relo.appie.data.local.entity.AttendanceQueueEntity
import com.relo.appie.data.local.entity.AttendanceType
import com.relo.appie.data.local.entity.QueueStatus
import kotlinx.coroutines.flow.Flow

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ATTENDANCE QUEUE DAO - Room Database Access Object
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * SCALABILITY: Optimized queries for high-volume attendance processing
 * 
 * Used for:
 * - Offline attendance queue management
 * - Batch processing of pending check-ins/check-outs
 * - Retry mechanism for failed syncs
 * - Idempotency checks (one action per worker per day)
 * 
 * Backend devs: This DAO is used by AttendanceQueueManager for queue operations.
 * All queries are optimized with proper indexes for fast lookups.
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Dao
interface AttendanceQueueDao {

    // ═══════════════════════════════════════════════════════════════════════════
    // QUEUE OPERATIONS - Core queue management
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Get all pending items ready for processing
     * Orders by timestamp to maintain FIFO order
     */
    @Query("SELECT * FROM attendance_queue WHERE status = :status ORDER BY createdAt ASC")
    suspend fun getByStatus(status: QueueStatus): List<AttendanceQueueEntity>

    /**
     * Get pending items as Flow for reactive updates
     */
    @Query("SELECT * FROM attendance_queue WHERE status = 'PENDING' ORDER BY createdAt ASC")
    fun observePendingItems(): Flow<List<AttendanceQueueEntity>>

    /**
     * Get next batch of pending items for processing
     * @param limit Max items to process in one batch (default 10)
     */
    @Query("SELECT * FROM attendance_queue WHERE status = 'PENDING' ORDER BY createdAt ASC LIMIT :limit")
    suspend fun getNextBatch(limit: Int = 10): List<AttendanceQueueEntity>

    /**
     * Get items that failed but can be retried
     * @param maxRetries Maximum retry attempts allowed
     */
    @Query("SELECT * FROM attendance_queue WHERE status = 'FAILED' AND retryCount < :maxRetries ORDER BY createdAt ASC")
    suspend fun getRetryableItems(maxRetries: Int = 5): List<AttendanceQueueEntity>

    // ═══════════════════════════════════════════════════════════════════════════
    // IDEMPOTENCY CHECKS - Prevent duplicate entries
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Check if attendance already exists for this worker on this date
     * Used for idempotency - one check-in/check-out per day per worker
     */
    @Query("SELECT * FROM attendance_queue WHERE companionId = :companionId AND dateString = :dateString AND type = :type LIMIT 1")
    suspend fun findExisting(companionId: String, dateString: String, type: AttendanceType): AttendanceQueueEntity?

    /**
     * Check if worker has checked in today (for check-out validation)
     */
    @Query("SELECT * FROM attendance_queue WHERE companionId = :companionId AND dateString = :dateString AND type = 'CHECK_IN' AND status = 'SYNCED' LIMIT 1")
    suspend fun findTodayCheckIn(companionId: String, dateString: String): AttendanceQueueEntity?

    /**
     * Get by queue ID
     */
    @Query("SELECT * FROM attendance_queue WHERE queueId = :queueId")
    suspend fun getById(queueId: String): AttendanceQueueEntity?

    // ═══════════════════════════════════════════════════════════════════════════
    // INSERT / UPDATE - Queue item management
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Insert new queue item
     * REPLACE strategy ensures idempotency (same queueId = same record)
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: AttendanceQueueEntity)

    /**
     * Batch insert multiple items
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AttendanceQueueEntity>)

    /**
     * Update existing item
     */
    @Update
    suspend fun update(item: AttendanceQueueEntity)

    /**
     * Update status of a queue item
     */
    @Query("UPDATE attendance_queue SET status = :status, processedAt = :processedAt WHERE queueId = :queueId")
    suspend fun updateStatus(queueId: String, status: QueueStatus, processedAt: Long = System.currentTimeMillis())

    /**
     * Mark item as processing (lock it)
     */
    @Query("UPDATE attendance_queue SET status = 'PROCESSING' WHERE queueId = :queueId AND status = 'PENDING'")
    suspend fun markProcessing(queueId: String): Int

    /**
     * Mark item as synced with Firestore references
     */
    @Query("""
        UPDATE attendance_queue 
        SET status = 'SYNCED', 
            processedAt = :processedAt,
            firestoreAttendanceId = :attendanceId,
            firestoreNotificationId = :notificationId,
            uploadedPhotoUrl = :photoUrl
        WHERE queueId = :queueId
    """)
    suspend fun markSynced(
        queueId: String,
        processedAt: Long = System.currentTimeMillis(),
        attendanceId: String,
        notificationId: String,
        photoUrl: String
    )

    /**
     * Mark item as failed with error message
     */
    @Query("""
        UPDATE attendance_queue 
        SET status = 'FAILED', 
            retryCount = retryCount + 1,
            lastError = :error
        WHERE queueId = :queueId
    """)
    suspend fun markFailed(queueId: String, error: String)

    /**
     * Reset failed items to pending for retry
     */
    @Query("UPDATE attendance_queue SET status = 'PENDING' WHERE status = 'FAILED' AND retryCount < :maxRetries")
    suspend fun resetFailedForRetry(maxRetries: Int = 5)

    // ═══════════════════════════════════════════════════════════════════════════
    // CLEANUP - Remove old/processed items
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Delete synced items older than specified time
     * @param olderThan Timestamp - delete items processed before this time
     */
    @Query("DELETE FROM attendance_queue WHERE status = 'SYNCED' AND processedAt < :olderThan")
    suspend fun deleteOldSyncedItems(olderThan: Long)

    /**
     * Delete all synced items (cleanup after successful batch)
     */
    @Query("DELETE FROM attendance_queue WHERE status = 'SYNCED'")
    suspend fun deleteAllSynced()

    /**
     * Delete specific item
     */
    @Query("DELETE FROM attendance_queue WHERE queueId = :queueId")
    suspend fun delete(queueId: String)

    /**
     * Clear entire queue (use with caution!)
     */
    @Query("DELETE FROM attendance_queue")
    suspend fun clearAll()

    // ═══════════════════════════════════════════════════════════════════════════
    // STATISTICS - For monitoring and debugging
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Count items by status
     */
    @Query("SELECT COUNT(*) FROM attendance_queue WHERE status = :status")
    suspend fun countByStatus(status: QueueStatus): Int

    /**
     * Get total pending count
     */
    @Query("SELECT COUNT(*) FROM attendance_queue WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    /**
     * Get queue statistics
     */
    @Query("""
        SELECT 
            SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END) as pending,
            SUM(CASE WHEN status = 'PROCESSING' THEN 1 ELSE 0 END) as processing,
            SUM(CASE WHEN status = 'SYNCED' THEN 1 ELSE 0 END) as synced,
            SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed
        FROM attendance_queue
    """)
    suspend fun getQueueStats(): QueueStats
}

/**
 * Queue statistics data class
 */
data class QueueStats(
    val pending: Int,
    val processing: Int,
    val synced: Int,
    val failed: Int
)
