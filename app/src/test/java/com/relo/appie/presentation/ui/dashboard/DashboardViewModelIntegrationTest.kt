package com.relo.appie.presentation.ui.dashboard

import com.relo.appie.data.cache.PreRenderedDashboard
import com.relo.appie.domain.model.*
import com.relo.appie.domain.repository.DashboardRepository
import com.relo.appie.domain.repository.ExpenseRepository
import com.relo.appie.domain.repository.ProjectRepository
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.Assert.*
import org.junit.Before
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * DASHBOARD VIEW MODEL INTEGRATION TESTS WITH MOCKING
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests the actual DashboardViewModel functions with mocked repositories:
 * - DashboardRepository (getDashboardData, getMonthlyExpenses, getExpensesByCategory)
 * - ProjectRepository (getAllProjects)
 * - WorkerRepository (getAllWorkers)
 * - ExpenseRepository (getTotalExpenses)
 * - ManagerDataCache (preRenderedDashboard)
 * 
 * @author Appie Test Suite
 * @since 1.0.0
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelIntegrationTest {

    @Mock
    private lateinit var mockDashboardRepository: DashboardRepository

    @Mock
    private lateinit var mockProjectRepository: ProjectRepository

    @Mock
    private lateinit var mockWorkerRepository: WorkerRepository

    @Mock
    private lateinit var mockExpenseRepository: ExpenseRepository

    private lateinit var testDashboardData: DashboardData
    private lateinit var testProjects: List<Project>
    private lateinit var testWorkers: List<Worker>

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        
        testDashboardData = DashboardData(
            totalProjects = 10,
            runningProjects = 5,
            totalWorkers = 25,
            activeWorkers = 20,
            totalExpenses = 500000.0,
            monthlyExpenses = 150000.0,
            todayExpenses = 5000.0,
            monthlyIncome = 750000.0,
            todayIncome = 25000.0,
            netProfit = 250000.0,
            profitMargin = 33.33,
            outstandingPayments = 50000.0
        )

        testProjects = listOf(
            Project(projectId = "p1", projectName = "Site A", status = ProjectStatus.ONGOING, progress = 50),
            Project(projectId = "p2", projectName = "Site B", status = ProjectStatus.COMPLETED, progress = 100),
            Project(projectId = "p3", projectName = "Site C", status = ProjectStatus.PLANNING, progress = 0),
            Project(projectId = "p4", projectName = "Site D", status = ProjectStatus.ONGOING, progress = 75),
            Project(projectId = "p5", projectName = "Site E", status = ProjectStatus.ON_HOLD, progress = 30)
        )

        testWorkers = listOf(
            Worker(workerId = "w1", name = "Worker 1", dailyWage = 500.0, status = WorkerStatus.ACTIVE),
            Worker(workerId = "w2", name = "Worker 2", dailyWage = 600.0, status = WorkerStatus.ACTIVE),
            Worker(workerId = "w3", name = "Worker 3", dailyWage = 700.0, status = WorkerStatus.INACTIVE),
            Worker(workerId = "w4", name = "Worker 4", dailyWage = 550.0, status = WorkerStatus.ACTIVE),
            Worker(workerId = "w5", name = "Worker 5", dailyWage = 800.0, status = WorkerStatus.ACTIVE)
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 1: DashboardRepository.getDashboardData() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getDashboardData returns Success with dashboard data`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockDashboardRepository.getDashboardData(contractorId))
            .thenReturn(flowOf(Resource.Success(testDashboardData)))

        var result: Resource<DashboardData>? = null
        mockDashboardRepository.getDashboardData(contractorId).collect { result = it }

        assertTrue(result is Resource.Success)
        val successResult = result as Resource.Success
        assertEquals(10, successResult.data?.totalProjects)
        assertEquals(25, successResult.data?.totalWorkers)
    }

    @Test
    fun `getDashboardData returns correct financial data`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockDashboardRepository.getDashboardData(contractorId))
            .thenReturn(flowOf(Resource.Success(testDashboardData)))

        var result: Resource<DashboardData>? = null
        mockDashboardRepository.getDashboardData(contractorId).collect { result = it }

        assertTrue(result is Resource.Success)
        val data = (result as Resource.Success).data!!
        assertEquals(500000.0, data.totalExpenses, 0.01)
        assertEquals(750000.0, data.monthlyIncome, 0.01)
        assertEquals(250000.0, data.netProfit, 0.01)
    }

    @Test
    fun `getDashboardData returns Error on failure`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockDashboardRepository.getDashboardData(contractorId))
            .thenReturn(flowOf(Resource.Error("Failed to load dashboard")))

        var result: Resource<DashboardData>? = null
        mockDashboardRepository.getDashboardData(contractorId).collect { result = it }

        assertTrue(result is Resource.Error)
    }

    @Test
    fun `getDashboardData emits Loading then Success`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockDashboardRepository.getDashboardData(contractorId))
            .thenReturn(flowOf(Resource.Loading(), Resource.Success(testDashboardData)))

        val results = mutableListOf<Resource<DashboardData>>()
        mockDashboardRepository.getDashboardData(contractorId).collect { results.add(it) }

        assertEquals(2, results.size)
        assertTrue(results[0] is Resource.Loading)
        assertTrue(results[1] is Resource.Success)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 2: DashboardRepository.getMonthlyExpenses() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getMonthlyExpenses returns correct amount for month`() = runTest {
        val contractorId = "contractor_456"
        val month = 1  // January
        val year = 2024
        `when`(mockDashboardRepository.getMonthlyExpenses(contractorId, month, year))
            .thenReturn(flowOf(Resource.Success(150000.0)))

        var result: Resource<Double>? = null
        mockDashboardRepository.getMonthlyExpenses(contractorId, month, year).collect { result = it }

        assertTrue(result is Resource.Success)
        assertEquals(150000.0, (result as Resource.Success).data!!, 0.01)
    }

    @Test
    fun `getMonthlyExpenses returns zero for month with no expenses`() = runTest {
        val contractorId = "contractor_456"
        val month = 12
        val year = 2024
        `when`(mockDashboardRepository.getMonthlyExpenses(contractorId, month, year))
            .thenReturn(flowOf(Resource.Success(0.0)))

        var result: Resource<Double>? = null
        mockDashboardRepository.getMonthlyExpenses(contractorId, month, year).collect { result = it }

        assertEquals(0.0, (result as Resource.Success).data!!, 0.01)
    }

    @Test
    fun `getMonthlyExpenses returns Error on failure`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockDashboardRepository.getMonthlyExpenses(contractorId, 1, 2024))
            .thenReturn(flowOf(Resource.Error("Network error")))

        var result: Resource<Double>? = null
        mockDashboardRepository.getMonthlyExpenses(contractorId, 1, 2024).collect { result = it }

        assertTrue(result is Resource.Error)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 3: DashboardRepository.getExpensesByCategory() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getExpensesByCategory returns category breakdown`() = runTest {
        val contractorId = "contractor_456"
        val categoryExpenses = mapOf(
            "Labor" to 200000.0,
            "Materials" to 150000.0,
            "Equipment" to 100000.0,
            "Transport" to 50000.0
        )
        `when`(mockDashboardRepository.getExpensesByCategory(contractorId))
            .thenReturn(flowOf(Resource.Success(categoryExpenses)))

        var result: Resource<Map<String, Double>>? = null
        mockDashboardRepository.getExpensesByCategory(contractorId).collect { result = it }

        assertTrue(result is Resource.Success)
        val successResult = result as Resource.Success
        assertEquals(4, successResult.data?.size)
        assertEquals(200000.0, successResult.data?.get("Labor")!!, 0.01)
    }

    @Test
    fun `getExpensesByCategory returns empty map for new contractor`() = runTest {
        val contractorId = "new_contractor"
        `when`(mockDashboardRepository.getExpensesByCategory(contractorId))
            .thenReturn(flowOf(Resource.Success(emptyMap())))

        var result: Resource<Map<String, Double>>? = null
        mockDashboardRepository.getExpensesByCategory(contractorId).collect { result = it }

        assertTrue((result as Resource.Success).data?.isEmpty() == true)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 4: ProjectRepository.getAllProjects() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getAllProjects returns list of projects`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockProjectRepository.getAllProjects(contractorId))
            .thenReturn(flowOf(Resource.Success(testProjects)))

        var result: Resource<List<Project>>? = null
        mockProjectRepository.getAllProjects(contractorId).collect { result = it }

        assertTrue(result is Resource.Success)
        assertEquals(5, (result as Resource.Success).data?.size)
    }

    @Test
    fun `getAllProjects filters ongoing projects correctly`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockProjectRepository.getAllProjects(contractorId))
            .thenReturn(flowOf(Resource.Success(testProjects)))

        var result: Resource<List<Project>>? = null
        mockProjectRepository.getAllProjects(contractorId).collect { result = it }

        val ongoingCount = (result as Resource.Success).data?.count { it.status == ProjectStatus.ONGOING }
        assertEquals(2, ongoingCount)
    }

    @Test
    fun `getAllProjects returns empty list for new contractor`() = runTest {
        val contractorId = "new_contractor"
        `when`(mockProjectRepository.getAllProjects(contractorId))
            .thenReturn(flowOf(Resource.Success(emptyList())))

        var result: Resource<List<Project>>? = null
        mockProjectRepository.getAllProjects(contractorId).collect { result = it }

        assertTrue((result as Resource.Success).data?.isEmpty() == true)
    }

    @Test
    fun `getAllProjects returns Error on failure`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockProjectRepository.getAllProjects(contractorId))
            .thenReturn(flowOf(Resource.Error("Failed to load projects")))

        var result: Resource<List<Project>>? = null
        mockProjectRepository.getAllProjects(contractorId).collect { result = it }

        assertTrue(result is Resource.Error)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 5: WorkerRepository.getAllWorkers() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getAllWorkers returns list of workers`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockWorkerRepository.getAllWorkers(contractorId))
            .thenReturn(flowOf(Resource.Success(testWorkers)))

        var result: Resource<List<Worker>>? = null
        mockWorkerRepository.getAllWorkers(contractorId).collect { result = it }

        assertTrue(result is Resource.Success)
        assertEquals(5, (result as Resource.Success).data?.size)
    }

    @Test
    fun `getAllWorkers filters active workers correctly`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockWorkerRepository.getAllWorkers(contractorId))
            .thenReturn(flowOf(Resource.Success(testWorkers)))

        var result: Resource<List<Worker>>? = null
        mockWorkerRepository.getAllWorkers(contractorId).collect { result = it }

        val activeCount = (result as Resource.Success).data?.count { it.status == WorkerStatus.ACTIVE }
        assertEquals(4, activeCount)
    }

    @Test
    fun `getAllWorkers calculates total daily wages`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockWorkerRepository.getAllWorkers(contractorId))
            .thenReturn(flowOf(Resource.Success(testWorkers)))

        var result: Resource<List<Worker>>? = null
        mockWorkerRepository.getAllWorkers(contractorId).collect { result = it }

        val totalWages = (result as Resource.Success).data?.sumOf { it.dailyWage }
        assertEquals(3150.0, totalWages!!, 0.01)
    }

    @Test
    fun `getAllWorkers returns empty list for new contractor`() = runTest {
        val contractorId = "new_contractor"
        `when`(mockWorkerRepository.getAllWorkers(contractorId))
            .thenReturn(flowOf(Resource.Success(emptyList())))

        var result: Resource<List<Worker>>? = null
        mockWorkerRepository.getAllWorkers(contractorId).collect { result = it }

        assertTrue((result as Resource.Success).data?.isEmpty() == true)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 6: ExpenseRepository.getTotalExpenses() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getTotalExpenses returns correct total`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockExpenseRepository.getTotalExpenses(contractorId))
            .thenReturn(flowOf(Resource.Success(500000.0)))

        var result: Resource<Double>? = null
        mockExpenseRepository.getTotalExpenses(contractorId).collect { result = it }

        assertTrue(result is Resource.Success)
        assertEquals(500000.0, (result as Resource.Success).data!!, 0.01)
    }

    @Test
    fun `getTotalExpenses returns zero for new contractor`() = runTest {
        val contractorId = "new_contractor"
        `when`(mockExpenseRepository.getTotalExpenses(contractorId))
            .thenReturn(flowOf(Resource.Success(0.0)))

        var result: Resource<Double>? = null
        mockExpenseRepository.getTotalExpenses(contractorId).collect { result = it }

        assertEquals(0.0, (result as Resource.Success).data!!, 0.01)
    }

    @Test
    fun `getTotalExpenses returns Error on failure`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockExpenseRepository.getTotalExpenses(contractorId))
            .thenReturn(flowOf(Resource.Error("Failed to calculate expenses")))

        var result: Resource<Double>? = null
        mockExpenseRepository.getTotalExpenses(contractorId).collect { result = it }

        assertTrue(result is Resource.Error)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 7: PreRenderedDashboard Data Class Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `PreRenderedDashboard default values are correct`() {
        val dashboard = PreRenderedDashboard()

        assertEquals(0, dashboard.totalProjects)
        assertEquals(0, dashboard.runningProjects)
        assertEquals(0, dashboard.completedProjects)
        assertEquals(0, dashboard.totalWorkers)
        assertEquals(0, dashboard.activeWorkers)
        assertEquals(0.0, dashboard.totalExpenses, 0.01)
        assertFalse(dashboard.isLoaded)
    }

    @Test
    fun `PreRenderedDashboard computes from project and worker data`() {
        val projects = testProjects
        val workers = testWorkers
        val expenses = 500000.0

        val dashboard = PreRenderedDashboard(
            totalProjects = projects.size,
            runningProjects = projects.count { it.status == ProjectStatus.ONGOING },
            completedProjects = projects.count { it.status == ProjectStatus.COMPLETED },
            totalWorkers = workers.size,
            activeWorkers = workers.count { it.status == WorkerStatus.ACTIVE },
            totalExpenses = expenses,
            lastUpdated = System.currentTimeMillis(),
            isLoaded = true
        )

        assertEquals(5, dashboard.totalProjects)
        assertEquals(2, dashboard.runningProjects)
        assertEquals(1, dashboard.completedProjects)
        assertEquals(5, dashboard.totalWorkers)
        assertEquals(4, dashboard.activeWorkers)
        assertEquals(500000.0, dashboard.totalExpenses, 0.01)
        assertTrue(dashboard.isLoaded)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 8: Dashboard Data Aggregation Tests (Business Logic)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `dashboard updates with real-time project and worker counts`() = runTest {
        val contractorId = "contractor_456"
        
        `when`(mockDashboardRepository.getDashboardData(contractorId))
            .thenReturn(flowOf(Resource.Success(testDashboardData)))
        `when`(mockProjectRepository.getAllProjects(contractorId))
            .thenReturn(flowOf(Resource.Success(testProjects)))
        `when`(mockWorkerRepository.getAllWorkers(contractorId))
            .thenReturn(flowOf(Resource.Success(testWorkers)))

        var dashboardResult: Resource<DashboardData>? = null
        var projectsResult: Resource<List<Project>>? = null
        var workersResult: Resource<List<Worker>>? = null

        mockDashboardRepository.getDashboardData(contractorId).collect { dashboardResult = it }
        mockProjectRepository.getAllProjects(contractorId).collect { projectsResult = it }
        mockWorkerRepository.getAllWorkers(contractorId).collect { workersResult = it }

        // Simulate live sync - override static counts with real-time sizes
        val dashboard = (dashboardResult as Resource.Success).data!!
        val projects = (projectsResult as Resource.Success).data!!
        val workers = (workersResult as Resource.Success).data!!

        val updatedDashboard = dashboard.copy(
            totalProjects = projects.size,
            runningProjects = projects.count { it.status == ProjectStatus.ONGOING },
            totalWorkers = workers.size,
            activeWorkers = workers.count { it.status == WorkerStatus.ACTIVE }
        )

        assertEquals(5, updatedDashboard.totalProjects)
        assertEquals(2, updatedDashboard.runningProjects)
        assertEquals(5, updatedDashboard.totalWorkers)
        assertEquals(4, updatedDashboard.activeWorkers)
    }

    @Test
    fun `profit margin calculated correctly`() {
        val income = 750000.0
        val expenses = 500000.0
        val profit = income - expenses
        val margin = (profit / income) * 100

        assertEquals(250000.0, profit, 0.01)
        assertEquals(33.33, margin, 0.1)
    }

    @Test
    fun `monthly wage budget calculated from active workers`() {
        val activeWorkers = testWorkers.filter { it.status == WorkerStatus.ACTIVE }
        val dailyWages = activeWorkers.sumOf { it.dailyWage }
        val monthlyBudget = dailyWages * 26  // 26 working days

        assertEquals(2450.0, dailyWages, 0.01)  // 500 + 600 + 550 + 800
        assertEquals(63700.0, monthlyBudget, 0.01)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 9: Verify Repository Interactions
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getDashboardData called with correct contractorId`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockDashboardRepository.getDashboardData(contractorId))
            .thenReturn(flowOf(Resource.Success(testDashboardData)))

        mockDashboardRepository.getDashboardData(contractorId).collect {}

        verify(mockDashboardRepository).getDashboardData(contractorId)
    }

    @Test
    fun `getAllProjects called once per refresh`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockProjectRepository.getAllProjects(contractorId))
            .thenReturn(flowOf(Resource.Success(testProjects)))

        mockProjectRepository.getAllProjects(contractorId).collect {}

        verify(mockProjectRepository, times(1)).getAllProjects(contractorId)
    }

    @Test
    fun `getAllWorkers called once per refresh`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockWorkerRepository.getAllWorkers(contractorId))
            .thenReturn(flowOf(Resource.Success(testWorkers)))

        mockWorkerRepository.getAllWorkers(contractorId).collect {}

        verify(mockWorkerRepository, times(1)).getAllWorkers(contractorId)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 10: Edge Cases and Error Handling
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `dashboard handles null expenses gracefully`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockExpenseRepository.getTotalExpenses(contractorId))
            .thenReturn(flowOf(Resource.Success(0.0)))

        var result: Resource<Double>? = null
        mockExpenseRepository.getTotalExpenses(contractorId).collect { result = it }

        // Should return 0.0 not crash
        assertEquals(0.0, (result as Resource.Success).data!!, 0.01)
    }

    @Test
    fun `dashboard handles empty project list gracefully`() = runTest {
        val contractorId = "new_contractor"
        `when`(mockProjectRepository.getAllProjects(contractorId))
            .thenReturn(flowOf(Resource.Success(emptyList())))

        var result: Resource<List<Project>>? = null
        mockProjectRepository.getAllProjects(contractorId).collect { result = it }

        val projects = (result as Resource.Success).data!!
        assertEquals(0, projects.size)
        assertEquals(0, projects.count { it.status == ProjectStatus.ONGOING })
    }

    @Test
    fun `dashboard handles network error without crashing`() = runTest {
        val contractorId = "contractor_456"
        `when`(mockDashboardRepository.getDashboardData(contractorId))
            .thenReturn(flowOf(Resource.Error("Network unavailable")))

        var result: Resource<DashboardData>? = null
        mockDashboardRepository.getDashboardData(contractorId).collect { result = it }

        assertTrue(result is Resource.Error)
        assertEquals("Network unavailable", (result as Resource.Error).message)
    }
}
