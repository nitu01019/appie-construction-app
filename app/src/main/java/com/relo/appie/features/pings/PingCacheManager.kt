package com.relo.appie.features.pings

import com.relo.appie.domain.model.WorkRequest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scalability Feature: Ping Cache Manager
 * Caches pings locally to reduce Firestore reads
 */
@Singleton
class PingCacheManager @Inject constructor() {
    
    private val cache = mutableMapOf<String, CachedPings>()
    private val CACHE_TTL_MS = 30_000L // 30 seconds
    
    data class CachedPings(
        val pings: List<WorkRequest>,
        val timestamp: Long
    )
    
    /**
     * Get cached pings for contractor if still valid
     */
    fun getCachedPings(contractorId: String): List<WorkRequest>? {
        val cached = cache[contractorId] ?: return null
        
        if (System.currentTimeMillis() - cached.timestamp > CACHE_TTL_MS) {
            cache.remove(contractorId)
            return null
        }
        
        return cached.pings
    }
    
    /**
     * Cache pings for contractor
     */
    fun cachePings(contractorId: String, pings: List<WorkRequest>) {
        cache[contractorId] = CachedPings(
            pings = pings,
            timestamp = System.currentTimeMillis()
        )
    }
    
    /**
     * Invalidate cache for contractor (after accept/reject)
     */
    fun invalidateCache(contractorId: String) {
        cache.remove(contractorId)
    }
    
    /**
     * Clear all caches
     */
    fun clearAll() {
        cache.clear()
    }
}
