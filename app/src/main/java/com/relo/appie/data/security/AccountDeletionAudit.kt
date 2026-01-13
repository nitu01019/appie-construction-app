package com.relo.appie.data.security

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ACCOUNT DELETION AUDIT - Security & Compliance Logging
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Provides comprehensive audit logging for account deletion operations.
 * Required for:
 * - Security compliance
 * - Legal requirements (data deletion records)
 * - Debugging and support
 * - Fraud prevention
 * 
 * SCALABILITY: Uses separate collection for audit logs
 * MODULARITY: Independent of deletion logic
 * SECURITY: Logs cannot be modified or deleted by users
 */
object AccountDeletionAudit {
    
    private const val TAG = "AccountDeletionAudit"
    private const val AUDIT_COLLECTION = "deletion_audit_logs"
    
    /**
     * Log deletion attempt (before deletion starts)
     */
    suspend fun logDeletionAttempt(
        firestore: FirebaseFirestore,
        userId: String,
        userEmail: String?,
        companionCount: Int,
        projectCount: Int,
        ipAddress: String? = null
    ): String {
        val auditId = UUID.randomUUID().toString()
        
        try {
            val auditLog = mapOf(
                "auditId" to auditId,
                "type" to "DELETION_ATTEMPT",
                "userId" to userId,
                "userEmail" to (userEmail ?: "unknown"),
                "companionCount" to companionCount,
                "projectCount" to projectCount,
                "ipAddress" to (ipAddress ?: "unknown"),
                "timestamp" to System.currentTimeMillis(),
                "timestampFormatted" to getCurrentTimestamp(),
                "status" to "INITIATED",
                "platform" to "android",
                "appVersion" to getAppVersion()
            )
            
            firestore.collection(AUDIT_COLLECTION)
                .document(auditId)
                .set(auditLog)
                .await()
            
            android.util.Log.d(TAG, "✅ Logged deletion attempt: $auditId")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to log deletion attempt: ${e.message}")
        }
        
        return auditId
    }
    
    /**
     * Log deletion progress (during deletion)
     */
    suspend fun logDeletionProgress(
        firestore: FirebaseFirestore,
        auditId: String,
        step: String,
        itemsDeleted: Int
    ) {
        try {
            val progressData = mapOf(
                "step" to step,
                "itemsDeleted" to itemsDeleted,
                "timestamp" to System.currentTimeMillis()
            )
            
            firestore.collection(AUDIT_COLLECTION)
                .document(auditId)
                .update("progress_$step", progressData)
                .await()
            
            android.util.Log.d(TAG, "📝 Logged progress: $step - $itemsDeleted items")
        } catch (e: Exception) {
            android.util.Log.w(TAG, "⚠️ Failed to log progress: ${e.message}")
        }
    }
    
    /**
     * Log deletion completion (after successful deletion)
     */
    suspend fun logDeletionComplete(
        firestore: FirebaseFirestore,
        auditId: String,
        totalItemsDeleted: Int
    ) {
        try {
            val updateData = mapOf(
                "status" to "COMPLETED",
                "completedAt" to System.currentTimeMillis(),
                "completedAtFormatted" to getCurrentTimestamp(),
                "totalItemsDeleted" to totalItemsDeleted
            )
            
            firestore.collection(AUDIT_COLLECTION)
                .document(auditId)
                .update(updateData)
                .await()
            
            android.util.Log.d(TAG, "✅ Logged deletion complete: $totalItemsDeleted items")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to log completion: ${e.message}")
        }
    }
    
    /**
     * Log deletion failure
     */
    suspend fun logDeletionFailure(
        firestore: FirebaseFirestore,
        auditId: String,
        errorMessage: String,
        failedStep: String
    ) {
        try {
            val updateData = mapOf(
                "status" to "FAILED",
                "failedAt" to System.currentTimeMillis(),
                "failedAtFormatted" to getCurrentTimestamp(),
                "errorMessage" to errorMessage,
                "failedStep" to failedStep
            )
            
            firestore.collection(AUDIT_COLLECTION)
                .document(auditId)
                .update(updateData)
                .await()
            
            android.util.Log.e(TAG, "❌ Logged deletion failure at $failedStep: $errorMessage")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to log failure: ${e.message}")
        }
    }
    
