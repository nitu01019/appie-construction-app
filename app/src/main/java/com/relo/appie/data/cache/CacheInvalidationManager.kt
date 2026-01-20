package com.relo.appie.data.cache

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.relo.appie.data.local.dao.MessageDao
import com.relo.appie.data.messaging.ChatContainerManager
import com.relo.appie.data.session.CompanionSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🧹 CACHE INVALIDATION MANAGER - Ensures Data Isolation Between Profiles
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * PROBLEM: When a user's account is deleted or they change managers, stale cached data can:
 * - Show messages from old chats
 * - Leak data between profiles
 * - Cause sync issues
 * 
 * SOLUTION: Listen to cache_invalidation_events collection and clear all caches when:
 * - USER_DELETED: User account is deleted
 * - WORKER_DELETED: Companion account is deleted
 * - MANAGER_CHANGED: Companion switches to different manager
 * 
 * HOW IT WORKS:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │ 1. Cloud Function creates event in cache_invalidation_events collection                        │
 * │ 2. This manager listens for events matching current user                                       │
 * │ 3. When event detected, ALL local caches are cleared                                           │
 * │ 4. User is forced to re-authenticate (data isolation guaranteed)                               │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class CacheInvalidationManager @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val companionSessionManager: CompanionSessionManager,
    private val chatContainerManager: ChatContainerManager,
    private val memoryChatCache: MemoryChatCache,
    private val messageDao: MessageDao
) {
    companion object {
        private const val TAG = "CacheInvalidation"
        private const val COLLECTION = "cache_invalidation_events"
    }
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    // Listener registration
    private var eventListener: ListenerRegistration? = null
    
    // State
    private val _invalidationRequired = MutableStateFlow<InvalidationEvent?>(null)
    val invalidationRequired: StateFlow<InvalidationEvent?> = _invalidationRequired.asStateFlow()
    
    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PUBLIC API
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Start listening for cache invalidation events
     * Call this after user logs in
     */
    fun startListening() {
        val userId = getCurrentUserId()
        if (userId.isNullOrEmpty()) {
            Log.w(TAG, "Cannot start listening - no user ID")
            return
        }
        
        // Stop existing listener if any
        stopListening()
        
        Log.d(TAG, "🎧 Starting cache invalidation listener for user: $userId")
        
        // Listen for events targeting this user
        eventListener = firestore.collection(COLLECTION)
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Listener error: ${error.message}")
                    return@addSnapshotListener
                }
                
                snapshot?.documentChanges?.forEach { change ->
                    if (change.type == com.google.firebase.firestore.DocumentChange.Type.ADDED) {
                        val data = change.document.data
                        val eventType = data["type"] as? String ?: return@forEach
                        val action = data["action"] as? String ?: "CLEAR_ALL_CACHE"
                        val reason = data["reason"] as? String ?: "Cache invalidation required"
                        
                        Log.w(TAG, "⚠️ Cache invalidation event received: $eventType - $reason")
                        
                        // Trigger cache invalidation
                        handleInvalidationEvent(
                            InvalidationEvent(
                                type = eventType,
                                action = action,
                                reason = reason,
                                eventId = change.document.id
                            )
                        )
                    }
                }
            }
        
        _isListening.value = true
    }
    
    /**
     * Stop listening for cache invalidation events
     * Call this on logout
     */
    fun stopListening() {
        eventListener?.remove()
        eventListener = null
        _isListening.value = false
        Log.d(TAG, "🛑 Cache invalidation listener stopped")
    }
    
    /**
     * Manually trigger cache invalidation
     * Use this for logout or profile switch
     */
    fun invalidateAllCaches(reason: String = "Manual invalidation") {
        Log.d(TAG, "🧹 Manual cache invalidation triggered: $reason")
        performCacheInvalidation(reason)
    }
    
    /**
     * Clear the invalidation event after handling
     */
    fun clearInvalidationEvent() {
        _invalidationRequired.value = null
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // INTERNAL
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private fun handleInvalidationEvent(event: InvalidationEvent) {
        when (event.type) {
            "USER_DELETED", "WORKER_DELETED" -> {
                // Account deleted - clear everything and force logout
                performCacheInvalidation(event.reason)
                _invalidationRequired.value = event.copy(action = "FORCE_LOGOUT")
            }
            
            "MANAGER_CHANGED" -> {
                // Manager changed - clear everything and force re-login
                performCacheInvalidation(event.reason)
                _invalidationRequired.value = event.copy(action = "FORCE_LOGOUT")
            }
            
            else -> {
                // Unknown event type - just clear cache
                performCacheInvalidation(event.reason)
                _invalidationRequired.value = event
            }
        }
        
        // Mark event as processed (delete from Firestore)
        scope.launch {
            try {
                firestore.collection(COLLECTION).document(event.eventId).delete()
                Log.d(TAG, "✅ Invalidation event processed and deleted: ${event.eventId}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to delete processed event: ${e.message}")
            }
        }
    }
    
    private fun performCacheInvalidation(reason: String) {
        Log.d(TAG, "═══════════════════════════════════════════════════")
        Log.d(TAG, "🧹 PERFORMING FULL CACHE INVALIDATION")
        Log.d(TAG, "   Reason: $reason")
        Log.d(TAG, "═══════════════════════════════════════════════════")
        
        scope.launch {
            try {
                // 1. Clear ChatContainerManager (stops all listeners)
                chatContainerManager.clearAllData()
                Log.d(TAG, "   ✅ ChatContainerManager cleared")
                
                // 2. Clear MemoryChatCache (in-memory LRU cache)
                memoryChatCache.clearAll()
                Log.d(TAG, "   ✅ MemoryChatCache cleared")
                
                // 3. Clear Room database messages
                messageDao.deleteAllMessages()
                Log.d(TAG, "   ✅ Room database messages cleared")
                
                // 4. Clear CompanionSessionManager if it's a companion
                if (companionSessionManager.isLoggedIn()) {
                    companionSessionManager.clearSession()
                    Log.d(TAG, "   ✅ CompanionSessionManager cleared")
                }
                
                Log.d(TAG, "═══════════════════════════════════════════════════")
                Log.d(TAG, "✅ CACHE INVALIDATION COMPLETE")
                Log.d(TAG, "═══════════════════════════════════════════════════")
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error during cache invalidation: ${e.message}", e)
            }
        }
    }
    
    private fun getCurrentUserId(): String? {
        // Try Firebase Auth first (for managers)
        auth.currentUser?.uid?.let { return it }
        
        // Try Companion Session (for workers)
        return companionSessionManager.getWorkerId()
    }
}

/**
 * Cache invalidation event data
 */
data class InvalidationEvent(
    val type: String,
    val action: String,
    val reason: String,
    val eventId: String
) {
    /**
     * Should the user be forced to logout?
     */
    val requiresLogout: Boolean
        get() = action == "FORCE_LOGOUT" || type in listOf("USER_DELETED", "WORKER_DELETED", "MANAGER_CHANGED")
    
    /**
     * Human-readable message for the user
     */
    val userMessage: String
        get() = when (type) {
            "USER_DELETED" -> "Your account has been deleted. Please contact your manager."
            "WORKER_DELETED" -> "Your account has been removed. Please contact your manager."
            "MANAGER_CHANGED" -> "Your manager has been changed. Please log in again to sync your data."
            else -> "Your session has expired. Please log in again."
        }
}
