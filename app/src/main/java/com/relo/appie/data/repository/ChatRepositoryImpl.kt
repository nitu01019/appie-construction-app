package com.relo.appie.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.data.local.dao.MessageDao
import com.relo.appie.data.local.entity.MessageEntity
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
    private val companionSessionManager: CompanionSessionManager
) : ChatRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    // Cache for current user's profile
    private var cachedUserProfile: UserProfile? = null
    private var cachedManagerId: String? = null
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
        
        // Combine global chat + project chats with REAL-TIME project IDs
        projectIdsFlow.flatMapLatest { projectIds ->
            android.util.Log.d("ChatRepo", "observeChatFolders: projectIds updated (count=${projectIds.size})")
            
            combine(
                firestoreDataSource.observeGlobalChatMeta(managerId, userId),
                if (projectIds.isNotEmpty()) {
                    firestoreDataSource.observeProjectChatFolders(projectIds)
                } else {
                    flowOf(emptyList())
                }
            ) { globalFolder, projectFolders ->
                android.util.Log.d("ChatRepo", "observeChatFolders: globalFolder=${globalFolder.name}, projectFolders=${projectFolders.size}")
                // Global chat always first, then projects sorted by last message time
                listOf(globalFolder) + projectFolders.sortedByDescending { it.lastMessageTime }
            }
        }.collect { emit(it) }
    }

    /**
     * Get manager ID for the current user
     * - For managers: returns their own ID
     * - For companions: returns their linked contractor/manager ID
     */
    override suspend fun getManagerId(): String = withContext(Dispatchers.IO) {
        // Return cached value if available
        cachedManagerId?.let { return@withContext it }
        
        val userId = currentUserId
        if (userId.isEmpty()) {
            android.util.Log.w("ChatRepo", "getManagerId: No user ID available")
            return@withContext ""
        }
        
        // First check if this is a companion with stored contractorId
        val sessionContractorId = companionSessionManager.getContractorId()
        if (!sessionContractorId.isNullOrEmpty()) {
            android.util.Log.d("ChatRepo", "getManagerId: Using session contractorId: $sessionContractorId")
            cachedManagerId = sessionContractorId
            cachedIsManager = false
            return@withContext sessionContractorId
        }
        
        // Check if user is a manager (Firebase Auth user)
        val isManager = firestoreDataSource.isManager(userId)
        cachedIsManager = isManager
        
        val managerId = if (isManager) {
            android.util.Log.d("ChatRepo", "getManagerId: User is manager, ID: $userId")
            userId // Manager's own ID
        } else {
            // Companion - get their linked manager from Firestore
            val linkedManager = firestoreDataSource.getManagerIdForCompanion(userId)
            android.util.Log.d("ChatRepo", "getManagerId: Companion linked to manager: $linkedManager")
            linkedManager ?: userId
        }
        
        cachedManagerId = managerId
        managerId
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GLOBAL CHAT
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Observe messages in global chat (REAL-TIME)
     */
    override fun observeGlobalMessages(): Flow<List<Message>> = flow {
        val managerId = getManagerId()
        if (managerId.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        
        firestoreDataSource.observeGlobalMessages(managerId).collect { emit(it) }
    }
    
    /**
     * Load older global messages (PAGINATION)
     */
    override suspend fun loadMoreGlobalMessages(beforeTimestamp: Long, pageSize: Int): List<Message> = 
        withContext(Dispatchers.IO) {
            val managerId = getManagerId()
            if (managerId.isEmpty()) return@withContext emptyList()
            
            firestoreDataSource.loadMoreGlobalMessages(managerId, beforeTimestamp, pageSize.toLong())
        }

    /**
     * Send message to global chat
     */
    override suspend fun sendGlobalMessage(text: String): Result<String> = withContext(Dispatchers.IO) {
        val userId = currentUserId
        android.util.Log.d("ChatRepo", "═══════════════════════════════════════════════════")
        android.util.Log.d("ChatRepo", "📤 sendGlobalMessage START")
        android.util.Log.d("ChatRepo", "   - userId: $userId")
        android.util.Log.d("ChatRepo", "   - text: ${text.take(50)}...")
        android.util.Log.d("ChatRepo", "   - auth.currentUser?.uid: ${auth.currentUser?.uid}")
        android.util.Log.d("ChatRepo", "   - companionSession.workerId: ${companionSessionManager.getWorkerId()}")
        android.util.Log.d("ChatRepo", "   - companionSession.contractorId: ${companionSessionManager.getContractorId()}")
        
        if (userId.isEmpty()) {
            android.util.Log.e("ChatRepo", "❌ sendGlobalMessage: User not logged in!")
            return@withContext Result.failure(Exception("User not logged in"))
        }
        if (text.isBlank()) {
            android.util.Log.e("ChatRepo", "❌ sendGlobalMessage: Message is empty!")
            return@withContext Result.failure(Exception("Message cannot be empty"))
        }
        
        val managerId = getManagerId()
        val profile = getUserProfile()
        android.util.Log.d("ChatRepo", "   - managerId: $managerId")
        android.util.Log.d("ChatRepo", "   - profile: ${profile?.name}, role=${profile?.role}")
        
        if (managerId.isEmpty()) {
            android.util.Log.e("ChatRepo", "❌ sendGlobalMessage: managerId is empty!")
            return@withContext Result.failure(Exception("Manager ID not found"))
        }
        
        android.util.Log.d("ChatRepo", "📤 Calling firestoreDataSource.sendGlobalMessage...")
        
        val result = firestoreDataSource.sendGlobalMessage(
            managerId = managerId,
            senderId = userId,
            senderName = profile?.name ?: "User",
            senderPhoto = profile?.photoUrl,
            senderRole = profile?.role ?: SenderRole.COMPANION,
            text = text.trim()
        )
        
        if (result.isSuccess) {
            android.util.Log.d("ChatRepo", "✅ sendGlobalMessage SUCCESS: ${result.getOrNull()}")
        } else {
            android.util.Log.e("ChatRepo", "❌ sendGlobalMessage FAILED: ${result.exceptionOrNull()?.message}")
        }
        android.util.Log.d("ChatRepo", "═══════════════════════════════════════════════════")
        
        result
    }

    /**
     * Send media to global chat
     */
    override suspend fun sendGlobalMedia(
        file: File,
        type: MessageType,
        durationSec: Int,
        waveform: List<Int>?
    ): Result<String> = withContext(Dispatchers.IO) {
        // TODO: Implement media upload to Firebase Storage
        // For now, return failure
        Result.failure(Exception("Media upload not yet implemented"))
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // PROJECT CHAT
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Observe messages in a project chat (REAL-TIME)
     */
    override fun observeProjectMessages(projectId: String): Flow<List<Message>> {
        return firestoreDataSource.observeProjectMessages(projectId)
    }
    
    /**
     * Load older project messages (PAGINATION)
     */
    override suspend fun loadMoreProjectMessages(
        projectId: String, 
        beforeTimestamp: Long, 
        pageSize: Int
    ): List<Message> = withContext(Dispatchers.IO) {
        firestoreDataSource.loadMoreProjectMessages(projectId, beforeTimestamp, pageSize.toLong())
    }

    /**
     * Send message to project chat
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
     * Mark global chat messages as read
     */
    override suspend fun markGlobalMessagesAsRead(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val managerId = getManagerId()
            firestoreDataSource.markChatAsRead(currentUserId, "global_$managerId")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Mark project chat messages as read
     */
    override suspend fun markProjectMessagesAsRead(projectId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firestoreDataSource.markChatAsRead(currentUserId, "project_$projectId")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Observe unread count for global chat
     */
    override fun observeGlobalUnreadCount(): Flow<Int> = flow {
        val managerId = getManagerId()
        firestoreDataSource.observeUnreadCount(currentUserId, "global_$managerId").collect { emit(it) }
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
     */
    fun clearCache() {
        cachedUserProfile = null
        cachedManagerId = null
        cachedIsManager = null
        android.util.Log.d("ChatRepo", "Cache cleared")
    }
}
