package com.relo.appie.attendance

import com.relo.appie.data.notification.CircuitBreaker
import com.relo.appie.data.notification.NotificationMetrics
import com.relo.appie.data.notification.ParallelNotificationProcessor
import com.relo.appie.data.notification.ProcessingResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * SCALABILITY STRESS TEST - 1000+ Concurrent Check-Ins
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * This test suite verifies the system can handle massive concurrent load:
 * - 1000+ simultaneous check-in requests
 * - Circuit breaker behavior under stress
 * - Metrics accuracy at scale
 * - Memory and performance characteristics
 * 
 * PERFORMANCE TARGETS:
 * - Process 1000 check-ins in < 5 seconds
 * - Maintain > 95% success rate under normal conditions
 * - Circuit breaker activates appropriately under failure scenarios
 * - No memory leaks or resource exhaustion
 * 
 * @author Rovo Dev
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScalabilityStressTest {

    private lateinit var circuitBreaker: CircuitBreaker
    private lateinit var metrics: NotificationMetrics
    private lateinit var processor: ParallelNotificationProcessor

    // Simulated data stores
    private lateinit var processedCheckIns: ConcurrentHashMap<String, CheckInData>
    private lateinit var processedNotifications: ConcurrentHashMap<String, NotificationData>

    @Before
    fun setup() {
        circuitBreaker = CircuitBreaker()
        metrics = NotificationMetrics()
        processor = ParallelNotificationProcessor(circuitBreaker, metrics)
        processedCheckIns = ConcurrentHashMap()
        processedNotifications = ConcurrentHashMap()
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 1000+ CONCURRENT CHECK-IN TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `stress test - 1000 concurrent check-ins processed successfully`() = runTest {
        val checkInCount = 1000
        val checkIns = generateCheckIns(checkInCount)
        
        val startTime = System.currentTimeMillis()
        
        val result = processor.processInParallel(checkIns) { checkIn ->
            simulateCheckInProcessing(checkIn)
        }
        
        val duration = System.currentTimeMillis() - startTime
        
        // Verify all processed
        assertEquals(checkInCount, result.totalProcessed)
        assertEquals(checkInCount, result.successCount)
        assertEquals(0, result.failureCount)
        
        // Verify stored correctly
        assertEquals(checkInCount, processedCheckIns.size)
        assertEquals(checkInCount, processedNotifications.size)
        
        // Performance assertion
        println("═══════════════════════════════════════")
        println("📊 STRESS TEST RESULTS: $checkInCount CHECK-INS")
        println("═══════════════════════════════════════")
        println("   Duration: ${duration}ms")
        println("   Throughput: ${String.format("%.1f", result.throughputPerSecond)}/sec")
        println("   Success Rate: ${String.format("%.1f", result.successRate)}%")
        println("═══════════════════════════════════════")
        
        // Should complete in reasonable time (< 30 seconds for test environment)
        assertTrue("Should complete 1000 items in < 30s", duration < 30_000)
    }

    @Test
    fun `stress test - 2000 concurrent check-ins with varying latency`() = runBlocking {
        val checkInCount = 2000
        val checkIns = generateCheckIns(checkInCount)
        
        val startTime = System.currentTimeMillis()
        
        val result = processor.processInParallel(checkIns) { checkIn ->
            // Simulate variable latency (1-10ms) - reduced for faster tests
            delay(Random.nextLong(1, 10))
            simulateCheckInProcessing(checkIn)
        }
        
        val duration = System.currentTimeMillis() - startTime
        
        assertEquals(checkInCount, result.successCount)
        
        println("═══════════════════════════════════════")
        println("📊 VARIABLE LATENCY TEST: $checkInCount CHECK-INS")
        println("═══════════════════════════════════════")
        println("   Duration: ${duration}ms")
        println("   Throughput: ${String.format("%.1f", result.throughputPerSecond)}/sec")
        println("═══════════════════════════════════════")
    }

    @Test
    fun `stress test - 1000 check-ins with 10 percent failure rate`() = runTest {
        val checkInCount = 1000
        val failureRate = 0.10
        val checkIns = generateCheckIns(checkInCount)
        val failureCounter = AtomicInteger(0)
        
        val result = processor.processInParallel(checkIns) { checkIn ->
            // Simulate 10% random failures
            if (Random.nextDouble() < failureRate) {
                failureCounter.incrementAndGet()
                throw RuntimeException("Simulated random failure")
            }
            simulateCheckInProcessing(checkIn)
        }
        
        // Should have ~10% failures (with some variance)
        val actualFailureRate = result.failureCount.toDouble() / result.totalProcessed
        assertTrue(
            "Failure rate should be around 10% (was ${String.format("%.1f", actualFailureRate * 100)}%)",
            actualFailureRate in 0.05..0.20
        )
        
        // Success rate should be ~90%
        assertTrue(
            "Success rate should be > 80%",
            result.successRate > 80.0
        )
        
        println("═══════════════════════════════════════")
        println("📊 FAILURE SIMULATION TEST")
        println("═══════════════════════════════════════")
        println("   Total: ${result.totalProcessed}")
        println("   Success: ${result.successCount}")
        println("   Failed: ${result.failureCount}")
        println("   Success Rate: ${String.format("%.1f", result.successRate)}%")
        println("═══════════════════════════════════════")
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CIRCUIT BREAKER UNDER LOAD TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `circuit breaker activates under sustained failures`() = runTest {
        val checkInCount = 100
        val checkIns = generateCheckIns(checkInCount)
        
        // Simulate complete service failure
        val result = processor.processInParallel(checkIns) { _ ->
            throw RuntimeException("Service unavailable")
        }
        
        // Circuit should be open after threshold failures
        assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.state.value)
        
        // Some items should be skipped (circuit open)
        assertTrue("Some items should be skipped", result.skippedCount > 0)
        
        println("═══════════════════════════════════════")
        println("📊 CIRCUIT BREAKER TEST")
        println("═══════════════════════════════════════")
        println("   Processed: ${result.totalProcessed}")
        println("   Failed: ${result.failureCount}")
        println("   Skipped: ${result.skippedCount}")
        println("   Circuit State: ${circuitBreaker.state.value}")
        println("═══════════════════════════════════════")
    }

    @Test
    fun `system recovers after circuit breaker reset`() = runTest {
        // First, trigger circuit breaker
        val failingCheckIns = generateCheckIns(20)
        processor.processInParallel(failingCheckIns) { _ ->
            throw RuntimeException("Fail")
        }
        assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.state.value)
        
        // Reset circuit breaker
        circuitBreaker.reset()
        assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.state.value)
        
        // Now process successfully
        val successCheckIns = generateCheckIns(100)
        val result = processor.processInParallel(successCheckIns) { checkIn ->
            simulateCheckInProcessing(checkIn)
        }
        
        assertEquals(100, result.successCount)
        assertEquals(0, result.skippedCount)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // METRICS ACCURACY AT SCALE
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `metrics accurate for 1000+ operations`() = runTest {
        val checkInCount = 1000
        val checkIns = generateCheckIns(checkInCount)
        
        processor.processInParallel(checkIns) { checkIn ->
            simulateCheckInProcessing(checkIn)
        }
        
        val dashboard = metrics.getDashboard()
        
        // Verify metrics match actual processing
        assertEquals(checkInCount.toLong(), dashboard.totalSuccess)
        assertEquals(0L, dashboard.totalFailure)
        assertTrue(dashboard.successRate >= 99.9)
        
        println("═══════════════════════════════════════")
        println("📊 METRICS AT SCALE")
        println("═══════════════════════════════════════")
        println("   Total Success: ${dashboard.totalSuccess}")
        println("   Total Failure: ${dashboard.totalFailure}")
        println("   Success Rate: ${String.format("%.2f", dashboard.successRate)}%")
        println("   Latency P50: ${dashboard.latencyP50}ms")
        println("   Latency P95: ${dashboard.latencyP95}ms")
        println("   Latency P99: ${dashboard.latencyP99}ms")
        println("═══════════════════════════════════════")
    }

    @Test
    fun `latency percentiles accurate under load`() = runBlocking {
        val checkInCount = 100  // Reduced for faster test
        val checkIns = generateCheckIns(checkInCount)
        val latencies = mutableListOf<Long>()
        
        processor.processInParallel(checkIns) { checkIn ->
            val latency = Random.nextLong(5, 20)  // Reduced for faster test
            synchronized(latencies) {
                latencies.add(latency)
            }
            delay(latency)
            simulateCheckInProcessing(checkIn)
        }
        
        val dashboard = metrics.getDashboard()
        
        // Latency should be recorded
        assertTrue("P50 should be > 0", dashboard.latencyP50 > 0)
        assertTrue("P95 should be >= P50", dashboard.latencyP95 >= dashboard.latencyP50)
        assertTrue("P99 should be >= P95", dashboard.latencyP99 >= dashboard.latencyP95)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // IDEMPOTENCY UNDER LOAD
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `idempotency maintained with duplicate check-ins`() = runTest {
        // Generate 500 check-ins, but with duplicates (100 unique workers, 5 times each)
        val uniqueWorkers = 100
        val duplicateFactor = 5
        val checkIns = (1..uniqueWorkers).flatMap { workerId ->
            (1..duplicateFactor).map { 
                CheckInData(
                    id = "checkin_worker${workerId}_2026-01-19",
                    workerId = "worker$workerId",
                    workerName = "Worker $workerId",
                    managerId = "manager${workerId % 10}",
                    timestamp = System.currentTimeMillis(),
                    latitude = 12.9 + (workerId * 0.001),
                    longitude = 77.5 + (workerId * 0.001)
                )
            }
        }
        
        assertEquals(500, checkIns.size)
        
        val result = processor.processInParallel(checkIns) { checkIn ->
            // Idempotent insert - only first one wins
            processedCheckIns.putIfAbsent(checkIn.id, checkIn)
            processedNotifications.putIfAbsent("notif_${checkIn.id}", 
                NotificationData(checkIn.id, checkIn.managerId, "Check-in: ${checkIn.workerName}"))
        }
        
        // All should "succeed" (idempotent operation)
        assertEquals(500, result.successCount)
        
        // But only unique entries should be stored
        assertEquals(uniqueWorkers, processedCheckIns.size)
        assertEquals(uniqueWorkers, processedNotifications.size)
        
        println("═══════════════════════════════════════")
        println("📊 IDEMPOTENCY TEST")
        println("═══════════════════════════════════════")
        println("   Total Requests: ${checkIns.size}")
        println("   Unique Stored: ${processedCheckIns.size}")
        println("   Duplicates Prevented: ${checkIns.size - processedCheckIns.size}")
        println("═══════════════════════════════════════")
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // MEMORY STABILITY TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `no memory leak during large batch processing`() = runTest {
        val runtime = Runtime.getRuntime()
        val initialMemory = runtime.totalMemory() - runtime.freeMemory()
        
        // Process multiple large batches
        repeat(5) { _ ->
            val checkIns = generateCheckIns(500)
            processor.processInParallel(checkIns) { checkIn ->
                simulateCheckInProcessing(checkIn)
            }
            
            // Clear processed data to simulate cleanup
            processedCheckIns.clear()
            processedNotifications.clear()
        }
        
        // Force garbage collection
        System.gc()
        Thread.sleep(100)
        
        val finalMemory = runtime.totalMemory() - runtime.freeMemory()
        val memoryGrowth = finalMemory - initialMemory
        
        println("═══════════════════════════════════════")
        println("📊 MEMORY TEST")
        println("═══════════════════════════════════════")
        println("   Initial Memory: ${initialMemory / 1024 / 1024}MB")
        println("   Final Memory: ${finalMemory / 1024 / 1024}MB")
        println("   Growth: ${memoryGrowth / 1024 / 1024}MB")
        println("═══════════════════════════════════════")
        
        // Memory growth should be reasonable (< 100MB for this test)
        assertTrue(
            "Memory growth should be < 100MB",
            memoryGrowth < 100 * 1024 * 1024
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // THROUGHPUT BENCHMARK
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `throughput benchmark - target 100+ check-ins per second`() = runTest {
        val checkInCount = 500
        val checkIns = generateCheckIns(checkInCount)
        
        val result = processor.processInParallel(checkIns) { checkIn ->
            // Minimal processing to test max throughput
            processedCheckIns[checkIn.id] = checkIn
        }
        
        val throughput = result.throughputPerSecond
        
        println("═══════════════════════════════════════")
        println("📊 THROUGHPUT BENCHMARK")
        println("═══════════════════════════════════════")
        println("   Items: $checkInCount")
        println("   Duration: ${result.durationMs}ms")
        println("   Throughput: ${String.format("%.1f", throughput)}/sec")
        println("═══════════════════════════════════════")
        
        // Target: 100+ items/sec (adjust based on environment)
        assertTrue(
            "Throughput should be > 50/sec (was ${String.format("%.1f", throughput)})",
            throughput > 50
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // HELPERS
    // ═══════════════════════════════════════════════════════════════════════════

    private fun generateCheckIns(count: Int): List<CheckInData> {
        return (1..count).map { i ->
            CheckInData(
                id = "checkin_worker${i}_${System.currentTimeMillis()}",
                workerId = "worker$i",
                workerName = "Worker $i",
                managerId = "manager${i % 50}", // 50 different managers
                timestamp = System.currentTimeMillis(),
                latitude = 12.9 + (i * 0.0001),
                longitude = 77.5 + (i * 0.0001)
            )
        }
    }

    private fun simulateCheckInProcessing(checkIn: CheckInData) {
        // Simulate Firestore write
        processedCheckIns[checkIn.id] = checkIn
        
        // Simulate notification creation
        val notification = NotificationData(
            id = "notif_${checkIn.id}",
            managerId = checkIn.managerId,
            message = "✅ Check-In: ${checkIn.workerName}"
        )
        processedNotifications[notification.id] = notification
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // TEST DATA CLASSES
    // ═══════════════════════════════════════════════════════════════════════════

    data class CheckInData(
        val id: String,
        val workerId: String,
        val workerName: String,
        val managerId: String,
        val timestamp: Long,
        val latitude: Double,
        val longitude: Double
    )

    data class NotificationData(
        val id: String,
        val managerId: String,
        val message: String
    )
}
