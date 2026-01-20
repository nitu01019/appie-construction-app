package com.relo.appie.data.notification

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION METRICS - Production Monitoring & Analytics
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tracks key metrics for notification system health monitoring:
 * - Check-in/Check-out counts
 * - Success/Failure rates
 * - Processing latency (P50, P95, P99)
 * - Throughput (notifications/second)
 * - Queue depths
 * - Error tracking
 * 
 * USAGE:
 * ```kotlin
 * // Record a check-in
 * metrics.recordCheckIn(durationMs = 150, success = true)
 * 
 * // Get dashboard data
 * val dashboard = metrics.getDashboard()
 * ```
 * 
 * @author Rovo Dev
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class NotificationMetrics @Inject constructor() {
    
    companion object {
        private const val TAG = "NotificationMetrics"
        private const val MAX_LATENCY_SAMPLES = 1000
        private const val METRICS_WINDOW_MS = 60_000L // 1 minute window
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // COUNTERS
    // ═══════════════════════════════════════════════════════════════════════════
    
    private val checkInCount = AtomicLong(0)
    private val checkOutCount = AtomicLong(0)
    private val successCount = AtomicLong(0)
    private val failureCount = AtomicLong(0)
    private val queuedCount = AtomicLong(0)
    private val deliveredCount = AtomicLong(0)
    
    // ═══════════════════════════════════════════════════════════════════════════
    // LATENCY TRACKING
    // ═══════════════════════════════════════════════════════════════════════════
    
    private val latencySamples = mutableListOf<Long>()
    private val latencyLock = Any()
    
    // ═══════════════════════════════════════════════════════════════════════════
    // ERROR TRACKING
    // ═══════════════════════════════════════════════════════════════════════════
    
    private val errorCounts = ConcurrentHashMap<String, AtomicLong>()
    private val recentErrors = mutableListOf<ErrorRecord>()
    private val errorLock = Any()
    
    // ═══════════════════════════════════════════════════════════════════════════
    // THROUGHPUT TRACKING
    // ═══════════════════════════════════════════════════════════════════════════
    
    private val windowStartTime = AtomicLong(System.currentTimeMillis())
    private val windowRequestCount = AtomicLong(0)
    
    // ═══════════════════════════════════════════════════════════════════════════
    // STATE FLOWS FOR UI
    // ═══════════════════════════════════════════════════════════════════════════
    
    private val _dashboard = MutableStateFlow(MetricsDashboard())
    val dashboard: StateFlow<MetricsDashboard> = _dashboard.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════════════════
    // RECORDING METHODS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Record a check-in notification
     */
    @Suppress("UNUSED_PARAMETER")
    fun recordCheckIn(durationMs: Long, success: Boolean, managerId: String = "") {
        checkInCount.incrementAndGet()
        recordOperation(durationMs, success, "CHECK_IN")
        Log.d(TAG, "📥 Check-in recorded: ${durationMs}ms, success=$success")
    }
    
    /**
     * Record a check-out notification
     */
    @Suppress("UNUSED_PARAMETER")
    fun recordCheckOut(durationMs: Long, success: Boolean, managerId: String = "") {
        checkOutCount.incrementAndGet()
        recordOperation(durationMs, success, "CHECK_OUT")
        Log.d(TAG, "📤 Check-out recorded: ${durationMs}ms, success=$success")
    }
    
    /**
     * Record notification queued (for offline delivery)
     */
    fun recordQueued(managerId: String) {
        queuedCount.incrementAndGet()
        Log.d(TAG, "📋 Notification queued for: $managerId")
    }
    
    /**
     * Record notification delivered
     */
    fun recordDelivered(count: Int = 1) {
        deliveredCount.addAndGet(count.toLong())
        Log.d(TAG, "✅ $count notification(s) delivered")
    }
    
    /**
     * Record batch processing completion
     */
    fun recordBatchProcessing(
        totalItems: Int,
        successCount: Int,
        failureCount: Int,
        durationMs: Long
    ) {
        this.successCount.addAndGet(successCount.toLong())
        this.failureCount.addAndGet(failureCount.toLong())
        
        // Record average latency per item
        if (totalItems > 0) {
            val avgLatency = durationMs / totalItems
            recordLatency(avgLatency)
        }
        
        val throughput = if (durationMs > 0) {
            (totalItems * 1000.0 / durationMs)
        } else 0.0
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "📊 Batch Processing Metrics")
        Log.d(TAG, "   Total: $totalItems")
        Log.d(TAG, "   Success: $successCount")
        Log.d(TAG, "   Failed: $failureCount")
        Log.d(TAG, "   Duration: ${durationMs}ms")
        Log.d(TAG, "   Throughput: ${String.format("%.1f", throughput)}/sec")
        Log.d(TAG, "═══════════════════════════════════════")
        
        updateDashboard()
    }
    
    /**
     * Record an error
     */
    fun recordError(errorType: String, message: String, context: String = "") {
        failureCount.incrementAndGet()
        
        // Increment error type counter
        errorCounts.computeIfAbsent(errorType) { AtomicLong(0) }.incrementAndGet()
        
        // Add to recent errors (keep last 50)
        synchronized(errorLock) {
            recentErrors.add(ErrorRecord(
                type = errorType,
                message = message,
                context = context,
                timestamp = System.currentTimeMillis()
            ))
            if (recentErrors.size > 50) {
                recentErrors.removeAt(0)
            }
        }
        
        Log.e(TAG, "❌ Error [$errorType]: $message")
        updateDashboard()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // PRIVATE HELPERS
    // ═══════════════════════════════════════════════════════════════════════════
    
    @Suppress("UNUSED_PARAMETER")
    private fun recordOperation(durationMs: Long, success: Boolean, type: String) {
        if (success) {
            successCount.incrementAndGet()
        } else {
            failureCount.incrementAndGet()
        }
        
        recordLatency(durationMs)
        recordThroughput()
        updateDashboard()
    }
    
    private fun recordLatency(durationMs: Long) {
        synchronized(latencyLock) {
            latencySamples.add(durationMs)
            if (latencySamples.size > MAX_LATENCY_SAMPLES) {
                latencySamples.removeAt(0)
            }
        }
    }
    
    private fun recordThroughput() {
        val now = System.currentTimeMillis()
        val windowStart = windowStartTime.get()
        
        if (now - windowStart > METRICS_WINDOW_MS) {
            // Reset window
            windowStartTime.set(now)
            windowRequestCount.set(1)
        } else {
            windowRequestCount.incrementAndGet()
        }
    }
    
    private fun updateDashboard() {
        _dashboard.value = getDashboard()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // QUERY METHODS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Get comprehensive metrics dashboard
     */
    fun getDashboard(): MetricsDashboard {
        val latencyStats = calculateLatencyStats()
        val throughput = calculateThroughput()
        val total = successCount.get() + failureCount.get()
        val successRate = if (total > 0) {
            (successCount.get().toDouble() / total) * 100
        } else 100.0
        
        return MetricsDashboard(
            checkInCount = checkInCount.get(),
            checkOutCount = checkOutCount.get(),
            totalSuccess = successCount.get(),
            totalFailure = failureCount.get(),
            successRate = successRate,
            queuedCount = queuedCount.get(),
            deliveredCount = deliveredCount.get(),
            latencyP50 = latencyStats.p50,
            latencyP95 = latencyStats.p95,
            latencyP99 = latencyStats.p99,
            latencyAvg = latencyStats.avg,
            throughputPerSecond = throughput,
            topErrors = getTopErrors(5),
            lastUpdated = System.currentTimeMillis()
        )
    }
    
    /**
     * Calculate latency percentiles
     */
    private fun calculateLatencyStats(): LatencyStats {
        synchronized(latencyLock) {
            if (latencySamples.isEmpty()) {
                return LatencyStats(0, 0, 0, 0.0)
            }
            
            val sorted = latencySamples.sorted()
            val size = sorted.size
            
            return LatencyStats(
                p50 = sorted[size / 2],
                p95 = sorted[(size * 0.95).toInt().coerceAtMost(size - 1)],
                p99 = sorted[(size * 0.99).toInt().coerceAtMost(size - 1)],
                avg = sorted.average()
            )
        }
    }
    
    /**
     * Calculate current throughput
     */
    private fun calculateThroughput(): Double {
        val elapsed = System.currentTimeMillis() - windowStartTime.get()
        return if (elapsed > 0) {
            (windowRequestCount.get() * 1000.0 / elapsed)
        } else 0.0
    }
    
    /**
     * Get top N errors by count
     */
    private fun getTopErrors(n: Int): List<ErrorSummary> {
        return errorCounts.entries
            .sortedByDescending { it.value.get() }
            .take(n)
            .map { ErrorSummary(it.key, it.value.get()) }
    }
    
    /**
     * Get recent errors
     */
    fun getRecentErrors(limit: Int = 20): List<ErrorRecord> {
        synchronized(errorLock) {
            return recentErrors.takeLast(limit).reversed()
        }
    }
    
    /**
     * Reset all metrics
     */
    fun reset() {
        Log.d(TAG, "🔄 Resetting all metrics")
        checkInCount.set(0)
        checkOutCount.set(0)
        successCount.set(0)
        failureCount.set(0)
        queuedCount.set(0)
        deliveredCount.set(0)
        windowStartTime.set(System.currentTimeMillis())
        windowRequestCount.set(0)
        
        synchronized(latencyLock) {
            latencySamples.clear()
        }
        
        errorCounts.clear()
        synchronized(errorLock) {
            recentErrors.clear()
        }
        
        updateDashboard()
    }
    
    /**
     * Get formatted report for logging
     */
    fun getFormattedReport(): String {
        val d = getDashboard()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        
        return """
            |═══════════════════════════════════════════════════════════════
            |📊 NOTIFICATION METRICS REPORT
            |   Generated: ${dateFormat.format(Date())}
            |═══════════════════════════════════════════════════════════════
            |
            |📥 CHECK-INS:     ${d.checkInCount}
            |📤 CHECK-OUTS:    ${d.checkOutCount}
            |✅ SUCCESS:       ${d.totalSuccess}
            |❌ FAILURES:      ${d.totalFailure}
            |📈 SUCCESS RATE:  ${String.format("%.1f", d.successRate)}%
            |
            |📋 QUEUED:        ${d.queuedCount}
            |📬 DELIVERED:     ${d.deliveredCount}
            |
            |⏱️ LATENCY:
            |   P50: ${d.latencyP50}ms
            |   P95: ${d.latencyP95}ms
            |   P99: ${d.latencyP99}ms
            |   Avg: ${String.format("%.1f", d.latencyAvg)}ms
            |
            |🚀 THROUGHPUT:    ${String.format("%.1f", d.throughputPerSecond)}/sec
            |
            |❌ TOP ERRORS:
            |${d.topErrors.joinToString("\n") { "   ${it.type}: ${it.count}" }}
            |═══════════════════════════════════════════════════════════════
        """.trimMargin()
    }
}

/**
 * Dashboard data for UI display
 */
data class MetricsDashboard(
    val checkInCount: Long = 0,
    val checkOutCount: Long = 0,
    val totalSuccess: Long = 0,
    val totalFailure: Long = 0,
    val successRate: Double = 100.0,
    val queuedCount: Long = 0,
    val deliveredCount: Long = 0,
    val latencyP50: Long = 0,
    val latencyP95: Long = 0,
    val latencyP99: Long = 0,
    val latencyAvg: Double = 0.0,
    val throughputPerSecond: Double = 0.0,
    val topErrors: List<ErrorSummary> = emptyList(),
    val lastUpdated: Long = 0
)

/**
 * Latency statistics
 */
data class LatencyStats(
    val p50: Long,
    val p95: Long,
    val p99: Long,
    val avg: Double
)

/**
 * Error summary for dashboard
 */
data class ErrorSummary(
    val type: String,
    val count: Long
)

/**
 * Individual error record
 */
data class ErrorRecord(
    val type: String,
    val message: String,
    val context: String,
    val timestamp: Long
)
