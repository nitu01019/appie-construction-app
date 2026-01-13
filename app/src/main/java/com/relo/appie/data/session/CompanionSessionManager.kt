package com.relo.appie.data.session

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Companion Session Manager
 * 
 * Stores companion/worker session data after OTP verification.
 * This is needed because companions don't have Firebase Auth accounts,
 * they authenticate via OTP only.
 */
@Singleton
class CompanionSessionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    companion object {
        private const val TAG = "CompanionSession"
        private const val PREFS_NAME = "companion_session"
        private const val KEY_WORKER_ID = "worker_id"
        private const val KEY_PHONE = "phone"
        private const val KEY_NAME = "name"
        private const val KEY_CONTRACTOR_ID = "contractor_id"
        private const val KEY_LOGIN_TIME = "login_time"
    }
    
    /**
     * Store companion session after OTP verification
     */
    fun setCompanionSession(
        workerId: String,
        phone: String = "",
        name: String = "",
        contractorId: String = ""
    ) {
        prefs.edit().apply {
            putString(KEY_WORKER_ID, workerId)
            putString(KEY_PHONE, phone)
            putString(KEY_NAME, name)
            putString(KEY_CONTRACTOR_ID, contractorId)
            putLong(KEY_LOGIN_TIME, System.currentTimeMillis())
        }.apply()
        
        Log.d(TAG, "Session stored for worker: $workerId")
    }
    
    /**
     * Get stored worker/companion ID
     */
    fun getWorkerId(): String? {
        return prefs.getString(KEY_WORKER_ID, null)
    }
    
    fun getContractorId(): String? {
        return prefs.getString(KEY_CONTRACTOR_ID, null)
    }

    /**
     * Get login timestamp
     */
    fun getLoginTime(): Long {
        return prefs.getLong(KEY_LOGIN_TIME, 0L)
    }
    
    /**
     * Check if companion is logged in
     */
    fun isLoggedIn(): Boolean {
        return !getWorkerId().isNullOrEmpty()
    }
    
    /**
     * Clear session on logout
     */
    fun clearSession() {
        prefs.edit().clear().apply()
        Log.d(TAG, "Session cleared")
    }
}
