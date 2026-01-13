package com.relo.appie.otp

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.data.remote.otp.OtpDeliveryService
import com.relo.appie.data.remote.otp.OtpDeliveryStatus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.*

/**
 * OTP End-to-End Integration Tests
 * 
 * These tests run on a real device/emulator with Firebase.
 * They test the complete OTP flow from request to verification.
 */
@RunWith(AndroidJUnit4::class)
class OtpIntegrationTest {
    
    private lateinit var firestore: FirebaseFirestore
    private lateinit var otpService: OtpDeliveryService
    
    private val testPhoneNumber = "TEST_9876543210"
    
    @Before
    fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        FirebaseApp.initializeApp(context)
        firestore = FirebaseFirestore.getInstance()
        otpService = OtpDeliveryService(firestore)
        
        // Clean up any existing test data
        runBlocking {
            try {
                firestore.collection("otp_requests")
                    .document(testPhoneNumber)
                    .delete()
                    .await()
            } catch (e: Exception) {
                // Ignore if doesn't exist
            }
        }
    }
    
    @After
    fun cleanup() {
        // Clean up test data
        runBlocking {
            try {
                firestore.collection("otp_requests")
                    .document(testPhoneNumber)
                    .delete()
                    .await()
            } catch (e: Exception) {
                // Ignore
            }
        }
    }
    
    // =========================================
    // END-TO-END TESTS
    // =========================================
    
    @Test
    fun test_TC_OTP_01_CompanionRequestsOtp_OtpStoredInFirestore() = runBlocking {
        // Arrange - Companion enters phone number
        
        // Act - Request OTP
        val result = otpService.sendOtp(
            phoneNumber = testPhoneNumber,
            contractorId = "TEST_CONTRACTOR_ID",
            contractorName = "Test Contractor",
            contractorPhone = "+919876543210",
            contractorEmail = "test@example.com",
            workerName = "Test Worker"
        )
        
        // Assert - OTP was generated and stored
        assertEquals(OtpDeliveryStatus.DELIVERED_MANUAL, result.status)
        assertNotNull(result.otp)
        assertEquals(6, result.otp?.length)
        
        // Verify data in Firestore
        val doc = firestore.collection("otp_requests")
            .document(testPhoneNumber)
            .get()
            .await()
        
        assertTrue(doc.exists())
        assertEquals(result.otp, doc.getString("otp"))
        assertEquals("Test Worker", doc.getString("workerName"))
        assertEquals("Test Contractor", doc.getString("contractorName"))
        assertEquals(false, doc.getBoolean("verified"))
    }
    
    @Test
    fun test_TC_OTP_02_UnregisteredPhone_OtpStillGenerated() = runBlocking {
        // This tests that OTP generation works even for first-time requests
        // (actual phone validation is done in WorkerRepository)
        
        val result = otpService.sendOtp(
            phoneNumber = "UNREGISTERED_1234567890",
            contractorId = "TEST_CONTRACTOR_ID",
            contractorName = "Unknown",
            contractorPhone = "",
            contractorEmail = "",
            workerName = "Unknown Worker"
        )
        
        // OTP service generates OTP regardless (validation is upstream)
        assertEquals(OtpDeliveryStatus.DELIVERED_MANUAL, result.status)
        assertNotNull(result.otp)
        
        // Cleanup
        firestore.collection("otp_requests")
            .document("UNREGISTERED_1234567890")
            .delete()
            .await()
    }
    
    @Test
    fun test_TC_OTP_03_CorrectOtp_VerificationSucceeds() = runBlocking {
        // Arrange - First send OTP
        val sendResult = otpService.sendOtp(
            phoneNumber = testPhoneNumber,
            contractorId = "TEST_CONTRACTOR_ID",
            contractorName = "Test Contractor",
            contractorPhone = "+919876543210",
            contractorEmail = "test@example.com",
            workerName = "Test Worker"
        )
        
        val correctOtp = sendResult.otp!!
        
        // Act - Verify with correct OTP
        val verifyResult = otpService.verifyOtp(testPhoneNumber, correctOtp)
        
        // Assert
        assertTrue(verifyResult.success)
        assertEquals("OTP verified successfully!", verifyResult.message)
        
        // Verify marked as verified in Firestore
        val doc = firestore.collection("otp_requests")
            .document(testPhoneNumber)
            .get()
            .await()
        
        assertEquals(true, doc.getBoolean("verified"))
    }
    
    @Test
    fun test_TC_OTP_04_IncorrectOtp_VerificationFails() = runBlocking {
        // Arrange - Send OTP
        otpService.sendOtp(
            phoneNumber = testPhoneNumber,
            contractorId = "TEST_CONTRACTOR_ID",
            contractorName = "Test Contractor",
            contractorPhone = "+919876543210",
            contractorEmail = "test@example.com",
            workerName = "Test Worker"
        )
        
        // Act - Verify with WRONG OTP
        val verifyResult = otpService.verifyOtp(testPhoneNumber, "000000")
        
        // Assert
        assertFalse(verifyResult.success)
        assertTrue(verifyResult.message.contains("Invalid OTP"))
    }
    
    @Test
    fun test_TC_OTP_05_ExpiredOtp_VerificationFails() = runBlocking {
        // Arrange - Create an expired OTP directly in Firestore
        val expiredOtpDoc = hashMapOf(
            "otp" to "123456",
            "phoneNumber" to testPhoneNumber,
            "workerName" to "Test Worker",
            "expiresAt" to System.currentTimeMillis() - 1000, // Already expired
            "createdAt" to System.currentTimeMillis() - 600000, // 10 mins ago
            "verified" to false,
            "attempts" to 0L
        )
        
        firestore.collection("otp_requests")
            .document(testPhoneNumber)
            .set(expiredOtpDoc)
            .await()
        
        // Act - Try to verify expired OTP
        val verifyResult = otpService.verifyOtp(testPhoneNumber, "123456")
        
        // Assert
        assertFalse(verifyResult.success)
        assertTrue(verifyResult.message.contains("expired"))
    }
    
    @Test
    fun test_TC_OTP_06_AlreadyUsedOtp_VerificationFails() = runBlocking {
        // Arrange - Send and verify OTP first
        val sendResult = otpService.sendOtp(
            phoneNumber = testPhoneNumber,
            contractorId = "TEST_CONTRACTOR_ID",
            contractorName = "Test Contractor",
            contractorPhone = "+919876543210",
            contractorEmail = "test@example.com",
            workerName = "Test Worker"
        )
        
        val otp = sendResult.otp!!
        
        // First verification - should succeed
        val firstVerify = otpService.verifyOtp(testPhoneNumber, otp)
        assertTrue(firstVerify.success)
        
        // Act - Try to use same OTP again
        val secondVerify = otpService.verifyOtp(testPhoneNumber, otp)
        
        // Assert - Should fail
        assertFalse(secondVerify.success)
        assertTrue(secondVerify.message.contains("already used"))
    }
    
    @Test
    fun test_TC_OTP_07_MaxAttempts_VerificationBlocked() = runBlocking {
        // Arrange - Create OTP with max attempts reached
        val maxAttemptsDoc = hashMapOf(
            "otp" to "123456",
            "phoneNumber" to testPhoneNumber,
            "workerName" to "Test Worker",
            "expiresAt" to System.currentTimeMillis() + 300000,
            "createdAt" to System.currentTimeMillis(),
            "verified" to false,
            "attempts" to 5L // Max attempts reached
        )
        
        firestore.collection("otp_requests")
            .document(testPhoneNumber)
            .set(maxAttemptsDoc)
            .await()
        
        // Act
        val verifyResult = otpService.verifyOtp(testPhoneNumber, "123456")
        
        // Assert
        assertFalse(verifyResult.success)
        assertTrue(verifyResult.message.contains("Too many attempts"))
    }
    
    @Test
    fun test_TC_OTP_08_NoOtpRequest_VerificationFails() = runBlocking {
        // Arrange - Make sure no OTP exists
        try {
            firestore.collection("otp_requests")
                .document("NONEXISTENT_PHONE")
                .delete()
                .await()
        } catch (e: Exception) { }
        
        // Act
        val verifyResult = otpService.verifyOtp("NONEXISTENT_PHONE", "123456")
        
        // Assert
        assertFalse(verifyResult.success)
        assertTrue(verifyResult.message.contains("No OTP request found"))
    }
    
    @Test
    fun test_TC_OTP_09_OtpIsNumericAndSixDigits() = runBlocking {
        // Run multiple times to ensure OTP format is consistent
        repeat(5) {
            val result = otpService.sendOtp(
                phoneNumber = "${testPhoneNumber}_$it",
                contractorId = "TEST_CONTRACTOR_ID",
                contractorName = "Test",
                contractorPhone = "",
                contractorEmail = "",
                workerName = "Worker $it"
            )
            
            val otp = result.otp!!
            
            // Assert format
            assertEquals(6, otp.length)
            assertTrue(otp.all { char -> char.isDigit() })
            assertTrue(otp.toInt() in 100000..999999)
            
            // Cleanup
            firestore.collection("otp_requests")
                .document("${testPhoneNumber}_$it")
                .delete()
                .await()
        }
    }
}
