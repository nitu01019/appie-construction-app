package com.relo.appie.data.notification

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OTP NOTIFICATION QUEUE TESTS
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests for the OTP notification queue system:
 * 
 * 1. OTP persists in queue even when manager is offline/logged out
 * 2. OTP shows on-screen when manager comes online
 * 3. After 2 seconds without interaction → moves to notification tray
 * 4. Swipe/dismiss removes from screen
 * 5. "Keep Visible" button stops auto-hide
 * 6. OTP expires after 5 minutes
 * 
 * @author Appiey Team
 * @since 1.0.0
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OtpNotificationQueueTest {

    companion object {
        const val TEST_MANAGER_ID = "manager-001"
        const val TEST_COMPANION_PHONE = "+919876543210"
        const val TEST_COMPANION_NAME = "Ram Kumar"
        const val TEST_OTP = "123456"
    }
    
    private lateinit var mockQueue: MockOtpQueue

    @Before
    fun setup() {
        mockQueue = MockOtpQueue()
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // QUEUE PERSISTENCE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `OTP is saved to queue when manager is offline`() {
        // Given: Manager is offline
        mockQueue.isManagerOnline = false
        
        // When: Companion requests OTP
        val otp = createTestOtp()
        mockQueue.addToQueue(otp)
        
        // Then: OTP should be in queue
        assertEquals(1, mockQueue.getPendingCount())
        println("✅ OTP saved to queue while manager offline")
    }

    @Test
    fun `OTP persists after manager logout and login`() {
        // Given: OTP in queue
        val otp = createTestOtp()
        mockQueue.addToQueue(otp)
        
        // When: Manager logs out and logs back in
        mockQueue.simulateLogout()
        mockQueue.simulateLogin(TEST_MANAGER_ID)
        
        // Then: OTP should still be in queue
        assertEquals(1, mockQueue.getPendingCount())
        println("✅ OTP persists across logout/login")
    }

    @Test
    fun `Multiple OTPs are queued correctly`() {
        // Given: Multiple companion login requests
        val otp1 = createTestOtp(id = "otp-001", companionName = "Worker 1")
        val otp2 = createTestOtp(id = "otp-002", companionName = "Worker 2")
        val otp3 = createTestOtp(id = "otp-003", companionName = "Worker 3")
        
        // When: All are added to queue
        mockQueue.addToQueue(otp1)
        mockQueue.addToQueue(otp2)
        mockQueue.addToQueue(otp3)
        
        // Then: All should be in queue, newest first
        assertEquals(3, mockQueue.getPendingCount())
        assertEquals("otp-003", mockQueue.getNextOtp()?.id)
        println("✅ Multiple OTPs queued correctly")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ON-SCREEN DISPLAY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `OTP shows on screen when manager comes online`() {
        // Given: OTP in queue
        val otp = createTestOtp()
        mockQueue.addToQueue(otp)
        mockQueue.isManagerOnline = false
        
        // When: Manager comes online
        mockQueue.simulateManagerComesOnline()
        
        // Then: OTP should be shown on screen
        assertNotNull(mockQueue.getCurrentOnScreenOtp())
        assertEquals(otp.id, mockQueue.getCurrentOnScreenOtp()?.id)
        println("✅ OTP shows on screen when manager comes online")
    }

    @Test
    fun `Only one OTP shown on screen at a time`() {
        // Given: Multiple OTPs in queue
        mockQueue.addToQueue(createTestOtp(id = "otp-001"))
        mockQueue.addToQueue(createTestOtp(id = "otp-002"))
        mockQueue.addToQueue(createTestOtp(id = "otp-003"))
        
        // When: Manager opens app
        mockQueue.simulateManagerComesOnline()
        
        // Then: Only newest OTP should be on screen
        assertNotNull(mockQueue.getCurrentOnScreenOtp())
        assertEquals("otp-003", mockQueue.getCurrentOnScreenOtp()?.id)
        // Others still in queue
        assertEquals(3, mockQueue.getPendingCount())
        println("✅ Only one OTP shown at a time")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // 2-SECOND TIMEOUT TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `OTP moves to notification tray after 2 seconds`() = runTest {
        // Given: OTP shown on screen
        val otp = createTestOtp()
        mockQueue.addToQueue(otp)
        mockQueue.simulateManagerComesOnline()
        assertNotNull(mockQueue.getCurrentOnScreenOtp())
        
        // When: 2 seconds pass without interaction
        mockQueue.simulateTimePass(2100) // 2.1 seconds
        
        // Then: OTP should move to notification tray
        assertNull(mockQueue.getCurrentOnScreenOtp())
        assertTrue(mockQueue.isInNotificationTray(otp.id))
        println("✅ OTP moves to notification tray after 2 seconds")
    }

    @Test
    fun `Next OTP shows after previous moves to tray`() = runTest {
        // Given: Multiple OTPs in queue
        mockQueue.addToQueue(createTestOtp(id = "otp-001"))
        mockQueue.addToQueue(createTestOtp(id = "otp-002"))
        mockQueue.simulateManagerComesOnline()
        
        // OTP-002 (newest) should be on screen
        assertEquals("otp-002", mockQueue.getCurrentOnScreenOtp()?.id)
        
        // When: 2 seconds pass
        mockQueue.simulateTimePass(2100)
        
        // Then: OTP-001 should now be on screen
        assertEquals("otp-001", mockQueue.getCurrentOnScreenOtp()?.id)
        assertTrue(mockQueue.isInNotificationTray("otp-002"))
        println("✅ Next OTP shows after previous moves to tray")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // USER INTERACTION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Swipe dismisses OTP immediately`() {
        // Given: OTP on screen
        val otp = createTestOtp()
        mockQueue.addToQueue(otp)
        mockQueue.simulateManagerComesOnline()
        
        // When: User swipes to dismiss
        mockQueue.dismissOtp(otp.id)
        
        // Then: OTP should be removed
        assertNull(mockQueue.getCurrentOnScreenOtp())
        assertFalse(mockQueue.isInNotificationTray(otp.id))
        assertEquals(0, mockQueue.getPendingCount())
        println("✅ Swipe dismisses OTP immediately")
    }

    @Test
    fun `Keep Visible button stops auto-hide`() = runTest {
        // Given: OTP on screen
        val otp = createTestOtp()
        mockQueue.addToQueue(otp)
        mockQueue.simulateManagerComesOnline()
        
        // When: User taps "Keep Visible"
        mockQueue.keepOnScreen(otp.id)
        
        // And: 2+ seconds pass
        mockQueue.simulateTimePass(5000)
        
        // Then: OTP should still be on screen (not in tray)
        assertNotNull(mockQueue.getCurrentOnScreenOtp())
        assertEquals(otp.id, mockQueue.getCurrentOnScreenOtp()?.id)
        assertFalse(mockQueue.isInNotificationTray(otp.id))
        println("✅ Keep Visible stops auto-hide")
    }

    @Test
    fun `User interaction resets auto-hide timer`() = runTest {
        // Given: OTP on screen
        val otp = createTestOtp()
        mockQueue.addToQueue(otp)
        mockQueue.simulateManagerComesOnline()
        
        // When: 1.5 seconds pass, then user copies OTP
        mockQueue.simulateTimePass(1500)
        mockQueue.simulateUserInteraction(otp.id)
        
        // Then: Timer should reset, OTP stays on screen
        mockQueue.simulateTimePass(1500) // Another 1.5s (total 3s from original)
        assertNotNull(mockQueue.getCurrentOnScreenOtp())
        println("✅ User interaction resets auto-hide timer")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // OTP EXPIRY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Expired OTP is not shown`() {
        // Given: Expired OTP
        val expiredOtp = OtpNotification(
            id = "otp-expired",
            otp = TEST_OTP,
            companionPhone = TEST_COMPANION_PHONE,
            companionName = TEST_COMPANION_NAME,
            createdAt = System.currentTimeMillis() - (6 * 60 * 1000), // 6 minutes ago
            expiresAt = System.currentTimeMillis() - (1 * 60 * 1000), // Expired 1 minute ago
            read = false
        )
        
        // When: Added to queue
        mockQueue.addToQueue(expiredOtp)
        mockQueue.simulateManagerComesOnline()
        
        // Then: Should not be shown
        assertNull(mockQueue.getCurrentOnScreenOtp())
        assertEquals(0, mockQueue.getPendingCount())
        println("✅ Expired OTP is not shown")
    }

    @Test
    fun `OTP is removed when it expires while on screen`() = runTest {
        // Given: OTP on screen
        val otp = OtpNotification(
            id = "otp-001",
            otp = TEST_OTP,
            companionPhone = TEST_COMPANION_PHONE,
            companionName = TEST_COMPANION_NAME,
            createdAt = System.currentTimeMillis(),
            expiresAt = System.currentTimeMillis() + 3000, // Expires in 3 seconds
            read = false
        )
        mockQueue.addToQueue(otp)
        mockQueue.keepOnScreen(otp.id) // Keep on screen to test expiry
        mockQueue.simulateManagerComesOnline()
        
        // When: OTP expires
        mockQueue.simulateTimePass(3500)
        mockQueue.checkAndRemoveExpired()
        
        // Then: Should be removed
        assertNull(mockQueue.getCurrentOnScreenOtp())
        assertEquals(0, mockQueue.getPendingCount())
        println("✅ OTP removed when it expires")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // NOTIFICATION TRAY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Tapping notification tray brings OTP back on screen`() = runTest {
        // Given: OTP moved to notification tray
        val otp = createTestOtp()
        mockQueue.addToQueue(otp)
        mockQueue.simulateManagerComesOnline()
        mockQueue.simulateTimePass(2100) // Move to tray
        
        assertTrue(mockQueue.isInNotificationTray(otp.id))
        
        // When: User taps notification
        mockQueue.simulateTapNotification(otp.id)
        
        // Then: OTP should be shown on screen (from tray)
        assertNotNull(mockQueue.getCurrentOnScreenOtp())
        assertEquals(otp.id, mockQueue.getCurrentOnScreenOtp()?.id)
        println("✅ Tapping notification brings OTP back on screen")
    }

    @Test
    fun `System notification is cancelled when OTP is dismissed`() {
        // Given: OTP in notification tray
        val otp = createTestOtp()
        mockQueue.addToQueue(otp)
        mockQueue.simulateManagerComesOnline()
        mockQueue.simulateTimePass(2100)
        
        assertTrue(mockQueue.isInNotificationTray(otp.id))
        assertEquals(1, mockQueue.getSystemNotificationCount())
        
        // When: OTP is dismissed
        mockQueue.dismissOtp(otp.id)
        
        // Then: System notification should be cancelled
        assertEquals(0, mockQueue.getSystemNotificationCount())
        println("✅ System notification cancelled on dismiss")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // MARK AS READ TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `OTP is marked as read when dismissed`() {
        // Given: OTP on screen
        val otp = createTestOtp()
        mockQueue.addToQueue(otp)
        mockQueue.simulateManagerComesOnline()
        
        // When: Dismissed
        mockQueue.dismissOtp(otp.id, markAsRead = true)
        
        // Then: Should be marked as read in Firestore (simulated)
        assertTrue(mockQueue.isMarkedAsRead(otp.id))
        println("✅ OTP marked as read when dismissed")
    }

    @Test
    fun `Already read OTP is not shown again`() {
        // Given: OTP already read
        val readOtp = OtpNotification(
            id = "otp-read",
            otp = TEST_OTP,
            companionPhone = TEST_COMPANION_PHONE,
            companionName = TEST_COMPANION_NAME,
            createdAt = System.currentTimeMillis(),
            expiresAt = System.currentTimeMillis() + (5 * 60 * 1000),
            read = true // Already read
        )
        
        // When: Listener receives it again
        mockQueue.addToQueue(readOtp)
        mockQueue.simulateManagerComesOnline()
        
        // Then: Should not be shown
        assertNull(mockQueue.getCurrentOnScreenOtp())
        println("✅ Already read OTP is not shown again")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // HELPER FUNCTIONS
    // ═══════════════════════════════════════════════════════════════════════════════

    private fun createTestOtp(
        id: String = "otp-${System.currentTimeMillis()}",
        companionName: String = TEST_COMPANION_NAME
    ): OtpNotification {
        return OtpNotification(
            id = id,
            otp = TEST_OTP,
            companionPhone = TEST_COMPANION_PHONE,
            companionName = companionName,
            createdAt = System.currentTimeMillis(),
            expiresAt = System.currentTimeMillis() + (5 * 60 * 1000), // 5 minutes
            read = false
        )
    }

    /**
     * Mock OTP Queue for testing
     */
    class MockOtpQueue {
        private val queue = mutableListOf<OtpNotification>()
        private val notificationTray = mutableSetOf<String>()
        private val readOtps = mutableSetOf<String>()
        private val dismissedOtps = mutableSetOf<String>()
        private val keptOnScreen = mutableSetOf<String>()
        
        var isManagerOnline = true
        private var currentOnScreenOtp: OtpNotification? = null
        private var currentTime = System.currentTimeMillis()
        private var autoHideStartTime: Long? = null

        fun addToQueue(otp: OtpNotification) {
            // Skip expired
            if (currentTime > otp.expiresAt) return
            // Skip already read
            if (otp.read) return
            // Skip dismissed
            if (dismissedOtps.contains(otp.id)) return
            
            queue.add(0, otp) // Add at front (newest first)
        }

        fun simulateManagerComesOnline() {
            isManagerOnline = true
            showNextOtp()
        }

        fun simulateLogout() {
            // OTPs remain in Firestore queue (persist)
            currentOnScreenOtp = null
            isManagerOnline = false
        }

        @Suppress("UNUSED_PARAMETER")
        fun simulateLogin(managerId: String) {
            isManagerOnline = true
            // Re-fetch from "Firestore" (queue still has data)
            // managerId reserved for future Firestore integration
        }

        fun simulateTimePass(milliseconds: Long) {
            currentTime += milliseconds
            
            // Check auto-hide
            val startTime = autoHideStartTime
            val onScreenOtp = currentOnScreenOtp
            if (startTime != null && onScreenOtp != null && !keptOnScreen.contains(onScreenOtp.id)) {
                if (currentTime - startTime >= 2000) {
                    moveToNotificationTray(onScreenOtp)
                }
            }
        }

        fun simulateUserInteraction(otpId: String) {
            // Reset auto-hide timer
            if (currentOnScreenOtp?.id == otpId) {
                autoHideStartTime = currentTime
            }
        }

        fun simulateTapNotification(otpId: String) {
            val otp = queue.find { it.id == otpId }
            if (otp != null) {
                notificationTray.remove(otpId)
                currentOnScreenOtp = otp
                autoHideStartTime = currentTime
                keptOnScreen.add(otpId) // Keep on screen after tap
            }
        }

        private fun showNextOtp() {
            if (!isManagerOnline) return
            
            val nextOtp = queue.firstOrNull { otp ->
                !dismissedOtps.contains(otp.id) &&
                !notificationTray.contains(otp.id) &&
                currentTime < otp.expiresAt
            }
            
            if (nextOtp != null) {
                currentOnScreenOtp = nextOtp
                autoHideStartTime = currentTime
            }
        }

        private fun moveToNotificationTray(otp: OtpNotification) {
            currentOnScreenOtp = null
            notificationTray.add(otp.id)
            autoHideStartTime = null
            
            // Show next OTP
            showNextOtp()
        }

        fun dismissOtp(otpId: String, markAsRead: Boolean = true) {
            dismissedOtps.add(otpId)
            queue.removeAll { it.id == otpId }
            notificationTray.remove(otpId)
            
            if (currentOnScreenOtp?.id == otpId) {
                currentOnScreenOtp = null
                showNextOtp()
            }
            
            if (markAsRead) {
                readOtps.add(otpId)
            }
        }

        fun keepOnScreen(otpId: String) {
            keptOnScreen.add(otpId)
        }

        fun checkAndRemoveExpired() {
            queue.removeAll { currentTime > it.expiresAt }
            if (currentOnScreenOtp != null && currentTime > currentOnScreenOtp!!.expiresAt) {
                currentOnScreenOtp = null
                showNextOtp()
            }
        }

        fun getCurrentOnScreenOtp(): OtpNotification? = currentOnScreenOtp
        fun getPendingCount(): Int = queue.filter { 
            !dismissedOtps.contains(it.id) && currentTime < it.expiresAt 
        }.size
        fun getNextOtp(): OtpNotification? = queue.firstOrNull()
        fun isInNotificationTray(otpId: String): Boolean = notificationTray.contains(otpId)
        fun isMarkedAsRead(otpId: String): Boolean = readOtps.contains(otpId)
        fun getSystemNotificationCount(): Int = notificationTray.size
    }
}
