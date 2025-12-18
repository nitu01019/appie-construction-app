package com.relo.appie.util

import android.content.Context
import androidx.room.Room
import com.relo.appie.data.local.database.AppDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.concurrent.ConcurrentHashMap

/**
 * Cache Manager for efficient data caching
 * Implements in-memory and disk caching strategies
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
class CacheManager private constructor(context: Context) {
    
    private val memoryCache = ConcurrentHashMap<String, CachedData<*>>()
    private val database: AppDatabase = Room.databaseBuilder(
        context,
        AppDatabase::class.java,
        "cache_database"
    ).build()
    
    companion object {
        @Volatile
        private var instance: CacheManager? = null
        
        fun getInstance(context: Context): CacheManager {
            return instance ?: synchronized(this) {
                instance ?: CacheManager(context).also { instance = it }
            }
        }
        
        // Cache expiration times
        const val CACHE_EXPIRY_SHORT = 5 * 60 * 1000L  // 5 minutes
        const val CACHE_EXPIRY_MEDIUM = 30 * 60 * 1000L // 30 minutes
        const val CACHE_EXPIRY_LONG = 24 * 60 * 60 * 1000L // 24 hours
    }
    
    data class CachedData<T>(
        val data: T,
        val timestamp: Long = System.currentTimeMillis(),
        val expiryTime: Long = CACHE_EXPIRY_MEDIUM
    ) {
        fun isExpired(): Boolean {
            return System.currentTimeMillis() - timestamp > expiryTime
        }
    }
    
    /**
     * Get from cache or fetch fresh data
     */
    fun <T> getOrFetch(
        key: String,
        expiryTime: Long = CACHE_EXPIRY_MEDIUM,
        fetchBlock: suspend () -> T
    ): Flow<Resource<T>> = flow {
        emit(Resource.Loading())
        
        // Try memory cache first
        val cached = memoryCache[key] as? CachedData<T>
        if (cached != null && !cached.isExpired()) {
            emit(Resource.Success(cached.data))
            return@flow
        }
        
        // Fetch fresh data
        try {
            val freshData = fetchBlock()
            
            // Cache the result
            memoryCache[key] = CachedData(freshData, expiryTime = expiryTime)
            
            emit(Resource.Success(freshData))
        } catch (e: Exception) {
            // If fetch fails, return stale cache if available
            if (cached != null) {
                emit(Resource.Success(cached.data))
            } else {
                emit(Resource.Error(e.message ?: "Failed to fetch data"))
            }
        }
    }
    
    /**
     * Put data in cache
     */
    fun <T> put(key: String, data: T, expiryTime: Long = CACHE_EXPIRY_MEDIUM) {
        memoryCache[key] = CachedData(data, expiryTime = expiryTime)
    }
    
    /**
     * Get from cache
     */
    fun <T> get(key: String): T? {
        val cached = memoryCache[key] as? CachedData<T>
        return if (cached != null && !cached.isExpired()) {
            cached.data
        } else {
            memoryCache.remove(key)
            null
        }
    }
    
    /**
     * Invalidate cache for key
     */
    fun invalidate(key: String) {
        memoryCache.remove(key)
    }
    
    /**
     * Invalidate all cache
     */
    fun invalidateAll() {
        memoryCache.clear()
    }
    
    /**
     * Clear expired entries
     */
    fun clearExpired() {
        val iterator = memoryCache.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val cached = entry.value
            if (cached.isExpired()) {
                iterator.remove()
            }
        }
    }
    
    /**
     * Get cache size
     */
    fun getCacheSize(): Int = memoryCache.size
    
    /**
     * Prefetch data for better UX
     */
    suspend fun <T> prefetch(
        key: String,
        expiryTime: Long = CACHE_EXPIRY_MEDIUM,
        fetchBlock: suspend () -> T
    ) {
        try {
            val data = fetchBlock()
            put(key, data, expiryTime)
        } catch (e: Exception) {
            // Silent fail for prefetch
        }
    }
}

/**
 * Cache keys for different data types
 */
object CacheKeys {
    const val DASHBOARD_DATA = "dashboard_data"
    const val PROJECTS_LIST = "projects_list"
    const val WORKERS_LIST = "workers_list"
    const val EXPENSES_LIST = "expenses_list"
    const val INCOME_LIST = "income_list"
    const val ATTENDANCE_TODAY = "attendance_today"
    const val USER_PROFILE = "user_profile"
    
    fun projectDetail(projectId: String) = "project_$projectId"
    fun workerDetail(workerId: String) = "worker_$workerId"
    fun attendanceByDate(date: String) = "attendance_$date"
}

/**
 * Image cache configuration
 */
object ImageCacheConfig {
    const val MAX_MEMORY_CACHE_SIZE = 50 * 1024 * 1024 // 50MB
    const val MAX_DISK_CACHE_SIZE = 200 * 1024 * 1024 // 200MB
}
