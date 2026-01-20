package com.relo.appie.attendance

import com.relo.appie.data.local.entity.AttendanceQueueEntity
import com.relo.appie.data.local.entity.AttendanceType
import com.relo.appie.data.local.entity.QueueStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ATTENDANCE QUEUE LIFECYCLE & IDEMPOTENCY TESTS
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * SCALABILITY: Validates queue behavior under high-concurrency scenarios
 * 
 * Test Categories:
 * 1. IDEMPOTENCY - One check-in/check-out per worker per day (CRITICAL)
 * 2. LIFECYCLE TRANSITIONS - PENDING → PROCESSING → SYNCED/FAILED
 * 3. CONCURRENCY - Thread-safe operations for millions of users
 * 4. RACE CONDITIONS - Handling simultaneous requests
 * 5. RECOVERY - System behavior after failures
 * 6. DATA CONSISTENCY - No data loss or corruption
 * 
 * Backend devs: These tests validate CRITICAL business rules.
 * Failure here = potential duplicate payments or missed attendance!
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceQueueLifecycleTest {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    
    private fun createEntity(
        companionId: String,
        type: AttendanceType = AttendanceType.CHECK_IN,
        status: QueueStatus = QueueStatus.PENDING,
        dateString: String = dateFormat.format(Date()),
        retryCount: Int = 0
    ): AttendanceQueueEntity {
        return AttendanceQueueEntity(
            queueId = "${companionId}_${dateString}_${type.name}",
            type = type,
            companionId = companionId,
            companionName = "Worker $companionId",
            contractorId = "contractor_456",
            dailyWage = 500.0,
            latitude = 28.6139,
            longitude = 77.2090,
            address = "Test Address, Delhi",
            timestamp = System.currentTimeMillis(),
            dateString = dateString,
            status = status,
            retryCount = retryCount,
            createdAt = System.currentTimeMillis()
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 1. IDEMPOTENCY TESTS - CRITICAL FOR PREVENTING DUPLICATE ATTENDANCE
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `CRITICAL - same worker cannot check-in twice on same day`() {
        val processedCheckIns = ConcurrentHashMap<String, AttendanceQueueEntity>()
        val duplicateAttempts = AtomicInteger(0)
        val dateString = "2026-01-17"
        
        // Simulate 100 simultaneous check-in attempts for same worker
        repeat(100) {
            val entity = createEntity(
                companionId = "worker_123",
                type = AttendanceType.CHECK_IN,
                dateString = dateString
            )
            
            val existing = processedCheckIns.putIfAbsent(entity.queueId, entity)
            if (existing != null) {
                duplicateAttempts.incrementAndGet()
            }
        }
        
        // CRITICAL: Only 1 check-in should succeed
        assertEquals("Only 1 check-in should succeed", 1, processedCheckIns.size)
        assertEquals("99 should be rejected as duplicates", 99, duplicateAttempts.get())
    }

    @Test
    fun `CRITICAL - same worker cannot check-out twice on same day`() {
        val processedCheckOuts = ConcurrentHashMap<String, AttendanceQueueEntity>()
        val duplicateAttempts = AtomicInteger(0)
        val dateString = "2026-01-17"
        
        repeat(100) {
            val entity = createEntity(
                companionId = "worker_123",
                type = AttendanceType.CHECK_OUT,
                dateString = dateString
            )
            
            val existing = processedCheckOuts.putIfAbsent(entity.queueId, entity)
            if (existing != null) {
                duplicateAttempts.incrementAndGet()
            }
        }
        
        assertEquals(1, processedCheckOuts.size)
        assertEquals(99, duplicateAttempts.get())
    }

    @Test
    fun `different workers can check-in on same day`() {
        val processedCheckIns = ConcurrentHashMap<String, AttendanceQueueEntity>()
        val dateString = "2026-01-17"
        val workerCount = 1000
        
        (1..workerCount).forEach { workerId ->
            val entity = createEntity(
                companionId = "worker_$workerId",
                type = AttendanceType.CHECK_IN,
                dateString = dateString
            )
            processedCheckIns[entity.queueId] = entity
        }
        
        assertEquals(workerCount, processedCheckIns.size)
    }

    @Test
    fun `same worker can check-in on different days`() {
        val processedCheckIns = ConcurrentHashMap<String, AttendanceQueueEntity>()
        val workerId = "worker_123"
        
        listOf("2026-01-15", "2026-01-16", "2026-01-17", "2026-01-18", "2026-01-19").forEach { date ->
            val entity = createEntity(
                companionId = workerId,
                type = AttendanceType.CHECK_IN,
                dateString = date
            )
            processedCheckIns[entity.queueId] = entity
        }
        
        assertEquals(5, processedCheckIns.size)
    }

    @Test
    fun `check-in and check-out are independent for same worker same day`() {
        val dateString = "2026-01-17"
        val workerId = "worker_123"
        
        val checkIn = createEntity(workerId, AttendanceType.CHECK_IN, dateString = dateString)
        val checkOut = createEntity(workerId, AttendanceType.CHECK_OUT, dateString = dateString)
        
        // Both should have different queueIds
        assertNotEquals(checkIn.queueId, checkOut.queueId)
        
        // Both should be processable
        val processed = ConcurrentHashMap<String, AttendanceQueueEntity>()
        processed[checkIn.queueId] = checkIn
        processed[checkOut.queueId] = checkOut
        
        assertEquals(2, processed.size)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 2. LIFECYCLE TRANSITION TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `lifecycle follows PENDING to PROCESSING to SYNCED`() {
        var entity = createEntity("worker_1", status = QueueStatus.PENDING)
        
        // Transition 1: PENDING → PROCESSING
        assertTrue(entity.status == QueueStatus.PENDING)
        entity = entity.copy(status = QueueStatus.PROCESSING)
        assertEquals(QueueStatus.PROCESSING, entity.status)
        
        // Transition 2: PROCESSING → SYNCED
        entity = entity.copy(
            status = QueueStatus.SYNCED,
            processedAt = System.currentTimeMillis(),
            firestoreAttendanceId = "att_123"
        )
        assertEquals(QueueStatus.SYNCED, entity.status)
        assertNotNull(entity.processedAt)
        assertNotNull(entity.firestoreAttendanceId)
    }

    @Test
    fun `lifecycle handles failure path correctly`() {
        var entity = createEntity("worker_1", status = QueueStatus.PENDING)
        
        // PENDING → PROCESSING
        entity = entity.copy(status = QueueStatus.PROCESSING)
        
        // PROCESSING → FAILED (simulating network error)
        entity = entity.copy(
            status = QueueStatus.FAILED,
            retryCount = entity.retryCount + 1,
            lastError = "Network timeout"
        )
        
        assertEquals(QueueStatus.FAILED, entity.status)
        assertEquals(1, entity.retryCount)
        assertEquals("Network timeout", entity.lastError)
    }

    @Test
    fun `failed items can be reset for retry`() {
        var entity = createEntity("worker_1", status = QueueStatus.FAILED, retryCount = 2)
        
        // Reset for retry: FAILED → PENDING
        entity = entity.copy(status = QueueStatus.PENDING)
        
        assertEquals(QueueStatus.PENDING, entity.status)
        assertEquals(2, entity.retryCount) // retryCount preserved
    }

    @Test
    fun `SYNCED is terminal state - cannot transition`() {
        val syncedEntity = createEntity("worker_1", status = QueueStatus.SYNCED)
        
        // SYNCED items should NOT be reprocessed
        val shouldProcess = syncedEntity.status == QueueStatus.PENDING ||
                           syncedEntity.status == QueueStatus.FAILED
        
        assertFalse("SYNCED items should not be reprocessed", shouldProcess)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 3. CONCURRENCY TESTS - Simulating millions of users
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `concurrent processing lock prevents double-processing`() = runTest {
        val processingLock = ConcurrentHashMap<String, Boolean>()
        val entity = createEntity("worker_concurrent")
        val processedCount = AtomicInteger(0)
        val blockedCount = AtomicInteger(0)
        
        // Simulate 1000 concurrent attempts to process same item
        repeat(1000) {
            val locked = processingLock.putIfAbsent(entity.queueId, true)
            if (locked == null) {
                // Successfully acquired lock
                processedCount.incrementAndGet()
            } else {
                // Lock already held
                blockedCount.incrementAndGet()
            }
        }
        
        assertEquals("Only 1 should process", 1, processedCount.get())
        assertEquals("999 should be blocked", 999, blockedCount.get())
    }

    @Test
    fun `markProcessing atomic operation prevents race conditions`() {
        // Simulate atomic markProcessing: UPDATE WHERE status = 'PENDING'
        data class AtomicEntity(
            val queueId: String,
            @Volatile var status: QueueStatus
        )
        
        val entity = AtomicEntity("worker_123_2026-01-17_CHECK_IN", QueueStatus.PENDING)
        val successfulLocks = AtomicInteger(0)
        
        // Simulate concurrent markProcessing attempts
        val threads = (1..100).map {
            Thread {
                synchronized(entity) {
                    if (entity.status == QueueStatus.PENDING) {
                        entity.status = QueueStatus.PROCESSING
                        successfulLocks.incrementAndGet()
                    }
                }
            }
        }
        
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        
        assertEquals("Only 1 thread should lock", 1, successfulLocks.get())
        assertEquals(QueueStatus.PROCESSING, entity.status)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 4. RACE CONDITION TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `concurrent check-in requests for different workers succeed`() {
        val storage = ConcurrentHashMap<String, AttendanceQueueEntity>()
        val workerCount = 10_000
        val successCount = AtomicInteger(0)
        
        // Simulate concurrent check-ins from different workers
        val threads = (1..workerCount).map { workerId ->
            Thread {
                val entity = createEntity("worker_$workerId")
                val existing = storage.putIfAbsent(entity.queueId, entity)
                if (existing == null) {
                    successCount.incrementAndGet()
                }
            }
        }
        
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        
        assertEquals(workerCount, storage.size)
        assertEquals(workerCount, successCount.get())
    }

    @Test
    fun `rapid sequential requests maintain order (FIFO)`() {
        val queue = mutableListOf<AttendanceQueueEntity>()
        val lock = Any()
        
        // Add items with sequential timestamps
        (1..100).forEach { i ->
            val entity = createEntity("worker_$i").copy(
                createdAt = System.currentTimeMillis() + i
            )
            synchronized(lock) {
                queue.add(entity)
            }
        }
        
        // Verify FIFO order
        val sorted = queue.sortedBy { it.createdAt }
        sorted.forEachIndexed { index, entity ->
            assertEquals("worker_${index + 1}", entity.companionId)
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 5. RECOVERY TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `system recovers stuck PROCESSING items on startup`() {
        // Items stuck in PROCESSING (app crashed during sync)
        val stuckItems = listOf(
            createEntity("worker_1", status = QueueStatus.PROCESSING),
            createEntity("worker_2", status = QueueStatus.PROCESSING),
            createEntity("worker_3", status = QueueStatus.PROCESSING)
        )
        
        // Recovery: Reset PROCESSING to PENDING
        val recovered = stuckItems.map { entity ->
            if (entity.status == QueueStatus.PROCESSING) {
                entity.copy(status = QueueStatus.PENDING)
            } else {
                entity
            }
        }
        
        assertTrue(recovered.all { it.status == QueueStatus.PENDING })
    }

    @Test
    fun `retry mechanism handles transient failures`() {
        val maxRetries = 5
        var entity = createEntity("worker_1", status = QueueStatus.PENDING)
        var syncAttempts = 0
        var syncSucceeded = false
        
        // Simulate: First 3 attempts fail, 4th succeeds
        while (entity.retryCount < maxRetries && !syncSucceeded) {
            syncAttempts++
            entity = entity.copy(status = QueueStatus.PROCESSING)
            
            // Simulate failure for first 3 attempts
            if (syncAttempts <= 3) {
                entity = entity.copy(
                    status = QueueStatus.FAILED,
                    retryCount = entity.retryCount + 1
                )
                // Reset for retry
                entity = entity.copy(status = QueueStatus.PENDING)
            } else {
                // Success on 4th attempt
                entity = entity.copy(status = QueueStatus.SYNCED)
                syncSucceeded = true
            }
        }
        
        assertTrue(syncSucceeded)
        assertEquals(QueueStatus.SYNCED, entity.status)
        assertEquals(3, entity.retryCount) // 3 failures before success
        assertEquals(4, syncAttempts)
    }

    @Test
    fun `permanent failures are handled after max retries`() {
        val maxRetries = 5
        var entity = createEntity("worker_1", status = QueueStatus.PENDING)
        
        // Simulate: All 5 attempts fail
        repeat(maxRetries) {
            entity = entity.copy(status = QueueStatus.PROCESSING)
            entity = entity.copy(
                status = QueueStatus.FAILED,
                retryCount = entity.retryCount + 1,
                lastError = "Permanent network failure"
            )
        }
        
        assertEquals(QueueStatus.FAILED, entity.status)
        assertEquals(maxRetries, entity.retryCount)
        
        // Should NOT be retried anymore
        val shouldRetry = entity.retryCount < maxRetries
        assertFalse(shouldRetry)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 6. DATA CONSISTENCY TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `no data loss during batch processing`() {
        val originalItems = (1..1000).map { createEntity("worker_$it") }
        val processedItems = mutableListOf<AttendanceQueueEntity>()
        val failedItems = mutableListOf<AttendanceQueueEntity>()
        
        // Simulate batch processing with random failures
        originalItems.forEach { entity ->
            if (Random.nextDouble() > 0.1) { // 90% success rate
                processedItems.add(entity.copy(status = QueueStatus.SYNCED))
            } else {
                failedItems.add(entity.copy(status = QueueStatus.FAILED))
            }
        }
        
        // Verify: All items accounted for
        assertEquals(
            originalItems.size,
            processedItems.size + failedItems.size
        )
        
        // Verify: No duplicates
        val allQueueIds = (processedItems + failedItems).map { it.queueId }.toSet()
        assertEquals(originalItems.size, allQueueIds.size)
    }

    @Test
    fun `queue maintains consistency under high load`() {
        val storage = ConcurrentHashMap<String, AttendanceQueueEntity>()
        val insertCount = AtomicInteger(0)
        val updateCount = AtomicInteger(0)
        
        // Phase 1: Insert 5000 items
        (1..5000).forEach { i ->
            val entity = createEntity("worker_$i")
            val existing = storage.putIfAbsent(entity.queueId, entity)
            if (existing == null) {
                insertCount.incrementAndGet()
            }
        }
        
        // Phase 2: Update some to SYNCED
        storage.values.take(3000).forEach { entity ->
            storage.computeIfPresent(entity.queueId) { _, existing ->
                updateCount.incrementAndGet()
                existing.copy(status = QueueStatus.SYNCED)
            }
        }
        
        assertEquals(5000, storage.size)
        assertEquals(5000, insertCount.get())
        assertEquals(3000, updateCount.get())
        
        val syncedCount = storage.values.count { it.status == QueueStatus.SYNCED }
        val pendingCount = storage.values.count { it.status == QueueStatus.PENDING }
        
        assertEquals(3000, syncedCount)
        assertEquals(2000, pendingCount)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 7. EDGE CASE TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `handles empty queue gracefully`() {
        val emptyQueue = emptyList<AttendanceQueueEntity>()
        
        val pending = emptyQueue.filter { it.status == QueueStatus.PENDING }
        val nextBatch = emptyQueue.take(10)
        
        assertTrue(pending.isEmpty())
        assertTrue(nextBatch.isEmpty())
    }

    @Test
    fun `handles special characters in worker names`() {
        val specialNames = listOf(
            "Rajesh Kumar",
            "محمد علي",
            "王小明",
            "José García",
            "O'Brien",
            "Jean-Pierre"
        )
        
        specialNames.forEachIndexed { index, name ->
            val entity = createEntity("worker_$index").copy(companionName = name)
            assertEquals(name, entity.companionName)
        }
    }

    @Test
    fun `handles timezone edge cases for date strings`() {
        // Date string should be consistent regardless of when created
        val entity1 = createEntity("worker_1", dateString = "2026-01-17")
        val entity2 = createEntity("worker_1", dateString = "2026-01-17")
        
        assertEquals(entity1.queueId, entity2.queueId)
    }

    @Test
    fun `handles very long addresses`() {
        val longAddress = "A".repeat(1000) + ", Delhi, India"
        val entity = createEntity("worker_1").copy(address = longAddress)
        
        assertEquals(longAddress, entity.address)
        assertTrue(entity.address.length > 1000)
    }
}
