package com.relo.appie.attendance

import org.junit.Assert.*
import org.junit.Test

/**
 * Earnings Aggregation Tests
 * Tests weekly/monthly earnings calculation
 */
class EarningsAggregationTest {

    data class AttendanceRecord(
        val dateString: String,
        val status: String,
        val wageForDay: Double,
        val attendanceType: String
    )
    
    // Helper function matching ViewModel logic
    private fun aggregateEarnings(
        records: List<AttendanceRecord>,
        weekStart: String,
        monthStart: String,
        today: String
    ): Map<String, Any> {
        var weekDays = 0
        var weekEarnings = 0.0
        var monthDays = 0
        var monthEarnings = 0.0
        
        for (record in records) {
            if (record.dateString < monthStart || record.dateString > today) continue
            if (record.status != "CHECKED_OUT" && record.status != "PRESENT") continue
            
            monthDays++
            monthEarnings += record.wageForDay
            
            if (record.dateString >= weekStart) {
                weekDays++
                weekEarnings += record.wageForDay
            }
        }
        
        return mapOf(
            "weekDays" to weekDays,
            "weekEarnings" to weekEarnings,
            "monthDays" to monthDays,
            "monthEarnings" to monthEarnings
        )
    }

    @Test
    fun `empty records should return zero totals`() {
        val result = aggregateEarnings(
            records = emptyList(),
            weekStart = "2025-12-16",
            monthStart = "2025-12-01",
            today = "2025-12-19"
        )
        assertEquals(0, result["weekDays"])
        assertEquals(0.0, result["weekEarnings"])
        assertEquals(0, result["monthDays"])
        assertEquals(0.0, result["monthEarnings"])
    }

    @Test
    fun `one full day should return 500 earnings`() {
        val records = listOf(
            AttendanceRecord("2025-12-19", "CHECKED_OUT", 500.0, "FULL_DAY")
        )
        val result = aggregateEarnings(
            records = records,
            weekStart = "2025-12-16",
            monthStart = "2025-12-01",
            today = "2025-12-19"
        )
        assertEquals(1, result["weekDays"])
        assertEquals(500.0, result["weekEarnings"])
        assertEquals(1, result["monthDays"])
        assertEquals(500.0, result["monthEarnings"])
    }

    @Test
    fun `one half day should return 250 earnings`() {
        val records = listOf(
            AttendanceRecord("2025-12-19", "CHECKED_OUT", 250.0, "HALF_DAY")
        )
        val result = aggregateEarnings(
            records = records,
            weekStart = "2025-12-16",
            monthStart = "2025-12-01",
            today = "2025-12-19"
        )
        assertEquals(1, result["weekDays"])
        assertEquals(250.0, result["weekEarnings"])
    }

    @Test
    fun `mixed days should sum correctly`() {
        val records = listOf(
            AttendanceRecord("2025-12-17", "CHECKED_OUT", 500.0, "FULL_DAY"),
            AttendanceRecord("2025-12-18", "CHECKED_OUT", 250.0, "HALF_DAY"),
            AttendanceRecord("2025-12-19", "CHECKED_OUT", 500.0, "FULL_DAY")
        )
        val result = aggregateEarnings(
            records = records,
            weekStart = "2025-12-16",
            monthStart = "2025-12-01",
            today = "2025-12-19"
        )
        assertEquals(3, result["weekDays"])
        assertEquals(1250.0, result["weekEarnings"])
    }

    @Test
    fun `CHECKED_IN status should not count`() {
        val records = listOf(
            AttendanceRecord("2025-12-19", "CHECKED_IN", 0.0, "")
        )
        val result = aggregateEarnings(
            records = records,
            weekStart = "2025-12-16",
            monthStart = "2025-12-01",
            today = "2025-12-19"
        )
        assertEquals(0, result["weekDays"])
        assertEquals(0.0, result["monthEarnings"])
    }

    @Test
    fun `records outside month should not count`() {
        val records = listOf(
            AttendanceRecord("2025-11-30", "CHECKED_OUT", 500.0, "FULL_DAY"),
            AttendanceRecord("2025-12-05", "CHECKED_OUT", 500.0, "FULL_DAY")
        )
        val result = aggregateEarnings(
            records = records,
            weekStart = "2025-12-16",
            monthStart = "2025-12-01",
            today = "2025-12-19"
        )
        assertEquals(1, result["monthDays"])
        assertEquals(500.0, result["monthEarnings"])
        assertEquals(0, result["weekDays"]) // Dec 5 is before week start
    }

    @Test
    fun `week and month totals should differ when appropriate`() {
        val records = listOf(
            AttendanceRecord("2025-12-02", "CHECKED_OUT", 500.0, "FULL_DAY"), // In month, not week
            AttendanceRecord("2025-12-17", "CHECKED_OUT", 500.0, "FULL_DAY")  // In both
        )
        val result = aggregateEarnings(
            records = records,
            weekStart = "2025-12-16",
            monthStart = "2025-12-01",
            today = "2025-12-19"
        )
        assertEquals(1, result["weekDays"])
        assertEquals(500.0, result["weekEarnings"])
        assertEquals(2, result["monthDays"])
        assertEquals(1000.0, result["monthEarnings"])
    }
}
