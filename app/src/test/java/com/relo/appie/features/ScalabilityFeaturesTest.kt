package com.relo.appie.features

import com.relo.appie.features.contractor_location.GeohashUtils
import com.relo.appie.features.pings.PingRateLimiter
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit Tests for Scalability Features
 */
class ScalabilityFeaturesTest {

    private lateinit var rateLimiter: PingRateLimiter

    @Before
    fun setup() {
        rateLimiter = PingRateLimiter()
    }

    // ==================== GeohashUtils Tests ====================

    @Test
    fun `geohash encodes Delhi coordinates correctly`() {
        // Delhi coordinates
        val lat = 28.6139
        val lng = 77.2090
        
        val geohash = GeohashUtils.encode(lat, lng, 6)
        
        // Geohash should start with 'tt' for Delhi region
        assertTrue("Geohash should start with 'tt' for Delhi", geohash.startsWith("tt"))
        assertEquals("Geohash should have precision 6", 6, geohash.length)
    }

    @Test
    fun `geohash encodes Mumbai coordinates correctly`() {
        // Mumbai coordinates
        val lat = 19.0760
        val lng = 72.8777
        
        val geohash = GeohashUtils.encode(lat, lng, 6)
        
        assertEquals("Geohash should have precision 6", 6, geohash.length)
        assertNotNull("Geohash should not be null", geohash)
    }

    @Test
    fun `bounding box calculation is correct`() {
        val lat = 28.6139
        val lng = 77.2090
        val radiusKm = 10.0
        
        val bbox = GeohashUtils.getBoundingBox(lat, lng, radiusKm)
        
        assertTrue("Min lat should be less than original", bbox.minLat < lat)
        assertTrue("Max lat should be greater than original", bbox.maxLat > lat)
        assertTrue("Min lng should be less than original", bbox.minLng < lng)
        assertTrue("Max lng should be greater than original", bbox.maxLng > lng)
        
        // Approximately 10km = 0.09 degrees
        val latDiff = bbox.maxLat - bbox.minLat
        assertTrue("Lat range should be approximately 0.18 degrees", latDiff > 0.15 && latDiff < 0.25)
    }

    @Test
    fun `precision for radius returns correct values`() {
        assertEquals(4, GeohashUtils.getPrefixForRadius(50.0))
        assertEquals(5, GeohashUtils.getPrefixForRadius(10.0))
        assertEquals(6, GeohashUtils.getPrefixForRadius(2.0))
        assertEquals(7, GeohashUtils.getPrefixForRadius(0.5))
    }

    @Test
    fun `neighbors returns adjacent geohashes`() {
        val geohash = "ttng5r"
        val neighbors = GeohashUtils.getNeighbors(geohash)
        
        assertTrue("Should contain original geohash", neighbors.contains(geohash))
        assertTrue("Should have multiple neighbors", neighbors.size >= 1)
    }

    // ==================== Rate Limiter Tests ====================

    @Test
    fun `first ping to contractor is allowed`() {
        val companionId = "companion123"
        val contractorId = "contractor456"
        
        val result = rateLimiter.canSendPing(companionId, contractorId)
        
        assertNull("First ping should be allowed", result)
    }

    @Test
    fun `second ping to same contractor within 5 minutes is blocked`() {
        val companionId = "companion123"
        val contractorId = "contractor456"
        
        // First ping
        rateLimiter.recordPing(companionId, contractorId)
        
        // Second ping immediately
        val result = rateLimiter.canSendPing(companionId, contractorId)
        
        assertNotNull("Second ping should be blocked", result)
        assertTrue("Error should mention wait time", result!!.contains("wait"))
    }

    @Test
    fun `ping to different contractor is allowed`() {
        val companionId = "companion123"
        val contractor1 = "contractor1"
        val contractor2 = "contractor2"
        
        // Ping first contractor
        rateLimiter.recordPing(companionId, contractor1)
        
        // Ping second contractor
        val result = rateLimiter.canSendPing(companionId, contractor2)
        
        assertNull("Ping to different contractor should be allowed", result)
    }

    @Test
    fun `clear resets rate limit for companion`() {
        val companionId = "companion123"
        val contractorId = "contractor456"
        
        rateLimiter.recordPing(companionId, contractorId)
        
        // Should be blocked
        assertNotNull(rateLimiter.canSendPing(companionId, contractorId))
        
        // Clear
        rateLimiter.clear(companionId)
        
        // Should be allowed now
        assertNull(rateLimiter.canSendPing(companionId, contractorId))
    }

    @Test
    fun `hourly limit of 10 pings is enforced`() {
        val companionId = "companion_hourly"
        
        // Send 10 pings to different contractors
        repeat(10) { i ->
            rateLimiter.recordPing(companionId, "contractor_$i")
        }
        
        // 11th ping should be blocked
        val result = rateLimiter.canSendPing(companionId, "contractor_11")
        
        assertNotNull("11th ping should be blocked", result)
        assertTrue("Error should mention maximum", result!!.contains("maximum"))
    }
}
