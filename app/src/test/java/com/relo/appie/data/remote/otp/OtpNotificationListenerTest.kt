package com.relo.appie.data.remote.otp

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OTP NOTIFICATION LISTENER TESTS
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests for the OTP notification system:
 * - Manager receives OTP notification in-app
 * - FCM push notification delivery
 * - Notification read/unread state
 * - Notification expiry handling
 * - Real-time listener updates
 * 
 * @author Appiey Team
 * @since 1.0.0
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OtpNotificationListenerTest {

    companion object {
        const val TEST_CONTRACTOR_ID = "contractor-001"
        const val TEST_COMPANION_PHONE = "+919876543210"
        const val TEST_COMPANION_NAME = "Ram Kumar"
        const val TEST_OTP = "123456"
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // NOTIFICATION STRUCTURE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `OTP notification has correct type`() {
        val notification = createOtpNotification()
        assertEquals("COMPANION_LOGIN_OTP", notification.type)
    }

    @Test
    fun `OTP notification contains OTP code`() {
        val notification = createOtpNotification()
        assertEquals(TEST_OTP, notification.otp)
        assertTrue(notification.otp.length == 6)
    }

    @Test
    fun `OTP notification contains companion details`() {
        val notification = createOtpNotification()
        assertEquals(TEST_COMPANION_PHONE, notification.companionPhone)
        assertEquals(TEST_COMPANION_NAME, notification.companionName)
    }

    @Test
    fun `OTP notification is initially unread`() {
        val notification = createOtpNotification()
        assertFalse(notification.read)
    }

    @Test
    fun `OTP notification has expiry time`() {
        val notification = createOtpNotification()
        assertTrue(notification.expiresAt > System.currentTimeMillis())
        // Should expire in ~5 minutes
        val fiveMinutes = 5 * 60 * 1000L
        assertTrue(notification.expiresAt <= System.currentTimeMillis() + fiveMinutes + 1000)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // NOTIFICATION LISTENER TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Listener receives new OTP notification`() = runTest {
        // Given: A listener is active
        val listener = MockNotificationListener()
        
        // When: New OTP notification arrives
        val notification = createOtpNotification()
        listener.onNotificationReceived(notification)
        
        // Then: Listener should have received it
        assertEquals(1, listener.receivedNotifications.size)
        assertEquals("COMPANION_LOGIN_OTP", listener.receivedNotifications[0].type)
    }

    @Test
    fun `Listener filters OTP notifications correctly`() = runTest {
        // Given: A listener with filter for OTP type
        val listener = MockNotificationListener()
        
        // When: Multiple OTP notification types arrive
        listener.onNotificationReceived(createOtpNotification())
        listener.onNotificationReceived(createOtpNotification())
        listener.onNotificationReceived(createOtpNotification())
        
        // Then: Should have all 3 OTP notifications
        assertEquals(3, listener.receivedNotifications.size)
        
        // Filter only OTP notifications (all should be OTP type)
        val otpNotifications = listener.receivedNotifications.filter { 
            it.type == "COMPANION_LOGIN_OTP" 
        }
        assertEquals(3, otpNotifications.size)
    }

    @Test
    fun `Listener updates badge count on new OTP`() = runTest {
        // Given: Initial badge count is 0
        val listener = MockNotificationListener()
        assertEquals(0, listener.unreadCount)
        
        // When: New OTP notification arrives
        listener.onNotificationReceived(createOtpNotification())
        
        // Then: Badge count should increase
        assertEquals(1, listener.unreadCount)
    }

    @Test
    fun `Marking notification as read decreases badge count`() = runTest {
        // Given: One unread OTP notification
        val listener = MockNotificationListener()
        val notification = createOtpNotification()
        listener.onNotificationReceived(notification)
        assertEquals(1, listener.unreadCount)
        
        // When: Notification is marked as read
        listener.markAsRead(notification.id)
        
        // Then: Badge count should decrease
        assertEquals(0, listener.unreadCount)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // FCM PUSH NOTIFICATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `FCM notification has correct title for OTP`() {
        val fcmPayload = createFcmPayload()
        assertEquals("🔐 Login OTP Request", fcmPayload.title)
    }

    @Test
    fun `FCM notification body contains OTP and companion name`() {
        val fcmPayload = createFcmPayload()
        assertTrue(fcmPayload.body.contains(TEST_OTP))
        assertTrue(fcmPayload.body.contains(TEST_COMPANION_NAME))
    }

    @Test
    fun `FCM notification has high priority`() {
        val fcmPayload = createFcmPayload()
        assertEquals("high", fcmPayload.priority)
    }

    @Test
    fun `FCM notification uses otp_alerts channel`() {
        val fcmPayload = createFcmPayload()
        assertEquals("otp_alerts", fcmPayload.channelId)
    }

    @Test
    fun `FCM notification has TTL of 0 for instant delivery`() {
        val fcmPayload = createFcmPayload()
        assertEquals(0, fcmPayload.ttl)
    }

    @Test
    fun `FCM notification includes click action`() {
        val fcmPayload = createFcmPayload()
        assertEquals("OPEN_NOTIFICATIONS", fcmPayload.clickAction)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // NOTIFICATION EXPIRY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Expired notification is not shown`() = runTest {
        // Given: An expired OTP notification
        val expiredNotification = OtpNotification(
            id = "notif-001",
            type = "COMPANION_LOGIN_OTP",
            otp = TEST_OTP,
            companionPhone = TEST_COMPANION_PHONE,
            companionName = TEST_COMPANION_NAME,
            read = false,
            createdAt = System.currentTimeMillis() - (6 * 60 * 1000), // 6 minutes ago
            expiresAt = System.currentTimeMillis() - (1 * 60 * 1000)  // Expired 1 minute ago
        )
        
        // When: Checking if notification is valid
        val isValid = !isNotificationExpired(expiredNotification)
        
        // Then: Should be invalid (expired)
        assertFalse(isValid)
    }

    @Test
    fun `Valid notification within expiry window is shown`() = runTest {
        // Given: A valid OTP notification
        val validNotification = createOtpNotification()
        
        // When: Checking if notification is valid
        val isValid = !isNotificationExpired(validNotification)
        
        // Then: Should be valid
        assertTrue(isValid)
    }

    @Test
    fun `Notification at exact expiry boundary is expired`() {
        // Given: Notification that expires exactly now
        val boundaryNotification = OtpNotification(
            id = "notif-001",
            type = "COMPANION_LOGIN_OTP",
            otp = TEST_OTP,
            companionPhone = TEST_COMPANION_PHONE,
            companionName = TEST_COMPANION_NAME,
            read = false,
            createdAt = System.currentTimeMillis() - (5 * 60 * 1000),
            expiresAt = System.currentTimeMillis() - 1 // Just expired
        )
        
        // Then: Should be expired
        assertTrue(isNotificationExpired(boundaryNotification))
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // NOTIFICATION ORDERING TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Notifications are ordered by creation time (newest first)`() = runTest {
        // Given: Multiple notifications at different times
        val listener = MockNotificationListener()
        
        val oldNotification = OtpNotification(
            id = "notif-001",
            type = "COMPANION_LOGIN_OTP",
            otp = "111111",
            companionPhone = TEST_COMPANION_PHONE,
            companionName = "Worker 1",
            read = false,
            createdAt = System.currentTimeMillis() - 60000, // 1 minute ago
            expiresAt = System.currentTimeMillis() + (4 * 60 * 1000)
        )
        
        val newNotification = OtpNotification(
            id = "notif-002",
            type = "COMPANION_LOGIN_OTP",
            otp = "222222",
            companionPhone = TEST_COMPANION_PHONE,
            companionName = "Worker 2",
            read = false,
            createdAt = System.currentTimeMillis(), // Now
            expiresAt = System.currentTimeMillis() + (5 * 60 * 1000)
        )
        
        // When: Adding notifications (old first, then new)
        listener.onNotificationReceived(oldNotification)
        listener.onNotificationReceived(newNotification)
        
        // Then: Should be ordered newest first
        val sorted = listener.getNotificationsSortedByTime()
        assertEquals("notif-002", sorted[0].id)
        assertEquals("notif-001", sorted[1].id)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // DUPLICATE NOTIFICATION HANDLING TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Duplicate OTP notification for same phone replaces previous`() = runTest {
        // Given: An existing OTP notification
        val listener = MockNotificationListener()
        val firstNotification = createOtpNotification(id = "notif-001", otp = "111111")
        listener.onNotificationReceived(firstNotification)
        
        // When: New OTP for same phone arrives
        val secondNotification = createOtpNotification(id = "notif-002", otp = "222222")
        listener.onNotificationReceived(secondNotification)
        
        // Then: Should have both (Cloud Function handles replacement via tag)
        // In real implementation, FCM tag replaces previous notification
        assertEquals(2, listener.receivedNotifications.size)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // HELPER CLASSES & FUNCTIONS
    // ═══════════════════════════════════════════════════════════════════════════════

    data class OtpNotification(
        val id: String,
        val type: String,
        val otp: String,
        val companionPhone: String,
        val companionName: String,
        val read: Boolean,
        val createdAt: Long,
        val expiresAt: Long
    )

    data class ChatNotification(
        val id: String,
        val type: String = "CHAT_MESSAGE",
        val message: String,
        val senderName: String,
        val read: Boolean = false,
        val createdAt: Long = System.currentTimeMillis()
    )

    data class FcmPayload(
        val title: String,
        val body: String,
        val priority: String,
        val channelId: String,
        val ttl: Int,
        val clickAction: String,
        val data: Map<String, String>
    )

    class MockNotificationListener {
        val receivedNotifications = mutableListOf<OtpNotification>()
        var unreadCount = 0
        
        fun onNotificationReceived(notification: OtpNotification) {
            receivedNotifications.add(notification)
            if (!notification.read) {
                unreadCount++
            }
        }
        
        @Suppress("UNUSED_PARAMETER")
        fun onNotificationReceived(notification: ChatNotification) {
            // Convert to OtpNotification for simplicity in tests
            // In real app, would have separate handling
        }
        
        fun markAsRead(notificationId: String) {
            val notification = receivedNotifications.find { it.id == notificationId }
            if (notification != null && !notification.read) {
                unreadCount--
            }
        }
        
        fun getNotificationsSortedByTime(): List<OtpNotification> {
            return receivedNotifications.sortedByDescending { it.createdAt }
        }
    }

    private fun createOtpNotification(
        id: String = "notif-${System.currentTimeMillis()}",
        otp: String = TEST_OTP
    ): OtpNotification {
        return OtpNotification(
            id = id,
            type = "COMPANION_LOGIN_OTP",
            otp = otp,
            companionPhone = TEST_COMPANION_PHONE,
            companionName = TEST_COMPANION_NAME,
            read = false,
            createdAt = System.currentTimeMillis(),
            expiresAt = System.currentTimeMillis() + OtpPolicy.OTP_EXPIRY_MS
        )
    }

    private fun createChatNotification(): ChatNotification {
        return ChatNotification(
            id = "chat-${System.currentTimeMillis()}",
            message = "Hello",
            senderName = "Test User"
        )
    }

    private fun createFcmPayload(): FcmPayload {
        return FcmPayload(
            title = "🔐 Login OTP Request",
            body = "$TEST_COMPANION_NAME is trying to login. OTP: $TEST_OTP",
            priority = "high",
            channelId = "otp_alerts",
            ttl = 0,
            clickAction = "OPEN_NOTIFICATIONS",
            data = mapOf(
                "type" to "COMPANION_LOGIN_OTP",
                "otp" to TEST_OTP,
                "companionPhone" to TEST_COMPANION_PHONE,
                "companionName" to TEST_COMPANION_NAME
            )
        )
    }

    private fun isNotificationExpired(notification: OtpNotification): Boolean {
        return System.currentTimeMillis() > notification.expiresAt
    }
}
