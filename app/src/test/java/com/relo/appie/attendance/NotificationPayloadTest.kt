package com.relo.appie.attendance

import org.junit.Assert.*
import org.junit.Test

/**
 * Notification Payload Tests
 * Tests that notification payloads contain all required fields
 */
class NotificationPayloadTest {

    data class NotificationPayload(
        val type: String,
        val priority: String,
        val title: String,
        val message: String,
        val companionId: String,
        val companionName: String,
        val latitude: Double,
        val longitude: Double,
        val attendanceId: String,
        val checkInTime: String? = null,
        val checkOutTime: String? = null,
        val hoursWorked: String? = null,
        val classification: String? = null,
        val todayEarnings: Double? = null,
        val photoUrl: String? = null
    )
    
    private fun createCheckInNotification(
        companionId: String,
        companionName: String,
        attendanceId: String,
        checkInTime: String,
        lat: Double,
        lon: Double
    ): NotificationPayload {
        return NotificationPayload(
            type = "CHECKIN",
            priority = "high",
            title = "✅ Check-In: $companionName",
            message = "$companionName checked in at $checkInTime",
            companionId = companionId,
            companionName = companionName,
            latitude = lat,
            longitude = lon,
            attendanceId = attendanceId,
            checkInTime = checkInTime,
            photoUrl = ""
        )
    }
    
    private fun createCheckOutNotification(
        companionId: String,
        companionName: String,
        attendanceId: String,
        checkOutTime: String,
        hoursWorked: Double,
        classification: String,
        earnings: Double
    ): NotificationPayload {
        return NotificationPayload(
            type = "CHECKOUT",
            priority = "high",
            title = "🏁 Check-Out: $companionName",
            message = "$companionName completed $hoursWorked hrs ($classification) - ₹${earnings.toInt()}",
            companionId = companionId,
            companionName = companionName,
            latitude = 0.0,
            longitude = 0.0,
            attendanceId = attendanceId,
            checkOutTime = checkOutTime,
            hoursWorked = hoursWorked.toString(),
            classification = classification,
            todayEarnings = earnings
        )
    }

    @Test
    fun `check-in notification should have correct type`() {
        val payload = createCheckInNotification(
            "comp1", "John", "att1", "10:30 AM", 28.6139, 77.2090
        )
        assertEquals("CHECKIN", payload.type)
    }

    @Test
    fun `check-in notification should be high priority`() {
        val payload = createCheckInNotification(
            "comp1", "John", "att1", "10:30 AM", 28.6139, 77.2090
        )
        assertEquals("high", payload.priority)
    }

    @Test
    fun `check-in notification should include location`() {
        val payload = createCheckInNotification(
            "comp1", "John", "att1", "10:30 AM", 28.6139, 77.2090
        )
        assertEquals(28.6139, payload.latitude, 0.0001)
        assertEquals(77.2090, payload.longitude, 0.0001)
    }

    @Test
    fun `check-in notification should have attendanceId`() {
        val payload = createCheckInNotification(
            "comp1", "John", "att1", "10:30 AM", 28.6139, 77.2090
        )
        assertEquals("att1", payload.attendanceId)
    }

    @Test
    fun `check-out notification should have correct type`() {
        val payload = createCheckOutNotification(
            "comp1", "John", "att1", "06:30 PM", 8.0, "FULL_DAY", 500.0
        )
        assertEquals("CHECKOUT", payload.type)
    }

    @Test
    fun `check-out notification should include classification`() {
        val payload = createCheckOutNotification(
            "comp1", "John", "att1", "06:30 PM", 8.0, "FULL_DAY", 500.0
        )
        assertEquals("FULL_DAY", payload.classification)
    }

    @Test
    fun `check-out notification should include earnings`() {
        val payload = createCheckOutNotification(
            "comp1", "John", "att1", "06:30 PM", 8.0, "FULL_DAY", 500.0
        )
        assertEquals(500.0, payload.todayEarnings!!, 0.01)
    }

    @Test
    fun `check-out notification should include hours worked`() {
        val payload = createCheckOutNotification(
            "comp1", "John", "att1", "06:30 PM", 8.0, "FULL_DAY", 500.0
        )
        assertEquals("8.0", payload.hoursWorked)
    }

    @Test
    fun `check-out message should include all details`() {
        val payload = createCheckOutNotification(
            "comp1", "John", "att1", "06:30 PM", 8.0, "FULL_DAY", 500.0
        )
        assertTrue(payload.message.contains("8.0"))
        assertTrue(payload.message.contains("FULL_DAY"))
        assertTrue(payload.message.contains("500"))
    }

    @Test
    fun `half day notification should show 250 earnings`() {
        val payload = createCheckOutNotification(
            "comp1", "John", "att1", "02:30 PM", 4.0, "HALF_DAY", 250.0
        )
        assertEquals(250.0, payload.todayEarnings!!, 0.01)
        assertTrue(payload.message.contains("250"))
    }
}
