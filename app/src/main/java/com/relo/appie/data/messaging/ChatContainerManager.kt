package com.relo.appie.data.messaging

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.relo.appie.data.cache.MemoryChatCache
import com.relo.appie.data.local.dao.MessageDao
import com.relo.appie.data.session.CompanionSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CHAT CONTAINER MANAGER - PROFILE ISOLATION & SESSION MANAGEMENT
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * CORE PRINCIPLE: All chat data is strictly isolated under the currently 
 * logged-in Manager profile. NO cross-manager data leakage allowed.
 * 
 * RESPONSIBILITIES:
 * 1. Track current manager context
 * 2. Manage all Firestore listeners lifecycle
 * 3. Clear ALL data on logout/profile switch
 * 4. Enforce Global Chat join date filtering
 * 5. Provide centralized cleanup on session change
 * 
 * SCALABILITY: Designed for millions of concurrent users
 * - Listener pooling and reuse
 * - Automatic cleanup of stale listeners
 * - Memory-efficient cache management
 * 
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class ChatContainerManager @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val companionSessionManager: CompanionSessionManager,
    private val messageDao: MessageDao,
    private val memoryChatCache: MemoryChatCache
) {
    companion object {
        private const val TAG = "ChatContainer"
        
        // Firestore collections
        // NEW: Using contractors collection for simplified architecture
        private const val CONTRACTORS = "contractors"
        @Deprecated("Use CONTRACTORS instead")
        private const val MANAGERS = "managers"
        private const val WORKERS = "workers"
        private const val PROJECTS = "projects"
        
        // Subcollections
        private const val GLOBAL_MESSAGES = "global_chat_messages"
        private const val PROJECT_MESSAGES = "chat_messages"
        private const val CHAT_META = "chat_meta"
    }
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    // ═══════════════════════════════════════════════════════════════════════════
    // CURRENT SESSION STATE
    // ═══════════════════════════════════════════════════════════════════════════
    
    private val _currentManagerId = MutableStateFlow<String?>(null)
    val currentManagerId: StateFlow<String?> = _currentManagerId.asStateFlow()
    
    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId.asStateFlow()
    
    private val _isManager = MutableStateFlow(false)
    val isManager: StateFlow<Boolean> = _isManager.asStateFlow()
    
    private val _globalChatJoinDate = MutableStateFlow<Long?>(null)
    val globalChatJoinDate: StateFlow<Long?> = _globalChatJoinDate.asStateFlow()
    
    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════════════════
    // LISTENER MANAGEMENT - Track all active listeners for cleanup
    // ═══════════════════════════════════════════════════════════════════════════
    
    private val activeListeners = ConcurrentHashMap<String, ListenerRegistration>()
    private val listenerLock = Any()
    
    // ═══════════════════════════════════════════════════════════════════════════
    // INITIALIZATION - Called on app start or login
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Initialize chat container for current user
     * Must be called after login (Firebase Auth or Companion OTP)
     * 
     * @return true if initialization successful
     */
    suspend fun initialize(): Boolean {
        Log.d(TAG, "═══════════════════════════════════════════════════")
        Log.d(TAG, "🔄 Initializing Chat Container...")
        Log.d(TAG, "═══════════════════════════════════════════════════")
        
        try {
            // Determine current user
            val firebaseUid = auth.currentUser?.uid
            val companionId = companionSessionManager.getWorkerId()
            
            val userId = firebaseUid ?: companionId
            if (userId.isNullOrEmpty()) {
                Log.w(TAG, "❌ No user logged in - cannot initialize")
                return false
            }
            
            _currentUserId.value = userId
            
            // Determine if user is a manager
            val isManagerUser = firebaseUid != null && isUserManager(firebaseUid)
            _isManager.value = isManagerUser
            
            // Get manager ID (own ID if manager, or linked manager if companion)
            val managerId = if (isManagerUser) {
                firebaseUid!!
            } else {
                getCompanionManagerId(userId)
            }
            
            if (managerId.isNullOrEmpty()) {
                Log.w(TAG, "❌ Could not determine manager ID")
                return false
            }
            
            // Check if manager changed - need full cleanup
            val previousManagerId = _currentManagerId.value
            if (previousManagerId != null && previousManagerId != managerId) {
                Log.w(TAG, "⚠️ Manager changed from $previousManagerId to $managerId - clearing all data")
                clearAllData()
            }
            
            _currentManagerId.value = managerId
            
            // Get Global Chat join date for companions
            if (!isManagerUser) {
                val joinDate = getGlobalChatJoinDate(userId, managerId)
                _globalChatJoinDate.value = joinDate
                Log.d(TAG, "📅 Global Chat join date: $joinDate")
            } else {
                // Managers see all messages (no join date filter)
                _globalChatJoinDate.value = 0L
            }
            
            _isInitialized.value = true
            
            Log.d(TAG, "✅ Chat Container initialized:")
            Log.d(TAG, "   User ID: $userId")
            Log.d(TAG, "   Manager ID: $managerId")
            Log.d(TAG, "   Is Manager: $isManagerUser")
            Log.d(TAG, "═══════════════════════════════════════════════════")
            
            return true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Initialization failed: ${e.message}", e)
            return false
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // LOGOUT / PROFILE SWITCH - Clear EVERYTHING
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Clear ALL chat data on logout or profile switch
     * This ensures ZERO data leakage between manager profiles
     */
    fun clearAllData() {
        Log.d(TAG, "═══════════════════════════════════════════════════")
        Log.d(TAG, "🧹 CLEARING ALL CHAT DATA...")
        Log.d(TAG, "═══════════════════════════════════════════════════")
        
        // 1. Stop ALL Firestore listeners
        stopAllListeners()
        
        // 2. Clear in-memory cache + Room DB (async - non-blocking)
        scope.launch {
            try {
                memoryChatCache.clearAll()
                Log.d(TAG, "   ✅ Memory cache cleared")
            } catch (e: Exception) {
                Log.w(TAG, "   ⚠️ Memory cache clear failed: ${e.message}")
            }
            
            try {
                messageDao.deleteAllMessages()
                Log.d(TAG, "   ✅ Room DB cleared")
            } catch (e: Exception) {
                Log.w(TAG, "   ⚠️ Room DB clear failed: ${e.message}")
            }
        }
        
        // 4. Reset state
        _currentManagerId.value = null
        _currentUserId.value = null
        _isManager.value = false
        _globalChatJoinDate.value = null
        _isInitialized.value = false
        
        // 5. Clear cached isManager result - CRITICAL for profile switching
        cachedIsManagerResult = null
        
        Log.d(TAG, "✅ All chat data cleared - ready for new session")
        Log.d(TAG, "═══════════════════════════════════════════════════")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // LISTENER LIFECYCLE MANAGEMENT
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Register a Firestore listener for tracking
     * All registered listeners will be stopped on logout
     */
    fun registerListener(key: String, listener: ListenerRegistration) {
        synchronized(listenerLock) {
            // Remove existing listener with same key
            activeListeners[key]?.remove()
            activeListeners[key] = listener
            Log.d(TAG, "📡 Listener registered: $key (total: ${activeListeners.size})")
        }
    }
    
    /**
     * Unregister and stop a specific listener
     */
    fun unregisterListener(key: String) {
        synchronized(listenerLock) {
            activeListeners.remove(key)?.let { listener ->
                listener.remove()
                Log.d(TAG, "🛑 Listener unregistered: $key (remaining: ${activeListeners.size})")
            }
        }
    }
    
    /**
     * Stop ALL active Firestore listeners
     * Called on logout or profile switch
     */
    fun stopAllListeners() {
        synchronized(listenerLock) {
            Log.d(TAG, "🛑 Stopping ${activeListeners.size} active listeners...")
            activeListeners.forEach { (key, listener) ->
                try {
                    listener.remove()
                    Log.d(TAG, "   ✅ Stopped: $key")
                } catch (e: Exception) {
                    Log.w(TAG, "   ⚠️ Failed to stop: $key - ${e.message}")
                }
            }
            activeListeners.clear()
        }
    }
    
    /**
     * Get count of active listeners (for debugging)
     */
    fun getActiveListenerCount(): Int = activeListeners.size
    
    // ═══════════════════════════════════════════════════════════════════════════
    // GLOBAL CHAT JOIN DATE - Companions only see messages after their join date
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Get the date when companion joined the global chat
     * Used to filter messages - companion should NOT see messages before join date
     * 
     * NEW PATH: contractors/{contractorId}/chat_meta/{companionId}
     */
    private suspend fun getGlobalChatJoinDate(companionId: String, contractorId: String): Long {
        return try {
            // First check if join date is stored in chat_meta under contractor
            val metaDoc = firestore.collection(CONTRACTORS)
                .document(contractorId)
                .collection(CHAT_META)
                .document(companionId)
                .get()
                .await()
            
            if (metaDoc.exists()) {
                val joinDate = metaDoc.getLong("globalChatJoinDate")
                if (joinDate != null) {
                    return joinDate
                }
            }
            
            // Fallback: Use companion's creation date from workers collection
            val workerDoc = firestore.collection(WORKERS)
                .document(companionId)
                .get()
                .await()
            
            val createdAt = workerDoc.getTimestamp("createdAt")?.toDate()?.time
                ?: workerDoc.getLong("createdAt")
                ?: System.currentTimeMillis()
            
            // Store join date for future use under contractor
            scope.launch {
                try {
                    firestore.collection(CONTRACTORS)
                        .document(contractorId)
                        .collection(CHAT_META)
                        .document(companionId)
                        .set(mapOf("globalChatJoinDate" to createdAt), com.google.firebase.firestore.SetOptions.merge())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to store join date: ${e.message}")
                }
            }
            
            createdAt
            
        } catch (e: Exception) {
            Log.e(TAG, "Error getting join date: ${e.message}")
            // Default to current time (safest - shows no historical messages)
            System.currentTimeMillis()
        }
    }
    
    /**
     * Check if a message timestamp is visible for current user
     * Managers see all, Companions only see after join date
     */
    fun isMessageVisibleForUser(messageTimestamp: Long): Boolean {
        // Managers see everything
        if (_isManager.value) return true
        
        // Companions only see messages after their join date
        val joinDate = _globalChatJoinDate.value ?: return false
        return messageTimestamp >= joinDate
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // HELPER FUNCTIONS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Check if user is a manager (checks role in users collection - consistent with FirestoreChatDataSource)
     * 
     * IMPORTANT: This must be consistent with FirestoreChatDataSource.isManager()
     * Previously this checked managers collection existence which caused issues
     * when a new manager hadn't created projects yet (no managers/{id} document)
     * 
     * SCALABILITY: Result is cached per session to reduce Firestore reads
     */
    private var cachedIsManagerResult: Boolean? = null
    
    private suspend fun isUserManager(userId: String): Boolean {
        // Return cached result if available
        cachedIsManagerResult?.let { return it }
        
        return try {
            // PRIMARY CHECK: Look at role in users collection (same as FirestoreChatDataSource)
            val userDoc = firestore.collection("users").document(userId).get().await()
            if (userDoc.exists()) {
                val role = userDoc.getString("role") ?: userDoc.getString("userType")
                val isManager = role?.lowercase() in listOf("manager", "contractor", "admin")
                if (isManager) {
                    Log.d(TAG, "✅ User $userId is a manager (role=$role in users collection)")
                    cachedIsManagerResult = true
                    return true
                }
            }
            
            // FALLBACK: Check if document exists in contractors collection
            // This handles cases where user might have contractors/{id} but no role set
            val contractorDoc = firestore.collection(CONTRACTORS).document(userId).get().await()
            if (contractorDoc.exists()) {
                Log.d(TAG, "✅ User $userId is a contractor (found in contractors collection)")
                cachedIsManagerResult = true
                return true
            }
            
            Log.d(TAG, "❌ User $userId is NOT a manager")
            cachedIsManagerResult = false
            false
        } catch (e: Exception) {
            Log.w(TAG, "Error checking manager status: ${e.message}")
            false
        }
    }
    
    /**
     * Get manager ID for a companion (from contractorId field)
     */
    private suspend fun getCompanionManagerId(companionId: String): String? {
        return try {
            val doc = firestore.collection(WORKERS).document(companionId).get().await()
            doc.getString("contractorId") ?: doc.getString("userId") ?: doc.getString("managerId")
        } catch (e: Exception) {
            Log.w(TAG, "Error getting companion's manager: ${e.message}")
            null
        }
    }
    
    /**
     * Validate that a chat path belongs to current manager
     * Returns false if path is for a different manager (security check)
     */
    fun validateChatPath(path: String): Boolean {
        val managerId = _currentManagerId.value ?: return false
        
        // Global chat path must contain current manager ID
        if (path.contains(GLOBAL_MESSAGES)) {
            return path.contains(managerId)
        }
        
        // Project chat paths are validated by project ownership (done in repository)
        return true
    }
    
    /**
     * Get safe manager ID (returns empty string if not initialized)
     */
    fun getManagerIdOrEmpty(): String = _currentManagerId.value ?: ""
    
    /**
     * Get safe user ID (returns empty string if not logged in)
     */
    fun getUserIdOrEmpty(): String = _currentUserId.value ?: ""
}
