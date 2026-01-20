package com.relo.appie.data.media

import com.relo.appie.domain.model.MessageType
import org.junit.Assert.*
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🧪 MEDIA MANAGERS TESTS - Upload & Download Manager Tests
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Tests for:
 * - Upload states
 * - Download states
 * - Cache statistics
 * - Pending uploads
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
class MediaManagersTest {
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // UPLOAD STATE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test upload state preparing`() {
        val state: UploadState = UploadState.Preparing
        assertEquals(UploadState.Preparing, state)
    }
    
    @Test
    fun `test upload state processing`() {
        val state: UploadState = UploadState.Processing
        assertEquals(UploadState.Processing, state)
    }
    
    @Test
    fun `test upload state uploading with progress`() {
        val state = UploadState.Uploading(progress = 45.5f)
        
        assertEquals(45.5f, state.progress, 0.01f)
    }
    
    @Test
    fun `test upload state uploading progress range`() {
        // Test 0% progress
        val start = UploadState.Uploading(0f)
        assertEquals(0f, start.progress, 0.01f)
        
        // Test 100% progress
        val complete = UploadState.Uploading(100f)
        assertEquals(100f, complete.progress, 0.01f)
        
        // Test mid progress
        val mid = UploadState.Uploading(50f)
        assertEquals(50f, mid.progress, 0.01f)
    }
    
    @Test
    fun `test upload state success`() {
        val state = UploadState.Success(
            downloadUrl = "https://firebase.storage/image.jpg",
            thumbnailUrl = "https://firebase.storage/thumb.jpg",
            fileSize = 1024000L,
            mimeType = "image/jpeg"
        )
        
        assertEquals("https://firebase.storage/image.jpg", state.downloadUrl)
        assertEquals("https://firebase.storage/thumb.jpg", state.thumbnailUrl)
        assertEquals(1024000L, state.fileSize)
        assertEquals("image/jpeg", state.mimeType)
    }
    
    @Test
    fun `test upload state success without thumbnail`() {
        val state = UploadState.Success(
            downloadUrl = "https://firebase.storage/doc.pdf",
            thumbnailUrl = null,
            fileSize = 2048000L,
            mimeType = "application/pdf"
        )
        
        assertNull(state.thumbnailUrl)
        assertEquals("application/pdf", state.mimeType)
    }
    
    @Test
    fun `test upload state failed`() {
        val state = UploadState.Failed(error = "Network error")
        
        assertEquals("Network error", state.error)
    }
    
    @Test
    fun `test upload state cancelled`() {
        val state: UploadState = UploadState.Cancelled
        assertEquals(UploadState.Cancelled, state)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PENDING UPLOAD TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test pending upload creation`() {
        val pending = PendingUpload(
            id = "upload_123",
            uri = "content://media/image.jpg",
            messageId = "msg_456",
            messageType = MessageType.IMAGE,
            chatId = "chat_789",
            createdAt = System.currentTimeMillis()
        )
        
        assertEquals("upload_123", pending.id)
        assertEquals("content://media/image.jpg", pending.uri)
        assertEquals("msg_456", pending.messageId)
        assertEquals(MessageType.IMAGE, pending.messageType)
        assertEquals("chat_789", pending.chatId)
    }
    
    @Test
    fun `test pending upload for different message types`() {
        val imageUpload = PendingUpload(
            id = "1", uri = "uri", messageId = "msg",
            messageType = MessageType.IMAGE, chatId = "chat",
            createdAt = 0L
        )
        assertEquals(MessageType.IMAGE, imageUpload.messageType)
        
        val videoUpload = PendingUpload(
            id = "2", uri = "uri", messageId = "msg",
            messageType = MessageType.VIDEO, chatId = "chat",
            createdAt = 0L
        )
        assertEquals(MessageType.VIDEO, videoUpload.messageType)
        
        val docUpload = PendingUpload(
            id = "3", uri = "uri", messageId = "msg",
            messageType = MessageType.DOCUMENT, chatId = "chat",
            createdAt = 0L
        )
        assertEquals(MessageType.DOCUMENT, docUpload.messageType)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // DOWNLOAD STATE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test download state checking`() {
        val state: DownloadState = DownloadState.Checking
        assertEquals(DownloadState.Checking, state)
    }
    
    @Test
    fun `test download state downloading with progress`() {
        val state = DownloadState.Downloading(progress = 75.0f)
        
        assertEquals(75.0f, state.progress, 0.01f)
    }
    
    @Test
    fun `test download state success from memory cache`() {
        val state = DownloadState.Success(
            localPath = "/data/cache/image.jpg",
            source = CacheSource.MEMORY
        )
        
        assertEquals("/data/cache/image.jpg", state.localPath)
        assertEquals(CacheSource.MEMORY, state.source)
    }
    
    @Test
    fun `test download state success from disk cache`() {
        val state = DownloadState.Success(
            localPath = "/data/cache/image.jpg",
            source = CacheSource.DISK
        )
        
        assertEquals(CacheSource.DISK, state.source)
    }
    
    @Test
    fun `test download state success from network`() {
        val state = DownloadState.Success(
            localPath = "/data/cache/image.jpg",
            source = CacheSource.NETWORK
        )
        
        assertEquals(CacheSource.NETWORK, state.source)
    }
    
    @Test
    fun `test download state failed`() {
        val state = DownloadState.Failed(error = "File not found")
        
        assertEquals("File not found", state.error)
    }
    
    @Test
    fun `test download state cancelled`() {
        val state: DownloadState = DownloadState.Cancelled
        assertEquals(DownloadState.Cancelled, state)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE SOURCE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test cache source enum values`() {
        val sources = CacheSource.values()
        
        assertEquals(3, sources.size)
        assertTrue(sources.contains(CacheSource.MEMORY))
        assertTrue(sources.contains(CacheSource.DISK))
        assertTrue(sources.contains(CacheSource.NETWORK))
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MEDIA CACHE STATS TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test media cache stats default values`() {
        val stats = MediaCacheStats()
        
        assertEquals(0L, stats.memoryCacheSize)
        assertEquals(0L, stats.diskCacheSize)
        assertEquals(0, stats.diskFileCount)
        assertEquals(0L, stats.maxMemoryCacheSize)
        assertEquals(0L, stats.maxDiskCacheSize)
    }
    
    @Test
    fun `test media cache stats with values`() {
        val stats = MediaCacheStats(
            memoryCacheSize = 25 * 1024 * 1024L, // 25MB
            diskCacheSize = 100 * 1024 * 1024L, // 100MB
            diskFileCount = 150,
            maxMemoryCacheSize = 50 * 1024 * 1024L, // 50MB
            maxDiskCacheSize = 200 * 1024 * 1024L // 200MB
        )
        
        assertEquals(25 * 1024 * 1024L, stats.memoryCacheSize)
        assertEquals(100 * 1024 * 1024L, stats.diskCacheSize)
        assertEquals(150, stats.diskFileCount)
    }
    
    @Test
    fun `test memory cache usage percent calculation`() {
        val stats = MediaCacheStats(
            memoryCacheSize = 25 * 1024 * 1024L, // 25MB
            maxMemoryCacheSize = 50 * 1024 * 1024L // 50MB
        )
        
        assertEquals(50f, stats.memoryCacheUsagePercent, 0.01f)
    }
    
    @Test
    fun `test disk cache usage percent calculation`() {
        val stats = MediaCacheStats(
            diskCacheSize = 150 * 1024 * 1024L, // 150MB
            maxDiskCacheSize = 200 * 1024 * 1024L // 200MB
        )
        
        assertEquals(75f, stats.diskCacheUsagePercent, 0.01f)
    }
    
    @Test
    fun `test cache usage percent with zero max`() {
        val stats = MediaCacheStats(
            memoryCacheSize = 100L,
            diskCacheSize = 100L,
            maxMemoryCacheSize = 0L,
            maxDiskCacheSize = 0L
        )
        
        // Should return 0% when max is 0 to avoid division by zero
        assertEquals(0f, stats.memoryCacheUsagePercent, 0.01f)
        assertEquals(0f, stats.diskCacheUsagePercent, 0.01f)
    }
    
    @Test
    fun `test cache usage at 100 percent`() {
        val maxSize = 50 * 1024 * 1024L
        val stats = MediaCacheStats(
            memoryCacheSize = maxSize,
            diskCacheSize = maxSize,
            maxMemoryCacheSize = maxSize,
            maxDiskCacheSize = maxSize
        )
        
        assertEquals(100f, stats.memoryCacheUsagePercent, 0.01f)
        assertEquals(100f, stats.diskCacheUsagePercent, 0.01f)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // FILE SIZE VALIDATION SIMULATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test image size limit`() {
        val maxImageSizeMB = 10
        val maxImageSizeBytes = maxImageSizeMB * 1024 * 1024L
        
        val validSize = 5 * 1024 * 1024L // 5MB
        val invalidSize = 15 * 1024 * 1024L // 15MB
        
        assertTrue(validSize <= maxImageSizeBytes)
        assertFalse(invalidSize <= maxImageSizeBytes)
    }
    
    @Test
    fun `test video size limit`() {
        val maxVideoSizeMB = 50
        val maxVideoSizeBytes = maxVideoSizeMB * 1024 * 1024L
        
        val validSize = 30 * 1024 * 1024L // 30MB
        val invalidSize = 60 * 1024 * 1024L // 60MB
        
        assertTrue(validSize <= maxVideoSizeBytes)
        assertFalse(invalidSize <= maxVideoSizeBytes)
    }
    
    @Test
    fun `test document size limit`() {
        val maxDocSizeMB = 25
        val maxDocSizeBytes = maxDocSizeMB * 1024 * 1024L
        
        val validSize = 20 * 1024 * 1024L // 20MB
        val invalidSize = 30 * 1024 * 1024L // 30MB
        
        assertTrue(validSize <= maxDocSizeBytes)
        assertFalse(invalidSize <= maxDocSizeBytes)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE KEY GENERATION SIMULATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test cache key uniqueness`() {
        val url1 = "https://firebase.storage/image1.jpg"
        val url2 = "https://firebase.storage/image2.jpg"
        
        // Simulate MD5 hash (simplified)
        val key1 = url1.hashCode().toString()
        val key2 = url2.hashCode().toString()
        
        assertNotEquals(key1, key2)
    }
    
    @Test
    fun `test same url produces same cache key`() {
        val url = "https://firebase.storage/image.jpg"
        
        val key1 = url.hashCode().toString()
        val key2 = url.hashCode().toString()
        
        assertEquals(key1, key2)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // RETRY LOGIC SIMULATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test exponential backoff calculation`() {
        val initialDelay = 1000L
        val maxDelay = 30000L
        
        var delay = initialDelay
        val delays = mutableListOf<Long>()
        
        repeat(5) {
            delays.add(delay)
            delay = (delay * 2).coerceAtMost(maxDelay)
        }
        
        assertEquals(1000L, delays[0])
        assertEquals(2000L, delays[1])
        assertEquals(4000L, delays[2])
        assertEquals(8000L, delays[3])
        assertEquals(16000L, delays[4])
    }
    
    @Test
    fun `test exponential backoff max limit`() {
        val initialDelay = 1000L
        val maxDelay = 5000L
        
        var delay = initialDelay
        repeat(10) {
            delay = (delay * 2).coerceAtMost(maxDelay)
        }
        
        assertEquals(maxDelay, delay)
    }
}
