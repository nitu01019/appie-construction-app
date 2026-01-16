package com.relo.appie.data.cache

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CACHE MANAGER UNIT TESTS
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests for the enterprise-grade CacheManager with:
 * - L1 Memory Cache
 * - L2 Disk Cache
 * - LRU Eviction
 * - Expiration handling
 * - Offline support
 * 
 * Run with: ./gradlew :app:testDebugUnitTest --tests "*.CacheManagerTest"
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CacheManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var mockContext: Context
    private lateinit var cacheManager: CacheManager
    private lateinit var cacheDir: File

    @Before
    fun setup() {
        cacheDir = tempFolder.newFolder("test_cache")
        mockContext = mock()
        whenever(mockContext.cacheDir).thenReturn(cacheDir)
        
        cacheManager = CacheManager(mockContext)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // BASIC CACHE OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `put and get returns cached data`() = runTest {
        // Given
        val key = "test_key"
        val data = "test_data"

        // When
        cacheManager.put(key, data)
        val result = cacheManager.get<String>(key)

        // Then
        assertEquals(data, result)
    }

    @Test
    fun `get returns null for non-existent key`() = runTest {
        // When
        val result = cacheManager.get<String>("non_existent_key")

        // Then
        assertNull(result)
    }

    @Test
    fun `put overwrites existing data`() = runTest {
        // Given
        val key = "test_key"
        cacheManager.put(key, "old_data")

        // When
        cacheManager.put(key, "new_data")
        val result = cacheManager.get<String>(key)

        // Then
        assertEquals("new_data", result)
    }

    @Test
    fun `cache stores complex objects`() = runTest {
        // Given
        val key = "project_key"
        val data = TestProject(id = "123", name = "Test Project", workerCount = 10)

        // When
        cacheManager.put(key, data)
        val result = cacheManager.get<TestProject>(key)

        // Then
        assertNotNull(result)
        assertEquals("123", result?.id)
        assertEquals("Test Project", result?.name)
        assertEquals(10, result?.workerCount)
    }

    @Test
    fun `cache stores lists`() = runTest {
        // Given
        val key = "workers_key"
        val data = listOf("Worker1", "Worker2", "Worker3")

        // When
        cacheManager.put(key, data)
        val result = cacheManager.get<List<String>>(key)

        // Then
        assertNotNull(result)
        assertEquals(3, result?.size)
        assertTrue(result?.contains("Worker1") == true)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CACHE INVALIDATION
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `invalidate removes specific key`() = runTest {
        // Given
        cacheManager.put("key1", "data1")
        cacheManager.put("key2", "data2")

        // When
        cacheManager.invalidate("key1")

        // Then
        assertNull(cacheManager.get<String>("key1"))
        assertEquals("data2", cacheManager.get<String>("key2"))
    }

    @Test
    fun `invalidatePrefix removes all matching keys`() = runTest {
        // Given
        cacheManager.put("project_1", "data1")
        cacheManager.put("project_2", "data2")
        cacheManager.put("worker_1", "data3")

        // When
        cacheManager.invalidatePrefix("project_")

        // Then
        assertNull(cacheManager.get<String>("project_1"))
        assertNull(cacheManager.get<String>("project_2"))
        assertEquals("data3", cacheManager.get<String>("worker_1"))
    }

    @Test
    fun `clearAll removes all cached data`() = runTest {
        // Given
        cacheManager.put("key1", "data1")
        cacheManager.put("key2", "data2")
        cacheManager.put("key3", "data3")

        // When
        cacheManager.clearAll()

        // Then
        assertNull(cacheManager.get<String>("key1"))
        assertNull(cacheManager.get<String>("key2"))
        assertNull(cacheManager.get<String>("key3"))
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CACHE HAS CHECK
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `has returns true for existing key`() = runTest {
        // Given
        cacheManager.put("test_key", "test_data")

        // When
        val result = cacheManager.has("test_key")

        // Then
        assertTrue(result)
    }

    @Test
    fun `has returns false for non-existent key`() = runTest {
        // When
        val result = cacheManager.has("non_existent")

        // Then
        assertFalse(result)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GET OR FETCH
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `getOrFetch returns cached data without fetching`() = runTest {
        // Given
        cacheManager.put("test_key", "cached_data")
        var fetchCalled = false

        // When
        val result = cacheManager.getOrFetch("test_key") {
            fetchCalled = true
            "fetched_data"
        }

        // Then
        assertEquals("cached_data", result)
        assertFalse(fetchCalled)
    }

    @Test
    fun `getOrFetch fetches and caches on miss`() = runTest {
        // Given
        var fetchCalled = false

        // When
        val result = cacheManager.getOrFetch("new_key") {
            fetchCalled = true
            "fetched_data"
        }

        // Then
        assertEquals("fetched_data", result)
        assertTrue(fetchCalled)
        
        // Verify it's cached
        assertEquals("fetched_data", cacheManager.get<String>("new_key"))
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CACHE STATISTICS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `getStats returns correct memory entry count`() = runTest {
        // Given
        cacheManager.put("key1", "data1")
        cacheManager.put("key2", "data2")
        cacheManager.put("key3", "data3")

        // When
        val stats = cacheManager.getStats()

        // Then
        assertEquals(3, stats.memoryEntries)
    }

    @Test
    fun `getStats returns zero for empty cache`() = runTest {
        // When
        val stats = cacheManager.getStats()

        // Then
        assertEquals(0, stats.memoryEntries)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CACHE KEYS CONSTANTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `cache keys are correctly defined`() {
        assertEquals("projects", CacheManager.KEY_PROJECTS)
        assertEquals("workers", CacheManager.KEY_WORKERS)
        assertEquals("expenses", CacheManager.KEY_EXPENSES)
        assertEquals("dashboard", CacheManager.KEY_DASHBOARD)
        assertEquals("daily_counts", CacheManager.KEY_DAILY_COUNTS)
        assertEquals("monthly_summary", CacheManager.KEY_MONTHLY_SUMMARY)
        assertEquals("chat_messages", CacheManager.KEY_CHAT_MESSAGES)
        assertEquals("user_profile", CacheManager.KEY_USER_PROFILE)
        assertEquals("companions", CacheManager.KEY_COMPANIONS)
    }

    @Test
    fun `cache duration constants are correctly defined`() {
        assertEquals(2 * 60 * 1000L, CacheManager.CACHE_DURATION_SHORT)
        assertEquals(5 * 60 * 1000L, CacheManager.CACHE_DURATION_MEDIUM)
        assertEquals(30 * 60 * 1000L, CacheManager.CACHE_DURATION_LONG)
        assertEquals(60 * 60 * 1000L, CacheManager.CACHE_DURATION_OFFLINE)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CACHE ENTRY EXPIRATION
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `CacheEntry isExpired returns false for fresh entry`() {
        // Given
        val entry = CacheEntry(
            data = "test",
            timestamp = System.currentTimeMillis(),
            durationMs = 5000L
        )

        // Then
        assertFalse(entry.isExpired())
    }

    @Test
    fun `CacheEntry isExpired returns true for old entry`() {
        // Given
        val entry = CacheEntry(
            data = "test",
            timestamp = System.currentTimeMillis() - 10000L,
            durationMs = 5000L
        )

        // Then
        assertTrue(entry.isExpired())
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // THREAD SAFETY (Basic verification)
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `concurrent puts do not cause data corruption`() = runTest {
        // Given - use this@runTest scope for async
        val jobs = (1..100).map { index ->
            async {
                cacheManager.put("key_$index", "data_$index")
            }
        }

        // When
        jobs.awaitAll()

        // Then - verify all keys are stored
        (1..100).forEach { index ->
            assertEquals("data_$index", cacheManager.get<String>("key_$index"))
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // TEST DATA CLASSES
    // ═══════════════════════════════════════════════════════════════════════════

    data class TestProject(
        val id: String,
        val name: String,
        val workerCount: Int
    )
}

/**
 * Additional tests for DiskCacheEntry
 */
class DiskCacheEntryTest {

    @Test
    fun `DiskCacheEntry holds correct data`() {
        // Given
        val entry = DiskCacheEntry(
            key = "test_key",
            data = """{"name":"test"}""",
            timestamp = 1234567890L,
            durationMs = 5000L
        )

        // Then
        assertEquals("test_key", entry.key)
        assertEquals("""{"name":"test"}""", entry.data)
        assertEquals(1234567890L, entry.timestamp)
        assertEquals(5000L, entry.durationMs)
    }
}

/**
 * Additional tests for CacheStats
 */
class CacheStatsTest {

    @Test
    fun `CacheStats holds correct values`() {
        // Given
        val stats = CacheStats(
            memoryEntries = 10,
            diskFiles = 5,
            memorySizeEstimate = 10240L
        )

        // Then
        assertEquals(10, stats.memoryEntries)
        assertEquals(5, stats.diskFiles)
        assertEquals(10240L, stats.memorySizeEstimate)
    }
}
