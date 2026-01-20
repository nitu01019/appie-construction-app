package com.relo.appie.data.notification

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * PARALLEL NOTIFICATION PROCESSOR TESTS - Verify High-Throughput Processing
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests parallel processing capabilities:
 * - Concurrent execution with controlled parallelism
 * - Circuit breaker integration
 * - Batch processing
 * - Result aggregation
 * - Error handling during parallel execution
 * 
 * @author Rovo Dev
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ParallelNotificationProcessorTest {

    private lateinit var circuitBreaker: CircuitBreaker
    private lateinit var metrics: NotificationMetrics
    private lateinit var processor: ParallelNotificationProcessor

    @Before
    fun setup() {
        circuitBreaker = CircuitBreaker()
        metrics = NotificationMetrics()
        processor = ParallelNotificationProcessor(circuitBreaker, metrics)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // BASIC PROCESSING TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `empty list returns zero counts`() = runTest {
        val result = processor.processInParallel(emptyList<String>()) { }
        
        assertEquals(0, result.successCount)
        assertEquals(0, result.failureCount)
        assertEquals(0, result.skippedCount)
    }

    @Test
    fun `all items processed successfully`() = runTest {
        val items = (1..20).toList()
        val processedItems = mutableListOf<Int>()
        
        val result = processor.processInParallel(items) { item ->
            synchronized(processedItems) {
                processedItems.add(item)
            }
        }
        
        assertEquals(20, result.successCount)
        assertEquals(0, result.failureCount)
        assertEquals(20, processedItems.size)
        assertTrue(processedItems.containsAll(items))
    }

    @Test
    fun `failures counted correctly`() = runTest {
        val items = (1..10).toList()
        
        val result = processor.processInParallel(items) { item ->
            if (item % 2 == 0) {
                throw RuntimeException("Even number failure")
            }
        }
        
        // 5 odd numbers succeed, 5 even numbers fail
        assertEquals(5, result.successCount)
        assertEquals(5, result.failureCount)
    }

    @Test
    fun `processing result calculates success rate`() = runTest {
        val items = (1..10).toList()
        
        val result = processor.processInParallel(items) { item ->
            if (item > 7) throw RuntimeException("fail")
        }
        
        // 7 successes, 3 failures = 70% success rate
        assertEquals(70.0, result.successRate, 0.01)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // PARALLEL EXECUTION TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `items processed in parallel`() = runTest {
        val items = (1..8).toList()
        val concurrentCount = AtomicInteger(0)
        val maxConcurrent = AtomicInteger(0)
        
        processor.processInParallel(items) { _ ->
            val current = concurrentCount.incrementAndGet()
            synchronized(maxConcurrent) {
                if (current > maxConcurrent.get()) {
                    maxConcurrent.set(current)
                }
            }
            delay(50) // Simulate work
            concurrentCount.decrementAndGet()
        }
        
        // Should have achieved some parallelism (at least 2 concurrent)
        assertTrue("Expected parallel execution", maxConcurrent.get() >= 2)
    }

    @Test
    fun `parallelism limited to configured value`() = runTest {
        val items = (1..100).toList()
        val concurrentCount = AtomicInteger(0)
        val maxConcurrent = AtomicInteger(0)
        
        processor.processInParallel(items) { _ ->
            val current = concurrentCount.incrementAndGet()
            synchronized(maxConcurrent) {
                if (current > maxConcurrent.get()) {
                    maxConcurrent.set(current)
                }
            }
            delay(10)
            concurrentCount.decrementAndGet()
        }
        
        // Should not exceed DEFAULT_PARALLELISM (4)
        assertTrue(
            "Max concurrent (${maxConcurrent.get()}) should not exceed ${ParallelNotificationProcessor.DEFAULT_PARALLELISM}",
            maxConcurrent.get() <= ParallelNotificationProcessor.DEFAULT_PARALLELISM
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CIRCUIT BREAKER INTEGRATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `circuit breaker integration - items skipped when open`() = runTest {
        // First, open the circuit breaker
        circuitBreaker.forceOpen()
        
        val items = (1..10).toList()
        val result = processor.processInParallel(items) { 
            // This should not execute
        }
        
        // All items should be skipped
        assertEquals(0, result.successCount)
        assertEquals(0, result.failureCount)
        assertEquals(10, result.skippedCount)
    }

    @Test
    fun `circuit breaker opens after too many failures`() = runTest {
        val items = (1..20).toList()
        
        processor.processInParallel(items) { _ ->
            throw RuntimeException("Always fail")
        }
        
        // After many failures, circuit should be open
        assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.state.value)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // METRICS INTEGRATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `metrics recorded after batch processing`() = runTest {
        val items = (1..10).toList()
        
        processor.processInParallel(items) { }
        
        val dashboard = metrics.getDashboard()
        assertEquals(10L, dashboard.totalSuccess)
    }

    @Test
    fun `throughput calculated and reported`() = runTest {
        val items = (1..50).toList()
        
        val result = processor.processInParallel(items) { 
            delay(10) // Small delay to make timing measurable
        }
        
        assertTrue("Duration should be > 0", result.durationMs > 0)
        assertTrue("Throughput should be > 0", result.throughputPerSecond > 0)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // BATCH PROCESSING TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `large lists processed in batches`() = runTest {
        val items = (1..200).toList()
        val processedCount = AtomicInteger(0)
        
        val result = processor.processInParallel(items) { _ ->
            processedCount.incrementAndGet()
        }
        
        assertEquals(200, result.successCount)
        assertEquals(200, processedCount.get())
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // STATISTICS TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `getStats returns current statistics`() = runTest {
        val items = (1..10).toList()
        processor.processInParallel(items) { }
        
        val stats = processor.getStats()
        assertEquals(10L, stats.totalProcessed)
        assertEquals(0L, stats.totalFailed)
        assertFalse(stats.isProcessing)
    }

    @Test
    fun `resetStats clears counters`() = runTest {
        val items = (1..10).toList()
        processor.processInParallel(items) { }
        
        processor.resetStats()
        
        val stats = processor.getStats()
        assertEquals(0L, stats.totalProcessed)
        assertEquals(0L, stats.totalFailed)
    }

    @Test
    fun `isProcessing state tracked correctly`() = runTest {
        assertFalse(processor.isProcessing.value)
        
        // Note: In a real test with proper timing, we could verify
        // isProcessing becomes true during execution
        val items = (1..5).toList()
        processor.processInParallel(items) { }
        
        assertFalse(processor.isProcessing.value)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // ERROR HANDLING TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `partial failures handled gracefully`() = runTest {
        val items = (1..10).toList()
        val successfulItems = mutableListOf<Int>()
        
        val result = processor.processInParallel(items) { item ->
            if (item <= 5) {
                synchronized(successfulItems) {
                    successfulItems.add(item)
                }
            } else {
                throw RuntimeException("Fail for item > 5")
            }
        }
        
        assertEquals(5, result.successCount)
        assertEquals(5, result.failureCount)
        assertEquals(5, successfulItems.size)
    }

    @Test
    fun `different exception types handled`() = runTest {
        val items = (1..6).toList()
        
        val result = processor.processInParallel(items) { item ->
            when (item) {
                1 -> throw IllegalArgumentException("arg error")
                2 -> throw IllegalStateException("state error")
                3 -> throw RuntimeException("runtime error")
                else -> { /* success */ }
            }
        }
        
        assertEquals(3, result.successCount)
        assertEquals(3, result.failureCount)
    }
}
