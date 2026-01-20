package com.relo.appie.data.notification

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CIRCUIT BREAKER - Prevents Cascading Failures in Notification System
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * STATE MACHINE:
 * ┌─────────────────────────────────────────────────────────────────────────────┐
 * │                                                                              │
 * │   CLOSED ──(failures >= threshold)──► OPEN ──(timeout)──► HALF_OPEN        │
 * │     ▲                                   │                      │            │
 * │     │                                   │                      │            │
 * │     └───────────────────────────────────┴──────(failure)───────┘            │
 * │     │                                                          │            │
 * │     └──────────────────────(success)───────────────────────────┘            │
 * │                                                                              │
 * └─────────────────────────────────────────────────────────────────────────────┘
 * 
 * STATES:
 * - CLOSED:    Normal operation, requests pass through
 * - OPEN:      Too many failures, requests fail immediately (fast-fail)
 * - HALF_OPEN: Testing if service recovered, allows limited requests
 * 
 * BENEFITS:
 * - Prevents overwhelming failed services
 * - Provides fast-fail for better UX
 * - Allows automatic recovery when service is back
 * - Metrics for monitoring system health
 * 
 * @author Rovo Dev
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class CircuitBreaker @Inject constructor() {
    
    companion object {
        private const val TAG = "CircuitBreaker"
        
        // Configuration - can be tuned based on production metrics
        const val FAILURE_THRESHOLD = 5          // Failures before opening circuit
        const val SUCCESS_THRESHOLD = 3          // Successes in HALF_OPEN to close
        const val OPEN_TIMEOUT_MS = 30_000L      // Time before trying again (30 seconds)
        const val HALF_OPEN_MAX_REQUESTS = 3     // Max requests allowed in HALF_OPEN state
    }
    
    /**
     * Circuit breaker states
     */
    enum class State {
        CLOSED,     // Normal operation
        OPEN,       // Failing fast
        HALF_OPEN   // Testing recovery
    }
    
    // Current state
    private val _state = MutableStateFlow(State.CLOSED)
    val state: StateFlow<State> = _state.asStateFlow()
    
    // Counters
    private val failureCount = AtomicInteger(0)
    private val successCount = AtomicInteger(0)
    private val halfOpenRequests = AtomicInteger(0)
    private val lastFailureTime = AtomicLong(0)
    
    // Thread safety
    private val mutex = Mutex()
    
    // Metrics
    private val _metrics = MutableStateFlow(CircuitBreakerMetrics())
    val metrics: StateFlow<CircuitBreakerMetrics> = _metrics.asStateFlow()
    
    /**
     * Execute an operation with circuit breaker protection
     * 
     * @param operation The suspend function to execute
     * @return Result of the operation, or null if circuit is open
     * @throws CircuitOpenException if circuit is open
     */
    suspend fun <T> execute(operation: suspend () -> T): T {
        return when (checkState()) {
            State.OPEN -> {
                Log.w(TAG, "⚡ Circuit OPEN - Fast-failing request")
                updateMetrics { it.copy(rejectedRequests = it.rejectedRequests + 1) }
                throw CircuitOpenException("Circuit breaker is OPEN - service unavailable")
            }
            State.HALF_OPEN -> {
                if (halfOpenRequests.incrementAndGet() > HALF_OPEN_MAX_REQUESTS) {
                    Log.w(TAG, "⚡ HALF_OPEN limit reached - rejecting request")
                    halfOpenRequests.decrementAndGet()
                    throw CircuitOpenException("Circuit breaker HALF_OPEN limit reached")
                }
                executeWithTracking(operation)
            }
            State.CLOSED -> {
                executeWithTracking(operation)
            }
        }
    }
    
    /**
     * Execute operation with success/failure tracking
     */
    private suspend fun <T> executeWithTracking(operation: suspend () -> T): T {
        return try {
            val result = operation()
            onSuccess()
            result
        } catch (e: Exception) {
            onFailure(e)
            throw e
        }
    }
    
    /**
     * Check and potentially update circuit state
     */
    private suspend fun checkState(): State = mutex.withLock {
        when (_state.value) {
            State.OPEN -> {
                val elapsed = System.currentTimeMillis() - lastFailureTime.get()
                if (elapsed >= OPEN_TIMEOUT_MS) {
                    Log.d(TAG, "═══════════════════════════════════════")
                    Log.d(TAG, "🔄 Circuit transitioning: OPEN → HALF_OPEN")
                    Log.d(TAG, "   Timeout elapsed: ${elapsed}ms")
                    Log.d(TAG, "═══════════════════════════════════════")
                    _state.value = State.HALF_OPEN
                    halfOpenRequests.set(0)
                    successCount.set(0)
                    updateMetrics { it.copy(stateTransitions = it.stateTransitions + 1) }
                }
            }
            else -> { /* No state change needed */ }
        }
        _state.value
    }
    
    /**
     * Record a successful operation
     */
    private suspend fun onSuccess() = mutex.withLock {
        updateMetrics { it.copy(successfulRequests = it.successfulRequests + 1) }
        
        when (_state.value) {
            State.HALF_OPEN -> {
                val successes = successCount.incrementAndGet()
                Log.d(TAG, "✅ Success in HALF_OPEN state ($successes/$SUCCESS_THRESHOLD)")
                
                if (successes >= SUCCESS_THRESHOLD) {
                    Log.d(TAG, "═══════════════════════════════════════")
                    Log.d(TAG, "✅ Circuit transitioning: HALF_OPEN → CLOSED")
                    Log.d(TAG, "   Service recovered!")
                    Log.d(TAG, "═══════════════════════════════════════")
                    _state.value = State.CLOSED
                    failureCount.set(0)
                    successCount.set(0)
                    updateMetrics { it.copy(stateTransitions = it.stateTransitions + 1) }
                }
            }
            State.CLOSED -> {
                // Reset failure count on success
                failureCount.set(0)
            }
            else -> { /* Ignore in OPEN state */ }
        }
    }
    
    /**
     * Record a failed operation
     */
    private suspend fun onFailure(error: Exception) = mutex.withLock {
        lastFailureTime.set(System.currentTimeMillis())
        updateMetrics { 
            it.copy(
                failedRequests = it.failedRequests + 1,
                lastError = error.message ?: "Unknown error"
            )
        }
        
        when (_state.value) {
            State.CLOSED -> {
                val failures = failureCount.incrementAndGet()
                Log.w(TAG, "❌ Failure in CLOSED state ($failures/$FAILURE_THRESHOLD): ${error.message}")
                
                if (failures >= FAILURE_THRESHOLD) {
                    Log.d(TAG, "═══════════════════════════════════════")
                    Log.e(TAG, "🔴 Circuit transitioning: CLOSED → OPEN")
                    Log.e(TAG, "   Too many failures! Fast-failing...")
                    Log.d(TAG, "═══════════════════════════════════════")
                    _state.value = State.OPEN
                    updateMetrics { it.copy(stateTransitions = it.stateTransitions + 1) }
                }
            }
            State.HALF_OPEN -> {
                Log.d(TAG, "═══════════════════════════════════════")
                Log.e(TAG, "🔴 Circuit transitioning: HALF_OPEN → OPEN")
                Log.e(TAG, "   Recovery test failed: ${error.message}")
                Log.d(TAG, "═══════════════════════════════════════")
                _state.value = State.OPEN
                halfOpenRequests.set(0)
                updateMetrics { it.copy(stateTransitions = it.stateTransitions + 1) }
            }
            else -> { /* Already OPEN */ }
        }
    }
    
    /**
     * Manually reset the circuit breaker
     */
    suspend fun reset() = mutex.withLock {
        Log.d(TAG, "🔄 Circuit breaker manually reset")
        _state.value = State.CLOSED
        failureCount.set(0)
        successCount.set(0)
        halfOpenRequests.set(0)
        updateMetrics { CircuitBreakerMetrics() }
    }
    
    /**
     * Force the circuit open (for testing or manual intervention)
     */
    suspend fun forceOpen() = mutex.withLock {
        Log.w(TAG, "⚠️ Circuit breaker forced OPEN")
        _state.value = State.OPEN
        lastFailureTime.set(System.currentTimeMillis())
    }
    
    /**
     * Update metrics atomically
     */
    private fun updateMetrics(update: (CircuitBreakerMetrics) -> CircuitBreakerMetrics) {
        _metrics.value = update(_metrics.value)
    }
    
    /**
     * Get current health status
     */
    fun getHealthStatus(): HealthStatus {
        val currentMetrics = _metrics.value
        val total = currentMetrics.successfulRequests + currentMetrics.failedRequests
        val successRate = if (total > 0) {
            (currentMetrics.successfulRequests.toDouble() / total) * 100
        } else 100.0
        
        return HealthStatus(
            state = _state.value,
            successRate = successRate,
            totalRequests = total,
            rejectedRequests = currentMetrics.rejectedRequests,
            isHealthy = _state.value == State.CLOSED && successRate > 95
        )
    }
}

/**
 * Metrics for circuit breaker monitoring
 */
data class CircuitBreakerMetrics(
    val successfulRequests: Long = 0,
    val failedRequests: Long = 0,
    val rejectedRequests: Long = 0,
    val stateTransitions: Int = 0,
    val lastError: String = ""
)

/**
 * Health status summary
 */
data class HealthStatus(
    val state: CircuitBreaker.State,
    val successRate: Double,
    val totalRequests: Long,
    val rejectedRequests: Long,
    val isHealthy: Boolean
)

/**
 * Exception thrown when circuit is open
 */
class CircuitOpenException(message: String) : Exception(message)
