package com.relo.appie.data.remote.firebase

import android.app.Activity
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firebase Phone Authentication Service
 * Handles REAL SMS OTP delivery via Firebase
 * 
 * This is the industry-standard method for phone OTP in Android apps:
 * - Firebase handles SMS delivery globally
 * - Automatic phone number formatting
 * - Rate limiting built-in
 * - Works without app reinstall
 */
@Singleton
class FirebasePhoneAuthService @Inject constructor(
    private val firebaseAuth: FirebaseAuth
) {
    
    // Store verification ID for OTP verification
    private var storedVerificationId: String? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null
    
    /**
     * Send OTP to phone number via Firebase SMS
     * 
     * @param phoneNumber Phone number with country code (e.g., +919876543210)
     * @param activity Required for reCAPTCHA verification
     * @param forceResend If true, forces resend even if previous OTP not expired
     */
    fun sendOtp(
        phoneNumber: String,
        activity: Activity,
        forceResend: Boolean = false
    ): Flow<PhoneAuthResult> = callbackFlow {
        
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                // Auto-verification (e.g., Google Play services detected OTP)
                trySend(PhoneAuthResult.AutoVerified(credential))
            }
            
            override fun onVerificationFailed(e: FirebaseException) {
                // OTP sending failed
                val errorMessage = when {
                    e.message?.contains("quota") == true -> "Too many requests. Please try again later."
                    e.message?.contains("invalid") == true -> "Invalid phone number format."
                    e.message?.contains("blocked") == true -> "This device is blocked. Contact support."
                    else -> e.message ?: "Failed to send OTP"
                }
                trySend(PhoneAuthResult.Failed(errorMessage))
            }
            
            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                // OTP sent successfully
                storedVerificationId = verificationId
                resendToken = token
                trySend(PhoneAuthResult.CodeSent(verificationId))
            }
            
            override fun onCodeAutoRetrievalTimeOut(verificationId: String) {
                // Auto-retrieval timeout (user needs to manually enter OTP)
                trySend(PhoneAuthResult.Timeout)
            }
        }
        
        // Build phone auth options
        val optionsBuilder = PhoneAuthOptions.newBuilder(firebaseAuth)
            .setPhoneNumber(phoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        
        // Add resend token if forcing resend
        if (forceResend && resendToken != null) {
            optionsBuilder.setForceResendingToken(resendToken!!)
        }
        
        // Start verification
        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
        
        awaitClose { /* Cleanup if needed */ }
    }
    
    /**
     * Verify OTP code entered by user
     * 
     * @param otp 6-digit OTP code
     * @return PhoneAuthCredential for signing in
     */
    fun verifyOtp(otp: String): PhoneAuthResult {
        val verificationId = storedVerificationId
        
        if (verificationId == null) {
            return PhoneAuthResult.Failed("No verification in progress. Please request OTP again.")
        }
        
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, otp)
            PhoneAuthResult.CredentialReady(credential)
        } catch (e: Exception) {
            PhoneAuthResult.Failed(e.message ?: "Invalid OTP")
        }
    }
    
    /**
     * Sign in with phone credential
     */
    suspend fun signInWithCredential(credential: PhoneAuthCredential): Flow<SignInResult> = callbackFlow {
        firebaseAuth.signInWithCredential(credential)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = task.result?.user
                    trySend(SignInResult.Success(user?.uid ?: "", user?.phoneNumber ?: ""))
                } else {
                    trySend(SignInResult.Failed(task.exception?.message ?: "Sign in failed"))
                }
            }
        
        awaitClose { }
    }
    
    /**
     * Clear stored verification state
     */
    fun clearState() {
        storedVerificationId = null
        resendToken = null
    }
}

/**
 * Phone Auth Result states
 */
sealed class PhoneAuthResult {
    data class CodeSent(val verificationId: String) : PhoneAuthResult()
    data class AutoVerified(val credential: PhoneAuthCredential) : PhoneAuthResult()
    data class CredentialReady(val credential: PhoneAuthCredential) : PhoneAuthResult()
    data class Failed(val message: String) : PhoneAuthResult()
    object Timeout : PhoneAuthResult()
}

/**
 * Sign In Result states
 */
sealed class SignInResult {
    data class Success(val userId: String, val phoneNumber: String) : SignInResult()
    data class Failed(val message: String) : SignInResult()
}
