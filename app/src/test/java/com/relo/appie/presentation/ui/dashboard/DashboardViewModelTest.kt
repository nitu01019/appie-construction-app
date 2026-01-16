package com.relo.appie.presentation.ui.dashboard

import com.relo.appie.domain.model.*
import org.junit.Test
import org.junit.Assert.*
import org.junit.Before

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * DASHBOARD/MANAGER PAGE TEST SUITE - Comprehensive Tests for Manager Functionality
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests cover:
 * - Dashboard data model validation
 * - Project metrics calculations
 * - Worker metrics calculations
 * - Financial metrics calculations
 * - UI state transitions
 * - User profile validation
 * 
 * @author Appie Test Suite
 * @since 1.0.0
 */
class DashboardViewModelTest {

    private lateinit var defaultDashboardData: DashboardData
    private lateinit var defaultUserProfile: UserProfile

    @Before
    fun setUp() {
        defaultDashboardData = DashboardData(
            totalProjects = 5,
            runningProjects = 3,
            totalWorkers = 10,
            activeWorkers = 8,
            totalExpenses = 150000.0,
            monthlyExpenses = 50000.0,
            todayExpenses = 5000.0,
            monthlyIncome = 200000.0,
            todayIncome = 10000.0,
            netProfit = 50000.0,
            profitMargin = 25.0,
            outstandingPayments = 25000.0
        )
        
        defaultUserProfile = UserProfile(
            userId = "user_123",
            name = "Contractor Name",
            email = "contractor@example.com",
            phone = "+91 9876543210"
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 1: DASHBOARD DATA MODEL TESTS (Tests 1-5)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test01_dashboardData_defaultValuesAreCorrect() {
        val dashboard = DashboardData()
        
        assertEquals("Default totalProjects should be 0", 0, dashboard.totalProjects)
        assertEquals("Default runningProjects should be 0", 0, dashboard.runningProjects)
        assertEquals("Default totalWorkers should be 0", 0, dashboard.totalWorkers)
        assertEquals("Default activeWorkers should be 0", 0, dashboard.activeWorkers)
        assertEquals("Default totalExpenses should be 0.0", 0.0, dashboard.totalExpenses, 0.01)
        assertEquals("Default monthlyExpenses should be 0.0", 0.0, dashboard.monthlyExpenses, 0.01)
        assertEquals("Default todayExpenses should be 0.0", 0.0, dashboard.todayExpenses, 0.01)
        assertEquals("Default monthlyIncome should be 0.0", 0.0, dashboard.monthlyIncome, 0.01)
        assertEquals("Default netProfit should be 0.0", 0.0, dashboard.netProfit, 0.01)
    }

    @Test
    fun test02_dashboardData_withDataCreatesCorrectly() {
        val dashboard = DashboardData(
            totalProjects = 10,
            runningProjects = 5,
            totalWorkers = 50,
            activeWorkers = 45,
            totalExpenses = 500000.0,
            monthlyIncome = 750000.0
        )
        
        assertEquals(10, dashboard.totalProjects)
        assertEquals(5, dashboard.runningProjects)
        assertEquals(50, dashboard.totalWorkers)
        assertEquals(45, dashboard.activeWorkers)
        assertEquals(500000.0, dashboard.totalExpenses, 0.01)
        assertEquals(750000.0, dashboard.monthlyIncome, 0.01)
    }

    @Test
    fun test03_dashboardData_copyWorksCorrectly() {
        val updatedDashboard = defaultDashboardData.copy(
            totalProjects = 10,
            totalExpenses = 200000.0
        )
        
        assertEquals(10, updatedDashboard.totalProjects)
        assertEquals(200000.0, updatedDashboard.totalExpenses, 0.01)
        // Original values should be preserved
        assertEquals(3, updatedDashboard.runningProjects)
        assertEquals(10, updatedDashboard.totalWorkers)
    }

    @Test
    fun test04_dashboardData_runningProjectsLessThanOrEqualToTotal() {
        val dashboard = defaultDashboardData
        
        assertTrue(
            "Running projects should be <= total projects",
            dashboard.runningProjects <= dashboard.totalProjects
        )
    }

    @Test
    fun test05_dashboardData_activeWorkersLessThanOrEqualToTotal() {
        val dashboard = defaultDashboardData
        
        assertTrue(
            "Active workers should be <= total workers",
            dashboard.activeWorkers <= dashboard.totalWorkers
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 2: PROJECT METRICS TESTS (Tests 6-10)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test06_projectMetrics_projectStatusesAreValid() {
        val statuses = ProjectStatus.values()
        
        assertTrue("Should have PLANNING status", statuses.contains(ProjectStatus.PLANNING))
        assertTrue("Should have ONGOING status", statuses.contains(ProjectStatus.ONGOING))
        assertTrue("Should have COMPLETED status", statuses.contains(ProjectStatus.COMPLETED))
        assertTrue("Should have ON_HOLD status", statuses.contains(ProjectStatus.ON_HOLD))
    }

    @Test
    fun test07_projectMetrics_countRunningProjects() {
        val projects = listOf(
            Project(projectId = "p1", status = ProjectStatus.ONGOING),
            Project(projectId = "p2", status = ProjectStatus.ONGOING),
            Project(projectId = "p3", status = ProjectStatus.COMPLETED),
            Project(projectId = "p4", status = ProjectStatus.PLANNING),
            Project(projectId = "p5", status = ProjectStatus.ONGOING)
        )
        
        val runningCount = projects.count { it.status == ProjectStatus.ONGOING }
        
        assertEquals("Should have 3 running projects", 3, runningCount)
    }

    @Test
    fun test08_projectMetrics_countCompletedProjects() {
        val projects = listOf(
            Project(projectId = "p1", status = ProjectStatus.COMPLETED),
            Project(projectId = "p2", status = ProjectStatus.ONGOING),
            Project(projectId = "p3", status = ProjectStatus.COMPLETED),
            Project(projectId = "p4", status = ProjectStatus.COMPLETED)
        )
        
        val completedCount = projects.count { it.status == ProjectStatus.COMPLETED }
        
        assertEquals("Should have 3 completed projects", 3, completedCount)
    }

    @Test
    fun test09_projectMetrics_calculateProjectProgress() {
        val project = Project(
            projectId = "p1",
            projectName = "Villa Construction",
            status = ProjectStatus.ONGOING,
            progress = 75
        )
        
        assertTrue("Progress should be between 0 and 100", project.progress in 0..100)
        assertEquals(75, project.progress)
    }

    @Test
    fun test10_projectMetrics_runningProjectsListIsNotNull() {
        val dashboard = DashboardData(
            runningProjectsList = listOf(
                Project(projectId = "p1", projectName = "Project 1"),
                Project(projectId = "p2", projectName = "Project 2")
            )
        )
        
        assertNotNull("Running projects list should not be null", dashboard.runningProjectsList)
        assertEquals("Should have 2 projects in list", 2, dashboard.runningProjectsList.size)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 3: WORKER METRICS TESTS (Tests 11-15)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test11_workerMetrics_workerStatusesAreValid() {
        val statuses = WorkerStatus.values()
        
        assertTrue("Should have ACTIVE status", statuses.contains(WorkerStatus.ACTIVE))
        assertTrue("Should have INACTIVE status", statuses.contains(WorkerStatus.INACTIVE))
    }

    @Test
    fun test12_workerMetrics_countActiveWorkers() {
        val workers = listOf(
            Worker(workerId = "w1", status = WorkerStatus.ACTIVE),
            Worker(workerId = "w2", status = WorkerStatus.ACTIVE),
            Worker(workerId = "w3", status = WorkerStatus.INACTIVE),
            Worker(workerId = "w4", status = WorkerStatus.ACTIVE),
            Worker(workerId = "w5", status = WorkerStatus.INACTIVE)
        )
        
        val activeCount = workers.count { it.status == WorkerStatus.ACTIVE }
        
        assertEquals("Should have 3 active workers", 3, activeCount)
    }

    @Test
    fun test13_workerMetrics_calculateTotalDailyWages() {
        val workers = listOf(
            Worker(workerId = "w1", dailyWage = 500.0, status = WorkerStatus.ACTIVE),
            Worker(workerId = "w2", dailyWage = 600.0, status = WorkerStatus.ACTIVE),
            Worker(workerId = "w3", dailyWage = 700.0, status = WorkerStatus.ACTIVE)
        )
        
        val totalDailyWages = workers.sumOf { it.dailyWage }
        
        assertEquals("Total daily wages should be 1800.0", 1800.0, totalDailyWages, 0.01)
    }

    @Test
    fun test14_workerMetrics_workerSpecializationsAreValid() {
        val specializations = WorkerSpecialization.values()
        
        assertTrue("Should have MASON", specializations.contains(WorkerSpecialization.MASON))
        assertTrue("Should have ELECTRICIAN", specializations.contains(WorkerSpecialization.ELECTRICIAN))
        assertTrue("Should have PLUMBER", specializations.contains(WorkerSpecialization.PLUMBER))
        assertTrue("Should have CARPENTER", specializations.contains(WorkerSpecialization.CARPENTER))
        assertTrue("Should have PAINTER", specializations.contains(WorkerSpecialization.PAINTER))
        assertTrue("Should have HELPER", specializations.contains(WorkerSpecialization.HELPER))
    }

    @Test
    fun test15_workerMetrics_groupWorkersBySpecialization() {
        val workers = listOf(
            Worker(workerId = "w1", specialization = WorkerSpecialization.MASON),
            Worker(workerId = "w2", specialization = WorkerSpecialization.MASON),
            Worker(workerId = "w3", specialization = WorkerSpecialization.ELECTRICIAN),
            Worker(workerId = "w4", specialization = WorkerSpecialization.PLUMBER)
        )
        
        val groupedWorkers = workers.groupBy { it.specialization }
        
        assertEquals("Should have 2 masons", 2, groupedWorkers[WorkerSpecialization.MASON]?.size ?: 0)
        assertEquals("Should have 1 electrician", 1, groupedWorkers[WorkerSpecialization.ELECTRICIAN]?.size ?: 0)
        assertEquals("Should have 1 plumber", 1, groupedWorkers[WorkerSpecialization.PLUMBER]?.size ?: 0)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 4: FINANCIAL METRICS TESTS (Tests 16-20)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test16_financialMetrics_calculateNetProfit() {
        val income = 200000.0
        val expenses = 150000.0
        val netProfit = income - expenses
        
        assertEquals("Net profit should be 50000.0", 50000.0, netProfit, 0.01)
    }

    @Test
    fun test17_financialMetrics_calculateProfitMargin() {
        val income = 200000.0
        val netProfit = 50000.0
        val profitMargin = (netProfit / income) * 100
        
        assertEquals("Profit margin should be 25%", 25.0, profitMargin, 0.01)
    }

    @Test
    fun test18_financialMetrics_expenseCategoriesAreValid() {
        val categories = ExpenseCategory.values()
        
        assertEquals("Should have 7 expense categories", 7, categories.size)
        assertTrue("Should have CEMENT", categories.contains(ExpenseCategory.CEMENT))
        assertTrue("Should have WORKER_WAGES", categories.contains(ExpenseCategory.WORKER_WAGES))
        assertTrue("Should have TRANSPORT", categories.contains(ExpenseCategory.TRANSPORT))
    }

    @Test
    fun test19_financialMetrics_calculateExpensesByCategory() {
        val expenses = listOf(
            Expense(expenseId = "e1", category = ExpenseCategory.CEMENT, amount = 10000.0),
            Expense(expenseId = "e2", category = ExpenseCategory.CEMENT, amount = 15000.0),
            Expense(expenseId = "e3", category = ExpenseCategory.WORKER_WAGES, amount = 20000.0),
            Expense(expenseId = "e4", category = ExpenseCategory.TRANSPORT, amount = 5000.0)
        )
        
        val expensesByCategory = expenses.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
        
        assertEquals("Cement expenses should be 25000.0", 25000.0, expensesByCategory[ExpenseCategory.CEMENT] ?: 0.0, 0.01)
        assertEquals("Worker wages should be 20000.0", 20000.0, expensesByCategory[ExpenseCategory.WORKER_WAGES] ?: 0.0, 0.01)
        assertEquals("Transport should be 5000.0", 5000.0, expensesByCategory[ExpenseCategory.TRANSPORT] ?: 0.0, 0.01)
    }

    @Test
    fun test20_financialMetrics_outstandingPaymentsCalculation() {
        val workers = listOf(
            Worker(workerId = "w1", outstandingPayment = 5000.0),
            Worker(workerId = "w2", outstandingPayment = 3000.0),
            Worker(workerId = "w3", outstandingPayment = 2000.0)
        )
        
        val totalOutstanding = workers.sumOf { it.outstandingPayment }
        
        assertEquals("Total outstanding should be 10000.0", 10000.0, totalOutstanding, 0.01)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 5: UI STATE TESTS (Tests 21-25)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test21_uiState_loadingStateIsCorrect() {
        val state: UiState<DashboardData> = UiState.Loading
        
        assertTrue("Should be Loading state", state is UiState.Loading)
    }

    @Test
    fun test22_uiState_successStateContainsData() {
        val state: UiState<DashboardData> = UiState.Success(defaultDashboardData)
        
        assertTrue("Should be Success state", state is UiState.Success)
        assertEquals(5, (state as UiState.Success).data.totalProjects)
    }

    @Test
    fun test23_uiState_errorStateContainsMessage() {
        val errorMessage = "Failed to load dashboard"
        val state: UiState<DashboardData> = UiState.Error(errorMessage)
        
        assertTrue("Should be Error state", state is UiState.Error)
        assertEquals(errorMessage, (state as UiState.Error).message)
    }

    @Test
    fun test24_uiState_emptyStateIsCorrect() {
        val state: UiState<DashboardData> = UiState.Empty
        
        assertTrue("Should be Empty state", state is UiState.Empty)
    }

    @Test
    fun test25_uiState_stateTransitionsWork() {
        var state: UiState<DashboardData> = UiState.Loading
        assertTrue("Initial state should be Loading", state is UiState.Loading)
        
        state = UiState.Success(defaultDashboardData)
        assertNotNull("After data load, should be Success with data", (state as? UiState.Success)?.data)
        
        state = UiState.Error("Network error")
        assertNotNull("On error, should be Error state with message", (state as? UiState.Error)?.message)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 6: USER PROFILE TESTS (Tests 26-30)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test26_userProfile_defaultValuesAreCorrect() {
        val profile = UserProfile()
        
        assertEquals("Default userId should be empty", "", profile.userId)
        assertEquals("Default name should be empty", "", profile.name)
        assertEquals("Default email should be empty", "", profile.email)
    }

    @Test
    fun test27_userProfile_withDataCreatesCorrectly() {
        val profile = UserProfile(
            userId = "user_001",
            name = "John Contractor",
            email = "john@contractor.com",
            phone = "+91 9876543210"
        )
        
        assertEquals("user_001", profile.userId)
        assertEquals("John Contractor", profile.name)
        assertEquals("john@contractor.com", profile.email)
        assertEquals("+91 9876543210", profile.phone)
    }

    @Test
    fun test28_userProfile_validationNameRequired() {
        val profile = UserProfile(name = "")
        val isValid = profile.name.isNotEmpty()
        
        assertFalse("Empty name should be invalid", isValid)
    }

    @Test
    fun test29_userProfile_validationEmailFormat() {
        val validEmail = "test@example.com"
        val invalidEmail = "invalid-email"
        
        val emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\$".toRegex()
        
        assertTrue("Valid email should match pattern", validEmail.matches(emailRegex))
        assertFalse("Invalid email should not match pattern", invalidEmail.matches(emailRegex))
    }

    @Test
    fun test30_userProfile_completeProfileIsValid() {
        val profile = UserProfile(
            userId = "user_001",
            name = "Complete User",
            email = "user@example.com",
            phone = "+91 9876543210"
        )
        
        val isValid = profile.userId.isNotEmpty() &&
                      profile.name.isNotEmpty() &&
                      profile.email.isNotEmpty() &&
                      profile.phone.isNotEmpty()
        
        assertTrue("Complete profile should be valid", isValid)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 7: DAILY EXPENSE MODEL TESTS (Tests 31-35)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun test31_dailyExpense_modelCreatesCorrectly() {
        val dailyExpense = DailyExpense(day = 15, amount = 5000.0)
        
        assertEquals(15, dailyExpense.day)
        assertEquals(5000.0, dailyExpense.amount, 0.01)
    }

    @Test
    fun test32_dailyExpense_calculateMonthlyTrend() {
        val monthlyTrend = listOf(
            DailyExpense(day = 1, amount = 1000.0),
            DailyExpense(day = 2, amount = 2000.0),
            DailyExpense(day = 3, amount = 1500.0),
            DailyExpense(day = 4, amount = 3000.0),
            DailyExpense(day = 5, amount = 2500.0)
        )
        
        val totalExpenses = monthlyTrend.sumOf { it.amount }
        val averageDaily = totalExpenses / monthlyTrend.size
        
        assertEquals("Total should be 10000.0", 10000.0, totalExpenses, 0.01)
        assertEquals("Average daily should be 2000.0", 2000.0, averageDaily, 0.01)
    }

    @Test
    fun test33_dailyExpense_findHighestExpenseDay() {
        val monthlyTrend = listOf(
            DailyExpense(day = 1, amount = 1000.0),
            DailyExpense(day = 2, amount = 5000.0),
            DailyExpense(day = 3, amount = 2000.0)
        )
        
        val highestDay = monthlyTrend.maxByOrNull { it.amount }
        
        assertNotNull("Should find highest day", highestDay)
        assertEquals("Highest expense day should be 2", 2, highestDay?.day)
        assertEquals("Highest amount should be 5000.0", 5000.0, highestDay?.amount ?: 0.0, 0.01)
    }

    @Test
    fun test34_dailyExpense_sortByDay() {
        val unsortedTrend = listOf(
            DailyExpense(day = 3, amount = 1500.0),
            DailyExpense(day = 1, amount = 1000.0),
            DailyExpense(day = 2, amount = 2000.0)
        )
        
        val sortedTrend = unsortedTrend.sortedBy { it.day }
        
        assertEquals(1, sortedTrend[0].day)
        assertEquals(2, sortedTrend[1].day)
        assertEquals(3, sortedTrend[2].day)
    }

    @Test
    fun test35_dashboardData_monthlyTrendIsAccessible() {
        val dashboard = DashboardData(
            monthlyTrend = listOf(
                DailyExpense(day = 1, amount = 1000.0),
                DailyExpense(day = 2, amount = 2000.0)
            )
        )
        
        assertNotNull("Monthly trend should not be null", dashboard.monthlyTrend)
        assertEquals("Should have 2 daily expenses", 2, dashboard.monthlyTrend.size)
    }
}
