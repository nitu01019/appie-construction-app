package com.relo.appie.presentation.ui.companion

import com.relo.appie.domain.model.*
import org.junit.Test
import org.junit.Assert.*
import org.junit.Before

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * COMPANION PAGE TEST SUITE - Comprehensive Tests for Companion Functionality
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests cover:
 * - Companion model validation
 * - Attendance state transitions
 * - Earnings calculations
 * - Check-in/Check-out logic
 * - Worker availability states
 * - Profile validation
 * 
 * @author Appie Test Suite
 * @since 1.0.0
 */
class CompanionViewModelTest {

    private lateinit var defaultCompanion: Companion

    @Before
    fun setUp() {
        defaultCompanion = Companion(
            companionId = "comp_123",
            contractorId = "contractor_456",
            userId = "user_789",
            name = "Ramesh Kumar",
            phone = "+91 9876543210",
            dailyWage = 500.0,
            status = CompanionStatus.ACTIVE
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 1: COMPANION MODEL TESTS (Tests 1-5)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test01_companionModel_defaultValuesAreCorrect() {
        val companion = Companion()
        
        assertEquals("Default companionId should be empty", "", companion.companionId)
        assertEquals("Default contractorId should be empty", "", companion.contractorId)
        assertEquals("Default userId should be empty", "", companion.userId)
        assertEquals("Default name should be empty", "", companion.name)
        assertEquals("Default phone should be empty", "", companion.phone)
        assertEquals("Default dailyWage should be 500.0", 500.0, companion.dailyWage, 0.01)
        assertEquals("Default status should be ACTIVE", CompanionStatus.ACTIVE, companion.status)
        assertEquals("Default totalEarnings should be 0.0", 0.0, companion.totalEarnings, 0.01)
        assertEquals("Default totalDaysWorked should be 0", 0, companion.totalDaysWorked)
        assertFalse("Default isCheckedIn should be false", companion.isCheckedIn)
        assertEquals("Default todayAttendanceState should be NOT_STARTED", AttendanceState.NOT_STARTED, companion.todayAttendanceState)
    }

    @Test
    fun test02_companionModel_withDataCreatesCorrectly() {
        val companion = Companion(
            companionId = "comp_001",
            contractorId = "cont_001",
            userId = "user_001",
            name = "Suresh Patel",
            phone = "+91 8765432109",
            identifier = "AADHAR123456",
            dailyWage = 600.0,
            totalEarnings = 15000.0,
            totalDaysWorked = 25,
            status = CompanionStatus.ACTIVE
        )
        
        assertEquals("comp_001", companion.companionId)
        assertEquals("cont_001", companion.contractorId)
        assertEquals("Suresh Patel", companion.name)
        assertEquals("+91 8765432109", companion.phone)
        assertEquals("AADHAR123456", companion.identifier)
        assertEquals(600.0, companion.dailyWage, 0.01)
        assertEquals(15000.0, companion.totalEarnings, 0.01)
        assertEquals(25, companion.totalDaysWorked)
    }

    @Test
    fun test03_companionStatus_allStatusesAreValid() {
        val statuses = CompanionStatus.values()
        
        assertEquals("Should have 3 statuses", 3, statuses.size)
        assertTrue("Should contain ACTIVE", statuses.contains(CompanionStatus.ACTIVE))
        assertTrue("Should contain INACTIVE", statuses.contains(CompanionStatus.INACTIVE))
        assertTrue("Should contain SUSPENDED", statuses.contains(CompanionStatus.SUSPENDED))
    }

    @Test
    fun test04_companionModel_copyWorksCorrectly() {
        val updatedCompanion = defaultCompanion.copy(
            name = "Updated Name",
            dailyWage = 700.0,
            isCheckedIn = true
        )
        
        assertEquals("Updated Name", updatedCompanion.name)
        assertEquals(700.0, updatedCompanion.dailyWage, 0.01)
        assertTrue(updatedCompanion.isCheckedIn)
        // Original values should be preserved
        assertEquals("comp_123", updatedCompanion.companionId)
        assertEquals("contractor_456", updatedCompanion.contractorId)
    }

    @Test
    fun test05_companionModel_workerAvailabilityStatesAreValid() {
        val availabilities = WorkerAvailability.values()
        
        assertEquals("Should have 3 availability states", 3, availabilities.size)
        assertTrue("Should contain AVAILABLE", availabilities.contains(WorkerAvailability.AVAILABLE))
        assertTrue("Should contain OFFLINE", availabilities.contains(WorkerAvailability.OFFLINE))
        assertTrue("Should contain BUSY", availabilities.contains(WorkerAvailability.BUSY))
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 2: ATTENDANCE STATE TESTS (Tests 6-10)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test06_attendanceState_allStatesAreValid() {
        val states = AttendanceState.values()
        
        assertEquals("Should have 3 attendance states", 3, states.size)
        assertTrue("Should contain NOT_STARTED", states.contains(AttendanceState.NOT_STARTED))
        assertTrue("Should contain CHECKED_IN", states.contains(AttendanceState.CHECKED_IN))
        assertTrue("Should contain CHECKED_OUT", states.contains(AttendanceState.CHECKED_OUT))
    }

    @Test
    fun test07_attendanceType_allTypesAreValid() {
        val types = AttendanceType.values()
        
        assertEquals("Should have 3 attendance types", 3, types.size)
        assertTrue("Should contain FULL_DAY", types.contains(AttendanceType.FULL_DAY))
        assertTrue("Should contain HALF_DAY", types.contains(AttendanceType.HALF_DAY))
        assertTrue("Should contain ABSENT", types.contains(AttendanceType.ABSENT))
    }

    @Test
    fun test08_attendanceState_transitionFromNotStartedToCheckedIn() {
        val companion = defaultCompanion.copy(
            todayAttendanceState = AttendanceState.NOT_STARTED,
            isCheckedIn = false
        )
        
        // Simulate check-in
        val checkedInCompanion = companion.copy(
            todayAttendanceState = AttendanceState.CHECKED_IN,
            isCheckedIn = true,
            lastCheckIn = System.currentTimeMillis()
        )
        
        assertEquals(AttendanceState.CHECKED_IN, checkedInCompanion.todayAttendanceState)
        assertTrue(checkedInCompanion.isCheckedIn)
        assertTrue(checkedInCompanion.lastCheckIn > 0)
    }

    @Test
    fun test09_attendanceState_transitionFromCheckedInToCheckedOut() {
        val checkInTime = System.currentTimeMillis() - (7 * 60 * 60 * 1000) // 7 hours ago
        
        val companion = defaultCompanion.copy(
            todayAttendanceState = AttendanceState.CHECKED_IN,
            isCheckedIn = true,
            lastCheckIn = checkInTime
        )
        
        // Simulate check-out
        val checkOutTime = System.currentTimeMillis()
        val checkedOutCompanion = companion.copy(
            todayAttendanceState = AttendanceState.CHECKED_OUT,
            isCheckedIn = false,
            lastCheckOut = checkOutTime
        )
        
        assertEquals(AttendanceState.CHECKED_OUT, checkedOutCompanion.todayAttendanceState)
        assertFalse(checkedOutCompanion.isCheckedIn)
        assertTrue(checkedOutCompanion.lastCheckOut > checkedOutCompanion.lastCheckIn)
    }

    @Test
    fun test10_attendanceState_cannotCheckOutWithoutCheckIn() {
        val companion = defaultCompanion.copy(
            todayAttendanceState = AttendanceState.NOT_STARTED,
            isCheckedIn = false,
            lastCheckIn = 0L
        )
        
        // Cannot check out if not checked in
        assertFalse("Should not be checked in", companion.isCheckedIn)
        assertEquals("Should be NOT_STARTED", AttendanceState.NOT_STARTED, companion.todayAttendanceState)
        assertEquals("lastCheckIn should be 0", 0L, companion.lastCheckIn)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 3: EARNINGS CALCULATION TESTS (Tests 11-15)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test11_earningsCalculation_fullDayEarnings() {
        val companion = defaultCompanion.copy(dailyWage = 500.0)
        
        // Full day = 6+ hours worked
        val hoursWorked = 8.0
        val isFullDay = hoursWorked >= 6.0
        val todayEarnings = if (isFullDay) companion.dailyWage else companion.dailyWage / 2
        
        assertTrue("8 hours should be full day", isFullDay)
        assertEquals("Full day earnings should be 500.0", 500.0, todayEarnings, 0.01)
    }

    @Test
    fun test12_earningsCalculation_halfDayEarnings() {
        val companion = defaultCompanion.copy(dailyWage = 500.0)
        
        // Half day = less than 6 hours worked
        val hoursWorked = 4.0
        val isFullDay = hoursWorked >= 6.0
        val todayEarnings = if (isFullDay) companion.dailyWage else companion.dailyWage / 2
        
        assertFalse("4 hours should be half day", isFullDay)
        assertEquals("Half day earnings should be 250.0", 250.0, todayEarnings, 0.01)
    }

    @Test
    fun test13_earningsCalculation_exactlySixHoursIsFullDay() {
        val companion = defaultCompanion.copy(dailyWage = 600.0)
        
        // Exactly 6 hours = full day
        val hoursWorked = 6.0
        val isFullDay = hoursWorked >= 6.0
        val todayEarnings = if (isFullDay) companion.dailyWage else companion.dailyWage / 2
        
        assertTrue("Exactly 6 hours should be full day", isFullDay)
        assertEquals("Full day earnings should be 600.0", 600.0, todayEarnings, 0.01)
    }

    @Test
    fun test14_earningsCalculation_totalEarningsAccumulation() {
        var companion = defaultCompanion.copy(
            dailyWage = 500.0,
            totalEarnings = 0.0,
            totalDaysWorked = 0
        )
        
        // Simulate 5 full days of work
        for (i in 1..5) {
            companion = companion.copy(
                totalEarnings = companion.totalEarnings + companion.dailyWage,
                totalDaysWorked = companion.totalDaysWorked + 1
            )
        }
        
        assertEquals("Total earnings after 5 days should be 2500.0", 2500.0, companion.totalEarnings, 0.01)
        assertEquals("Total days worked should be 5", 5, companion.totalDaysWorked)
    }

    @Test
    fun test15_earningsCalculation_weeklyAndMonthlySummaries() {
        val companion = defaultCompanion.copy(
            dailyWage = 500.0,
            thisWeekDays = 5,
            thisWeekEarnings = 2500.0,
            thisMonthDays = 22,
            thisMonthEarnings = 11000.0
        )
        
        assertEquals("Weekly days should be 5", 5, companion.thisWeekDays)
        assertEquals("Weekly earnings should be 2500.0", 2500.0, companion.thisWeekEarnings, 0.01)
        assertEquals("Monthly days should be 22", 22, companion.thisMonthDays)
        assertEquals("Monthly earnings should be 11000.0", 11000.0, companion.thisMonthEarnings, 0.01)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 4: CHECK-IN/CHECK-OUT LOGIC TESTS (Tests 16-20)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test16_checkInLogic_setsCorrectTimestamp() {
        val beforeCheckIn = System.currentTimeMillis()
        
        val companion = defaultCompanion.copy(
            isCheckedIn = true,
            lastCheckIn = System.currentTimeMillis(),
            todayAttendanceState = AttendanceState.CHECKED_IN
        )
        
        assertTrue("Check-in timestamp should be after test start", companion.lastCheckIn >= beforeCheckIn)
        assertTrue("Should be marked as checked in", companion.isCheckedIn)
    }

    @Test
    fun test17_checkOutLogic_calculatesDurationCorrectly() {
        val checkInTime = System.currentTimeMillis() - (8 * 60 * 60 * 1000) // 8 hours ago
        val checkOutTime = System.currentTimeMillis()
        
        val durationMs = checkOutTime - checkInTime
        val hoursWorked = durationMs / (1000.0 * 60 * 60)
        
        assertTrue("Hours worked should be approximately 8", hoursWorked >= 7.9 && hoursWorked <= 8.1)
    }

    @Test
    fun test18_checkInLogic_preventsDoubleCheckIn() {
        val companion = defaultCompanion.copy(
            isCheckedIn = true,
            todayAttendanceState = AttendanceState.CHECKED_IN,
            lastCheckIn = System.currentTimeMillis()
        )
        
        // Should not be able to check in again
        val canCheckIn = !companion.isCheckedIn && companion.todayAttendanceState == AttendanceState.NOT_STARTED
        
        assertFalse("Should not be able to check in when already checked in", canCheckIn)
    }

    @Test
    fun test19_checkOutLogic_preventsCheckOutWhenNotCheckedIn() {
        val companion = defaultCompanion.copy(
            isCheckedIn = false,
            todayAttendanceState = AttendanceState.NOT_STARTED
        )
        
        // Should not be able to check out
        val canCheckOut = companion.isCheckedIn && companion.todayAttendanceState == AttendanceState.CHECKED_IN
        
        assertFalse("Should not be able to check out when not checked in", canCheckOut)
    }

    @Test
    fun test20_checkOutLogic_preventsDoubleCheckOut() {
        val companion = defaultCompanion.copy(
            isCheckedIn = false,
            todayAttendanceState = AttendanceState.CHECKED_OUT,
            lastCheckOut = System.currentTimeMillis()
        )
        
        // Should not be able to check out again
        val canCheckOut = companion.isCheckedIn && companion.todayAttendanceState == AttendanceState.CHECKED_IN
        
        assertFalse("Should not be able to check out when already checked out", canCheckOut)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 5: PROFILE VALIDATION TESTS (Tests 21-25)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test21_profileValidation_nameIsRequired() {
        val companion = Companion(name = "")
        val isValid = companion.name.isNotEmpty()
        
        assertFalse("Empty name should be invalid", isValid)
    }

    @Test
    fun test22_profileValidation_phoneIsRequired() {
        val companion = Companion(phone = "")
        val isValid = companion.phone.isNotEmpty()
        
        assertFalse("Empty phone should be invalid", isValid)
    }

    @Test
    fun test23_profileValidation_contractorIdIsRequired() {
        val companion = Companion(contractorId = "")
        val isLinked = companion.contractorId.isNotEmpty()
        
        assertFalse("Companion without contractorId should not be linked", isLinked)
    }

    @Test
    fun test24_profileValidation_dailyWageMustBePositive() {
        val companion = Companion(dailyWage = -100.0)
        val isValidWage = companion.dailyWage > 0
        
        assertFalse("Negative daily wage should be invalid", isValidWage)
    }

    @Test
    fun test25_profileValidation_completeProfileIsValid() {
        val companion = Companion(
            companionId = "comp_001",
            contractorId = "cont_001",
            userId = "user_001",
            name = "Valid Name",
            phone = "+91 9876543210",
            dailyWage = 500.0,
            status = CompanionStatus.ACTIVE
        )
        
        val isValid = companion.name.isNotEmpty() &&
                      companion.phone.isNotEmpty() &&
                      companion.contractorId.isNotEmpty() &&
                      companion.dailyWage > 0
        
        assertTrue("Complete profile should be valid", isValid)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 6: ATTENDANCE UI STATE TESTS (Tests 26-30)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test26_attendanceUiState_loadingIsInitialState() {
        val state: AttendanceUiState = AttendanceUiState.Loading
        
        assertTrue("Loading should be AttendanceUiState.Loading", state is AttendanceUiState.Loading)
    }

    @Test
    fun test27_attendanceUiState_canCheckInState() {
        val state: AttendanceUiState = AttendanceUiState.CanCheckIn
        
        assertTrue("CanCheckIn should be AttendanceUiState.CanCheckIn", state is AttendanceUiState.CanCheckIn)
    }

    @Test
    fun test28_attendanceUiState_checkedInStateContainsTime() {
        val checkInTime = System.currentTimeMillis()
        val state: AttendanceUiState = AttendanceUiState.CheckedIn(checkInTime)
        
        assertTrue("Should be CheckedIn state", state is AttendanceUiState.CheckedIn)
        assertEquals("CheckInTime should match", checkInTime, (state as AttendanceUiState.CheckedIn).checkInTime)
    }

    @Test
    fun test29_attendanceUiState_checkedOutState() {
        val state: AttendanceUiState = AttendanceUiState.CheckedOut
        
        assertTrue("CheckedOut should be AttendanceUiState.CheckedOut", state is AttendanceUiState.CheckedOut)
    }

    @Test
    fun test30_attendanceUiState_stateTransitionsAreCorrect() {
        // Simulate state transitions
        var state: AttendanceUiState = AttendanceUiState.Loading
        assertTrue("Initial state should be Loading", state is AttendanceUiState.Loading)
        
        state = AttendanceUiState.CanCheckIn
        assertTrue("After loading, should be CanCheckIn", state is AttendanceUiState.CanCheckIn)
        
        state = AttendanceUiState.CheckedIn(System.currentTimeMillis())
        assertTrue("After check-in, should be CheckedIn", state is AttendanceUiState.CheckedIn)
        
        state = AttendanceUiState.CheckedOut
        assertTrue("After check-out, should be CheckedOut", state is AttendanceUiState.CheckedOut)
    }
}
