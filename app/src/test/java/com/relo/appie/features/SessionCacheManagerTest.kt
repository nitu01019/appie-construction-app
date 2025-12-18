package com.relo.appie.features

import com.relo.appie.data.cache.SessionCacheManager
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.domain.model.UserType
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Module 8: Caching Layer Unit Tests
 */
class SessionCacheManagerTest {

    private lateinit var cacheManager: SessionCacheManager

    @Before
    fun setup() {
        cacheManager = SessionCacheManager()
    }

    // === Profile Cache Tests ===

    @Test
    fun `getCachedProfile returns null when empty`() {
        assertNull(cacheManager.getCachedProfile())
    }

    @Test
    fun `getCachedProfile returns cached profile`() {
        val profile = UserProfile(
            id = "123",
            userId = "123",
            name = "Test User",
            email = "test@test.com",
            phone = "1234567890",
            role = UserType.CONTRACTOR
        )
        
        cacheManager.cacheProfile(profile)
        
        val cached = cacheManager.getCachedProfile()
        assertNotNull(cached)
        assertEquals("Test User", cached?.name)
    }

    @Test
    fun `hasValidProfileCache returns true after caching`() {
        val profile = UserProfile(
            id = "123",
            userId = "123",
            name = "Test",
            role = UserType.CONTRACTOR
        )
        
        assertFalse(cacheManager.hasValidProfileCache())
        
        cacheManager.cacheProfile(profile)
        
        assertTrue(cacheManager.hasValidProfileCache())
    }

    // === Location Cache Tests ===

    @Test
    fun `getCachedLocation returns null when empty`() {
        assertNull(cacheManager.getCachedLocation())
    }

    @Test
    fun `getCachedLocation returns cached location`() {
        val location = Location(
            latitude = 28.6139,
            longitude = 77.2090,
            city = "Delhi",
            area = "Connaught Place"
        )
        
        cacheManager.cacheLocation(location)
        
        val cached = cacheManager.getCachedLocation()
        assertNotNull(cached)
        assertEquals("Delhi", cached?.city)
    }

    @Test
    fun `invalidateLocationCache clears location`() {
        val location = Location(latitude = 28.0, longitude = 77.0, city = "Delhi")
        
        cacheManager.cacheLocation(location)
        assertNotNull(cacheManager.getCachedLocation())
        
        cacheManager.invalidateLocationCache()
        assertNull(cacheManager.getCachedLocation())
    }

    // === Contractors Cache Tests ===

    @Test
    fun `getCachedContractors returns null when empty`() {
        assertNull(cacheManager.getCachedContractors())
    }

    @Test
    fun `getCachedContractors returns cached list`() {
        val contractors = listOf(
            UserProfile(id = "1", userId = "1", name = "Contractor A", role = UserType.CONTRACTOR),
            UserProfile(id = "2", userId = "2", name = "Contractor B", role = UserType.CONTRACTOR)
        )
        
        cacheManager.cacheContractors(contractors)
        
        val cached = cacheManager.getCachedContractors()
        assertNotNull(cached)
        assertEquals(2, cached?.size)
    }

    // === Clear All Cache Tests ===

    @Test
    fun `clearAllCaches removes all cached data`() {
        // Cache everything
        cacheManager.cacheProfile(UserProfile(id = "1", userId = "1", name = "Test", role = UserType.CONTRACTOR))
        cacheManager.cacheLocation(Location(latitude = 28.0, longitude = 77.0, city = "Delhi"))
        cacheManager.cacheContractors(listOf(UserProfile(id = "2", userId = "2", name = "C", role = UserType.CONTRACTOR)))
        
        // All should be cached
        assertNotNull(cacheManager.getCachedProfile())
        assertNotNull(cacheManager.getCachedLocation())
        assertNotNull(cacheManager.getCachedContractors())
        
        // Clear all
        cacheManager.clearAllCaches()
        
        // All should be null
        assertNull(cacheManager.getCachedProfile())
        assertNull(cacheManager.getCachedLocation())
        assertNull(cacheManager.getCachedContractors())
    }
}
