package com.relo.appie.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.data.local.dao.MessageDao
import com.relo.appie.data.local.entity.MessageEntity
import com.relo.appie.data.messaging.ChatContainerManager
import com.relo.appie.data.remote.FirestoreChatDataSource
import com.relo.appie.data.remote.UserProfile
import com.relo.appie.data.service.PresenceService
import com.relo.appie.data.session.CompanionSessionManager
import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import com.relo.appie.domain.repository.ChatRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CHAT REPOSITORY IMPLEMENTATION
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Implements the ChatRepository interface with:
 * - GLOBAL CHAT: Manager broadcasts to all companions
 * - PROJECT CHAT: Group chat within a project
 * 
 * Architecture:
 * ┌─────────────────────────────────────────────────────────────────────────────┐
 * │                         STORE-AND-FORWARD PATTERN                           │
 * ├─────────────────────────────────────────────────────────────────────────────┤
 * │ 1. Message saved to Room DB (PENDING) - Instant local commit                │
 * │ 2. Message sent to Firestore                                                │
 * │ 3. Status updated to SENT (✓)                                               │
 * │ 4. Firestore listener pushes to recipients                                  │
 * │ 5. Status updated to DELIVERED (✓✓) when recipient online                   │
 * │ 6. Status updated to READ (blue ✓✓) when chat opened                        │
 * └─────────────────────────────────────────────────────────────────────────────┘
 * 
 * SCALABILITY:
 * - No cross-collection Firestore queries
 * - Messages partitioned by manager (global) or project (project chat)
 * - Real-time listeners scoped to specific paths
 * - Offline-first with Room DB cache
 * 
 * AUTHENTICATION:
 * - Managers: Use Firebase Auth (auth.currentUser.uid)
 * - Companions: Use CompanionSessionManager (workerId from OTP login)
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val messageDao: MessageDao,
    private val firestoreDataSource: FirestoreChatDataSource,
    private val presenceService: PresenceService,
    private val auth: FirebaseAuth,
    private val companionSessionManager: CompanionSessionManager,
    private val chatContainerManager: ChatContainerManager,
    private val rateLimiter: com.relo.appie.data.messaging.MessageRateLimiter,
    private val batchedReadReceiptService: com.relo.appie.data.service.BatchedReadReceiptService
) : ChatRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    // Cache for current user's profile
    private var cachedUserProfile: UserProfile? = null
    // contractorId = The contractor who owns this chat container
    // For contractors: their own ID. For companions: their linked contractor's ID
    private var cachedContractorId: String? = null
    
    @Deprecated("Use cachedContractorId", ReplaceWith("cachedContractorId"))
    private var cachedManagerId: String?
        get() = cachedContractorId
        set(value) { cachedContractorId = value }
    private var cachedIsManager: Boolean? = null
    
    /**
     * Get current user ID - supports both Firebase Auth (managers) and Companion Session (workers)
     * Priority: Firebase Auth > Companion Session
     */
    private val currentUserId: String
        get() {
            // First try Firebase Auth (for managers)
            val firebaseUid = auth.currentUser?.uid
            if (!firebaseUid.isNullOrEmpty()) {
                return firebaseUid
            }
            // Fallback to Companion Session (for workers logged in via OTP)
            return companionSessionManager.getWorkerId() ?: ""
        }

    // ═══════════════════════════════════════════════════════════════════════════
    // CHAT FOLDER LIST
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Observe all chat folders for current user (REAL-TIME)
     * Returns: Global Chat (always first) + Project chats (sorted by last message)
     * 
     * REAL-TIME UPDATES:
     * - When manager adds companion to project: New project appears INSTANTLY
     * - When manager removes companion: Project disappears INSTANTLY
     * - Message updates: Last message, unread count update in real-time
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun observeChatFolders(): Flow<List<ChatFolder>> = flow {
        val userId = currentUserId
        android.util.Log.d("ChatRepo", "observeChatFolders: userId=$userId")
        
        if (userId.isEmpty()) {
            android.util.Log.w("ChatRepo", "observeChatFolders: No user ID, returning empty")
            emit(emptyList())
            return@flow
        }
        
        val managerId = getManagerId()
        android.util.Log.d("ChatRepo", "observeChatFolders: managerId=$managerId")
        
        val isManager = cachedIsManager ?: firestoreDataSource.isManager(userId).also { cachedIsManager = it }
        android.util.Log.d("ChatRepo", "observeChatFolders: isManager=$isManager")
        
        // REAL-TIME: Observe project IDs based on role
        // For companions: Uses real-time listener that updates when manager adds/removes them
        val projectIdsFlow: Flow<List<String>> = if (isManager) {
            // Manager: One-time fetch is fine (they control their own projects)
            flowOf(firestoreDataSource.getManagerProjects(userId))
        } else {
            // Companion: REAL-TIME listener for instant updates when added to projects
            firestoreDataSource.observeAssignedProjects(userId)
        }
        
        // Project chats with REAL-TIME project IDs
        projectIdsFlow.flatMapLatest { projectIds ->
            android.util.Log.d("ChatRepo", "observeChatFolders: projectIds updated (count=${projectIds.size})")
            
            if (projectIds.isNotEmpty()) {
                firestoreDataSource.observeProjectChatFolders(projectIds)
            } else {
                flowOf(emptyList())
            }
        }.collect { projectFolders ->
            android.util.Log.d("ChatRepo", "observeChatFolders: projectFolders=${projectFolders.size}")
            // Projects sorted by last message time
            emit(projectFolders.sortedByDescending { it.lastMessageTime })
        }
    }

    /**
     * Get contractor ID for the current user's chat container
     * 
     * - For contractors: returns their own ID (they own the global chat)
     * - For companions: returns their linked contractor's ID
     * 
     * ═══════════════════════════════════════════════════════════════════════════
     * ⚠️  CRITICAL: This determines which global chat container the user sees.
     * ═══════════════════════════════════════════════════════════════════════════
     * 
     * Wrong contractorId = SECURITY BUG (seeing another contractor's messages!)
     * 
     * DETECTION PRIORITY:
     * 1. If companion session has contractorId → use that (companion flow)
     * 2. If logged in via Firebase Auth → they ARE a contractor (use own ID)
     * 3. Fallback: check Firestore role field
     * 
     * NOTE: This method is named getManagerId() for backward compatibility.
     * Internally it returns contractorId which is the correct terminology.
     */
    override suspend fun getManagerId(): String = withContext(Dispatchers.IO) {
        // Return cached value if available
        cachedContractorId?.let { 
            android.util.Log.d("ChatRepo", "getContractorId: Returning cached: $it")
            return@withContext it 
        }
        
        val userId = currentUserId
        android.util.Log.d("ChatRepo", "═══════════════════════════════════════════════════")
        android.util.Log.d("ChatRepo", "🔍 getContractorId: DETERMINING CONTRACTOR ID FOR CHAT")
        android.util.Log.d("ChatRepo", "   userId: $userId")
        android.util.Log.d("ChatRepo", "   Firebase UID: ${auth.currentUser?.uid}")
        android.util.Log.d("ChatRepo", "   Companion workerId: ${companionSessionManager.getWorkerId()}")
        android.util.Log.d("ChatRepo", "   Companion contractorId: ${companionSessionManager.getContractorId()}")
        
        if (userId.isEmpty()) {
            android.util.Log.w("ChatRepo", "❌ getContractorId: No user ID available!")
            return@withContext ""
        }
        
        // ═══════════════════════════════════════════════════════════════════════════
        // STEP 1: Check if this is a COMPANION with stored contractorId
        // Companions login via OTP and have contractorId stored in session
        // ═══════════════════════════════════════════════════════════════════════════
        val sessionContractorId = companionSessionManager.getContractorId()
        if (!sessionContractorId.isNullOrEmpty()) {
            android.util.Log.d("ChatRepo", "✅ COMPANION detected - using contractorId: $sessionContractorId")
            cachedContractorId = sessionContractorId
            cachedIsManager = false
            return@withContext sessionContractorId
        }
        
        // ═══════════════════════════════════════════════════════════════════════════
        // STEP 2: Check if logged in via Firebase Auth
        // Firebase Auth users are ALWAYS contractors (companions use OTP)
        // This is the PRIMARY check - role field is secondary
        // ═══════════════════════════════════════════════════════════════════════════
        val firebaseUid = auth.currentUser?.uid
        if (!firebaseUid.isNullOrEmpty() && firebaseUid == userId) {
            // User is logged in via Firebase Auth = CONTRACTOR
            // Their contractorId is their own userId (they own their global chat)
            android.util.Log.d("ChatRepo", "✅ CONTRACTOR detected (Firebase Auth) - using own ID: $userId")
            cachedContractorId = userId
            cachedIsManager = true
            return@withContext userId
        }
        
        // ═══════════════════════════════════════════════════════════════════════════
        // STEP 3: Fallback - Check Firestore role (shouldn't reach here normally)
        // This handles edge cases where auth state is unclear
        // ═══════════════════════════════════════════════════════════════════════════
        android.util.Log.w("ChatRepo", "⚠️ Fallback: Checking Firestore role for userId: $userId")
        val isContractor = firestoreDataSource.isManager(userId)
        cachedIsManager = isContractor
        
        val contractorId = if (isContractor) {
            android.util.Log.d("ChatRepo", "   Firestore says: IS contractor - using own ID")
            userId
        } else {
            // Last resort: try to find linked contractor
            val linkedContractor = firestoreDataSource.getManagerIdForCompanion(userId)
            android.util.Log.d("ChatRepo", "   Firestore says: NOT contractor - linkedContractor: $linkedContractor")
            if (linkedContractor.isNullOrEmpty()) {
                // No linked contractor found - use own ID as fallback to prevent cross-contamination
                android.util.Log.w("ChatRepo", "   ⚠️ No linkedContractor found, using own ID as fallback")
                userId
            } else {
                linkedContractor
            }
        }
        
        android.util.Log.d("ChatRepo", "📌 FINAL contractorId: $contractorId")
        android.util.Log.d("ChatRepo", "═══════════════════════════════════════════════════")
        
        cachedContractorId = contractorId
        contractorId
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GLOBAL CHAT
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Observe messages in a project chat (REAL-TIME)
     * 
     * IMPORTANT: Filters out messages that are deleted for the current user
     * This ensures each user only sees messages visible to them (chat isolation)
     */
    override fun observeProjectMessages(projectId: String): Flow<List<Message>> {
        val userId = currentUserId
        return firestoreDataSource.observeProjectMessages(projectId).map { messages ->
            // Filter messages to only show those visible to current user
            if (userId.isNotEmpty()) {
                messages.filter { it.isVisibleTo(userId) }
            } else {
                messages
            }
        }
    }
    
    /**
     * Load older project messages (PAGINATION)
     * 
     * IMPORTANT: Filters out messages that are deleted for the current user
     */
    override suspend fun loadMoreProjectMessages(
        projectId: String, 
        beforeTimestamp: Long, 
        pageSize: Int
    ): List<Message> = withContext(Dispatchers.IO) {
        val userId = currentUserId
        val messages = firestoreDataSource.loadMoreProjectMessages(projectId, beforeTimestamp, pageSize.toLong())
        
        // Filter messages to only show those visible to current user
        if (userId.isNotEmpty()) {
            messages.filter { it.isVisibleTo(userId) }
        } else {
            messages
        }
    }

    /**
     * Send message to project chat
     * SCALABILITY: Uses rate limiting to prevent abuse at million-user scale
     */
    override suspend fun sendProjectMessage(projectId: String, text: String): Result<String> = withContext(Dispatchers.IO) {
        val userId = currentUserId
        android.util.Log.d("ChatRepo", "═══════════════════════════════════════════════════")
        android.util.Log.d("ChatRepo", "📤 sendProjectMessage START")
        android.util.Log.d("ChatRepo", "   - projectId: $projectId")
        android.util.Log.d("ChatRepo", "   - userId: $userId")
        android.util.Log.d("ChatRepo", "   - text: ${text.take(50)}...")
        android.util.Log.d("ChatRepo", "   - auth.currentUser?.uid: ${auth.currentUser?.uid}")
        android.util.Log.d("ChatRepo", "   - companionSession.workerId: ${companionSessionManager.getWorkerId()}")
        
        if (userId.isEmpty()) {
            android.util.Log.e("ChatRepo", "❌ sendProjectMessage: User not logged in!")
            return@withContext Result.failure(Exception("User not logged in"))
        }
        if (text.isBlank()) {
            android.util.Log.e("ChatRepo", "❌ sendProjectMessage: Message is empty!")
            return@withContext Result.failure(Exception("Message cannot be empty"))
        }
        
        // ═══════════════════════════════════════════════════════════════════════════
        // RATE LIMITING - Prevents abuse at scale (millions of users)
        // ═══════════════════════════════════════════════════════════════════════════
        val chatId = "project_$projectId"
        when (val rateLimitResult = rateLimiter.checkTextMessage(userId, chatId)) {
            is com.relo.appie.data.messaging.RateLimitResult.RateLimited -> {
                android.util.Log.w("ChatRepo", "🚫 Rate limited: ${rateLimitResult.reason}")
                return@withContext Result.failure(
                    RateLimitException(rateLimitResult.reason, rateLimitResult.retryAfterMs)
                )
            }
            is com.relo.appie.data.messaging.RateLimitResult.Allowed -> {
                android.util.Log.d("ChatRepo", "✅ Rate limit check passed")
            }
        }
        
        val profile = getUserProfile()
        android.util.Log.d("ChatRepo", "   - profile: ${profile?.name}, role=${profile?.role}")
        android.util.Log.d("ChatRepo", "📤 Calling firestoreDataSource.sendProjectMessage...")
        
        val result = firestoreDataSource.sendProjectMessage(
            projectId = projectId,
            senderId = userId,
            senderName = profile?.name ?: "User",
            senderPhoto = profile?.photoUrl,
            senderRole = profile?.role ?: SenderRole.COMPANION,
            text = text.trim()
        )
        
        if (result.isSuccess) {
            android.util.Log.d("ChatRepo", "✅ sendProjectMessage SUCCESS: ${result.getOrNull()}")
        } else {
            android.util.Log.e("ChatRepo", "❌ sendProjectMessage FAILED: ${result.exceptionOrNull()?.message}")
        }
        android.util.Log.d("ChatRepo", "═══════════════════════════════════════════════════")
        
        result
    }

    /**
     * Send media to project chat
     */
    override suspend fun sendProjectMedia(
        projectId: String,
        file: File,
        type: MessageType,
        durationSec: Int,
        waveform: List<Int>?
    ): Result<String> = withContext(Dispatchers.IO) {
        // TODO: Implement media upload to Firebase Storage
        Result.failure(Exception("Media upload not yet implemented"))
    }

    /**
     * Get project chat details
     */
    override suspend fun getProjectChatInfo(projectId: String): Result<ChatFolder> = withContext(Dispatchers.IO) {
        val folder = firestoreDataSource.getProjectChatFolder(projectId)
        if (folder != null) {
            Result.success(folder)
        } else {
            Result.failure(Exception("Project not found"))
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // PROJECT MEMBERS (Scalable subcollection)
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Add member to project (uses subcollection for scale)
     */
    override suspend fun addProjectMember(
        projectId: String, 
        workerId: String, 
        workerName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        firestoreDataSource.addProjectMember(projectId, workerId, workerName)
    }
    
    /**
     * Remove member from project
     */
    override suspend fun removeProjectMember(
        projectId: String, 
        workerId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        firestoreDataSource.removeProjectMember(projectId, workerId)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // READ RECEIPTS & UNREAD COUNTS
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Mark project chat messages as read
     */
    override suspend fun markProjectMessagesAsRead(projectId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val userId = currentUserId
            
            // Update user's chat meta (for unread count)
            firestoreDataSource.markChatAsRead(userId, "project_$projectId")
            
            // Note: Individual message read receipts are handled by BatchedReadReceiptService
            // when observing messages - this just updates the user's metadata
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Observe unread count for project chat
     */
    override fun observeProjectUnreadCount(projectId: String): Flow<Int> {
        return firestoreDataSource.observeUnreadCount(currentUserId, "project_$projectId")
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // OFFLINE SUPPORT
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Sync pending messages from offline queue
     */
    override suspend fun syncOfflineQueue(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // Get pending messages from Room DB
            val pendingMessages = messageDao.getMessagesByStatus(
                listOf(MessageStatus.PENDING, MessageStatus.SENDING)
            )
            
            // Send each to Firestore
            pendingMessages.forEach { entity ->
                // Determine if global or project message
                if (entity.projectId != null) {
                    firestoreDataSource.sendProjectMessage(
                        projectId = entity.projectId,
                        senderId = entity.senderId,
                        senderName = "", // Will be fetched
                        senderPhoto = null,
                        senderRole = SenderRole.COMPANION,
                        text = entity.text ?: ""
                    )
                }
                // Update local status
                messageDao.updateMessageStatus(entity.messageId, MessageStatus.SENT)
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // HELPERS
    // ═══════════════════════════════════════════════════════════════════════════

    private suspend fun getUserProfile(): UserProfile? {
        cachedUserProfile?.let { return it }
        
        val userId = currentUserId
        if (userId.isEmpty()) return null
        
        // Try to get profile from Firestore first
        var profile = firestoreDataSource.getUserProfile(userId)
        
        // If not found and we have companion session data, create profile from session
        if (profile == null && companionSessionManager.isLoggedIn()) {
            val workerId = companionSessionManager.getWorkerId()
            if (!workerId.isNullOrEmpty()) {
                // Try to get from workers collection using workerId
                profile = firestoreDataSource.getUserProfile(workerId)
                
                // If still null, create a basic profile from session data
                if (profile == null) {
                    profile = UserProfile(
                        userId = workerId,
                        name = "Companion", // Will be fetched from Firestore on next load
                        photoUrl = null,
                        role = SenderRole.COMPANION
                    )
                }
            }
        }
        
        cachedUserProfile = profile
        return profile
    }

    /**
     * Clear cached data (call on logout)
     * This ensures ZERO data leakage between contractor profiles
     * 
     * CRITICAL: Must be called on logout to prevent cross-contractor data leaks
     */
    fun clearCache() {
        cachedUserProfile = null
        cachedContractorId = null
        cachedIsManager = null
        
        // Also clear ChatContainerManager for full isolation
        chatContainerManager.clearAllData()
        
        // Clear rate limiter data for this user
        rateLimiter.clearAll()
        
        // Flush any pending read receipts before logout
        repoScope.launch {
            try {
                batchedReadReceiptService.flushPendingUpdates()
            } catch (e: Exception) {
                android.util.Log.w("ChatRepo", "Failed to flush read receipts on logout: ${e.message}")
            }
        }
        
        android.util.Log.d("ChatRepo", "Cache cleared - full profile isolation")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // ADDITIONAL SAFEGUARDS - Data Integrity Checks
    // ═══════════════════════════════════════════════════════════════════════════════
    
    /**
     * SAFEGUARD: Validate that the current session matches the expected contractorId
     * Call this on app startup or before critical operations
     * 
     * Returns true if session is valid, false if there's a potential data leak risk
     * 
     * ═══════════════════════════════════════════════════════════════════════════
     * ⚠️  CRITICAL: This prevents cross-contractor data leaks
     * ═══════════════════════════════════════════════════════════════════════════
     * 
     * This catches edge cases like:
     * - App crashed during logout (cache not fully cleared)
     * - Firestore offline cache contains stale data
     * - Session state became inconsistent
     * - Different contractor logged in on same device
     */
    suspend fun validateSessionIntegrity(): Boolean = withContext(Dispatchers.IO) {
        val currentFirebaseUid = auth.currentUser?.uid
        val currentCompanionId = companionSessionManager.getWorkerId()
        val sessionContractorId = companionSessionManager.getContractorId()
        
        android.util.Log.d("ChatRepo", "═══════════════════════════════════════════════════")
        android.util.Log.d("ChatRepo", "🔒 SESSION INTEGRITY CHECK (Cross-Contractor Leak Prevention)")
        android.util.Log.d("ChatRepo", "   Firebase UID: $currentFirebaseUid")
        android.util.Log.d("ChatRepo", "   Companion ID: $currentCompanionId")
        android.util.Log.d("ChatRepo", "   Session Contractor ID: $sessionContractorId")
        android.util.Log.d("ChatRepo", "   Cached Contractor ID: $cachedContractorId")
        
        // Case 1: No user logged in - should have no cached data
        if (currentFirebaseUid.isNullOrEmpty() && currentCompanionId.isNullOrEmpty()) {
            if (cachedContractorId != null) {
                android.util.Log.w("ChatRepo", "⚠️ INTEGRITY WARNING: No user logged in but cachedContractorId exists!")
                android.util.Log.w("ChatRepo", "   Clearing stale cache to prevent cross-contractor data leak...")
                clearCache()
                return@withContext false
            }
            android.util.Log.d("ChatRepo", "✅ No user logged in, no stale cache - OK")
            return@withContext true
        }
        
        // Case 2: Firebase user (contractor) logged in - validate contractorId matches their UID
        if (!currentFirebaseUid.isNullOrEmpty()) {
            if (cachedContractorId != null && cachedContractorId != currentFirebaseUid) {
                android.util.Log.w("ChatRepo", "⚠️ INTEGRITY WARNING: Contractor ID mismatch!")
                android.util.Log.w("ChatRepo", "   Expected: $currentFirebaseUid, Cached: $cachedContractorId")
                android.util.Log.w("ChatRepo", "   This could cause CROSS-CONTRACTOR DATA LEAK!")
                android.util.Log.w("ChatRepo", "   Clearing stale cache...")
                clearCache()
                return@withContext false
            }
        }
        
        // Case 3: Companion logged in - validate their linked contractorId matches cache
        if (!currentCompanionId.isNullOrEmpty() && !sessionContractorId.isNullOrEmpty()) {
            if (cachedContractorId != null && cachedContractorId != sessionContractorId) {
                android.util.Log.w("ChatRepo", "⚠️ INTEGRITY WARNING: Companion's Contractor ID mismatch!")
                android.util.Log.w("ChatRepo", "   Expected: $sessionContractorId, Cached: $cachedContractorId")
                android.util.Log.w("ChatRepo", "   This could cause CROSS-CONTRACTOR DATA LEAK!")
                android.util.Log.w("ChatRepo", "   Clearing stale cache...")
                clearCache()
                return@withContext false
            }
        }
        
        android.util.Log.d("ChatRepo", "✅ Session integrity validated - no cross-contractor leak risk")
        android.util.Log.d("ChatRepo", "═══════════════════════════════════════════════════")
        return@withContext true
    }
    
}

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * RATE LIMIT EXCEPTION - Thrown when user exceeds message rate limits
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * This exception allows UI to show appropriate feedback:
 * - Display the reason message to user
 * - Optionally show countdown using retryAfterMs
 * - Temporarily disable send button
 */
class RateLimitException(
    override val message: String,
    val retryAfterMs: Long
) : Exception(message) {
    
    /**
     * Get human-readable retry time
     */
    fun getRetryTimeFormatted(): String {
        val seconds = (retryAfterMs / 1000).toInt()
        return when {
            seconds < 60 -> "$seconds seconds"
            seconds < 3600 -> "${seconds / 60} minutes"
            else -> "${seconds / 3600} hours"
        }
    }
}
