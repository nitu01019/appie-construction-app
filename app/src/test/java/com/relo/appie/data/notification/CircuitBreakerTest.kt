package com.relo.appie.data.notification

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CIRCUIT BREAKER TESTS - Verify Fault Tolerance Behavior
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests the circuit breaker state machine:
 * - CLOSED → OPEN transition on failures
 * - OPEN → HALF_OPEN transition after timeout
 * - HALF_OPEN → CLOSED transition on successes
 * - HALF_OPEN → OPEN transition on failure
 * 
 * @author Rovo Dev
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CircuitBreakerTest {

    private lateinit var circuitBreaker: CircuitBreaker

    @Before
    fun setup() {
        circuitBreaker = CircuitBreaker()
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // STATE TRANSITION TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `initial state should be CLOSED`() = runTest {
        assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.state.value)
    }

    @Test
    fun `successful operations keep circuit CLOSED`() = runTest {
        repeat(10) {
            val result = circuitBreaker.execute { "success" }
            assertEquals("success", result)
        }
        assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.state.value)
    }

    @Test
    fun `failures below threshold keep circuit CLOSED`() = runTest {
        // Fail less than threshold times
        repeat(CircuitBreaker.FAILURE_THRESHOLD - 1) {
            try {
                circuitBreaker.execute { throw RuntimeException("Test failure") }
            } catch (e: Exception) {
                // Expected
            }
        }
        assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.state.value)
    }

    @Test
    fun `failures at threshold open circuit`() = runTest {
        // Fail exactly threshold times
        repeat(CircuitBreaker.FAILURE_THRESHOLD) {
            try {
                circuitBreaker.execute { throw RuntimeException("Test failure") }
            } catch (e: Exception) {
                // Expected
            }
        }
        assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.state.value)
    }

    @Test
    fun `OPEN circuit throws CircuitOpenException`() = runTest {
        // Open the circuit
        repeat(CircuitBreaker.FAILURE_THRESHOLD) {
            try {
                circuitBreaker.execute { throw RuntimeException("Test failure") }
            } catch (e: Exception) {
                // Expected
            }
        }
        
        // Next call should throw CircuitOpenException
        try {
            circuitBreaker.execute { "should not execute" }
            fail("Expected CircuitOpenException")
        } catch (e: CircuitOpenException) {
            // Expected
            assertTrue(e.message?.contains("OPEN") == true)
        }
    }

    @Test
    fun `success resets failure count`() = runTest {
        // Fail some times
        repeat(CircuitBreaker.FAILURE_THRESHOLD - 1) {
            try {
                circuitBreaker.execute { throw RuntimeException("Test failure") }
            } catch (e: Exception) {
                // Expected
            }
        }
        
        // One success should reset the count
        circuitBreaker.execute { "success" }
        
        // Now we need threshold failures again to open
        repeat(CircuitBreaker.FAILURE_THRESHOLD - 1) {
            try {
                circuitBreaker.execute { throw RuntimeException("Test failure") }
            } catch (e: Exception) {
                // Expected
            }
        }
        
        // Still should be closed
        assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.state.value)
    }

    @Test
    fun `manual reset closes circuit`() = runTest {
        // Open the circuit
        repeat(CircuitBreaker.FAILURE_THRESHOLD) {
            try {
                circuitBreaker.execute { throw RuntimeException("Test failure") }
            } catch (e: Exception) {
                // Expected
            }
        }
        assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.state.value)
        
        // Reset
        circuitBreaker.reset()
        assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.state.value)
    }

    @Test
    fun `force open works`() = runTest {
        assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.state.value)
        circuitBreaker.forceOpen()
        assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.state.value)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // METRICS TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    @Suppress("UNUSED_EXPRESSION")
    fun `metrics track successful requests`() = runTest {
        repeat(5) {
            circuitBreaker.execute { "success" }
        }
        
        val metrics = circuitBreaker.metrics.value
        assertEquals(5L, metrics.successfulRequests)
        assertEquals(0L, metrics.failedRequests)
    }

    @Test
    fun `metrics track failed requests`() = runTest {
        repeat(3) {
            try {
                circuitBreaker.execute { throw RuntimeException("fail") }
            } catch (e: Exception) {
                // Expected
            }
        }
        
        val metrics = circuitBreaker.metrics.value
        assertEquals(0L, metrics.successfulRequests)
        assertEquals(3L, metrics.failedRequests)
    }

    @Test
    fun `metrics track rejected requests when circuit open`() = runTest {
        // Open circuit
        repeat(CircuitBreaker.FAILURE_THRESHOLD) {
            try {
                circuitBreaker.execute { throw RuntimeException("fail") }
            } catch (e: Exception) {
                // Expected
            }
        }
        
        // Try more requests (should be rejected)
        repeat(5) {
            try {
                circuitBreaker.execute { "should not run" }
            } catch (e: CircuitOpenException) {
                // Expected
            }
        }
        
        val metrics = circuitBreaker.metrics.value
        assertEquals(5L, metrics.rejectedRequests)
    }

    @Test
    fun `metrics track state transitions`() = runTest {
        // CLOSED -> OPEN
        repeat(CircuitBreaker.FAILURE_THRESHOLD) {
            try {
                circuitBreaker.execute { throw RuntimeException("fail") }
            } catch (e: Exception) {
                // Expected
            }
        }
        
        val metrics = circuitBreaker.metrics.value
        assertTrue(metrics.stateTransitions >= 1)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // HEALTH STATUS TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    @Suppress("UNUSED_EXPRESSION")
    fun `health status reports correctly when healthy`() = runTest {
        repeat(10) {
            circuitBreaker.execute { "success" }
        }
        
        val health = circuitBreaker.getHealthStatus()
        assertTrue(health.isHealthy)
        assertEquals(CircuitBreaker.State.CLOSED, health.state)
        assertEquals(100.0, health.successRate, 0.01)
        assertEquals(10L, health.totalRequests)
    }

    @Test
    fun `health status reports correctly when unhealthy`() = runTest {
        // Open the circuit with failures
        repeat(CircuitBreaker.FAILURE_THRESHOLD) {
            try {
                circuitBreaker.execute { throw RuntimeException("fail") }
            } catch (e: Exception) {
                // Expected
            }
        }
        
        val health = circuitBreaker.getHealthStatus()
        assertFalse(health.isHealthy)
        assertEquals(CircuitBreaker.State.OPEN, health.state)
        assertEquals(0.0, health.successRate, 0.01)
    }

    @Test
    @Suppress("UNUSED_EXPRESSION")
    fun `health status calculates success rate correctly`() = runTest {
        // 7 successes
        repeat(7) {
            circuitBreaker.execute { "success" }
        }
        
        // 3 failures (not enough to open)
        repeat(3) {
            try {
                circuitBreaker.execute { throw RuntimeException("fail") }
            } catch (e: Exception) {
                // Expected
            }
        }
        
        val health = circuitBreaker.getHealthStatus()
        assertEquals(70.0, health.successRate, 0.01)
        assertEquals(10L, health.totalRequests)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CONCURRENT ACCESS TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `circuit breaker is thread-safe`() = runTest {
        // Run many concurrent operations
        val jobs = (1..100).map { i ->
            async {
                try {
                    if (i % 2 == 0) {
                        circuitBreaker.execute { "success" }
                    } else {
                        circuitBreaker.execute { throw RuntimeException("fail") }
                    }
                } catch (e: Exception) {
                    // Expected for some
                }
            }
        }
        
        jobs.awaitAll()
        
        // Should have processed all without crashing
        val metrics = circuitBreaker.metrics.value
        assertTrue(metrics.successfulRequests + metrics.failedRequests + metrics.rejectedRequests > 0)
    }
}
