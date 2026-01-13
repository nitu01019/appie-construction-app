package com.relo.appie.data.session

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Worker Session Manager
 * 
 * Stores worker dashboard login session after code verification.
 * Once logged in, user goes directly to dashboard until logout.
 */
@Singleton
class WorkerSessionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    companion object {
        private const val TAG = "WorkerSession"
        private const val PREFS_NAME = "worker_dashboard_session"
        private const val KEY_WORKER_ID = "worker_id"
        private const val KEY_LOGIN_CODE = "login_code"
        private const val KEY_NAME = "name"
        private const val KEY_LOGIN_TIME = "login_time"
    }
    
    /**
     * Store worker session after successful code login
     */
    fun setSession(
        workerId: String,
        loginCode: String = "",
        name: String = ""
    ) {
        prefs.edit().apply {
            putString(KEY_WORKER_ID, workerId)
            putString(KEY_LOGIN_CODE, loginCode)
            putString(KEY_NAME, name)
            putLong(KEY_LOGIN_TIME, System.currentTimeMillis())
        }.apply()
        
        Log.d(TAG, "Session stored for worker: $workerId")
    }
    
    /**
     * Get stored worker ID
     */
    fun getWorkerId(): String? {
        return prefs.getString(KEY_WORKER_ID, null)
    }
    
    /**
     * Get stored login code
     */
    fun getLoginCode(): String? {
        return prefs.getString(KEY_LOGIN_CODE, null)
    }
    
    fun getName(): String? {
        return prefs.getString(KEY_NAME, null)
    }

    /**
     * Get login timestamp
     */
    fun getLoginTime(): Long {
        return prefs.getLong(KEY_LOGIN_TIME, 0L)
    }
    
    /**
     * Check if worker is logged in
     */
    fun isLoggedIn(): Boolean {
        return !getWorkerId().isNullOrEmpty()
    }
    
    /**
     * Clear session on logout
     */
    fun logout() {
        prefs.edit().clear().apply()
        Log.d(TAG, "Session cleared - logged out")
    }
}
