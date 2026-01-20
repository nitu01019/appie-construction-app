package com.relo.appie.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.util.LruCache
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.firebase.storage.FirebaseStorage
import com.relo.appie.domain.model.MessageType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 📥 MEDIA DOWNLOAD MANAGER - Enterprise-Grade Media Download with Multi-Layer Caching
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Handles all media downloads with:
 * - Three-layer caching (Memory LRU → Disk Cache → Network)
 * - Progress tracking
 * - Automatic retry with exponential backoff
 * - Preloading/prefetching support
 * - Cache size management
 * - Offline access to cached media
 * 
 * ARCHITECTURE:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │                                                                                                 │
 * │   Request ──▶ Memory Cache (L1) ──miss──▶ Disk Cache (L2) ──miss──▶ Network (L3)               │
 * │                     │                           │                        │                      │
 * │                     └───────────hit─────────────┴────────────────────────┘                      │
 * │                                  │                                                              │
 * │                                  ▼                                                              │
 * │                           Instant Display                                                       │
 * │                                                                                                 │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class MediaDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "MediaDownloadManager"
        
        // Cache configuration
        private const val MEMORY_CACHE_SIZE_MB = 50
        private const val DISK_CACHE_SIZE_MB = 200
        private const val DISK_CACHE_DIR = "media_cache"
        
        // Download configuration
        private const val MAX_CONCURRENT_DOWNLOADS = 5
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val INITIAL_RETRY_DELAY_MS = 1000L
        
        // Cache expiration
        private const val CACHE_EXPIRY_DAYS = 30
    }
    
    private val storage = FirebaseStorage.getInstance()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    // Memory cache (L1) - Fast access for recent images
    private val memoryCache: LruCache<String, ByteArray> = object : LruCache<String, ByteArray>(
        MEMORY_CACHE_SIZE_MB * 1024 * 1024
    ) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size
    }
    
    // Disk cache directory (L2)
    private val diskCacheDir: File by lazy {
        File(context.cacheDir, DISK_CACHE_DIR).also { it.mkdirs() }
    }
    
    // Active downloads tracking
    private val activeDownloads = ConcurrentHashMap<String, Job>()
    private val downloadStates = ConcurrentHashMap<String, MutableStateFlow<DownloadState>>()
    
    // Download queue for prefetching
    private val prefetchQueue = ConcurrentHashMap<String, PrefetchRequest>()
    
    // Cache statistics
    private val _cacheStats = MutableStateFlow(MediaCacheStats())
    val cacheStats: StateFlow<MediaCacheStats> = _cacheStats.asStateFlow()
    
    init {
        // Clean expired cache on init
        scope.launch {
            cleanExpiredCache()
            updateCacheStats()
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // DOWNLOAD OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Download media and return local file path
     * Uses three-layer cache: Memory → Disk → Network
     */
    fun downloadMedia(
        url: String,
        messageType: MessageType = MessageType.IMAGE
    ): Flow<DownloadState> {
        val cacheKey = getCacheKey(url)
        
        // Return existing flow if download in progress
        downloadStates[cacheKey]?.let { existingFlow ->
            val currentState = existingFlow.value
            if (currentState is DownloadState.Downloading || currentState is DownloadState.Success) {
                return existingFlow.asStateFlow()
            }
        }
        
        val stateFlow = MutableStateFlow<DownloadState>(DownloadState.Checking)
        downloadStates[cacheKey] = stateFlow
        
        val job = scope.launch {
            try {
                // Check memory cache (L1)
                memoryCache.get(cacheKey)?.let { cachedBytes ->
                    Log.d(TAG, "📦 Memory cache hit: $cacheKey")
                    val file = saveToDiskCache(cacheKey, cachedBytes, messageType)
                    stateFlow.value = DownloadState.Success(
                        localPath = file.absolutePath,
                        source = CacheSource.MEMORY
                    )
                    return@launch
                }
                
                // Check disk cache (L2)
                val diskFile = getDiskCacheFile(cacheKey, messageType)
                if (diskFile.exists() && diskFile.length() > 0) {
                    Log.d(TAG, "💾 Disk cache hit: $cacheKey")
                    // Load into memory cache for next time
                    val bytes = diskFile.readBytes()
                    memoryCache.put(cacheKey, bytes)
                    
                    stateFlow.value = DownloadState.Success(
                        localPath = diskFile.absolutePath,
                        source = CacheSource.DISK
                    )
                    return@launch
                }
                
                // Download from network (L3)
                Log.d(TAG, "🌐 Downloading from network: $url")
                stateFlow.value = DownloadState.Downloading(0f)
                
                val bytes = downloadFromNetwork(url, stateFlow)
                
                // Save to both caches
                memoryCache.put(cacheKey, bytes)
                val file = saveToDiskCache(cacheKey, bytes, messageType)
                
                stateFlow.value = DownloadState.Success(
                    localPath = file.absolutePath,
                    source = CacheSource.NETWORK
                )
                
                updateCacheStats()
                
            } catch (e: CancellationException) {
                stateFlow.value = DownloadState.Cancelled
            } catch (e: Exception) {
                Log.e(TAG, "Download failed: $url", e)
                stateFlow.value = DownloadState.Failed(e.message ?: "Download failed")
            } finally {
                activeDownloads.remove(cacheKey)
            }
        }
        
        activeDownloads[cacheKey] = job
        return stateFlow.asStateFlow()
    }
    
    /**
     * Download from network with retry
     */
    private suspend fun downloadFromNetwork(
        url: String,
        stateFlow: MutableStateFlow<DownloadState>
    ): ByteArray = withContext(Dispatchers.IO) {
        var lastException: Exception? = null
        var retryDelay = INITIAL_RETRY_DELAY_MS
        
        repeat(MAX_RETRY_ATTEMPTS) { attempt ->
            try {
                val storageRef = storage.getReferenceFromUrl(url)
                
                // Download file
                val bytes = storageRef.getBytes(Long.MAX_VALUE).await()
                
                stateFlow.value = DownloadState.Downloading(100f)
                return@withContext bytes
                
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastException = e
                Log.w(TAG, "Download attempt ${attempt + 1} failed, retrying", e)
                
                if (attempt < MAX_RETRY_ATTEMPTS - 1) {
                    delay(retryDelay)
                    retryDelay *= 2
                }
            }
        }
        
        throw lastException ?: Exception("Download failed after $MAX_RETRY_ATTEMPTS attempts")
    }
    
    /**
     * Get cached file path if available (no download)
     */
    fun getCachedPath(url: String, messageType: MessageType = MessageType.IMAGE): String? {
        val cacheKey = getCacheKey(url)
        val diskFile = getDiskCacheFile(cacheKey, messageType)
        return if (diskFile.exists() && diskFile.length() > 0) diskFile.absolutePath else null
    }
    
    /**
     * Check if media is cached
     */
    fun isCached(url: String, messageType: MessageType = MessageType.IMAGE): Boolean {
        val cacheKey = getCacheKey(url)
        
        // Check memory
        if (memoryCache.get(cacheKey) != null) return true
        
        // Check disk
        val diskFile = getDiskCacheFile(cacheKey, messageType)
        return diskFile.exists() && diskFile.length() > 0
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PREFETCHING
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Prefetch media for smooth scrolling experience
     */
    fun prefetch(urls: List<String>, messageType: MessageType = MessageType.IMAGE) {
        urls.forEach { url ->
            val cacheKey = getCacheKey(url)
            
            // Skip if already cached or downloading
            if (isCached(url, messageType) || activeDownloads.containsKey(cacheKey)) {
                return@forEach
            }
            
            // Add to prefetch queue
            prefetchQueue[cacheKey] = PrefetchRequest(url, messageType)
        }
        
        // Process prefetch queue
        processPrefetchQueue()
    }
    
    private fun processPrefetchQueue() {
        scope.launch {
            val currentDownloads = activeDownloads.size
            val availableSlots = MAX_CONCURRENT_DOWNLOADS - currentDownloads
            
            if (availableSlots <= 0) return@launch
            
            prefetchQueue.entries.take(availableSlots).forEach { (key, request) ->
                prefetchQueue.remove(key)
                
                // Download with low priority
                downloadMedia(request.url, request.messageType).collect { _ ->
                    // Just collect to trigger download, no UI update needed
                }
            }
        }
    }
    
    /**
     * Prefetch thumbnails for a list of messages
     */
    fun prefetchThumbnails(thumbnailUrls: List<String>) {
        prefetch(thumbnailUrls.filter { it.isNotBlank() }, MessageType.IMAGE)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // BITMAP OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Get bitmap from cache or download
     */
    suspend fun getBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = getCacheKey(url)
        
        // Try memory cache
        memoryCache.get(cacheKey)?.let { bytes ->
            return@withContext BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
        
        // Try disk cache
        val diskFile = getDiskCacheFile(cacheKey, MessageType.IMAGE)
        if (diskFile.exists()) {
            return@withContext BitmapFactory.decodeFile(diskFile.absolutePath)
        }
        
        // Download
        try {
            downloadMedia(url, MessageType.IMAGE).first { it is DownloadState.Success || it is DownloadState.Failed }
            
            // Try again from cache
            memoryCache.get(cacheKey)?.let { bytes ->
                return@withContext BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get bitmap: $url", e)
        }
        
        null
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE MANAGEMENT
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Save to disk cache
     */
    private fun saveToDiskCache(cacheKey: String, bytes: ByteArray, messageType: MessageType): File {
        val file = getDiskCacheFile(cacheKey, messageType)
        file.parentFile?.mkdirs()
        
        FileOutputStream(file).use { fos ->
            fos.write(bytes)
        }
        
        return file
    }
    
    /**
     * Get disk cache file path
     */
    private fun getDiskCacheFile(cacheKey: String, messageType: MessageType): File {
        val extension = when (messageType) {
            MessageType.IMAGE -> "jpg"
            MessageType.VIDEO -> "mp4"
            MessageType.AUDIO -> "mp3"
            MessageType.DOCUMENT -> "bin"
            else -> "bin"
        }
        return File(diskCacheDir, "$cacheKey.$extension")
    }
    
    /**
     * Generate cache key from URL
     */
    private fun getCacheKey(url: String): String {
        val md = MessageDigest.getInstance("MD5")
        val digest = md.digest(url.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
    
    /**
     * Clean expired cache files
     */
    private suspend fun cleanExpiredCache() = withContext(Dispatchers.IO) {
        val expiryTime = System.currentTimeMillis() - (CACHE_EXPIRY_DAYS * 24 * 60 * 60 * 1000L)
        var deletedCount = 0
        var deletedSize = 0L
        
        diskCacheDir.listFiles()?.forEach { file ->
            if (file.lastModified() < expiryTime) {
                deletedSize += file.length()
                file.delete()
                deletedCount++
            }
        }
        
        if (deletedCount > 0) {
            Log.d(TAG, "🧹 Cleaned $deletedCount expired cache files (${deletedSize / 1024}KB)")
        }
    }
    
    /**
     * Clear all cache
     */
    fun clearCache() {
        scope.launch {
            // Clear memory cache
            memoryCache.evictAll()
            
            // Clear disk cache
            diskCacheDir.listFiles()?.forEach { it.delete() }
            
            updateCacheStats()
            Log.d(TAG, "🗑️ Cleared all media cache")
        }
    }
    
    /**
     * Clear cache for specific URL
     */
    fun clearCacheForUrl(url: String) {
        val cacheKey = getCacheKey(url)
        memoryCache.remove(cacheKey)
        
        // Remove all possible extensions
        listOf("jpg", "mp4", "mp3", "bin").forEach { ext ->
            File(diskCacheDir, "$cacheKey.$ext").delete()
        }
    }
    
    /**
     * Update cache statistics
     */
    private suspend fun updateCacheStats() = withContext(Dispatchers.IO) {
        val diskSize = diskCacheDir.listFiles()?.sumOf { it.length() } ?: 0L
        val diskFileCount = diskCacheDir.listFiles()?.size ?: 0
        val memorySize = memoryCache.size().toLong()
        
        _cacheStats.value = MediaCacheStats(
            memoryCacheSize = memorySize,
            diskCacheSize = diskSize,
            diskFileCount = diskFileCount,
            maxMemoryCacheSize = (MEMORY_CACHE_SIZE_MB * 1024 * 1024).toLong(),
            maxDiskCacheSize = (DISK_CACHE_SIZE_MB * 1024 * 1024).toLong()
        )
    }
    
    /**
     * Get current cache statistics
     */
    suspend fun getCacheStatistics(): MediaCacheStats {
        updateCacheStats()
        return _cacheStats.value
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // DOWNLOAD MANAGEMENT
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Cancel download
     */
    fun cancelDownload(url: String) {
        val cacheKey = getCacheKey(url)
        activeDownloads[cacheKey]?.cancel()
        downloadStates[cacheKey]?.value = DownloadState.Cancelled
        activeDownloads.remove(cacheKey)
    }
    
    /**
     * Cancel all downloads
     */
    fun cancelAllDownloads() {
        activeDownloads.forEach { (key, job) ->
            job.cancel()
            downloadStates[key]?.value = DownloadState.Cancelled
        }
        activeDownloads.clear()
        prefetchQueue.clear()
    }
    
    /**
     * Get download state
     */
    fun getDownloadState(url: String): StateFlow<DownloadState>? {
        val cacheKey = getCacheKey(url)
        return downloadStates[cacheKey]?.asStateFlow()
    }
    
    fun destroy() {
        cancelAllDownloads()
        scope.cancel()
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// DATA CLASSES
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

/**
 * Download state sealed class
 */
sealed class DownloadState {
    object Checking : DownloadState()
    data class Downloading(val progress: Float) : DownloadState() // 0-100
    data class Success(val localPath: String, val source: CacheSource) : DownloadState()
    data class Failed(val error: String) : DownloadState()
    object Cancelled : DownloadState()
}

/**
 * Cache source for analytics
 */
enum class CacheSource {
    MEMORY,
    DISK,
    NETWORK
}

/**
 * Media cache statistics
 */
data class MediaCacheStats(
    val memoryCacheSize: Long = 0,
    val diskCacheSize: Long = 0,
    val diskFileCount: Int = 0,
    val maxMemoryCacheSize: Long = 0,
    val maxDiskCacheSize: Long = 0
) {
    val memoryCacheUsagePercent: Float
        get() = if (maxMemoryCacheSize > 0) (memoryCacheSize * 100f / maxMemoryCacheSize) else 0f
    
    val diskCacheUsagePercent: Float
        get() = if (maxDiskCacheSize > 0) (diskCacheSize * 100f / maxDiskCacheSize) else 0f
}

/**
 * Prefetch request
 */
private data class PrefetchRequest(
    val url: String,
    val messageType: MessageType
)
