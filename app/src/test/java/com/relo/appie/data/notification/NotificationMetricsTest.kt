package com.relo.appie.data.notification

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION METRICS TESTS - Verify Analytics & Monitoring
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests metrics collection for:
 * - Check-in/Check-out counting
 * - Latency percentile calculations (P50, P95, P99)
 * - Throughput measurement
 * - Error tracking
 * - Dashboard generation
 * 
 * @author Rovo Dev
 * ═══════════════════════════════════════════════════════════════════════════════
 */
class NotificationMetricsTest {

    private lateinit var metrics: NotificationMetrics

    @Before
    fun setup() {
        metrics = NotificationMetrics()
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CHECK-IN/CHECK-OUT COUNTING
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `recordCheckIn increments check-in count`() {
        metrics.recordCheckIn(durationMs = 100, success = true)
        metrics.recordCheckIn(durationMs = 150, success = true)
        metrics.recordCheckIn(durationMs = 200, success = true)
        
        val dashboard = metrics.getDashboard()
        assertEquals(3L, dashboard.checkInCount)
    }

    @Test
    fun `recordCheckOut increments check-out count`() {
        metrics.recordCheckOut(durationMs = 100, success = true)
        metrics.recordCheckOut(durationMs = 150, success = true)
        
        val dashboard = metrics.getDashboard()
        assertEquals(2L, dashboard.checkOutCount)
    }

    @Test
    fun `success and failure counts tracked separately`() {
        metrics.recordCheckIn(durationMs = 100, success = true)
        metrics.recordCheckIn(durationMs = 100, success = true)
        metrics.recordCheckIn(durationMs = 100, success = false)
        metrics.recordCheckOut(durationMs = 100, success = true)
        metrics.recordCheckOut(durationMs = 100, success = false)
        
        val dashboard = metrics.getDashboard()
        assertEquals(3L, dashboard.totalSuccess)
        assertEquals(2L, dashboard.totalFailure)
    }

    @Test
    fun `success rate calculated correctly`() {
        // 8 successes
        repeat(8) { metrics.recordCheckIn(100, success = true) }
        // 2 failures
        repeat(2) { metrics.recordCheckIn(100, success = false) }
        
        val dashboard = metrics.getDashboard()
        assertEquals(80.0, dashboard.successRate, 0.01)
    }

    @Test
    fun `success rate is 100 percent with no operations`() {
        val dashboard = metrics.getDashboard()
        assertEquals(100.0, dashboard.successRate, 0.01)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // LATENCY TRACKING
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `latency percentiles calculated correctly`() {
        // Add samples from 1ms to 100ms
        (1..100).forEach { ms ->
            metrics.recordCheckIn(durationMs = ms.toLong(), success = true)
        }
        
        val dashboard = metrics.getDashboard()
        
        // P50 should be around 50ms
        assertTrue("P50 should be around 50", dashboard.latencyP50 in 45..55)
        // P95 should be around 95ms
        assertTrue("P95 should be around 95", dashboard.latencyP95 in 90..100)
        // P99 should be around 99ms
        assertTrue("P99 should be around 99", dashboard.latencyP99 in 95..100)
    }

    @Test
    fun `average latency calculated correctly`() {
        metrics.recordCheckIn(durationMs = 100, success = true)
        metrics.recordCheckIn(durationMs = 200, success = true)
        metrics.recordCheckIn(durationMs = 300, success = true)
        
        val dashboard = metrics.getDashboard()
        assertEquals(200.0, dashboard.latencyAvg, 0.01)
    }

    @Test
    fun `latency defaults to 0 with no samples`() {
        val dashboard = metrics.getDashboard()
        assertEquals(0L, dashboard.latencyP50)
        assertEquals(0L, dashboard.latencyP95)
        assertEquals(0L, dashboard.latencyP99)
        assertEquals(0.0, dashboard.latencyAvg, 0.01)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // QUEUE TRACKING
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `queued count tracked`() {
        metrics.recordQueued("manager1")
        metrics.recordQueued("manager2")
        metrics.recordQueued("manager3")
        
        val dashboard = metrics.getDashboard()
        assertEquals(3L, dashboard.queuedCount)
    }

    @Test
    fun `delivered count tracked`() {
        metrics.recordDelivered(5)
        metrics.recordDelivered(3)
        
        val dashboard = metrics.getDashboard()
        assertEquals(8L, dashboard.deliveredCount)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // ERROR TRACKING
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `errors tracked by type`() {
        metrics.recordError("NETWORK_ERROR", "Connection failed")
        metrics.recordError("NETWORK_ERROR", "Timeout")
        metrics.recordError("AUTH_ERROR", "Invalid token")
        
        val dashboard = metrics.getDashboard()
        assertEquals(2, dashboard.topErrors.size)
        
        val networkError = dashboard.topErrors.find { it.type == "NETWORK_ERROR" }
        assertNotNull(networkError)
        assertEquals(2L, networkError!!.count)
    }

    @Test
    fun `recent errors stored with details`() {
        metrics.recordError("TEST_ERROR", "Test message", "context123")
        
        val recentErrors = metrics.getRecentErrors()
        assertEquals(1, recentErrors.size)
        assertEquals("TEST_ERROR", recentErrors[0].type)
        assertEquals("Test message", recentErrors[0].message)
        assertEquals("context123", recentErrors[0].context)
    }

    @Test
    fun `recent errors limited to 50`() {
        repeat(60) { i ->
            metrics.recordError("ERROR_$i", "Message $i")
        }
        
        val recentErrors = metrics.getRecentErrors(limit = 50)
        assertTrue(recentErrors.size <= 50)
    }

    @Test
    fun `top errors sorted by count`() {
        metrics.recordError("ERROR_A", "msg")
        repeat(5) { metrics.recordError("ERROR_B", "msg") }
        repeat(3) { metrics.recordError("ERROR_C", "msg") }
        
        val dashboard = metrics.getDashboard()
        assertEquals("ERROR_B", dashboard.topErrors[0].type)
        assertEquals(5L, dashboard.topErrors[0].count)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // BATCH PROCESSING METRICS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `batch processing metrics recorded`() {
        metrics.recordBatchProcessing(
            totalItems = 100,
            successCount = 95,
            failureCount = 5,
            durationMs = 1000
        )
        
        val dashboard = metrics.getDashboard()
        assertEquals(95L, dashboard.totalSuccess)
        assertEquals(5L, dashboard.totalFailure)
    }

    @Test
    fun `batch processing calculates average latency`() {
        metrics.recordBatchProcessing(
            totalItems = 10,
            successCount = 10,
            failureCount = 0,
            durationMs = 1000  // 100ms average per item
        )
        
        val dashboard = metrics.getDashboard()
        assertEquals(100L, dashboard.latencyP50)  // Only one sample: 100ms
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // RESET FUNCTIONALITY
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `reset clears all metrics`() {
        // Record some data
        metrics.recordCheckIn(100, true)
        metrics.recordCheckOut(100, true)
        metrics.recordError("ERROR", "msg")
        metrics.recordQueued("manager")
        
        // Reset
        metrics.reset()
        
        val dashboard = metrics.getDashboard()
        assertEquals(0L, dashboard.checkInCount)
        assertEquals(0L, dashboard.checkOutCount)
        assertEquals(0L, dashboard.totalSuccess)
        assertEquals(0L, dashboard.totalFailure)
        assertEquals(0L, dashboard.queuedCount)
        assertTrue(dashboard.topErrors.isEmpty())
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // FORMATTED REPORT
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `formatted report contains all sections`() {
        metrics.recordCheckIn(100, true)
        metrics.recordCheckOut(150, true)
        metrics.recordError("TEST_ERROR", "test")
        
        val report = metrics.getFormattedReport()
        
        assertTrue(report.contains("CHECK-INS"))
        assertTrue(report.contains("CHECK-OUTS"))
        assertTrue(report.contains("SUCCESS"))
        assertTrue(report.contains("LATENCY"))
        assertTrue(report.contains("THROUGHPUT"))
        assertTrue(report.contains("ERRORS"))
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // DASHBOARD STATE FLOW
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `dashboard StateFlow updates on changes`() {
        val initialDashboard = metrics.dashboard.value
        assertEquals(0L, initialDashboard.checkInCount)
        
        metrics.recordCheckIn(100, true)
        
        val updatedDashboard = metrics.dashboard.value
        assertEquals(1L, updatedDashboard.checkInCount)
    }
}
