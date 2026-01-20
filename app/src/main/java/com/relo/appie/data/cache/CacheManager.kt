package com.relo.appie.data.cache

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ENHANCED CACHE MANAGER - Enterprise-Grade with Offline Support
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * FEATURES:
 * - In-memory L1 cache for instant access
 * - Disk-based L2 cache for offline support
 * - Thread-safe operations with Mutex
 * - Automatic cache expiration
 * - LRU eviction when memory limit reached
 * - Designed for millions of users
 * 
 * ARCHITECTURE:
 * ┌─────────────────────────────────────────────────────────────────────────┐
 * │  App Request                                                            │
 * │       ↓                                                                 │
 * │  ┌─────────────┐    miss    ┌─────────────┐    miss    ┌─────────────┐ │
 * │  │ L1: Memory  │ ────────→  │ L2: Disk    │ ────────→  │  Firebase   │ │
 * │  │  (5 min)    │ ←──hit──   │  (1 hour)   │ ←──hit──   │  (remote)   │ │
 * │  └─────────────┘            └─────────────┘            └─────────────┘ │
 * └─────────────────────────────────────────────────────────────────────────┘
 * 
 * @author Rovo Dev
 */
@Singleton
class CacheManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    
    private val memoryCache = mutableMapOf<String, CacheEntry<Any>>()
    private val mutex = Mutex()
    private val gson = Gson()
    private val cacheDir: File by lazy { 
        File(context.cacheDir, "appie_cache").also { it.mkdirs() }
    }
    
    companion object {
        private const val TAG = "CacheManager"
        
        // Cache durations
        const val CACHE_DURATION_SHORT = 2 * 60 * 1000L      // 2 minutes - frequently changing data
        const val CACHE_DURATION_MEDIUM = 5 * 60 * 1000L     // 5 minutes - default
        const val CACHE_DURATION_LONG = 30 * 60 * 1000L      // 30 minutes - stable data
        const val CACHE_DURATION_OFFLINE = 60 * 60 * 1000L   // 1 hour - offline support
        
        // Legacy constant for backward compatibility
        const val CACHE_DURATION_MS = CACHE_DURATION_MEDIUM
        
        // Memory limits
        const val MAX_MEMORY_ENTRIES = 100
        
        // Cache Keys - Organized by feature
        const val KEY_PROJECTS = "projects"
        const val KEY_WORKERS = "workers"
        const val KEY_EXPENSES = "expenses"
        const val KEY_PROJECT_EXPENSES_PREFIX = "project_expenses_"
        const val KEY_DASHBOARD = "dashboard"
        const val KEY_DAILY_COUNTS = "daily_counts"
        const val KEY_MONTHLY_SUMMARY = "monthly_summary"
        const val KEY_CHAT_MESSAGES = "chat_messages"
        const val KEY_USER_PROFILE = "user_profile"
        const val KEY_COMPANIONS = "companions"
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // L1: MEMORY CACHE - Lightning fast access
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Get cached data from memory (L1) or disk (L2)
     * Returns null if not found or expired
     */
    @Suppress("UNCHECKED_CAST")
    suspend fun <T> get(key: String): T? {
        return mutex.withLock {
            // Try L1 (memory) first
            val memEntry = memoryCache[key] as? CacheEntry<T>
            if (memEntry != null && !memEntry.isExpired()) {
                Log.d(TAG, "L1 HIT: $key")
                return@withLock memEntry.data
            }
            
            // L1 miss - remove stale entry
            memoryCache.remove(key)
            
            // Try L2 (disk)
            val diskData = getFromDisk<T>(key)
            if (diskData != null) {
                Log.d(TAG, "L2 HIT: $key")
                // Promote to L1
                memoryCache[key] = CacheEntry(
                    data = diskData as Any,
                    timestamp = System.currentTimeMillis(),
                    durationMs = CACHE_DURATION_MEDIUM
                )
                return@withLock diskData
            }
            
            Log.d(TAG, "CACHE MISS: $key")
            null
        }
    }
    
    /**
     * Store data in both L1 (memory) and L2 (disk) cache
     */
    suspend fun <T : Any> put(
        key: String, 
        data: T, 
        durationMs: Long = CACHE_DURATION_MS,
        persistToDisk: Boolean = true
    ) {
        mutex.withLock {
            // Evict oldest if at capacity
            if (memoryCache.size >= MAX_MEMORY_ENTRIES) {
                evictOldest()
            }
            
            // Store in L1 (memory)
            memoryCache[key] = CacheEntry(
                data = data,
                timestamp = System.currentTimeMillis(),
                durationMs = durationMs
            )
            
            // Store in L2 (disk) for offline support
            if (persistToDisk) {
                saveToDisk(key, data, durationMs)
            }
        }
    }
    
    /**
     * Get or fetch data with automatic caching
     * This is the recommended way to use the cache
     */
    suspend fun <T : Any> getOrFetch(
        key: String,
        durationMs: Long = CACHE_DURATION_MS,
        fetch: suspend () -> T
    ): T {
        // Try cache first
        get<T>(key)?.let { return it }
        
        // Fetch fresh data
        val data = fetch()
        put(key, data, durationMs)
        return data
    }
    
    /**
     * Invalidate specific cache entry (both L1 and L2)
     */
    suspend fun invalidate(key: String) {
        mutex.withLock {
            memoryCache.remove(key)
            deleteFromDisk(key)
        }
    }
    
    /**
     * Invalidate all entries with prefix
     */
    suspend fun invalidatePrefix(prefix: String) {
        mutex.withLock {
            memoryCache.keys.filter { it.startsWith(prefix) }.forEach { 
                memoryCache.remove(it)
                deleteFromDisk(it)
            }
        }
    }
    
    /**
     * Clear all cache (both memory and disk)
     */
    suspend fun clearAll() {
        mutex.withLock {
            memoryCache.clear()
            cacheDir.listFiles()?.forEach { it.delete() }
        }
    }
    
    /**
     * Check if cache has valid entry
     */
    suspend fun has(key: String): Boolean {
        return get<Any>(key) != null
    }
    
    /**
     * Get cache statistics for monitoring
     */
    fun getStats(): CacheStats {
        return CacheStats(
            memoryEntries = memoryCache.size,
            diskFiles = cacheDir.listFiles()?.size ?: 0,
            memorySizeEstimate = memoryCache.size * 1024L // rough estimate
        )
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // L2: DISK CACHE - Offline support
    // ═══════════════════════════════════════════════════════════════════════════
    
    private suspend fun <T> getFromDisk(key: String): T? = withContext(Dispatchers.IO) {
        try {
            val file = File(cacheDir, key.hashCode().toString())
            if (!file.exists()) return@withContext null
            
            val content = file.readText()
            val diskEntry = gson.fromJson<DiskCacheEntry>(
                content, 
                object : TypeToken<DiskCacheEntry>() {}.type
            )
            
            // Check expiration
            if (System.currentTimeMillis() - diskEntry.timestamp > diskEntry.durationMs) {
                file.delete()
                return@withContext null
            }
            
            @Suppress("UNCHECKED_CAST")
            gson.fromJson<T>(diskEntry.data, object : TypeToken<T>() {}.type)
        } catch (e: Exception) {
            Log.e(TAG, "Error reading from disk cache: $key", e)
            null
        }
    }
    
    private suspend fun <T : Any> saveToDisk(
        key: String, 
        data: T, 
        durationMs: Long
    ) = withContext(Dispatchers.IO) {
        try {
            val file = File(cacheDir, key.hashCode().toString())
            val diskEntry = DiskCacheEntry(
                key = key,
                data = gson.toJson(data),
                timestamp = System.currentTimeMillis(),
                // Use longer duration for disk cache (offline support)
                durationMs = maxOf(durationMs, CACHE_DURATION_OFFLINE)
            )
            file.writeText(gson.toJson(diskEntry))
        } catch (e: Exception) {
            Log.e(TAG, "Error writing to disk cache: $key", e)
        }
    }
    
    private fun deleteFromDisk(key: String) {
        try {
            File(cacheDir, key.hashCode().toString()).delete()
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting from disk cache: $key", e)
        }
    }
    
    /**
     * Evict oldest entries when memory limit reached (LRU)
     */
    private fun evictOldest() {
        val sortedEntries = memoryCache.entries
            .sortedBy { it.value.timestamp }
            .take(MAX_MEMORY_ENTRIES / 4) // Remove 25% oldest
        
        sortedEntries.forEach { memoryCache.remove(it.key) }
        Log.d(TAG, "Evicted ${sortedEntries.size} entries from memory cache")
    }
}

/**
 * Cache entry with expiration (in-memory)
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

/**
 * Disk cache entry for JSON serialization
 */
data class DiskCacheEntry(
    val key: String,
    val data: String,
    val timestamp: Long,
    val durationMs: Long
)

/**
 * Cache statistics for monitoring and debugging
 */
data class CacheStats(
    val memoryEntries: Int,
    val diskFiles: Int,
    val memorySizeEstimate: Long
)
