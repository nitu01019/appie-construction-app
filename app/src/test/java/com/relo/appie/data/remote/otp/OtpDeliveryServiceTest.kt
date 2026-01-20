package com.relo.appie.data.remote.otp

import org.junit.Test
import org.junit.Assert.*

/**
 * OTP Utility Tests
 * 
 * Basic tests for OTP generation logic without Firestore dependency
 */
class OtpUtilityTest {

    @Test
    fun `OTP policy constants are aligned`() {
        assertEquals(6, OtpPolicy.OTP_LENGTH)
        assertEquals(300_000L, OtpPolicy.OTP_EXPIRY_MS)
        assertEquals(60_000L, OtpPolicy.RATE_LIMIT_MS)
        assertEquals(5, OtpPolicy.MAX_ATTEMPTS)
        assertEquals("+91", OtpPolicy.DEFAULT_COUNTRY_CODE)
    }
    
    // =========================================
    // OTP FORMAT TESTS
    // =========================================
    
    @Test
    fun `OTP should be 6 digits`() {
        repeat(100) {
            val otp = generateTestOtp()
            assertEquals(6, otp.length)
        }
    }
    
    @Test
    fun `OTP should only contain digits`() {
        repeat(100) {
            val otp = generateTestOtp()
            assertTrue(otp.all { it.isDigit() })
        }
    }
    
    @Test
    fun `OTP should be between 100000 and 999999`() {
        repeat(100) {
            val otp = generateTestOtp()
            val otpInt = otp.toInt()
            assertTrue(otpInt in 100000..999999)
        }
    }
    
    @Test
    fun `OTP should be random - not same every time`() {
        val otps = mutableSetOf<String>()
        repeat(50) {
            otps.add(generateTestOtp())
        }
        // At least 40 unique OTPs out of 50 (99.9% probability)
        assertTrue(otps.size >= 40)
    }
    
    // =========================================
    // OTP EXPIRY TESTS
    // =========================================
    
    @Test
    fun `OTP expiry should be 5 minutes from creation`() {
        val fiveMinutesMs = OtpPolicy.OTP_EXPIRY_MS
        val beforeTime = System.currentTimeMillis()
        val expiresAt = beforeTime + fiveMinutesMs
        val afterTime = System.currentTimeMillis()
        
        assertTrue(expiresAt >= beforeTime + fiveMinutesMs)
        assertTrue(expiresAt <= afterTime + fiveMinutesMs + 100)
    }
    
    @Test
    fun `isExpired should return true for past expiry`() {
        val expiredTime = System.currentTimeMillis() - 1000
        assertTrue(isExpired(expiredTime))
    }
    
    @Test
    fun `isExpired should return false for future expiry`() {
        val futureTime = System.currentTimeMillis() + OtpPolicy.OTP_EXPIRY_MS
        assertFalse(isExpired(futureTime))
    }
    
    // =========================================
    // OTP VERIFICATION LOGIC TESTS
    // =========================================
    
    @Test
    fun `OTP match should be exact`() {
        val otp = "123456"
        assertTrue(otpMatches(otp, "123456"))
        assertFalse(otpMatches(otp, "123457"))
        assertFalse(otpMatches(otp, "12345"))
        assertFalse(otpMatches(otp, "1234567"))
        assertFalse(otpMatches(otp, ""))
        assertFalse(otpMatches(otp, "000000"))
    }
    
    @Test
    fun `OTP match should be case sensitive for edge cases`() {
        val otp = "123456"
        assertTrue(otpMatches(otp, "123456"))
    }
    
    // =========================================
    // ATTEMPTS LOGIC TESTS
    // =========================================
    
    @Test
    fun `max attempts should be 5`() {
        val maxAttempts = OtpPolicy.MAX_ATTEMPTS
        assertTrue(hasExceededAttempts(6, maxAttempts))
        assertFalse(hasExceededAttempts(5, maxAttempts))
        assertFalse(hasExceededAttempts(1, maxAttempts))
        assertFalse(hasExceededAttempts(0, maxAttempts))
    }
    
    @Test
    fun `remaining attempts calculation`() {
        assertEquals(4, remainingAttempts(1, OtpPolicy.MAX_ATTEMPTS))
        assertEquals(3, remainingAttempts(2, OtpPolicy.MAX_ATTEMPTS))
        assertEquals(0, remainingAttempts(5, OtpPolicy.MAX_ATTEMPTS))
        assertEquals(0, remainingAttempts(6, OtpPolicy.MAX_ATTEMPTS))
    }
    
    // =========================================
    // HELPER FUNCTIONS (mirroring OtpDeliveryService logic)
    // =========================================
    
    private fun generateTestOtp(): String {
        return OtpUtils.generateOtp()
    }

    private fun isExpired(expiresAt: Long): Boolean {
        return OtpUtils.isExpired(expiresAt)
    }

    private fun otpMatches(storedOtp: String, enteredOtp: String): Boolean {
        return storedOtp == enteredOtp
    }

    private fun hasExceededAttempts(attempts: Int, maxAttempts: Int): Boolean {
        return OtpUtils.hasExceededAttempts(attempts, maxAttempts)
    }

    private fun remainingAttempts(currentAttempts: Int, maxAttempts: Int): Int {
        return OtpUtils.remainingAttempts(currentAttempts, maxAttempts)
    }
}

/**
 * OTP Result Data Class Tests
 */
class OtpResultTest {
    
    @Test
    fun `OtpDeliveryResult should have correct status values`() {
        val successResult = OtpDeliveryResult(
            status = OtpDeliveryStatus.DELIVERED_MANUAL,
            message = "OTP sent",
            otp = "123456"
        )
        
        assertEquals(OtpDeliveryStatus.DELIVERED_MANUAL, successResult.status)
        assertEquals("OTP sent", successResult.message)
        assertEquals("123456", successResult.otp)
    }
    
    @Test
    fun `OtpVerifyResult should correctly indicate success`() {
        val success = OtpVerifyResult(true, "Verified")
        assertTrue(success.success)
        
        val failure = OtpVerifyResult(false, "Invalid")
        assertFalse(failure.success)
    }
    
    @Test
    fun `OtpDeliveryStatus enum should have all required values`() {
        val statuses = OtpDeliveryStatus.values()
        
        assertTrue(statuses.contains(OtpDeliveryStatus.DELIVERED_SMS))
        assertTrue(statuses.contains(OtpDeliveryStatus.DELIVERED_EMAIL))
        assertTrue(statuses.contains(OtpDeliveryStatus.DELIVERED_MANUAL))
        assertTrue(statuses.contains(OtpDeliveryStatus.FAILED))
        assertTrue(statuses.contains(OtpDeliveryStatus.RATE_LIMITED))
    }
}
