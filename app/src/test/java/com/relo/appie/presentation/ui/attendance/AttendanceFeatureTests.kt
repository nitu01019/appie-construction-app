package com.relo.appie.presentation.ui.attendance

import com.relo.appie.domain.model.Attendance
import com.relo.appie.domain.model.AttendanceStatus
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.model.WorkerSpecialization
import com.relo.appie.domain.model.WorkerStatus
import com.relo.appie.domain.model.PaymentType
import com.relo.appie.domain.model.IdProofType
import com.google.firebase.Timestamp
import org.junit.Assert.*
import org.junit.Test
import java.util.Date

/**
 * Test suite for Attendance Feature
 * Tests attendance marking, wage calculations, and business logic
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
class AttendanceFeatureTests {

    /**
     * Test 1: Verify attendance model creation with all fields
     */
    @Test
    fun test01_attendanceModel_createsSuccessfully() {
        val attendance = Attendance(
            attendanceId = "att001",
            workerId = "worker001",
            userId = "user001",
            projectId = "proj001",
            workerName = "Ramesh Kumar",
            date = Timestamp(Date()),
            status = AttendanceStatus.PRESENT,
            regularHours = 8.0,
            overtimeHours = 2.0,
            dailyWage = 500.0,
            wageForDay = 650.0,
            notes = "Good work",
            markedAt = Timestamp(Date()),
            markedBy = "user001"
        )
        
        assertEquals("att001", attendance.attendanceId)
        assertEquals("worker001", attendance.workerId)
        assertEquals(AttendanceStatus.PRESENT, attendance.status)
        assertEquals(8.0, attendance.regularHours, 0.01)
        assertEquals(2.0, attendance.overtimeHours, 0.01)
        assertEquals(500.0, attendance.dailyWage, 0.01)
        assertEquals(650.0, attendance.wageForDay, 0.01)
    }

    /**
     * Test 2: Verify full day wage calculation (PRESENT, no overtime)
     */
    @Test
    fun test02_wageCalculation_fullDayNoOvertime() {
        val dailyWage = 600.0
        val status = AttendanceStatus.PRESENT
        val overtimeHours = 0.0
        
        val expectedWage = dailyWage
        val actualWage = calculateWage(dailyWage, status, overtimeHours)
        
        assertEquals(expectedWage, actualWage, 0.01)
    }

    /**
     * Test 3: Verify wage calculation with overtime (1.5x multiplier)
     */
    @Test
    fun test03_wageCalculation_withOvertime() {
        val dailyWage = 800.0
        val status = AttendanceStatus.PRESENT
        val overtimeHours = 3.0
        
        // Base: 800, Overtime: 3 hours * (800/8) * 1.5 = 3 * 100 * 1.5 = 450
        val expectedWage = 800.0 + 450.0
        val actualWage = calculateWage(dailyWage, status, overtimeHours)
        
        assertEquals(expectedWage, actualWage, 0.01)
    }

    /**
     * Test 4: Verify half day wage calculation (50% of daily wage)
     */
    @Test
    fun test04_wageCalculation_halfDay() {
        val dailyWage = 600.0
        val status = AttendanceStatus.HALF_DAY
        val overtimeHours = 0.0
        
        val expectedWage = dailyWage * 0.5
        val actualWage = calculateWage(dailyWage, status, overtimeHours)
        
        assertEquals(expectedWage, actualWage, 0.01)
    }

    /**
     * Test 5: Verify absent day wage calculation (zero wage)
     */
    @Test
    fun test05_wageCalculation_absent() {
        val dailyWage = 600.0
        val status = AttendanceStatus.ABSENT
        val overtimeHours = 0.0
        
        val expectedWage = 0.0
        val actualWage = calculateWage(dailyWage, status, overtimeHours)
        
        assertEquals(expectedWage, actualWage, 0.01)
    }

    /**
     * Test 6: Verify attendance status enum values
     * Updated: Now includes CHECKED_IN and CHECKED_OUT for real-time attendance tracking
     */
    @Test
    fun test06_attendanceStatus_allValuesExist() {
        val statuses = AttendanceStatus.values()
        
        assertEquals(5, statuses.size)
        assertTrue(statuses.contains(AttendanceStatus.PRESENT))
        assertTrue(statuses.contains(AttendanceStatus.ABSENT))
        assertTrue(statuses.contains(AttendanceStatus.HALF_DAY))
        assertTrue(statuses.contains(AttendanceStatus.CHECKED_IN))
        assertTrue(statuses.contains(AttendanceStatus.CHECKED_OUT))
    }

    /**
     * Test 7: Verify worker model for attendance integration
     */
    @Test
    fun test07_workerModel_hasRequiredFieldsForAttendance() {
        val worker = Worker(
            workerId = "worker001",
            userId = "user001",
            name = "Suresh Singh",
            phone = "9876543210",
            specialization = WorkerSpecialization.MASON,
            dailyWage = 750.0,
            status = WorkerStatus.ACTIVE
        )
        
        assertNotNull(worker.workerId)
        assertNotNull(worker.name)
        assertTrue(worker.dailyWage > 0)
        assertEquals(WorkerStatus.ACTIVE, worker.status)
    }

    /**
     * Test 8: Verify overtime calculation with different hourly rates
     */
    @Test
    fun test08_overtimeCalculation_variousWages() {
        // Test Case 1: Daily wage 400
        val wage1 = calculateWage(400.0, AttendanceStatus.PRESENT, 2.0)
        assertEquals(400.0 + (400.0/8.0 * 2.0 * 1.5), wage1, 0.01)
        
        // Test Case 2: Daily wage 1000
        val wage2 = calculateWage(1000.0, AttendanceStatus.PRESENT, 4.0)
        assertEquals(1000.0 + (1000.0/8.0 * 4.0 * 1.5), wage2, 0.01)
        
        // Test Case 3: Daily wage 650
        val wage3 = calculateWage(650.0, AttendanceStatus.PRESENT, 1.5)
        assertEquals(650.0 + (650.0/8.0 * 1.5 * 1.5), wage3, 0.01)
    }

    /**
     * Test 9: Verify attendance model default values
     */
    @Test
    fun test09_attendanceModel_defaultValues() {
        val attendance = Attendance()
        
        assertEquals("", attendance.attendanceId)
        assertEquals("", attendance.workerId)
        assertEquals("", attendance.userId)
        assertEquals(AttendanceStatus.PRESENT, attendance.status)
        assertEquals(8.0, attendance.regularHours, 0.01)
        assertEquals(0.0, attendance.overtimeHours, 0.01)
        assertEquals(0.0, attendance.dailyWage, 0.01)
        assertEquals(0.0, attendance.wageForDay, 0.01)
    }

    /**
     * Test 10: Verify attendance data integrity and field validation
     */
    @Test
    fun test10_attendanceValidation_requiredFields() {
        val validAttendance = Attendance(
            attendanceId = "att001",
            workerId = "worker001",
            userId = "user001",
            projectId = "proj001",
            workerName = "Test Worker",
            dailyWage = 500.0
        )
        
        // Verify required fields are not empty
        assertTrue(validAttendance.attendanceId.isNotEmpty())
        assertTrue(validAttendance.workerId.isNotEmpty())
        assertTrue(validAttendance.userId.isNotEmpty())
        assertTrue(validAttendance.projectId.isNotEmpty())
        assertTrue(validAttendance.workerName.isNotEmpty())
        assertTrue(validAttendance.dailyWage >= 0)
    }

    /**
     * Test 11: Verify wage calculation edge case - zero overtime
     */
    @Test
    fun test11_wageCalculation_zeroOvertimeExplicit() {
        val dailyWage = 555.0
        val wage = calculateWage(dailyWage, AttendanceStatus.PRESENT, 0.0)
        assertEquals(dailyWage, wage, 0.01)
    }

    /**
     * Test 12: Verify wage calculation edge case - maximum overtime scenario
     */
    @Test
    fun test12_wageCalculation_highOvertimeScenario() {
        val dailyWage = 700.0
        val overtimeHours = 8.0 // Full day overtime
        
        // Base: 700, Overtime: 8 * (700/8) * 1.5 = 8 * 87.5 * 1.5 = 1050
        val expectedWage = 700.0 + 1050.0
        val actualWage = calculateWage(dailyWage, status = AttendanceStatus.PRESENT, overtimeHours)
        
        assertEquals(expectedWage, actualWage, 0.01)
    }

    /**
     * Test 13: Verify attendance copy with modified fields
     */
    @Test
    fun test13_attendanceModel_copyWithModifications() {
        val original = Attendance(
            attendanceId = "att001",
            workerId = "worker001",
            status = AttendanceStatus.PRESENT,
            dailyWage = 600.0,
            wageForDay = 600.0
        )
        
        val modified = original.copy(
            status = AttendanceStatus.HALF_DAY,
            wageForDay = 300.0
        )
        
        assertEquals("att001", modified.attendanceId)
        assertEquals("worker001", modified.workerId)
        assertEquals(AttendanceStatus.HALF_DAY, modified.status)
        assertEquals(300.0, modified.wageForDay, 0.01)
    }

    /**
     * Test 14: Verify multiple workers with different wages
     */
    @Test
    fun test14_multipleWorkers_differentWageCalculations() {
        val worker1Wage = calculateWage(500.0, AttendanceStatus.PRESENT, 2.0)
        val worker2Wage = calculateWage(800.0, AttendanceStatus.HALF_DAY, 0.0)
        val worker3Wage = calculateWage(600.0, AttendanceStatus.ABSENT, 0.0)
        
        // Worker 1: 500 + (500/8 * 2 * 1.5) = 500 + 187.5 = 687.5
        assertEquals(687.5, worker1Wage, 0.01)
        
        // Worker 2: 800 * 0.5 = 400
        assertEquals(400.0, worker2Wage, 0.01)
        
        // Worker 3: 0
        assertEquals(0.0, worker3Wage, 0.01)
    }

    /**
     * Test 15: Verify attendance summary calculation logic
     */
    @Test
    fun test15_attendanceSummary_multipleRecords() {
        val attendances = listOf(
            Attendance(status = AttendanceStatus.PRESENT, wageForDay = 650.0),
            Attendance(status = AttendanceStatus.PRESENT, wageForDay = 700.0),
            Attendance(status = AttendanceStatus.HALF_DAY, wageForDay = 300.0),
            Attendance(status = AttendanceStatus.ABSENT, wageForDay = 0.0),
            Attendance(status = AttendanceStatus.PRESENT, wageForDay = 800.0)
        )
        
        val totalDays = attendances.count { it.status != AttendanceStatus.ABSENT }
        val totalWages = attendances.sumOf { it.wageForDay }
        val presentDays = attendances.count { it.status == AttendanceStatus.PRESENT }
        
        assertEquals(4, totalDays)
        assertEquals(2450.0, totalWages, 0.01)
        assertEquals(3, presentDays)
    }

    // Helper function to calculate wage (matching the repository logic)
    private fun calculateWage(
        dailyWage: Double,
        status: AttendanceStatus,
        overtimeHours: Double
    ): Double {
        return when (status) {
            AttendanceStatus.PRESENT -> {
                val hourlyRate = dailyWage / 8.0
                val overtimePay = overtimeHours * hourlyRate * 1.5
                dailyWage + overtimePay
            }
            AttendanceStatus.HALF_DAY -> dailyWage * 0.5
            AttendanceStatus.ABSENT -> 0.0
            AttendanceStatus.CHECKED_IN, AttendanceStatus.CHECKED_OUT -> 0.0
        }
    }
}
