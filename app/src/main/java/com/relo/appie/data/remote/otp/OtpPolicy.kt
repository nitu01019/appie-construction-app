package com.relo.appie.data.remote.otp

import kotlin.random.Random

/**
 * Shared OTP policy and utilities.
 * Centralizes rules so services/tests stay consistent.
 */
object OtpPolicy {
    const val OTP_LENGTH = 6
    const val OTP_EXPIRY_MS = 5 * 60 * 1000L
    const val RATE_LIMIT_MS = 60_000L
    const val MAX_ATTEMPTS = 5
    const val DEFAULT_COUNTRY_CODE = "+91"
}

object OtpUtils {
    fun generateOtp(random: Random = Random.Default): String {
        // Upper bound is exclusive so use 1_000_000 to include 999999
        val min = 100_000
        val maxExclusive = 1_000_000
        return String.format("%0${OtpPolicy.OTP_LENGTH}d", random.nextInt(min, maxExclusive))
    }

    fun isOtpFormatValid(otp: String): Boolean {
        return otp.length == OtpPolicy.OTP_LENGTH && otp.all { it.isDigit() }
    }

    fun isExpired(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return nowMillis > expiresAtMillis
    }

    fun normalizePhoneNumber(phone: String, defaultCountryCode: String = OtpPolicy.DEFAULT_COUNTRY_CODE): String {
        var normalized = phone.replace(Regex("[\\s-()]"), "")

        if (!normalized.startsWith("+") && normalized.length > 10) {
            normalized = "+$normalized"
        }

        if (!normalized.startsWith("+") && normalized.length == 10) {
            normalized = "$defaultCountryCode$normalized"
        }

        return normalized
    }

    fun hasExceededAttempts(attempts: Int, maxAttempts: Int = OtpPolicy.MAX_ATTEMPTS): Boolean {
        return attempts > maxAttempts
    }

    fun remainingAttempts(attempts: Int, maxAttempts: Int = OtpPolicy.MAX_ATTEMPTS): Int {
        return (maxAttempts - attempts).coerceAtLeast(0)
    }

    fun mapFirebaseErrorToUserMessage(firebaseError: String): String {
        return when {
            firebaseError.contains("expired", ignoreCase = true) ->
                "OTP has expired. Please request a new one."
            firebaseError.contains("invalid", ignoreCase = true) ->
                "Invalid OTP. Please check and try again."
            firebaseError.contains("too-many", ignoreCase = true) ->
                "Too many attempts. Please wait and try again."
            else -> "Invalid OTP. Please try again."
        }
    }
}
