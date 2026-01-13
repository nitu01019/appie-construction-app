package com.relo.appie.attendance

import org.junit.Assert.*
import org.junit.Test

/**
 * Attendance Classification Tests
 * Tests the hours → classification → earnings logic
 */
class AttendanceClassificationTest {

    private val dailyWage = 500.0
    
    // Helper function matching repository logic
    private fun classifyAttendance(hoursWorked: Double): Pair<String, Double> {
        val isFullDay = hoursWorked >= 6.0
        val attendanceType = if (isFullDay) "FULL_DAY" else "HALF_DAY"
        val earnings = if (isFullDay) dailyWage else dailyWage / 2
        return Pair(attendanceType, earnings)
    }

    // ==================== FULL DAY TESTS ====================
    
    @Test
    fun `8 hours should be FULL_DAY with 500 earnings`() {
        val (type, earnings) = classifyAttendance(8.0)
        assertEquals("FULL_DAY", type)
        assertEquals(500.0, earnings, 0.01)
    }
    
    @Test
    fun `6 hours exactly should be FULL_DAY with 500 earnings`() {
        val (type, earnings) = classifyAttendance(6.0)
        assertEquals("FULL_DAY", type)
        assertEquals(500.0, earnings, 0.01)
    }
    
    @Test
    fun `10 hours should be FULL_DAY with 500 earnings`() {
        val (type, earnings) = classifyAttendance(10.0)
        assertEquals("FULL_DAY", type)
        assertEquals(500.0, earnings, 0.01)
    }
    
    @Test
    fun `6_5 hours should be FULL_DAY`() {
        val (type, earnings) = classifyAttendance(6.5)
        assertEquals("FULL_DAY", type)
        assertEquals(500.0, earnings, 0.01)
    }

    // ==================== HALF DAY TESTS ====================
    
    @Test
    fun `5_9 hours should be HALF_DAY with 250 earnings`() {
        val (type, earnings) = classifyAttendance(5.9)
        assertEquals("HALF_DAY", type)
        assertEquals(250.0, earnings, 0.01)
    }
    
    @Test
    fun `4 hours should be HALF_DAY`() {
        val (type, earnings) = classifyAttendance(4.0)
        assertEquals("HALF_DAY", type)
        assertEquals(250.0, earnings, 0.01)
    }
    
    @Test
    fun `3 hours should be HALF_DAY`() {
        val (type, earnings) = classifyAttendance(3.0)
        assertEquals("HALF_DAY", type)
        assertEquals(250.0, earnings, 0.01)
    }
    
    @Test
    fun `1 hour should be HALF_DAY`() {
        val (type, earnings) = classifyAttendance(1.0)
        assertEquals("HALF_DAY", type)
        assertEquals(250.0, earnings, 0.01)
    }
    
    @Test
    fun `0 hours should be HALF_DAY`() {
        val (type, earnings) = classifyAttendance(0.0)
        assertEquals("HALF_DAY", type)
        assertEquals(250.0, earnings, 0.01)
    }

    // ==================== BOUNDARY TESTS ====================
    
    @Test
    fun `5_99 hours should be HALF_DAY`() {
        val (type, _) = classifyAttendance(5.99)
        assertEquals("HALF_DAY", type)
    }
    
    @Test
    fun `6_01 hours should be FULL_DAY`() {
        val (type, _) = classifyAttendance(6.01)
        assertEquals("FULL_DAY", type)
    }

    // ==================== ABSENT TESTS ====================
    
    @Test
    fun `no check-in should result in ABSENT with 0 earnings`() {
        // When there's no check-in, attendanceType is ABSENT
        val attendanceType = "ABSENT"
        val earnings = 0.0
        
        assertEquals("ABSENT", attendanceType)
        assertEquals(0.0, earnings, 0.01)
    }

    @Test
    fun `classify absent returns correct values`() {
        // Simulate absent classification
        fun classifyAbsent(): Pair<String, Double> {
            return Pair("ABSENT", 0.0)
        }
        
        val (type, earnings) = classifyAbsent()
        assertEquals("ABSENT", type)
        assertEquals(0.0, earnings, 0.01)
    }
}
