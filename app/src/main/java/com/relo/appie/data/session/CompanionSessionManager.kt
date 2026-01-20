package com.relo.appie.data.session

import android.content.Context
import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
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
        private const val KEY_ASSIGNED_PROJECTS = "assigned_projects" // JSON array of project IDs
        private const val KEY_ASSIGNED_PROJECT_NAMES = "assigned_project_names" // JSON array of names
        private const val KEY_CURRENT_PROJECT_ID = "current_project_id" // Currently checked-in project
        private const val KEY_CURRENT_PROJECT_NAME = "current_project_name"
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
     * Store assigned projects for the companion
     * Called after fetching from Firestore
     */
    fun setAssignedProjects(projectIds: List<String>, projectNames: List<String>) {
        prefs.edit().apply {
            putString(KEY_ASSIGNED_PROJECTS, projectIds.joinToString(","))
            putString(KEY_ASSIGNED_PROJECT_NAMES, projectNames.joinToString("|||")) // Use ||| as separator for names with commas
        }.apply()
        Log.d(TAG, "Stored ${projectIds.size} assigned projects")
    }
    
    /**
     * Get list of assigned project IDs
     */
    fun getAssignedProjectIds(): List<String> {
        val projectsString = prefs.getString(KEY_ASSIGNED_PROJECTS, null) ?: return emptyList()
        return if (projectsString.isEmpty()) emptyList() else projectsString.split(",")
    }
    
    /**
     * Get list of assigned project names
     */
    fun getAssignedProjectNames(): List<String> {
        val namesString = prefs.getString(KEY_ASSIGNED_PROJECT_NAMES, null) ?: return emptyList()
        return if (namesString.isEmpty()) emptyList() else namesString.split("|||")
    }
    
    /**
     * Get assigned projects as pairs of (id, name)
     */
    fun getAssignedProjects(): List<Pair<String, String>> {
        val ids = getAssignedProjectIds()
        val names = getAssignedProjectNames()
        return ids.zip(names)
    }
    
    /**
     * Check if companion has multiple projects assigned
     */
    fun hasMultipleProjects(): Boolean {
        return getAssignedProjectIds().size > 1
    }
    
    /**
     * Set current project for check-in session
     */
    fun setCurrentProject(projectId: String, projectName: String) {
        prefs.edit().apply {
            putString(KEY_CURRENT_PROJECT_ID, projectId)
            putString(KEY_CURRENT_PROJECT_NAME, projectName)
        }.apply()
        Log.d(TAG, "Current project set: $projectName ($projectId)")
    }
    
    /**
     * Get current checked-in project ID
     */
    fun getCurrentProjectId(): String? {
        return prefs.getString(KEY_CURRENT_PROJECT_ID, null)
    }
    
    /**
     * Get current checked-in project name
     */
    fun getCurrentProjectName(): String? {
        return prefs.getString(KEY_CURRENT_PROJECT_NAME, null)
    }
    
    /**
     * Clear current project (on checkout)
     */
    fun clearCurrentProject() {
        prefs.edit().apply {
            remove(KEY_CURRENT_PROJECT_ID)
            remove(KEY_CURRENT_PROJECT_NAME)
        }.apply()
        Log.d(TAG, "Current project cleared")
    }
    
    /**
     * Get stored worker/companion ID
     */
    fun getWorkerId(): String? {
        return prefs.getString(KEY_WORKER_ID, null)
    }
    
    /**
     * Get stored worker/companion name
     */
    fun getWorkerName(): String? {
        return prefs.getString(KEY_NAME, null)
    }
    
    /**
     * Get stored phone number
     */
    fun getPhone(): String? {
        return prefs.getString(KEY_PHONE, null)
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
     * Sends logout notification to manager before clearing session data
     */
    fun clearSession() {
        // Send logout notification BEFORE clearing session (we need the data)
        sendLogoutNotificationToManager()
        
        prefs.edit().clear().apply()
        Log.d(TAG, "Session cleared")
    }
    
    /**
     * Send notification to manager when companion logs out
     */
    private fun sendLogoutNotificationToManager() {
        try {
            val workerId = getWorkerId()
            val workerName = getWorkerName()
            val contractorId = getContractorId()
            
            if (contractorId.isNullOrEmpty() || workerId.isNullOrEmpty()) {
                Log.w(TAG, "⚠️ No contractorId or workerId - skipping logout notification")
                return
            }
            
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                .format(java.util.Date())
            val timeString = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                .format(java.util.Date())
            val notificationId = "logout_${workerId}_${today}_${System.currentTimeMillis()}"
            
            val notification = hashMapOf(
                "type" to "INFO",  // General info notification
                "priority" to "normal",
                "title" to "🔴 ${workerName ?: "Companion"} is Offline",
                "message" to "${workerName ?: "Companion"} logged out at $timeString",
                "read" to false,
                "timestamp" to Timestamp.now(),
                "companionId" to workerId,
                "companionName" to (workerName ?: ""),
                "actionPayload" to hashMapOf(
                    "companionId" to workerId,
                    "companionName" to (workerName ?: ""),
                    "logoutTime" to System.currentTimeMillis().toString(),
                    "action" to "COMPANION_LOGOUT"
                )
            )
            
            // Fire-and-forget for logout (user is leaving anyway)
            FirebaseFirestore.getInstance()
                .collection("users")
                .document(contractorId)
                .collection("notifications")
                .document(notificationId)
                .set(notification)
                .addOnSuccessListener {
                    Log.d(TAG, "✅ Logout notification sent to manager: $contractorId")
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "❌ Failed to send logout notification: ${e.message}")
                }
                
        } catch (e: Exception) {
            Log.e(TAG, "❌ Logout notification error: ${e.message}")
        }
    }
}