    /**
     * Log data export
     */
    suspend fun logDataExport(
        firestore: FirebaseFirestore,
        userId: String,
        exportSizeBytes: Long
    ) {
        try {
            val exportLog = mapOf(
                "type" to "DATA_EXPORT",
                "userId" to userId,
                "exportSizeBytes" to exportSizeBytes,
                "timestamp" to System.currentTimeMillis(),
                "timestampFormatted" to getCurrentTimestamp()
            )
            
            firestore.collection(AUDIT_COLLECTION)
                .add(exportLog)
                .await()
            
            android.util.Log.d(TAG, "✅ Logged data export: ${exportSizeBytes / 1024} KB")
        } catch (e: Exception) {
            android.util.Log.w(TAG, "⚠️ Failed to log export: ${e.message}")
        }
    }
    
    /**
     * Log companion removal by manager
     */
    suspend fun logCompanionRemoval(
        firestore: FirebaseFirestore,
        managerId: String,
        companionId: String,
        companionName: String
    ) {
        try {
            val removalLog = mapOf(
                "type" to "COMPANION_REMOVAL",
                "managerId" to managerId,
                "companionId" to companionId,
                "companionName" to companionName,
                "timestamp" to System.currentTimeMillis(),
                "timestampFormatted" to getCurrentTimestamp()
            )
            
            firestore.collection(AUDIT_COLLECTION)
                .add(removalLog)
                .await()
            
            android.util.Log.d(TAG, "✅ Logged companion removal: $companionName")
        } catch (e: Exception) {
            android.util.Log.w(TAG, "⚠️ Failed to log removal: ${e.message}")
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // SECURITY VALIDATION
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Validate user can perform deletion
     */
    fun validateDeletionPermission(
        currentUserId: String?,
        targetUserId: String
    ): ValidationResult {
        // Check if user is authenticated
        if (currentUserId.isNullOrEmpty()) {
            return ValidationResult(
                isValid = false,
                error = "User not authenticated"
            )
        }
        
        // Check if user is deleting their own account
        if (currentUserId != targetUserId) {
            return ValidationResult(
                isValid = false,
                error = "Cannot delete other user's account"
            )
        }
        
        // Check for valid user ID format
        if (currentUserId.length < 10) {
            return ValidationResult(
                isValid = false,
                error = "Invalid user ID format"
            )
        }
        
        return ValidationResult(isValid = true)
    }
    
    /**
     * Validate manager can remove companion
     */
    suspend fun validateCompanionRemoval(
        firestore: FirebaseFirestore,
        managerId: String,
        companionId: String
    ): ValidationResult {
        try {
            // Check companions collection
            val companionDoc = firestore.collection("companions")
                .document(companionId)
                .get()
                .await()
            
            if (companionDoc.exists()) {
                val contractorId = companionDoc.getString("contractorId")
                if (contractorId == managerId) {
                    return ValidationResult(isValid = true)
                }
            }
            
            // Check workers collection
            val workerDoc = firestore.collection("workers")
                .document(companionId)
                .get()
                .await()
            
            if (workerDoc.exists()) {
                val contractorId = workerDoc.getString("contractorId")
                if (contractorId == managerId) {
                    return ValidationResult(isValid = true)
                }
            }
            
            return ValidationResult(
                isValid = false,
                error = "Companion not found or doesn't belong to you"
            )
        } catch (e: Exception) {
            return ValidationResult(
                isValid = false,
                error = "Validation failed: ${e.message}"
            )
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // HELPER FUNCTIONS
    // ═══════════════════════════════════════════════════════════════════════════
    
    private fun getCurrentTimestamp(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return sdf.format(Date())
    }
    
    private fun getAppVersion(): String {
        return try {
            com.relo.appie.BuildConfig.VERSION_NAME
        } catch (e: Exception) {
            "unknown"
        }
    }
}

/**
 * Result of validation check
 */
data class ValidationResult(
    val isValid: Boolean,
    val error: String? = null
)
