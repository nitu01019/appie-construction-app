package com.relo.appie.data.cache

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory cache manager for quick data access
 * Reduces Firebase reads and improves app performance
 */
@Singleton
class CacheManager @Inject constructor() {
    
    private val cache = mutableMapOf<String, CacheEntry<Any>>()
    private val mutex = Mutex()
    
    companion object {
        const val CACHE_DURATION_MS = 5 * 60 * 1000L // 5 minutes
        
        // Cache Keys
        const val KEY_PROJECTS = "projects"
        const val KEY_WORKERS = "workers"
        const val KEY_EXPENSES = "expenses"
        const val KEY_PROJECT_EXPENSES_PREFIX = "project_expenses_"
        const val KEY_DASHBOARD = "dashboard"
    }
    
    /**
     * Get cached data if valid
     */
    @Suppress("UNCHECKED_CAST")
    suspend fun <T> get(key: String): T? {
        return mutex.withLock {
            val entry = cache[key] as? CacheEntry<T>
            if (entry != null && !entry.isExpired()) {
                entry.data
            } else {
                cache.remove(key)
                null
            }
        }
    }
    
    /**
     * Store data in cache
     */
    suspend fun <T : Any> put(key: String, data: T, durationMs: Long = CACHE_DURATION_MS) {
        mutex.withLock {
            cache[key] = CacheEntry(
                data = data,
                timestamp = System.currentTimeMillis(),
                durationMs = durationMs
            )
        }
    }
    
    /**
     * Invalidate specific cache entry
     */
    suspend fun invalidate(key: String) {
        mutex.withLock {
            cache.remove(key)
        }
    }
    
    /**
     * Invalidate all entries with prefix
     */
    suspend fun invalidatePrefix(prefix: String) {
        mutex.withLock {
            cache.keys.filter { it.startsWith(prefix) }.forEach { cache.remove(it) }
        }
    }
    
    /**
     * Clear all cache
     */
    suspend fun clearAll() {
        mutex.withLock {
            cache.clear()
        }
    }
    
    /**
     * Check if cache has valid entry
     */
    suspend fun has(key: String): Boolean {
        return mutex.withLock {
            val entry = cache[key]
            entry != null && !entry.isExpired()
        }
    }
}

/**
 * Cache entry with expiration
 */
data class CacheEntry<T>(
    val data: T,
    val timestamp: Long,
    val durationMs: Long
) {
    fun isExpired(): Boolean {
        return System.currentTimeMillis() - timestamp > durationMs
    }
}
