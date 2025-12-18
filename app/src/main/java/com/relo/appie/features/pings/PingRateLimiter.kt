package com.relo.appie.features.pings

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scalability Feature: Rate Limiter
 * Prevents spam pings from companions
 */
@Singleton
class PingRateLimiter @Inject constructor() {
    
    // Map of companionId to last ping timestamps per contractor
    private val pingHistory = mutableMapOf<String, MutableMap<String, Long>>()
    
    private val MIN_PING_INTERVAL_MS = 5 * 60 * 1000L // 5 minutes between pings to same contractor
    private val MAX_PINGS_PER_HOUR = 10 // Max pings per hour per companion
    private val hourlyPingCount = mutableMapOf<String, MutableList<Long>>()
    
    /**
     * Check if companion can send ping to contractor
     * Returns error message if not allowed, null if allowed
     */
    fun canSendPing(companionId: String, contractorId: String): String? {
        val now = System.currentTimeMillis()
        
        // Check per-contractor rate limit
        val companionHistory = pingHistory.getOrPut(companionId) { mutableMapOf() }
        val lastPingToContractor = companionHistory[contractorId]
        
        if (lastPingToContractor != null) {
            val timeSinceLastPing = now - lastPingToContractor
            if (timeSinceLastPing < MIN_PING_INTERVAL_MS) {
                val waitMinutes = ((MIN_PING_INTERVAL_MS - timeSinceLastPing) / 60000) + 1
                return "Please wait $waitMinutes minutes before sending another request to this contractor"
            }
        }
        
        // Check hourly limit
        val hourlyPings = hourlyPingCount.getOrPut(companionId) { mutableListOf() }
        hourlyPings.removeAll { now - it > 60 * 60 * 1000 } // Remove pings older than 1 hour
        
        if (hourlyPings.size >= MAX_PINGS_PER_HOUR) {
            return "You've reached the maximum of $MAX_PINGS_PER_HOUR requests per hour. Please try again later."
        }
        
        return null // Allowed
    }
    
    /**
     * Record a sent ping
     */
    fun recordPing(companionId: String, contractorId: String) {
        val now = System.currentTimeMillis()
        
        val companionHistory = pingHistory.getOrPut(companionId) { mutableMapOf() }
        companionHistory[contractorId] = now
        
        val hourlyPings = hourlyPingCount.getOrPut(companionId) { mutableListOf() }
        hourlyPings.add(now)
    }
    
    /**
     * Clear rate limit data (for testing or logout)
     */
    fun clear(companionId: String? = null) {
        if (companionId != null) {
            pingHistory.remove(companionId)
            hourlyPingCount.remove(companionId)
        } else {
            pingHistory.clear()
            hourlyPingCount.clear()
        }
    }
}
