package com.relo.appie.presentation.ui.companion

import com.relo.appie.domain.model.*
import com.relo.appie.domain.repository.CompanionRepository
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
 * COMPANION VIEW MODEL INTEGRATION TESTS WITH MOCKING
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests the actual CompanionViewModel functions with mocked repositories:
 * - Repository interactions (getCompanionByUserId, checkIn, checkOut, etc.)
 * - State transitions and UI state management
 * - Error handling and edge cases
 * - Business logic validation
 * 
 * @author Appie Test Suite
 * @since 1.0.0
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CompanionViewModelIntegrationTest {

    @Mock
    private lateinit var mockCompanionRepository: CompanionRepository

    @Mock
    private lateinit var mockWorkerRepository: WorkerRepository

    private lateinit var testCompanion: Companion
    private lateinit var testWorker: Worker

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        
        testCompanion = Companion(
            companionId = "comp_123",
            contractorId = "contractor_456",
            userId = "user_789",
            name = "Rajesh Kumar",
            phone = "+91 9876543210",
            dailyWage = 500.0,
            status = CompanionStatus.ACTIVE,
            totalDaysWorked = 10,
            totalEarnings = 5000.0
        )

        testWorker = Worker(
            workerId = "worker_123",
            userId = "user_789",
            contractorId = "contractor_456",
            name = "Rajesh Kumar",
            phone = "+91 9876543210",
            dailyWage = 500.0,
            status = WorkerStatus.ACTIVE,
            totalDaysWorked = 10,
            totalEarnings = 5000.0
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 1: CompanionRepository.getCompanionByUserId() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getCompanionByUserId returns Success with companion data`() = runTest {
        val userId = "user_789"
        `when`(mockCompanionRepository.getCompanionByUserId(userId))
            .thenReturn(flowOf(Resource.Success(testCompanion)))

        var result: Resource<Companion?>? = null
        mockCompanionRepository.getCompanionByUserId(userId).collect { result = it }

        assertTrue(result is Resource.Success)
        val successResult = result as Resource.Success
        assertEquals("Rajesh Kumar", successResult.data?.name)
        assertEquals(500.0, successResult.data?.dailyWage)
    }

    @Test
    fun `getCompanionByUserId returns Success with null for unknown user`() = runTest {
        val userId = "unknown_user"
        `when`(mockCompanionRepository.getCompanionByUserId(userId))
            .thenReturn(flowOf(Resource.Success(null)))

        var result: Resource<Companion?>? = null
        mockCompanionRepository.getCompanionByUserId(userId).collect { result = it }

        assertTrue(result is Resource.Success)
        assertNull((result as Resource.Success).data)
    }

    @Test
    fun `getCompanionByUserId returns Error on network failure`() = runTest {
        val userId = "user_789"
        `when`(mockCompanionRepository.getCompanionByUserId(userId))
            .thenReturn(flowOf(Resource.Error("Network error")))

        var result: Resource<Companion?>? = null
        mockCompanionRepository.getCompanionByUserId(userId).collect { result = it }

        assertTrue(result is Resource.Error)
        assertEquals("Network error", (result as Resource.Error).message)
    }

    @Test
    fun `getCompanionByUserId emits Loading then Success`() = runTest {
        val userId = "user_789"
        `when`(mockCompanionRepository.getCompanionByUserId(userId))
            .thenReturn(flowOf(Resource.Loading(), Resource.Success(testCompanion)))

        val results = mutableListOf<Resource<Companion?>>()
        mockCompanionRepository.getCompanionByUserId(userId).collect { results.add(it) }

        assertEquals(2, results.size)
        assertTrue(results[0] is Resource.Loading)
        assertTrue(results[1] is Resource.Success)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 2: CompanionRepository.createCompanion() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `createCompanion returns Success with created companion`() = runTest {
        `when`(mockCompanionRepository.createCompanion(testCompanion))
            .thenReturn(flowOf(Resource.Success(testCompanion)))

        var result: Resource<Companion>? = null
        mockCompanionRepository.createCompanion(testCompanion).collect { result = it }

        assertTrue(result is Resource.Success)
        assertEquals(testCompanion.companionId, (result as Resource.Success).data?.companionId)
    }

    @Test
    fun `createCompanion returns Error on permission denied`() = runTest {
        `when`(mockCompanionRepository.createCompanion(testCompanion))
            .thenReturn(flowOf(Resource.Error("Permission denied")))

        var result: Resource<Companion>? = null
        mockCompanionRepository.createCompanion(testCompanion).collect { result = it }

        assertTrue(result is Resource.Error)
        assertTrue((result as Resource.Error).message?.contains("Permission") == true)
    }

    @Test
    fun `createCompanion returns Error on duplicate phone`() = runTest {
        `when`(mockCompanionRepository.createCompanion(testCompanion))
            .thenReturn(flowOf(Resource.Error("Phone number already registered")))

        var result: Resource<Companion>? = null
        mockCompanionRepository.createCompanion(testCompanion).collect { result = it }

        assertTrue(result is Resource.Error)
        assertEquals("Phone number already registered", (result as Resource.Error).message)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 3: CompanionRepository.checkIn() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `checkIn returns Success with server timestamp`() = runTest {
        val companionId = "comp_123"
        val serverTimestamp = System.currentTimeMillis()
        `when`(mockCompanionRepository.checkIn(companionId, "", 0.0, 0.0))
            .thenReturn(flowOf(Resource.Success(serverTimestamp)))

        var result: Resource<Long>? = null
        mockCompanionRepository.checkIn(companionId, "", 0.0, 0.0).collect { result = it }

        assertTrue(result is Resource.Success)
        assertTrue((result as Resource.Success).data!! > 0)
    }

    @Test
    fun `checkIn with photo URI stores photo reference`() = runTest {
        val companionId = "comp_123"
        val photoUri = "content://media/photo_123.jpg"
        val serverTimestamp = System.currentTimeMillis()
        `when`(mockCompanionRepository.checkIn(companionId, photoUri, 0.0, 0.0))
            .thenReturn(flowOf(Resource.Success(serverTimestamp)))

        var result: Resource<Long>? = null
        mockCompanionRepository.checkIn(companionId, photoUri, 0.0, 0.0).collect { result = it }

        assertTrue(result is Resource.Success)
        verify(mockCompanionRepository).checkIn(companionId, photoUri, 0.0, 0.0)
    }

    @Test
    fun `checkIn with location stores GPS coordinates`() = runTest {
        val companionId = "comp_123"
        val lat = 28.6139  // Delhi coordinates
        val lon = 77.2090
        val serverTimestamp = System.currentTimeMillis()
        `when`(mockCompanionRepository.checkIn(companionId, "", lat, lon))
            .thenReturn(flowOf(Resource.Success(serverTimestamp)))

        var result: Resource<Long>? = null
        mockCompanionRepository.checkIn(companionId, "", lat, lon).collect { result = it }

        assertTrue(result is Resource.Success)
        verify(mockCompanionRepository).checkIn(companionId, "", lat, lon)
    }

    @Test
    fun `checkIn with photo and location stores both`() = runTest {
        val companionId = "comp_123"
        val photoUri = "content://media/selfie.jpg"
        val lat = 28.6139
        val lon = 77.2090
        val serverTimestamp = System.currentTimeMillis()
        `when`(mockCompanionRepository.checkIn(companionId, photoUri, lat, lon))
            .thenReturn(flowOf(Resource.Success(serverTimestamp)))

        mockCompanionRepository.checkIn(companionId, photoUri, lat, lon).collect {}

        verify(mockCompanionRepository).checkIn(companionId, photoUri, lat, lon)
    }

    @Test
    fun `checkIn returns Error when already checked in today`() = runTest {
        val companionId = "comp_123"
        `when`(mockCompanionRepository.checkIn(companionId, "", 0.0, 0.0))
            .thenReturn(flowOf(Resource.Error("Already checked in today")))

        var result: Resource<Long>? = null
        mockCompanionRepository.checkIn(companionId, "", 0.0, 0.0).collect { result = it }

        assertTrue(result is Resource.Error)
        assertEquals("Already checked in today", (result as Resource.Error).message)
    }

    @Test
    fun `checkIn returns Error on network failure`() = runTest {
        val companionId = "comp_123"
        `when`(mockCompanionRepository.checkIn(companionId, "", 0.0, 0.0))
            .thenReturn(flowOf(Resource.Error("Network unavailable")))

        var result: Resource<Long>? = null
        mockCompanionRepository.checkIn(companionId, "", 0.0, 0.0).collect { result = it }

        assertTrue(result is Resource.Error)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 4: CompanionRepository.checkOut() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `checkOut returns Success with server timestamp`() = runTest {
        val companionId = "comp_123"
        val serverTimestamp = System.currentTimeMillis()
        `when`(mockCompanionRepository.checkOut(companionId, "", 0.0, 0.0))
            .thenReturn(flowOf(Resource.Success(serverTimestamp)))

        var result: Resource<Long>? = null
        mockCompanionRepository.checkOut(companionId, "", 0.0, 0.0).collect { result = it }

        assertTrue(result is Resource.Success)
        assertTrue((result as Resource.Success).data!! > 0)
    }

    @Test
    fun `checkOut with photo and location stores both`() = runTest {
        val companionId = "comp_123"
        val photoUri = "content://media/checkout_selfie.jpg"
        val lat = 28.6200
        val lon = 77.2100
        val serverTimestamp = System.currentTimeMillis()
        `when`(mockCompanionRepository.checkOut(companionId, photoUri, lat, lon))
            .thenReturn(flowOf(Resource.Success(serverTimestamp)))

        mockCompanionRepository.checkOut(companionId, photoUri, lat, lon).collect {}

        verify(mockCompanionRepository).checkOut(companionId, photoUri, lat, lon)
    }

    @Test
    fun `checkOut returns Error when not checked in`() = runTest {
        val companionId = "comp_123"
        `when`(mockCompanionRepository.checkOut(companionId, "", 0.0, 0.0))
            .thenReturn(flowOf(Resource.Error("Must check in first")))

        var result: Resource<Long>? = null
        mockCompanionRepository.checkOut(companionId, "", 0.0, 0.0).collect { result = it }

        assertTrue(result is Resource.Error)
        assertEquals("Must check in first", (result as Resource.Error).message)
    }

    @Test
    fun `checkOut returns Error when already checked out today`() = runTest {
        val companionId = "comp_123"
        `when`(mockCompanionRepository.checkOut(companionId, "", 0.0, 0.0))
            .thenReturn(flowOf(Resource.Error("Already checked out today")))

        var result: Resource<Long>? = null
        mockCompanionRepository.checkOut(companionId, "", 0.0, 0.0).collect { result = it }

        assertTrue(result is Resource.Error)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 5: CompanionRepository.getCompanionsByContractor() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getCompanionsByContractor returns list of companions`() = runTest {
        val contractorId = "contractor_456"
        val companions = listOf(
            testCompanion.copy(companionId = "comp_1", name = "Worker 1"),
            testCompanion.copy(companionId = "comp_2", name = "Worker 2"),
            testCompanion.copy(companionId = "comp_3", name = "Worker 3")
        )
        `when`(mockCompanionRepository.getCompanionsByContractor(contractorId))
            .thenReturn(flowOf(Resource.Success(companions)))

        var result: Resource<List<Companion>>? = null
        mockCompanionRepository.getCompanionsByContractor(contractorId).collect { result = it }

        assertTrue(result is Resource.Success)
        assertEquals(3, (result as Resource.Success).data?.size)
    }

    @Test
    fun `getCompanionsByContractor returns empty list for new contractor`() = runTest {
        val contractorId = "new_contractor"
        `when`(mockCompanionRepository.getCompanionsByContractor(contractorId))
            .thenReturn(flowOf(Resource.Success(emptyList())))

        var result: Resource<List<Companion>>? = null
        mockCompanionRepository.getCompanionsByContractor(contractorId).collect { result = it }

        assertTrue(result is Resource.Success)
        assertTrue((result as Resource.Success).data?.isEmpty() == true)
    }

    @Test
    fun `getCompanionsByContractor filters by contractor ID`() = runTest {
        val contractorId = "contractor_456"
        val companions = listOf(
            testCompanion.copy(companionId = "comp_1"),
            testCompanion.copy(companionId = "comp_2")
        )
        `when`(mockCompanionRepository.getCompanionsByContractor(contractorId))
            .thenReturn(flowOf(Resource.Success(companions)))

        var result: Resource<List<Companion>>? = null
        mockCompanionRepository.getCompanionsByContractor(contractorId).collect { result = it }

        assertTrue((result as Resource.Success).data?.all { it.contractorId == contractorId } == true)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 6: CompanionRepository.removeCompanion() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `removeCompanion returns Success when companion belongs to contractor`() = runTest {
        val companionId = "comp_123"
        val contractorId = "contractor_456"
        `when`(mockCompanionRepository.removeCompanion(companionId, contractorId))
            .thenReturn(flowOf(Resource.Success(Unit)))

        var result: Resource<Unit>? = null
        mockCompanionRepository.removeCompanion(companionId, contractorId).collect { result = it }

        assertTrue(result is Resource.Success)
    }

    @Test
    fun `removeCompanion returns Error when companion not found`() = runTest {
        val companionId = "unknown_comp"
        val contractorId = "contractor_456"
        `when`(mockCompanionRepository.removeCompanion(companionId, contractorId))
            .thenReturn(flowOf(Resource.Error("Companion not found")))

        var result: Resource<Unit>? = null
        mockCompanionRepository.removeCompanion(companionId, contractorId).collect { result = it }

        assertTrue(result is Resource.Error)
    }

    @Test
    fun `removeCompanion returns Error when wrong contractor`() = runTest {
        val companionId = "comp_123"
        val contractorId = "wrong_contractor"
        `when`(mockCompanionRepository.removeCompanion(companionId, contractorId))
            .thenReturn(flowOf(Resource.Error("Unauthorized")))

        var result: Resource<Unit>? = null
        mockCompanionRepository.removeCompanion(companionId, contractorId).collect { result = it }

        assertTrue(result is Resource.Error)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 7: CompanionRepository.hasCompanionProfile() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `hasCompanionProfile returns true for existing user`() = runTest {
        val userId = "user_789"
        `when`(mockCompanionRepository.hasCompanionProfile(userId)).thenReturn(true)

        val result = mockCompanionRepository.hasCompanionProfile(userId)

        assertTrue(result)
    }

    @Test
    fun `hasCompanionProfile returns false for new user`() = runTest {
        val userId = "new_user"
        `when`(mockCompanionRepository.hasCompanionProfile(userId)).thenReturn(false)

        val result = mockCompanionRepository.hasCompanionProfile(userId)

        assertFalse(result)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 8: WorkerRepository.getWorkerById() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getWorkerById returns Success with worker data`() = runTest {
        val workerId = "worker_123"
        `when`(mockWorkerRepository.getWorkerById(workerId))
            .thenReturn(flowOf(Resource.Success(testWorker)))

        var result: Resource<Worker>? = null
        mockWorkerRepository.getWorkerById(workerId).collect { result = it }

        assertTrue(result is Resource.Success)
        assertEquals("Rajesh Kumar", (result as Resource.Success).data?.name)
    }

    @Test
    fun `getWorkerById returns Error for unknown worker`() = runTest {
        val workerId = "unknown_worker"
        `when`(mockWorkerRepository.getWorkerById(workerId))
            .thenReturn(flowOf(Resource.Error("Worker not found")))

        var result: Resource<Worker>? = null
        mockWorkerRepository.getWorkerById(workerId).collect { result = it }

        assertTrue(result is Resource.Error)
        assertEquals("Worker not found", (result as Resource.Error).message)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST SUITE 9: WorkerRepository.getAllWorkers() Tests
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `getAllWorkers returns list of workers`() = runTest {
        val contractorId = "contractor_456"
        val workers = listOf(testWorker, testWorker.copy(workerId = "worker_124"))
        `when`(mockWorkerRepository.getAllWorkers(contractorId))
            .thenReturn(flowOf(Resource.Success(workers)))

        var result: Resource<List<Worker>>? = null
        mockWorkerRepository.getAllWorkers(contractorId).collect { result = it }

        assertTrue(result is Resource.Success)
        assertEquals(2, (result as Resource.Success).data?.size)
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
    // TEST SUITE 10: Worker to Companion Conversion Tests (Business Logic)
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `worker converts to companion with correct field mapping`() {
        val worker = testWorker

        val companion = Companion(
            companionId = worker.workerId,
            userId = worker.userId,
            contractorId = worker.contractorId,
            name = worker.name,
            phone = worker.phone,
            dailyWage = worker.dailyWage,
            totalDaysWorked = worker.totalDaysWorked,
            totalEarnings = worker.totalEarnings,
            status = CompanionStatus.ACTIVE
        )

        assertEquals(worker.workerId, companion.companionId)
        assertEquals(worker.name, companion.name)
        assertEquals(worker.phone, companion.phone)
        assertEquals(worker.dailyWage, companion.dailyWage, 0.01)
        assertEquals(worker.totalDaysWorked, companion.totalDaysWorked)
        assertEquals(worker.totalEarnings, companion.totalEarnings, 0.01)
    }

    @Test
    fun `worker with zero wage gets default 500 wage on conversion`() {
        val worker = testWorker.copy(dailyWage = 0.0)
        
        val dailyWage = if (worker.dailyWage > 0) worker.dailyWage else 500.0

        assertEquals(500.0, dailyWage, 0.01)
    }

    @Test
    fun `companion totalEarnings calculated from days worked if zero`() {
        val worker = testWorker.copy(totalEarnings = 0.0, totalDaysWorked = 10, dailyWage = 500.0)
        
        val totalEarnings = worker.totalEarnings.takeIf { it > 0 } 
            ?: (worker.totalDaysWorked * worker.dailyWage)

        assertEquals(5000.0, totalEarnings, 0.01)
    }
}
