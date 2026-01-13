package com.relo.appie.attendance

import org.junit.Assert.*
import org.junit.Test

/**
 * Idempotency Tests
 * Tests that attendance operations are idempotent
 */
class AttendanceIdempotencyTest {

    data class AttendanceRecord(
        val id: String,
        val workerId: String,
        val dateString: String,
        val status: String
    )
    
    // Simulates check-in logic
    private fun checkIn(
        workerId: String,
        today: String,
        existingRecords: List<AttendanceRecord>
    ): Pair<Boolean, String> {
        val existingToday = existingRecords.find { 
            it.workerId == workerId && it.dateString == today 
        }
        
        return if (existingToday == null) {
            Pair(true, "NEW_RECORD_CREATED")
        } else {
            Pair(false, "ALREADY_EXISTS")
        }
    }

    @Test
    fun `first check-in of day should create record`() {
        val (created, message) = checkIn(
            workerId = "worker1",
            today = "2025-12-19",
            existingRecords = emptyList()
        )
        assertTrue(created)
        assertEquals("NEW_RECORD_CREATED", message)
    }

    @Test
    fun `second check-in same day should not create record`() {
        val existing = listOf(
            AttendanceRecord("att1", "worker1", "2025-12-19", "CHECKED_IN")
        )
        val (created, message) = checkIn(
            workerId = "worker1",
            today = "2025-12-19",
            existingRecords = existing
        )
        assertFalse(created)
        assertEquals("ALREADY_EXISTS", message)
    }

    @Test
    fun `check-in on different day should create record`() {
        val existing = listOf(
            AttendanceRecord("att1", "worker1", "2025-12-18", "CHECKED_OUT")
        )
        val (created, _) = checkIn(
            workerId = "worker1",
            today = "2025-12-19",
            existingRecords = existing
        )
        assertTrue(created)
    }

    @Test
    fun `different worker same day should create record`() {
        val existing = listOf(
            AttendanceRecord("att1", "worker1", "2025-12-19", "CHECKED_IN")
        )
        val (created, _) = checkIn(
            workerId = "worker2",
            today = "2025-12-19",
            existingRecords = existing
        )
        assertTrue(created)
    }

    @Test
    fun `multiple rapid check-ins should only count once`() {
        val existing = mutableListOf<AttendanceRecord>()
        var createdCount = 0
        
        // Simulate 5 rapid check-in attempts
        repeat(5) {
            val (created, _) = checkIn(
                workerId = "worker1",
                today = "2025-12-19",
                existingRecords = existing
            )
            if (created) {
                existing.add(AttendanceRecord("att$it", "worker1", "2025-12-19", "CHECKED_IN"))
                createdCount++
            }
        }
        
        assertEquals(1, createdCount)
        assertEquals(1, existing.size)
    }
}
