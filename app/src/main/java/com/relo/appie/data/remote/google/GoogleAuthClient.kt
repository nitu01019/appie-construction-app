package com.relo.appie.data.remote.google

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.relo.appie.BuildConfig
import com.relo.appie.util.Resource
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * GoogleAuthClient - Handles Google Sign-In using Credential Manager
 * 
 * OPTIMIZED FOR SPEED:
 * - Pre-caches CredentialManager and GetCredentialRequest
 * - Request is built once and reused
 * - No redundant initialization on each sign-in
 * 
 * SECURITY: OAuth Client ID is loaded from BuildConfig (set in local.properties)
 * Backend devs: Add GOOGLE_WEB_CLIENT_ID=your_client_id to local.properties
 */
@Singleton
class GoogleAuthClient @Inject constructor(
    @ApplicationContext private val appContext: Context
) {
    companion object {
        private const val TAG = "GoogleAuthClient"
    }
    
    // Pre-initialize CredentialManager once (expensive operation)
    private val credentialManager: CredentialManager by lazy {
        Log.d(TAG, "Initializing CredentialManager...")
        CredentialManager.create(appContext)
    }
    
    // Pre-build the request once (reusable)
    private val cachedRequest: GetCredentialRequest? by lazy {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        if (webClientId.isBlank()) {
            Log.e(TAG, "Web Client ID not configured!")
            null
        } else {
            Log.d(TAG, "Building Google Sign-In request...")
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true) // Enable auto-select for faster flow
                .build()
            
            GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
        }
    }
    
    /**
     * Pre-warm the CredentialManager on app startup
     * Call this from Application.onCreate() or MainActivity for instant Google Sign-In
     */
    fun preWarm() {
        // Access lazy properties to trigger initialization in background
        credentialManager.hashCode() // Force lazy init
        cachedRequest?.hashCode() // Force lazy init
        Log.d(TAG, "Pre-warm complete - Google Sign-In ready!")
    }

    suspend fun googleSignIn(context: Context): Resource<GoogleSignInResult> {
        val startTime = System.currentTimeMillis()
        
        try {
            val request = cachedRequest
                ?: return Resource.Error("Web Client ID is not configured. Add GOOGLE_WEB_CLIENT_ID to local.properties")

            Log.d(TAG, "Starting Google Sign-In...")
            Log.d(TAG, "Context type: ${context.javaClass.simpleName}")
            Log.d(TAG, "Web Client ID: ${BuildConfig.GOOGLE_WEB_CLIENT_ID.take(20)}...")
            
            val result = credentialManager.getCredential(
                request = request,
                context = context  // Activity context for UI
            )
            
            val elapsed = System.currentTimeMillis() - startTime
            Log.d(TAG, "Google Sign-In completed in ${elapsed}ms")
            Log.d(TAG, "Got credential type: ${result.credential.type}")

            return handleSignIn(result)
        } catch (e: androidx.credentials.exceptions.NoCredentialException) {
            Log.e(TAG, "No credentials available on device.")
            return Resource.Error("No Google Account found. Please add an account in Device Settings.")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Sign in failed: ${e.type} - ${e.message}")
            if (e.message?.contains("No credentials available") == true) {
                return Resource.Error("No Google Account found. Please add an account in Device Settings.")
            }
            // User cancelled
            if (e.type == "android.credentials.GetCredentialException.TYPE_USER_CANCELED") {
                return Resource.Error("Sign-in cancelled")
            }
            return Resource.Error(e.message ?: "Google Sign-In failed")
        } catch (e: Exception) {
            Log.e(TAG, "Unknown error: ${e.javaClass.simpleName} - ${e.message}")
            return Resource.Error(e.message ?: "An unknown error occurred")
        }
    }

    private fun handleSignIn(result: GetCredentialResponse): Resource<GoogleSignInResult> {
        val credential = result.credential
        Log.d(TAG, "handleSignIn - Credential class: ${credential.javaClass.simpleName}")
        Log.d(TAG, "handleSignIn - Credential type: ${credential.type}")
        Log.d(TAG, "handleSignIn - Is CustomCredential: ${credential is CustomCredential}")
        
        return if (credential is CustomCredential && 
                   credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            try {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                Log.d(TAG, "handleSignIn - Got ID token for: ${googleIdTokenCredential.id}")
                Log.d(TAG, "handleSignIn - Display name: ${googleIdTokenCredential.displayName}")
                Log.d(TAG, "handleSignIn - Token length: ${googleIdTokenCredential.idToken.length}")
                Resource.Success(
                    GoogleSignInResult(
                        idToken = googleIdTokenCredential.idToken,
                        displayName = googleIdTokenCredential.displayName,
                        profilePictureUrl = googleIdTokenCredential.profilePictureUri?.toString(),
                        email = googleIdTokenCredential.id
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "handleSignIn - Failed to parse credential", e)
                Resource.Error("Failed to parse Google credential: ${e.message}")
            }
        } else {
            Log.e(TAG, "handleSignIn - Unexpected credential type: ${credential.type}")
            Resource.Error("Unexpected credential type: ${credential.type}")
        }
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun signOut(context: Context) {
        try {
            credentialManager.clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
            Log.d(TAG, "Sign out successful")
        } catch (e: Exception) {
            Log.e(TAG, "Sign out failed", e)
        }
    }
}

data class GoogleSignInResult(
    val idToken: String,
    val displayName: String?,
    val profilePictureUrl: String?,
    val email: String
)
