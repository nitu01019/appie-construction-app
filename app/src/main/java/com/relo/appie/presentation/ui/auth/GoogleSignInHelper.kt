package com.relo.appie.presentation.ui.auth

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.BeginSignInRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.SignInClient
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.relo.appie.BuildConfig
import kotlinx.coroutines.tasks.await

/**
 * Google Sign-In Helper using One Tap Sign-In
 * 
 * SECURITY: OAuth Client ID is loaded from BuildConfig (set in local.properties)
 * Backend devs: Add GOOGLE_WEB_CLIENT_ID=your_client_id to local.properties
 */
class GoogleSignInHelper(private val context: Context) {
    
    private val oneTapClient: SignInClient = Identity.getSignInClient(context)
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    
    // SECURITY FIX: Load Web Client ID from BuildConfig instead of hardcoding
    private val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
    
    /**
     * Build sign-in request
     */
    private fun buildSignInRequest(): BeginSignInRequest {
        return BeginSignInRequest.builder()
            .setGoogleIdTokenRequestOptions(
                BeginSignInRequest.GoogleIdTokenRequestOptions.builder()
                    .setSupported(true)
                    .setServerClientId(webClientId)
                    .setFilterByAuthorizedAccounts(false)
                    .build()
            )
            .setAutoSelectEnabled(true)
            .build()
    }
    
    /**
     * Start Google Sign-In flow
     */
    suspend fun signIn(): IntentSender? {
        return try {
            val result = oneTapClient.beginSignIn(buildSignInRequest()).await()
            result.pendingIntent.intentSender
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    /**
     * Handle sign-in result from activity result
     */
    suspend fun handleSignInResult(intent: Intent): Result<com.google.firebase.auth.FirebaseUser> {
        return try {
            val credential = oneTapClient.getSignInCredentialFromIntent(intent)
            val idToken = credential.googleIdToken
            
            if (idToken != null) {
                val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                Result.success(authResult.user!!)
            } else {
                Result.failure(Exception("No ID token found"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }
    
    /**
     * Sign out
     */
    suspend fun signOut() {
        try {
            oneTapClient.signOut().await()
            auth.signOut()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
