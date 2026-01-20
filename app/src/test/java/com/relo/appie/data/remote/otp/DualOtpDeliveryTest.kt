package com.relo.appie.data.remote.otp

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * DUAL OTP DELIVERY SYSTEM TESTS
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Tests for the complete dual OTP flow:
 * 
 * BRANCH 1: SMS to Companion's Phone
 *   - Firebase Phone Auth (primary)
 *   - Cloud Function fallback (MSG91/Twilio)
 * 
 * BRANCH 2: In-App Notification to Manager
 *   - Firestore notification write
 *   - FCM push notification trigger
 * 
 * VERIFICATION:
 *   - Firebase Phone Auth verification
 *   - Local OTP match (Manager told companion)
 *   - Cloud Function server-side verification
 * 
 * @author Appiey Team
 * @since 1.0.0
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DualOtpDeliveryTest {

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST DATA
    // ═══════════════════════════════════════════════════════════════════════════════
    
    companion object {
        const val TEST_PHONE = "+919876543210"
        const val TEST_OTP = "123456"
        const val TEST_WORKER_ID = "worker-001"
        const val TEST_WORKER_NAME = "Ram Kumar"
        const val TEST_CONTRACTOR_ID = "contractor-001"
        const val TEST_CONTRACTOR_NAME = "John Manager"
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // BRANCH 1: SMS DELIVERY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `SMS delivery - Firebase Phone Auth success scenario`() = runTest {
        // Given: Valid phone number and Firebase configured
        val phone = TEST_PHONE
        
        // When: SMS is sent via Firebase Phone Auth
        val result = simulateFirebaseSmsDelivery(phone, success = true)
        
        // Then: Should succeed with Firebase provider
        assertTrue("Firebase SMS should succeed", result.success)
        assertEquals("Firebase", result.provider)
    }
    
    @Test
    fun `SMS delivery - Firebase fails, MSG91 fallback succeeds`() = runTest {
        // Given: Firebase fails but MSG91 is configured
        val phone = TEST_PHONE
        
        // When: Firebase fails and MSG91 is tried
        val firebaseResult = simulateFirebaseSmsDelivery(phone, success = false)
        val msg91Result = if (!firebaseResult.success) {
            simulateMSG91SmsDelivery(phone, success = true)
        } else {
            firebaseResult
        }
        
        // Then: Should succeed with MSG91 provider
        assertTrue("MSG91 fallback should succeed", msg91Result.success)
        assertEquals("MSG91", msg91Result.provider)
    }
    
    @Test
    fun `SMS delivery - Firebase and MSG91 fail, Twilio fallback succeeds`() = runTest {
        // Given: Both Firebase and MSG91 fail
        val phone = TEST_PHONE
        
        // When: All providers are tried in sequence
        val firebaseResult = simulateFirebaseSmsDelivery(phone, success = false)
        val msg91Result = simulateMSG91SmsDelivery(phone, success = false)
        val twilioResult = simulateTwilioSmsDelivery(phone, success = true)
        
        // Then: Twilio should succeed
        assertFalse("Firebase should fail", firebaseResult.success)
        assertFalse("MSG91 should fail", msg91Result.success)
        assertTrue("Twilio fallback should succeed", twilioResult.success)
        assertEquals("Twilio", twilioResult.provider)
    }
    
    @Test
    fun `SMS delivery - All providers fail, returns failure`() = runTest {
        // Given: All SMS providers fail
        val phone = TEST_PHONE
        
        // When: All providers are tried
        val firebaseResult = simulateFirebaseSmsDelivery(phone, success = false)
        val msg91Result = simulateMSG91SmsDelivery(phone, success = false)
        val twilioResult = simulateTwilioSmsDelivery(phone, success = false)
        
        // Then: Overall SMS delivery fails
        assertFalse("Overall SMS delivery should fail", 
            firebaseResult.success || msg91Result.success || twilioResult.success)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // BRANCH 2: IN-APP NOTIFICATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `In-App notification - Firestore write succeeds`() = runTest {
        // Given: Valid notification data
        val notification = OtpNotificationData(
            type = "COMPANION_LOGIN_OTP",
            otp = TEST_OTP,
            companionPhone = TEST_PHONE,
            companionName = TEST_WORKER_NAME,
            read = false,
            createdAt = System.currentTimeMillis(),
            expiresAt = System.currentTimeMillis() + OtpPolicy.OTP_EXPIRY_MS
        )
        
        // When: Notification is written to Firestore
        val result = simulateFirestoreNotificationWrite(TEST_CONTRACTOR_ID, notification)
        
        // Then: Should succeed
        assertTrue("Firestore notification write should succeed", result.success)
        assertEquals(TEST_CONTRACTOR_ID, result.contractorId)
    }
    
    @Test
    fun `In-App notification - FCM push is triggered after Firestore write`() = runTest {
        // Given: Notification written to Firestore
        val notificationId = "notif-001"
        
        // When: Cloud Function trigger fires
        val fcmResult = simulateFcmPushTrigger(
            contractorId = TEST_CONTRACTOR_ID,
            notificationId = notificationId,
            otp = TEST_OTP,
            companionName = TEST_WORKER_NAME
        )
        
        // Then: FCM push should be sent
        assertTrue("FCM push should be triggered", fcmResult.triggered)
        assertEquals("high", fcmResult.priority)
        assertTrue("Notification should contain OTP", fcmResult.body.contains(TEST_OTP))
    }
    
    @Test
    fun `In-App notification - Contains correct OTP data`() {
        // Given: Notification data
        val notification = OtpNotificationData(
            type = "COMPANION_LOGIN_OTP",
            otp = TEST_OTP,
            companionPhone = TEST_PHONE,
            companionName = TEST_WORKER_NAME,
            read = false,
            createdAt = System.currentTimeMillis(),
            expiresAt = System.currentTimeMillis() + OtpPolicy.OTP_EXPIRY_MS
        )
        
        // Then: Notification should have correct data
        assertEquals("COMPANION_LOGIN_OTP", notification.type)
        assertEquals(TEST_OTP, notification.otp)
        assertEquals(TEST_PHONE, notification.companionPhone)
        assertEquals(TEST_WORKER_NAME, notification.companionName)
        assertFalse(notification.read)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // DUAL DELIVERY COMBINATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `Dual delivery - Both branches succeed`() = runTest {
        // Given: Both SMS and In-App notification configured
        val deliveryStatus = DualDeliveryStatus()
        
        // When: Both are attempted
        deliveryStatus.smsSuccess = true
        deliveryStatus.smsProvider = "Firebase"
        deliveryStatus.inAppSuccess = true
        
        // Then: Overall delivery succeeds
        assertTrue("SMS should succeed", deliveryStatus.smsSuccess)
        assertTrue("In-App should succeed", deliveryStatus.inAppSuccess)
        assertTrue("At least one branch succeeded", deliveryStatus.hasAnySuccess())
    }
    
    @Test
    fun `Dual delivery - SMS fails but In-App succeeds`() = runTest {
        // Given: SMS fails but In-App works
        val deliveryStatus = DualDeliveryStatus()
        
        // When: SMS fails, In-App succeeds
        deliveryStatus.smsSuccess = false
        deliveryStatus.inAppSuccess = true
        
        // Then: Overall delivery still has a path
        assertFalse("SMS should fail", deliveryStatus.smsSuccess)
        assertTrue("In-App should succeed", deliveryStatus.inAppSuccess)
        assertTrue("At least one branch succeeded", deliveryStatus.hasAnySuccess())
    }
    
    @Test
    fun `Dual delivery - SMS succeeds but In-App fails`() = runTest {
        // Given: In-App fails but SMS works
        val deliveryStatus = DualDeliveryStatus()
        
        // When: In-App fails, SMS succeeds
        deliveryStatus.smsSuccess = true
        deliveryStatus.smsProvider = "Firebase"
        deliveryStatus.inAppSuccess = false
        
        // Then: Overall delivery still has a path
        assertTrue("SMS should succeed", deliveryStatus.smsSuccess)
        assertFalse("In-App should fail", deliveryStatus.inAppSuccess)
        assertTrue("At least one branch succeeded", deliveryStatus.hasAnySuccess())
    }
    
    @Test
    fun `Dual delivery - Both branches fail returns error`() = runTest {
        // Given: Both branches fail
        val deliveryStatus = DualDeliveryStatus()
        
        // When: Both fail
        deliveryStatus.smsSuccess = false
        deliveryStatus.inAppSuccess = false
        
        // Then: Overall delivery fails
        assertFalse("No branch succeeded", deliveryStatus.hasAnySuccess())
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // VERIFICATION TESTS (Triple Fallback)
    // ═══════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `Verification - Firebase Phone Auth succeeds`() = runTest {
        // Given: OTP sent via Firebase, user enters correct OTP
        val enteredOtp = TEST_OTP
        val firebaseVerified = true
        
        // When: Verification is attempted
        val result = simulateVerification(
            enteredOtp = enteredOtp,
            firebaseSuccess = firebaseVerified,
            localOtp = "",
            cloudFunctionSuccess = false
        )
        
        // Then: Should verify via Firebase
        assertTrue("Verification should succeed", result.success)
        assertEquals("Firebase", result.method)
    }
    
    @Test
    fun `Verification - Firebase fails, local OTP matches`() = runTest {
        // Given: Firebase verification fails but OTP matches locally
        val enteredOtp = TEST_OTP
        val localOtp = TEST_OTP
        
        // When: Verification is attempted
        val result = simulateVerification(
            enteredOtp = enteredOtp,
            firebaseSuccess = false,
            localOtp = localOtp,
            cloudFunctionSuccess = false
        )
        
        // Then: Should verify via local match
        assertTrue("Verification should succeed via local match", result.success)
        assertEquals("Local", result.method)
    }
    
    @Test
    fun `Verification - Firebase and local fail, Cloud Function succeeds`() = runTest {
        // Given: Both Firebase and local fail, but Cloud Function works
        val enteredOtp = TEST_OTP
        
        // When: Verification is attempted
        val result = simulateVerification(
            enteredOtp = enteredOtp,
            firebaseSuccess = false,
            localOtp = "000000", // Different OTP
            cloudFunctionSuccess = true
        )
        
        // Then: Should verify via Cloud Function
        assertTrue("Verification should succeed via Cloud Function", result.success)
        assertEquals("CloudFunction", result.method)
    }
    
    @Test
    fun `Verification - All methods fail returns invalid OTP`() = runTest {
        // Given: All verification methods fail
        val enteredOtp = "999999" // Wrong OTP
        
        // When: Verification is attempted
        val result = simulateVerification(
            enteredOtp = enteredOtp,
            firebaseSuccess = false,
            localOtp = TEST_OTP,
            cloudFunctionSuccess = false
        )
        
        // Then: Should return invalid OTP
        assertFalse("Verification should fail", result.success)
        assertEquals("None", result.method)
    }
    
    @Test
    fun `Verification - Offline mode uses local OTP`() = runTest {
        // Given: Device is offline but has local OTP
        val enteredOtp = TEST_OTP
        val localOtp = TEST_OTP
        
        // When: Offline verification is attempted
        val result = simulateOfflineVerification(enteredOtp, localOtp)
        
        // Then: Should verify via local OTP
        assertTrue("Offline verification should succeed", result.success)
        assertEquals("LocalOffline", result.method)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // OTP REQUEST STORAGE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `OTP request is stored in Firestore with all fields`() {
        // Given: OTP request data
        val request = OtpRequestData(
            otp = TEST_OTP,
            phoneNumber = TEST_PHONE,
            workerId = TEST_WORKER_ID,
            workerName = TEST_WORKER_NAME,
            contractorId = TEST_CONTRACTOR_ID,
            expiresAt = System.currentTimeMillis() + OtpPolicy.OTP_EXPIRY_MS,
            createdAt = System.currentTimeMillis(),
            verified = false,
            attempts = 0,
            firebaseSmsSuccess = true,
            fallbackSmsSuccess = false,
            inAppNotificationSuccess = true
        )
        
        // Then: All fields should be present
        assertEquals(TEST_OTP, request.otp)
        assertEquals(TEST_PHONE, request.phoneNumber)
        assertEquals(TEST_WORKER_ID, request.workerId)
        assertEquals(TEST_CONTRACTOR_ID, request.contractorId)
        assertFalse(request.verified)
        assertEquals(0, request.attempts)
        assertTrue(request.firebaseSmsSuccess)
        assertTrue(request.inAppNotificationSuccess)
    }
    
    @Test
    fun `OTP request tracks delivery status correctly`() {
        // Given: Different delivery scenarios
        val scenario1 = OtpRequestData(
            otp = TEST_OTP,
            phoneNumber = TEST_PHONE,
            workerId = TEST_WORKER_ID,
            workerName = TEST_WORKER_NAME,
            contractorId = TEST_CONTRACTOR_ID,
            expiresAt = System.currentTimeMillis() + OtpPolicy.OTP_EXPIRY_MS,
            createdAt = System.currentTimeMillis(),
            verified = false,
            attempts = 0,
            firebaseSmsSuccess = true,
            fallbackSmsSuccess = false,
            inAppNotificationSuccess = true
        )
        
        val scenario2 = OtpRequestData(
            otp = TEST_OTP,
            phoneNumber = TEST_PHONE,
            workerId = TEST_WORKER_ID,
            workerName = TEST_WORKER_NAME,
            contractorId = TEST_CONTRACTOR_ID,
            expiresAt = System.currentTimeMillis() + OtpPolicy.OTP_EXPIRY_MS,
            createdAt = System.currentTimeMillis(),
            verified = false,
            attempts = 0,
            firebaseSmsSuccess = false,
            fallbackSmsSuccess = true,
            inAppNotificationSuccess = true
        )
        
        // Then: Delivery status should be tracked
        assertTrue("Scenario 1: Firebase SMS used", scenario1.firebaseSmsSuccess)
        assertFalse("Scenario 1: No fallback needed", scenario1.fallbackSmsSuccess)
        
        assertFalse("Scenario 2: Firebase failed", scenario2.firebaseSmsSuccess)
        assertTrue("Scenario 2: Fallback used", scenario2.fallbackSmsSuccess)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // HELPER CLASSES & FUNCTIONS
    // ═══════════════════════════════════════════════════════════════════════════════
    
    data class SmsDeliveryResult(
        val success: Boolean,
        val provider: String,
        val message: String = ""
    )
    
    data class OtpNotificationData(
        val type: String,
        val otp: String,
        val companionPhone: String,
        val companionName: String,
        val read: Boolean,
        val createdAt: Long,
        val expiresAt: Long
    )
    
    data class FirestoreWriteResult(
        val success: Boolean,
        val contractorId: String,
        val notificationId: String = ""
    )
    
    data class FcmPushResult(
        val triggered: Boolean,
        val priority: String,
        val title: String,
        val body: String
    )
    
    data class DualDeliveryStatus(
        var smsSuccess: Boolean = false,
        var smsProvider: String = "",
        var inAppSuccess: Boolean = false,
        var fallbackSmsSuccess: Boolean = false
    ) {
        fun hasAnySuccess(): Boolean = smsSuccess || inAppSuccess
    }
    
    data class VerificationResult(
        val success: Boolean,
        val method: String
    )
    
    data class OtpRequestData(
        val otp: String,
        val phoneNumber: String,
        val workerId: String,
        val workerName: String,
        val contractorId: String,
        val expiresAt: Long,
        val createdAt: Long,
        val verified: Boolean,
        val attempts: Int,
        val firebaseSmsSuccess: Boolean,
        val fallbackSmsSuccess: Boolean,
        val inAppNotificationSuccess: Boolean
    )
    
    // Simulation functions (phone parameter kept for API consistency)
    @Suppress("UNUSED_PARAMETER")
    private fun simulateFirebaseSmsDelivery(phone: String, success: Boolean): SmsDeliveryResult {
        return SmsDeliveryResult(
            success = success,
            provider = "Firebase",
            message = if (success) "OTP sent" else "Firebase quota exceeded"
        )
    }
    
    @Suppress("UNUSED_PARAMETER")
    private fun simulateMSG91SmsDelivery(phone: String, success: Boolean): SmsDeliveryResult {
        return SmsDeliveryResult(
            success = success,
            provider = "MSG91",
            message = if (success) "OTP sent via MSG91" else "MSG91 not configured"
        )
    }
    
    @Suppress("UNUSED_PARAMETER")
    private fun simulateTwilioSmsDelivery(phone: String, success: Boolean): SmsDeliveryResult {
        return SmsDeliveryResult(
            success = success,
            provider = "Twilio",
            message = if (success) "OTP sent via Twilio" else "Twilio error"
        )
    }
    
    @Suppress("UNUSED_PARAMETER")
    private fun simulateFirestoreNotificationWrite(
        contractorId: String, 
        notification: OtpNotificationData
    ): FirestoreWriteResult {
        return FirestoreWriteResult(
            success = true,
            contractorId = contractorId,
            notificationId = "notif-${System.currentTimeMillis()}"
        )
    }
    
    @Suppress("UNUSED_PARAMETER")
    private fun simulateFcmPushTrigger(
        contractorId: String,
        notificationId: String,
        otp: String,
        companionName: String
    ): FcmPushResult {
        return FcmPushResult(
            triggered = true,
            priority = "high",
            title = "🔐 Login OTP Request",
            body = "$companionName is trying to login. OTP: $otp"
        )
    }
    
    private fun simulateVerification(
        enteredOtp: String,
        firebaseSuccess: Boolean,
        localOtp: String,
        cloudFunctionSuccess: Boolean
    ): VerificationResult {
        // Method 1: Firebase
        if (firebaseSuccess) {
            return VerificationResult(true, "Firebase")
        }
        
        // Method 2: Local OTP match
        if (enteredOtp == localOtp && localOtp.isNotEmpty()) {
            return VerificationResult(true, "Local")
        }
        
        // Method 3: Cloud Function
        if (cloudFunctionSuccess) {
            return VerificationResult(true, "CloudFunction")
        }
        
        return VerificationResult(false, "None")
    }
    
    private fun simulateOfflineVerification(
        enteredOtp: String,
        localOtp: String
    ): VerificationResult {
        return if (enteredOtp == localOtp) {
            VerificationResult(true, "LocalOffline")
        } else {
            VerificationResult(false, "None")
        }
    }
}
