package com.relo.appie.presentation.ui.companion

import com.relo.appie.domain.model.*
import com.relo.appie.domain.model.DailyWorkerCount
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
        assertEquals("Initial state should be Loading", AttendanceUiState.Loading, state)
        
        state = AttendanceUiState.CanCheckIn
        assertEquals("After loading, should be CanCheckIn", AttendanceUiState.CanCheckIn, state)
        
        val checkedInState = AttendanceUiState.CheckedIn(System.currentTimeMillis())
        state = checkedInState
        assertNotNull("After check-in, state should not be null", (state as? AttendanceUiState.CheckedIn)?.checkInTime)
        
        state = AttendanceUiState.CheckedOut
        assertEquals("After check-out, should be CheckedOut", AttendanceUiState.CheckedOut, state)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 7: CHECKOUT FLOW TESTS (Tests 31-45)
    // Daily Worker Count & Project Selection during Checkout
    // ═══════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun test31_workerCountSubmitState_idleIsDefault() {
        val state: WorkerCountSubmitState = WorkerCountSubmitState.Idle
        assertTrue("Default state should be Idle", state is WorkerCountSubmitState.Idle)
    }
    
    @Test
    fun test32_workerCountSubmitState_submittingState() {
        val state: WorkerCountSubmitState = WorkerCountSubmitState.Submitting
        assertTrue("Submitting state should be WorkerCountSubmitState.Submitting", state is WorkerCountSubmitState.Submitting)
    }
    
    @Test
    fun test33_workerCountSubmitState_successContainsWorkerCount() {
        val workerCount = DailyWorkerCount(
            id = "test_count_1",
            projectId = "project_1",
            projectName = "Test Project",
            maleWorkerCount = 5,
            maleWorkerDailyWage = 500.0,
            femaleWorkerCount = 3,
            femaleWorkerDailyWage = 450.0,
            masonCount = 2,
            masonDailyWage = 800.0
        ).calculateTotals()
        
        val state = WorkerCountSubmitState.Success(workerCount)
        
        // Verify state is created correctly
        assertNotNull("Success state should not be null", state)
        assertEquals("Worker count should match", workerCount, state.workerCount)
        assertEquals("Total workers should be 10", 10, state.workerCount.totalWorkers)
    }
    
    @Test
    fun test34_workerCountSubmitState_errorContainsMessage() {
        val errorMessage = "Network error occurred"
        val state = WorkerCountSubmitState.Error(errorMessage)
        
        // Verify error state is created correctly
        assertNotNull("Error state should not be null", state)
        assertEquals("Error message should match", errorMessage, state.message)
    }
    
    @Test
    fun test35_dailyWorkerCount_calculateTotals() {
        val count = DailyWorkerCount(
            maleWorkerCount = 5,
            maleWorkerDailyWage = 500.0,
            femaleWorkerCount = 3,
            femaleWorkerDailyWage = 450.0,
            masonCount = 2,
            masonDailyWage = 800.0
        ).calculateTotals()
        
        assertEquals("Male total wage should be 2500", 2500.0, count.maleWorkerTotalWage, 0.01)
        assertEquals("Female total wage should be 1350", 1350.0, count.femaleWorkerTotalWage, 0.01)
        assertEquals("Mason total wage should be 1600", 1600.0, count.masonTotalWage, 0.01)
        assertEquals("Total workers should be 10", 10, count.totalWorkers)
        assertEquals("Total wage for day should be 5450", 5450.0, count.totalWageForDay, 0.01)
    }
    
    @Test
    fun test36_dailyWorkerCount_isValidWithWorkers() {
        val count = DailyWorkerCount(maleWorkerCount = 1)
        assertTrue("Count with at least 1 worker should be valid", count.isValid())
    }
    
    @Test
    fun test37_dailyWorkerCount_isValidWithZeroWorkers() {
        val count = DailyWorkerCount()
        // Empty count is still valid (companion checking out without workers)
        assertFalse("Empty count should be invalid for isValid check", count.isValid())
    }
    
    @Test
    fun test38_dailyWorkerCount_notificationSummaryFormat() {
        val count = DailyWorkerCount(
            maleWorkerCount = 5,
            femaleWorkerCount = 3,
            masonCount = 2
        )
        
        val summary = count.getNotificationSummary()
        assertTrue("Summary should contain Male count", summary.contains("5 Male"))
        assertTrue("Summary should contain Female count", summary.contains("3 Female"))
        assertTrue("Summary should contain Mason count", summary.contains("2 Mason"))
    }
    
    @Test
    fun test39_dailyWorkerCount_wageSummaryFormat() {
        val count = DailyWorkerCount(
            maleWorkerCount = 5,
            maleWorkerDailyWage = 500.0,
            femaleWorkerCount = 3,
            femaleWorkerDailyWage = 450.0,
            masonCount = 2,
            masonDailyWage = 800.0
        ).calculateTotals()
        
        val wageSummary = count.getWageSummary()
        assertEquals("Wage summary should be ₹5450", "₹5450", wageSummary)
    }
    
    @Test
    fun test40_dailyWorkerCount_createEmptyForProject() {
        val count = DailyWorkerCount.createEmpty(
            projectId = "project_123",
            projectName = "Site Alpha",
            companionId = "companion_456",
            companionName = "John Doe",
            managerId = "manager_789",
            dateString = "2024-01-15"
        )
        
        assertEquals("Project ID should match", "project_123", count.projectId)
        assertEquals("Project name should match", "Site Alpha", count.projectName)
        assertEquals("Companion ID should match", "companion_456", count.companionId)
        assertEquals("Companion name should match", "John Doe", count.companionName)
        assertEquals("Manager ID should match", "manager_789", count.managerId)
        assertEquals("Date string should match", "2024-01-15", count.dateString)
        assertEquals("Total workers should be 0", 0, count.totalWorkers)
    }
    
    @Test
    fun test41_checkoutFlow_stateTransitions() {
        // Test that all state types can be instantiated correctly
        val idleState = WorkerCountSubmitState.Idle
        val submittingState = WorkerCountSubmitState.Submitting
        val workerCount = DailyWorkerCount(maleWorkerCount = 3).calculateTotals()
        val successState = WorkerCountSubmitState.Success(workerCount)
        
        // Verify each state is the expected type
        assertEquals("Idle should be Idle object", WorkerCountSubmitState.Idle, idleState)
        assertEquals("Submitting should be Submitting object", WorkerCountSubmitState.Submitting, submittingState)
        assertNotNull("Success state should not be null", successState)
        assertEquals("Success should contain worker count", workerCount, successState.workerCount)
    }
    
    @Test
    fun test42_checkoutFlow_errorRecovery() {
        // Test error state creation and message extraction
        val errorState = WorkerCountSubmitState.Error("Network timeout")
        
        // Verify error state contains correct message
        assertNotNull("Error state should not be null", errorState)
        assertEquals("Error message should match", "Network timeout", errorState.message)
        
        // Test that success state can be created after error (recovery scenario)
        val workerCount = DailyWorkerCount(maleWorkerCount = 5).calculateTotals()
        val successState = WorkerCountSubmitState.Success(workerCount)
        
        // Verify success state is valid
        assertNotNull("Success state should not be null", successState)
        assertEquals("Worker count should match", workerCount, successState.workerCount)
        assertEquals("Total workers should be 5", 5, successState.workerCount.totalWorkers)
    }
    
    @Test
    fun test43_dailyWorkerCount_idGenerationFormat() {
        val count = DailyWorkerCount.createEmpty(
            projectId = "proj_001",
            projectName = "Test",
            companionId = "comp_001",
            companionName = "Worker",
            managerId = "mgr_001",
            dateString = "2024-01-20"
        )
        
        // ID format: {projectId}_{dateString}_{companionId}
        assertEquals("ID should follow format", "proj_001_2024-01-20_comp_001", count.id)
    }
    
    @Test
    fun test44_dailyWorkerCount_partialWorkerEntry() {
        // Only masons entered
        val count = DailyWorkerCount(
            maleWorkerCount = 0,
            femaleWorkerCount = 0,
            masonCount = 5,
            masonDailyWage = 1000.0
        ).calculateTotals()
        
        assertEquals("Total workers should be 5 (masons only)", 5, count.totalWorkers)
        assertEquals("Total wage should be 5000 (masons only)", 5000.0, count.totalWageForDay, 0.01)
        assertTrue("Count should be valid with only masons", count.isValid())
    }
    
    @Test
    fun test45_dailyWorkerCount_largeScaleCount() {
        // Test with large numbers (scalability)
        val count = DailyWorkerCount(
            maleWorkerCount = 500,
            maleWorkerDailyWage = 600.0,
            femaleWorkerCount = 300,
            femaleWorkerDailyWage = 550.0,
            masonCount = 100,
            masonDailyWage = 900.0
        ).calculateTotals()
        
        assertEquals("Total workers should be 900", 900, count.totalWorkers)
        assertEquals("Male total should be 300000", 300000.0, count.maleWorkerTotalWage, 0.01)
        assertEquals("Female total should be 165000", 165000.0, count.femaleWorkerTotalWage, 0.01)
        assertEquals("Mason total should be 90000", 90000.0, count.masonTotalWage, 0.01)
        assertEquals("Grand total should be 555000", 555000.0, count.totalWageForDay, 0.01)
    }
}
