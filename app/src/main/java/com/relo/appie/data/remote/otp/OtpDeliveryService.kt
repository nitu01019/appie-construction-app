package com.relo.appie.data.remote.otp

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Simple OTP Service - Stores OTP in Firestore
 * 
 * Flow:
 * 1. Companion requests OTP
 * 2. OTP stored in Firestore under contractor's pending_otp collection
 * 3. Contractor sees OTP notification in their app
 * 4. Contractor tells OTP to companion
 * 5. Companion logs in
 */
@Singleton
class OtpDeliveryService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    
    companion object {
        private const val TAG = "OTP_SERVICE"
        private const val OTP_EXPIRY_MS = 5 * 60 * 1000L // 5 minutes
    }
    
    /**
     * Send OTP - Stores in Firestore for contractor to see
     * Added timeout to prevent hanging on slow network
     */
    suspend fun sendOtp(
        phoneNumber: String,
        contractorId: String,
        contractorName: String,
        contractorPhone: String,
        contractorEmail: String,
        workerName: String
    ): OtpDeliveryResult = withContext(Dispatchers.IO) {
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "OTP Request: $workerName ($phoneNumber)")
        Log.d(TAG, "═══════════════════════════════════════")
        
        try {
            // Generate OTP
            val otp = String.format("%06d", Random.nextInt(100000, 999999))
            val expiresAt = System.currentTimeMillis() + OTP_EXPIRY_MS
            
            // Store in otp_requests collection (indexed by phone)
            val otpDoc = hashMapOf(
                "otp" to otp,
                "phoneNumber" to phoneNumber,
                "workerName" to workerName,
                "contractorPhone" to contractorPhone,
                "contractorEmail" to contractorEmail,
                "contractorName" to contractorName,
                "expiresAt" to expiresAt,
                "createdAt" to System.currentTimeMillis(),
                "verified" to false,
                "attempts" to 0
            )
            
            Log.d(TAG, "📝 Storing OTP in Firestore...")
            
            // Store by phone number for easy lookup (with 10 second timeout)
            kotlinx.coroutines.withTimeout(10000L) {
                firestore.collection("otp_requests")
                    .document(phoneNumber)
                    .set(otpDoc)
                    .await()
            }
            
            Log.d(TAG, "✅ OTP stored successfully")
                
            // ====================================================================================
            // ====================================================================================
            // REALTIME NOTIFICATION TRIGGER (AJAX STYLE)
            // ====================================================================================
            try {
                if (contractorId.isNotEmpty()) {
                    // Write to the Contractor's dedicated notification stream
                    val notification = hashMapOf(
                        "type" to "LOGIN_REQUEST",
                        "title" to "Login Request",
                        "message" to "$workerName is requesting to login.",
                        "read" to false,
                        "timestamp" to com.google.firebase.Timestamp.now(),
                        "actionPayload" to hashMapOf(
                            "phoneNumber" to phoneNumber,
                            "otp" to otp,
                            "workerName" to workerName
                        )
                    )
                    
                    firestore.collection("users")
                        .document(contractorId)
                        .collection("notifications")
                        .add(notification)
                    // We don't need to await() for notification - fire and forget to reduce latency
                        
                    Log.d(TAG, "✓ Realtime notification sent to Contractor: $contractorId")
                } else {
                     Log.w(TAG, "No contractorId provided for notification")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to trigger notification: ${e.message}")
                // Non-critical failure
            }
            
            Log.d(TAG, "✓ OTP stored: $otp for $workerName")
            Log.d(TAG, "✓ Contractor will see notification: $contractorName")
            
            return@withContext OtpDeliveryResult(
                status = OtpDeliveryStatus.DELIVERED_MANUAL,
                message = "OTP sent to your contractor ($contractorName). They will see it in their app.",
                otp = otp
            )
            
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Log.e(TAG, "❌ Timeout: Firestore operation took too long")
            return@withContext OtpDeliveryResult(
                status = OtpDeliveryStatus.FAILED,
                message = "Network timeout. Please check your internet connection and try again."
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error: ${e.message}")
            return@withContext OtpDeliveryResult(
                status = OtpDeliveryStatus.FAILED,
                message = "Failed to send OTP: ${e.message}"
            )
        }
    }
    
    /**
     * Verify OTP
     */
    suspend fun verifyOtp(phoneNumber: String, enteredOtp: String): OtpVerifyResult = withContext(Dispatchers.IO) {
        try {
            val doc = firestore.collection("otp_requests")
                .document(phoneNumber)
                .get()
                .await()
            
            if (!doc.exists()) {
                return@withContext OtpVerifyResult(false, "No OTP request found. Please request a new OTP.")
            }
            
            val storedOtp = doc.getString("otp") ?: ""
            val expiresAt = doc.getLong("expiresAt") ?: 0
            val verified = doc.getBoolean("verified") ?: false
            val attempts = (doc.getLong("attempts") ?: 0) + 1
            
            // Update attempts
            firestore.collection("otp_requests")
                .document(phoneNumber)
                .update("attempts", attempts)
                .await()
            
            if (verified) {
                return@withContext OtpVerifyResult(false, "OTP already used. Please request a new OTP.")
            }
            
            if (System.currentTimeMillis() > expiresAt) {
                return@withContext OtpVerifyResult(false, "OTP expired. Please request a new OTP.")
            }
            
            if (attempts > 5) {
                return@withContext OtpVerifyResult(false, "Too many attempts. Please request a new OTP.")
            }
            
            if (storedOtp == enteredOtp) {
                // Mark as verified
                firestore.collection("otp_requests")
                    .document(phoneNumber)
                    .update("verified", true)
                    .await()
                
                return@withContext OtpVerifyResult(true, "OTP verified successfully!")
            } else {
                return@withContext OtpVerifyResult(false, "Invalid OTP. ${5 - attempts} attempts remaining.")
            }
            
        } catch (e: Exception) {
            return@withContext OtpVerifyResult(false, "Verification failed: ${e.message}")
        }
    }
}

data class OtpDeliveryResult(
    val status: OtpDeliveryStatus,
    val message: String,
    val otp: String? = null
)

enum class OtpDeliveryStatus {
    DELIVERED_SMS,
    DELIVERED_EMAIL,
    DELIVERED_MANUAL,
    FAILED,
    RATE_LIMITED
}

data class OtpVerifyResult(
    val success: Boolean,
    val message: String
)
