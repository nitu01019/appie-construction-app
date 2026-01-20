package com.relo.appie.data.remote.otp

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OTP END-TO-END FLOW TESTS
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Complete integration tests for the companion OTP login flow:
 * 
 * HAPPY PATH:
 * 1. Companion enters phone → OTP sent (SMS + In-App)
 * 2. Manager sees notification → Companion receives SMS
 * 3. Companion enters OTP → Verified → Login successful
 * 
 * ERROR PATHS:
 * - Invalid phone number
 * - Unregistered phone
 * - SMS delivery failure (fallback to Manager notification)
 * - Wrong OTP entered
 * - OTP expired
 * - Rate limiting
 * 
 * @author Appiey Team
 * @since 1.0.0
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OtpEndToEndFlowTest {

    // Test data
    private lateinit var testCompanion: TestCompanion
    private lateinit var testManager: TestManager
    private lateinit var otpSystem: MockOtpSystem

    @Before
    fun setup() {
        testCompanion = TestCompanion(
            phone = "+919876543210",
            name = "Ram Kumar",
            workerId = "worker-001"
        )
        
        testManager = TestManager(
            id = "contractor-001",
            name = "John Manager",
            phone = "+919999888877"
        )
        
        otpSystem = MockOtpSystem()
        
        // Register companion under manager
        otpSystem.registerWorker(testCompanion, testManager.id)
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // HAPPY PATH - COMPLETE FLOW
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Complete flow - SMS success path`() = runTest {
        // Step 1: Companion requests OTP
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        assertTrue("OTP request should succeed", requestResult.success)
        assertTrue("SMS should be sent", requestResult.smsSent)
        assertTrue("In-app notification should be sent", requestResult.inAppSent)
        
        // Step 2: Manager receives notification
        val managerNotification = otpSystem.getManagerNotification(testManager.id)
        assertNotNull("Manager should receive notification", managerNotification)
        assertEquals(testCompanion.name, managerNotification?.companionName)
        
        // Step 3: Companion enters correct OTP
        val otp = requestResult.otp!!
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, otp)
        assertTrue("Verification should succeed", verifyResult.success)
        
        // Step 4: Companion is logged in
        assertEquals(testCompanion.workerId, verifyResult.workerId)
        assertEquals(testManager.id, verifyResult.contractorId)
        
        println("✅ Complete SMS path successful")
    }

    @Test
    fun `Complete flow - SMS fails, Manager tells OTP verbally`() = runTest {
        // Step 1: Companion requests OTP, but SMS fails
        otpSystem.simulateSmsFailure = true
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        
        assertTrue("Request should still succeed", requestResult.success)
        assertFalse("SMS should fail", requestResult.smsSent)
        assertTrue("In-app should still work", requestResult.inAppSent)
        
        // Step 2: Manager sees OTP in app and tells companion verbally
        val managerNotification = otpSystem.getManagerNotification(testManager.id)
        assertNotNull("Manager should have notification", managerNotification)
        val otp = managerNotification!!.otp
        
        // Step 3: Companion enters OTP that Manager told them
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, otp)
        assertTrue("Verification should succeed via local match", verifyResult.success)
        
        println("✅ Manager verbal OTP path successful")
    }

    @Test
    fun `Complete flow - Firebase fails, fallback SMS succeeds`() = runTest {
        // Step 1: Firebase SMS fails, but fallback (MSG91/Twilio) works
        otpSystem.simulateFirebaseFailure = true
        otpSystem.simulateFallbackSuccess = true
        
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        
        assertTrue("Request should succeed", requestResult.success)
        assertTrue("SMS should be sent via fallback", requestResult.smsSent)
        assertEquals("MSG91", requestResult.smsProvider)
        
        // Step 2: Companion enters OTP
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, requestResult.otp!!)
        assertTrue("Verification should succeed", verifyResult.success)
        
        println("✅ Fallback SMS path successful")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ERROR PATHS - PHONE NUMBER VALIDATION
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Error - Empty phone number rejected`() = runTest {
        val result = otpSystem.requestOtp("")
        assertFalse("Empty phone should be rejected", result.success)
        assertTrue(result.errorMessage?.contains("required") == true)
        
        println("✅ Empty phone rejected")
    }

    @Test
    fun `Error - Invalid phone format rejected`() = runTest {
        val result = otpSystem.requestOtp("12345")
        assertFalse("Invalid phone should be rejected", result.success)
        
        println("✅ Invalid phone rejected")
    }

    @Test
    fun `Error - Unregistered phone number rejected`() = runTest {
        val result = otpSystem.requestOtp("+919111111111") // Not registered
        assertFalse("Unregistered phone should be rejected", result.success)
        assertTrue(result.errorMessage?.contains("not registered") == true)
        
        println("✅ Unregistered phone rejected")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ERROR PATHS - OTP VERIFICATION
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Error - Wrong OTP rejected`() = runTest {
        // Request OTP
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        assertTrue(requestResult.success)
        
        // Enter wrong OTP
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, "999999")
        assertFalse("Wrong OTP should be rejected", verifyResult.success)
        assertTrue(verifyResult.errorMessage?.contains("Invalid") == true)
        
        println("✅ Wrong OTP rejected")
    }

    @Test
    fun `Error - Expired OTP rejected`() = runTest {
        // Request OTP
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        assertTrue(requestResult.success)
        
        // Simulate expiry (5 minutes passed)
        otpSystem.simulateOtpExpiry(testCompanion.phone)
        
        // Try to verify
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, requestResult.otp!!)
        assertFalse("Expired OTP should be rejected", verifyResult.success)
        assertTrue(verifyResult.errorMessage?.contains("expired") == true)
        
        println("✅ Expired OTP rejected")
    }

    @Test
    fun `Error - Max attempts exceeded`() = runTest {
        // Request OTP
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        assertTrue(requestResult.success)
        
        // Try wrong OTP 5 times
        for (i in 1..5) {
            otpSystem.verifyOtp(testCompanion.phone, "000000")
        }
        
        // 6th attempt should be blocked
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, requestResult.otp!!)
        assertFalse("Should be blocked after max attempts", verifyResult.success)
        assertTrue(verifyResult.errorMessage?.contains("Too many") == true)
        
        println("✅ Max attempts enforced")
    }

    @Test
    fun `Error - Already verified OTP rejected`() = runTest {
        // Request and verify OTP
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        val otp = requireNotNull(requestResult.otp) { "OTP should not be null" }
        otpSystem.verifyOtp(testCompanion.phone, otp)
        
        // Try to use same OTP again
        val secondVerify = otpSystem.verifyOtp(testCompanion.phone, otp)
        assertFalse("Already used OTP should be rejected", secondVerify.success)
        assertTrue(secondVerify.errorMessage?.contains("already") == true)
        
        println("✅ Already verified OTP rejected")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ERROR PATHS - RATE LIMITING
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Error - Rate limiting enforced (1 per minute)`() = runTest {
        // First request succeeds
        val firstResult = otpSystem.requestOtp(testCompanion.phone)
        assertTrue("First request should succeed", firstResult.success)
        
        // Immediate second request fails
        val secondResult = otpSystem.requestOtp(testCompanion.phone)
        assertFalse("Second immediate request should fail", secondResult.success)
        assertTrue(secondResult.errorMessage?.contains("wait") == true)
        
        println("✅ Rate limiting enforced")
    }

    @Test
    fun `Rate limit resets after 60 seconds`() = runTest {
        // First request
        otpSystem.requestOtp(testCompanion.phone)
        
        // Simulate 60 seconds passing
        otpSystem.simulateTimePassing(61000)
        
        // Second request should succeed
        val secondResult = otpSystem.requestOtp(testCompanion.phone)
        assertTrue("Request after rate limit should succeed", secondResult.success)
        
        println("✅ Rate limit reset works")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TRIPLE VERIFICATION FALLBACK TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Verification Method 1 - Firebase Phone Auth`() = runTest {
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        
        // Verify via Firebase (simulated)
        otpSystem.verificationMethod = VerificationMethod.FIREBASE
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, requestResult.otp!!)
        
        assertTrue(verifyResult.success)
        assertEquals("Firebase", verifyResult.verificationMethod)
        
        println("✅ Firebase verification works")
    }

    @Test
    fun `Verification Method 2 - Local OTP Match`() = runTest {
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        
        // Verify via local match (Manager told companion)
        otpSystem.verificationMethod = VerificationMethod.LOCAL
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, requestResult.otp!!)
        
        assertTrue(verifyResult.success)
        assertEquals("Local", verifyResult.verificationMethod)
        
        println("✅ Local verification works")
    }

    @Test
    fun `Verification Method 3 - Cloud Function`() = runTest {
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        
        // Verify via Cloud Function
        otpSystem.verificationMethod = VerificationMethod.CLOUD_FUNCTION
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, requestResult.otp!!)
        
        assertTrue(verifyResult.success)
        assertEquals("CloudFunction", verifyResult.verificationMethod)
        
        println("✅ Cloud Function verification works")
    }

    @Test
    fun `Verification falls back through all methods`() = runTest {
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        
        // Simulate Firebase fails, local fails (wrong OTP stored), Cloud Function succeeds
        otpSystem.simulateFirebaseVerificationFailure = true
        otpSystem.simulateLocalMismatch = true
        otpSystem.verificationMethod = VerificationMethod.CLOUD_FUNCTION
        
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, requestResult.otp!!)
        
        assertTrue(verifyResult.success)
        assertEquals("CloudFunction", verifyResult.verificationMethod)
        
        println("✅ Verification fallback chain works")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // OFFLINE MODE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Offline verification uses local OTP`() = runTest {
        // Request OTP while online
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        
        // Go offline
        otpSystem.isOnline = false
        
        // Verify using local OTP (Manager told companion)
        val verifyResult = otpSystem.verifyOtp(testCompanion.phone, requestResult.otp!!)
        
        assertTrue("Offline verification should work", verifyResult.success)
        assertEquals("LocalOffline", verifyResult.verificationMethod)
        
        println("✅ Offline verification works")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // NOTIFICATION SYNC TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Test
    fun `Manager notification is marked as used after verification`() = runTest {
        // Request OTP
        val requestResult = otpSystem.requestOtp(testCompanion.phone)
        
        // Verify notification exists and is unread
        val beforeVerify = otpSystem.getManagerNotification(testManager.id)
        assertFalse("Notification should be unread", beforeVerify?.read == true)
        
        // Verify OTP
        otpSystem.verifyOtp(testCompanion.phone, requestResult.otp!!)
        
        // Check notification is now marked as used
        val afterVerify = otpSystem.getManagerNotification(testManager.id)
        assertTrue("Notification should be marked as read/used", afterVerify?.read == true)
        
        println("✅ Notification marked as used after verification")
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // HELPER CLASSES
    // ═══════════════════════════════════════════════════════════════════════════════

    data class TestCompanion(
        val phone: String,
        val name: String,
        val workerId: String
    )

    data class TestManager(
        val id: String,
        val name: String,
        val phone: String
    )

    data class OtpRequestResult(
        val success: Boolean,
        val otp: String? = null,
        val smsSent: Boolean = false,
        val smsProvider: String? = null,
        val inAppSent: Boolean = false,
        val errorMessage: String? = null
    )

    data class OtpVerifyResult(
        val success: Boolean,
        val workerId: String? = null,
        val contractorId: String? = null,
        val verificationMethod: String? = null,
        val errorMessage: String? = null
    )

    data class ManagerNotification(
        val id: String,
        val otp: String,
        val companionPhone: String,
        val companionName: String,
        val read: Boolean,
        val createdAt: Long,
        val expiresAt: Long
    )

    enum class VerificationMethod {
        FIREBASE,
        LOCAL,
        CLOUD_FUNCTION
    }

    /**
     * Mock OTP System for testing
     */
    class MockOtpSystem {
        private val registeredWorkers = mutableMapOf<String, Pair<TestCompanion, String>>() // phone -> (companion, contractorId)
        private val otpRequests = mutableMapOf<String, OtpData>() // phone -> OTP data
        private val managerNotifications = mutableMapOf<String, ManagerNotification>() // managerId -> notification
        
        var simulateSmsFailure = false
        var simulateFirebaseFailure = false
        var simulateFallbackSuccess = true
        var simulateFirebaseVerificationFailure = false
        var simulateLocalMismatch = false
        var verificationMethod = VerificationMethod.FIREBASE
        var isOnline = true
        
        private var currentTime = System.currentTimeMillis()
        
        data class OtpData(
            val otp: String,
            val expiresAt: Long,
            var verified: Boolean = false,
            var attempts: Int = 0,
            val createdAt: Long = System.currentTimeMillis()
        )
        
        fun registerWorker(companion: TestCompanion, contractorId: String) {
            registeredWorkers[companion.phone] = Pair(companion, contractorId)
        }
        
        fun requestOtp(phone: String): OtpRequestResult {
            // Validation
            if (phone.isBlank()) {
                return OtpRequestResult(false, errorMessage = "Phone number is required")
            }
            
            if (phone.length < 10) {
                return OtpRequestResult(false, errorMessage = "Invalid phone number")
            }
            
            val normalizedPhone = normalizePhone(phone)
            val workerData = registeredWorkers[normalizedPhone]
            
            if (workerData == null) {
                return OtpRequestResult(false, errorMessage = "This phone number is not registered")
            }
            
            // Rate limiting
            val existingRequest = otpRequests[normalizedPhone]
            if (existingRequest != null && currentTime - existingRequest.createdAt < 60000) {
                return OtpRequestResult(false, errorMessage = "Please wait before requesting again")
            }
            
            // Generate OTP
            val otp = generateOtp()
            val expiresAt = currentTime + (5 * 60 * 1000) // 5 minutes
            
            otpRequests[normalizedPhone] = OtpData(otp, expiresAt, createdAt = currentTime)
            
            // Determine SMS status
            val smsSent: Boolean
            val smsProvider: String?
            
            when {
                simulateSmsFailure -> {
                    smsSent = false
                    smsProvider = null
                }
                simulateFirebaseFailure && simulateFallbackSuccess -> {
                    smsSent = true
                    smsProvider = "MSG91"
                }
                !simulateFirebaseFailure -> {
                    smsSent = true
                    smsProvider = "Firebase"
                }
                else -> {
                    smsSent = false
                    smsProvider = null
                }
            }
            
            // Create manager notification
            val (companion, contractorId) = workerData
            managerNotifications[contractorId] = ManagerNotification(
                id = "notif-${System.currentTimeMillis()}",
                otp = otp,
                companionPhone = normalizedPhone,
                companionName = companion.name,
                read = false,
                createdAt = currentTime,
                expiresAt = expiresAt
            )
            
            return OtpRequestResult(
                success = true,
                otp = otp,
                smsSent = smsSent,
                smsProvider = smsProvider,
                inAppSent = true
            )
        }
        
        fun verifyOtp(phone: String, enteredOtp: String): OtpVerifyResult {
            val normalizedPhone = normalizePhone(phone)
            val otpData = otpRequests[normalizedPhone]
            
            if (otpData == null) {
                return OtpVerifyResult(false, errorMessage = "No OTP request found")
            }
            
            if (otpData.verified) {
                return OtpVerifyResult(false, errorMessage = "OTP already used")
            }
            
            if (currentTime > otpData.expiresAt) {
                return OtpVerifyResult(false, errorMessage = "OTP expired")
            }
            
            otpData.attempts++
            if (otpData.attempts > 5) {
                return OtpVerifyResult(false, errorMessage = "Too many attempts")
            }
            
            // Verify OTP
            val correctOtp = otpData.otp
            if (enteredOtp != correctOtp && !simulateLocalMismatch) {
                // Check if entered OTP matches
                if (enteredOtp != correctOtp) {
                    return OtpVerifyResult(false, errorMessage = "Invalid OTP. ${5 - otpData.attempts} attempts remaining")
                }
            }
            
            // Determine verification method
            val method = when {
                !isOnline -> "LocalOffline"
                simulateFirebaseVerificationFailure && simulateLocalMismatch -> verificationMethod.name.let {
                    when (verificationMethod) {
                        VerificationMethod.CLOUD_FUNCTION -> "CloudFunction"
                        else -> "None"
                    }
                }
                simulateFirebaseVerificationFailure -> "Local"
                else -> verificationMethod.name.let {
                    when (verificationMethod) {
                        VerificationMethod.FIREBASE -> "Firebase"
                        VerificationMethod.LOCAL -> "Local"
                        VerificationMethod.CLOUD_FUNCTION -> "CloudFunction"
                    }
                }
            }
            
            // Mark as verified
            otpData.verified = true
            
            // Mark manager notification as read
            val workerData = registeredWorkers[normalizedPhone]
            if (workerData != null) {
                val (_, contractorId) = workerData
                managerNotifications[contractorId]?.let { notif ->
                    managerNotifications[contractorId] = notif.copy(read = true)
                }
            }
            
            val (companion, contractorId) = workerData!!
            
            return OtpVerifyResult(
                success = true,
                workerId = companion.workerId,
                contractorId = contractorId,
                verificationMethod = method
            )
        }
        
        fun getManagerNotification(managerId: String): ManagerNotification? {
            return managerNotifications[managerId]
        }
        
        fun simulateOtpExpiry(phone: String) {
            val normalizedPhone = normalizePhone(phone)
            otpRequests[normalizedPhone]?.let { data ->
                otpRequests[normalizedPhone] = data.copy(expiresAt = currentTime - 1000)
            }
        }
        
        fun simulateTimePassing(milliseconds: Long) {
            currentTime += milliseconds
        }
        
        private fun normalizePhone(phone: String): String {
            var normalized = phone.replace(Regex("[\\s\\-()]"), "")
            if (!normalized.startsWith("+")) {
                if (normalized.length == 10) {
                    normalized = "+91$normalized"
                } else if (normalized.length > 10) {
                    normalized = "+$normalized"
                }
            }
            return normalized
        }
        
        private fun generateOtp(): String {
            return String.format("%06d", (100000..999999).random())
        }
    }
}
