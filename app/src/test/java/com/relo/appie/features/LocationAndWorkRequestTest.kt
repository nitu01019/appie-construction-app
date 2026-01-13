package com.relo.appie.features

import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.RequestStatus
import com.relo.appie.domain.model.WorkRequest
import org.junit.Assert.*
import org.junit.Test

/**
 * Unit Tests for Location Model and WorkRequest
 */
class LocationAndWorkRequestTest {

    // ==================== Location Model Tests ====================

    @Test
    fun `location hasValidCoordinates returns true for non-zero coordinates`() {
        val location = Location(
            latitude = 28.6139,
            longitude = 77.2090,
            city = "Delhi",
            area = "Connaught Place"
        )
        
        assertTrue("Location with coordinates should be valid", location.hasValidCoordinates())
    }

    @Test
    fun `location hasValidCoordinates returns false for zero coordinates`() {
        val location = Location(
            latitude = 0.0,
            longitude = 0.0,
            city = "Delhi",
            area = "Unknown"
        )
        
        assertFalse("Location with zero coordinates should be invalid", location.hasValidCoordinates())
    }

    @Test
    fun `distance calculation between Delhi and Mumbai is approximately correct`() {
        // Delhi
        val delhi = Location(latitude = 28.6139, longitude = 77.2090)
        // Mumbai
        val mumbai = Location(latitude = 19.0760, longitude = 72.8777)
        
        val distance = delhi.distanceTo(mumbai)
        
        // Actual distance is ~1150km
        assertTrue("Distance should be between 1100 and 1200 km", distance > 1100 && distance < 1200)
    }

    @Test
    fun `distance to same location is zero`() {
        val location = Location(latitude = 28.6139, longitude = 77.2090)
        
        val distance = location.distanceTo(location)
        
        assertEquals("Distance to self should be 0", 0.0, distance, 0.001)
    }

    @Test
    fun `short distance calculation is accurate`() {
        // Two points ~11km apart (0.1 degree latitude)
        val point1 = Location(latitude = 28.6139, longitude = 77.2090)
        val point2 = Location(latitude = 28.7139, longitude = 77.2090)
        
        val distance = point1.distanceTo(point2)
        
        // 0.1 degree latitude ≈ 11.1 km
        assertTrue("Distance should be approximately 11 km", distance > 10 && distance < 12)
    }

    // ==================== WorkRequest Model Tests ====================

    @Test
    fun `workRequest has default pending status`() {
        val request = WorkRequest(
            requestId = "req123",
            companionId = "comp456",
            companionName = "Test Companion",
            contractorId = "cont789"
        )
        
        assertEquals("Default status should be PENDING", RequestStatus.PENDING, request.status)
    }

    @Test
    fun `workRequest has default message`() {
        val request = WorkRequest()
        
        assertEquals("Default message should be 'Sir, I want to work'", 
            "Sir, I want to work", request.message)
    }

    @Test
    fun `workRequest copy changes status correctly`() {
        val original = WorkRequest(
            requestId = "req123",
            status = RequestStatus.PENDING
        )
        
        val accepted = original.copy(
            status = RequestStatus.ACCEPTED,
            assignedProjectId = "project123"
        )
        
        assertEquals("Original should still be PENDING", RequestStatus.PENDING, original.status)
        assertEquals("Copy should be ACCEPTED", RequestStatus.ACCEPTED, accepted.status)
        assertEquals("Copy should have project ID", "project123", accepted.assignedProjectId)
    }

    @Test
    fun `requestStatus enum has all expected values`() {
        val statuses = RequestStatus.values()
        
        assertTrue("Should have PENDING", statuses.contains(RequestStatus.PENDING))
        assertTrue("Should have ACCEPTED", statuses.contains(RequestStatus.ACCEPTED))
        assertTrue("Should have REJECTED", statuses.contains(RequestStatus.REJECTED))
        assertTrue("Should have EXPIRED", statuses.contains(RequestStatus.EXPIRED))
    }
}
