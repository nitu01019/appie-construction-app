package com.relo.appie.presentation.ui.project

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.cache.ChatCacheManager
import com.relo.appie.data.remote.FirestoreChatDataSource
import com.relo.appie.data.remote.TypingUser
import com.relo.appie.data.service.MessageDeletionService
import com.relo.appie.data.service.PresenceService
import com.relo.appie.data.service.ReadReceiptService
import com.relo.appie.data.session.CompanionSessionManager
import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ProjectChatViewModel - Manages chat within a specific project
 * 
 * Architecture:
 * - Group chat for Manager + All assigned Companions
 * - Messages stored at: projects/{projectId}/chat_messages
 * 
 * Features:
 * - Real-time message updates
 * - Typing indicator
 * - Mark as read when opened
 * - CACHE-FIRST STRATEGY: Instant display, no skeleton on revisit
 * 
 * AUTHENTICATION:
 * - Managers: Use Firebase Auth (auth.currentUser.uid)
 * - Companions: Use CompanionSessionManager (workerId from OTP login)
 */
@HiltViewModel
class ProjectChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val presenceService: PresenceService,
    private val readReceiptService: ReadReceiptService,
    private val firestoreDataSource: FirestoreChatDataSource,
    private val messageDeletionService: MessageDeletionService,
    private val auth: com.google.firebase.auth.FirebaseAuth,
    private val companionSessionManager: CompanionSessionManager,
    private val projectChatNotificationService: com.relo.appie.data.service.ProjectChatNotificationService,
    private val chatCacheManager: ChatCacheManager
) : ViewModel() {

    private val _projectMessagesState = MutableStateFlow<UiState<List<Message>>>(UiState.Loading)
    val projectMessagesState: StateFlow<UiState<List<Message>>> = _projectMessagesState.asStateFlow()

    private val _sendMessageState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val sendMessageState: StateFlow<UiState<Unit>> = _sendMessageState.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _projectInfo = MutableStateFlow<ChatFolder?>(null)
    val projectInfo: StateFlow<ChatFolder?> = _projectInfo.asStateFlow()
    
    // Typing users - shows "X is typing..." in project chat
    private val _typingUsers = MutableStateFlow<List<TypingUser>>(emptyList())
    val typingUsers: StateFlow<List<TypingUser>> = _typingUsers.asStateFlow()
    
    private val _typingText = MutableStateFlow<String?>(null)
    val typingText: StateFlow<String?> = _typingText.asStateFlow()
    
    // Pagination state
    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()
    
    private val _hasMoreMessages = MutableStateFlow(true)
    val hasMoreMessages: StateFlow<Boolean> = _hasMoreMessages.asStateFlow()
    
    // Store all loaded messages (real-time + paginated)
    private val _allMessages = MutableStateFlow<List<Message>>(emptyList())

    private var currentProjectId: String? = null
    private var typingJob: Job? = null
    private var typingObserverJob: Job? = null
    private val typingDebounceMs = 2000L
    private val pageSize = 50

    /**
     * Initialize project chat - load messages and project info
     * Uses CACHE-FIRST strategy for instant display
     */
    fun initializeProjectChat(projectId: String) {
        currentProjectId = projectId
        
        // ═══════════════════════════════════════════════════════════════════════════════════════════════
        // CACHE-FIRST INITIALIZATION
        // 1. Load from cache FIRST (instant display, no skeleton)
        // 2. Then setup real-time listener
        // ═══════════════════════════════════════════════════════════════════════════════════════════════
        
        // Set this chat as ACTIVE (suppresses notifications for this chat)
        projectChatNotificationService.setActiveChat(projectId)
        
        // Load from cache FIRST for instant display
        loadFromCache(projectId)
        
        // CRITICAL: Initialize presence tracking with user info FIRST
        // enterChat is called INSIDE initializePresenceTracking AFTER startTracking
        // This ensures currentUserId is set before typing indicator can be used
        initializePresenceTracking(projectId)
        
        // Load project info
        loadProjectInfo(projectId)
        
        // Load and observe messages (will update cache)
        loadProjectMessages(projectId)
        
        // Observe typing users
        observeTypingUsers(projectId)
        
        // Mark as read (changes to blue ticks)
        markAsRead(projectId)
    }
    
    /**
     * Load messages from cache immediately (no skeleton loading)
     * Provides instant UI display while Firestore listener connects
     */
    private fun loadFromCache(projectId: String) {
        viewModelScope.launch {
            val cached = chatCacheManager.getProjectChatMessages(projectId)
            if (cached != null && cached.isNotEmpty()) {
                _allMessages.value = cached
                _projectMessagesState.value = UiState.Success(cached)
                android.util.Log.d("ProjectChatVM", "✅ Loaded ${cached.size} messages from cache (instant display)")
            } else {
                // No cache, will show loading state
                android.util.Log.d("ProjectChatVM", "❌ No cache for project $projectId")
            }
        }
    }
    
    /**
     * Initialize presence tracking with user ID and name.
     * This MUST be called for typing indicators to work.
     * Uses local session data - NO database calls!
     * 
     * IMPORTANT: enterChat() is called AFTER startTracking() to ensure
     * currentUserId is set before typing indicator can be used.
     */
    private fun initializePresenceTracking(projectId: String) {
        val userId = getCurrentUserId()
        if (userId.isEmpty()) {
            android.util.Log.w("ProjectChatVM", "Cannot init presence - no user ID")
            return
        }
        
        // Get user name from local sources only - no DB calls
        val userName = companionSessionManager.getWorkerName()  // For companions
            ?: auth.currentUser?.displayName                     // For managers (from Firebase Auth cache)
            ?: "User"
        
        android.util.Log.d("ProjectChatVM", "Starting presence tracking: userId=$userId, userName=$userName")
        
        // STEP 1: Start tracking FIRST (sets currentUserId in PresenceService)
        presenceService.startTracking(userId, userName)
        
        // STEP 2: Enter chat AFTER startTracking (now currentUserId is guaranteed to be set)
        // This ensures typing indicator will work correctly
        val chatId = "project_$projectId"
        presenceService.enterChat(chatId)
        
        android.util.Log.d("ProjectChatVM", "✅ Presence initialized: entered chat $chatId")
    }
    
    /**
     * Observe who is typing in this project chat
     */
    private fun observeTypingUsers(projectId: String) {
        typingObserverJob?.cancel()
        typingObserverJob = viewModelScope.launch {
            firestoreDataSource.observeTypingUsers("project_$projectId")
                .collect { users ->
                    // Filter out current user
                    val currentUserId = getCurrentUserId()
                    val otherTypingUsers = users.filter { it.userId != currentUserId }
                    _typingUsers.value = otherTypingUsers
                    _typingText.value = formatTypingText(otherTypingUsers)
                }
        }
    }
    
    /**
     * Format typing indicator text
     * Examples: "John is typing...", "John and Mary are typing...", "3 people are typing..."
     */
    private fun formatTypingText(users: List<TypingUser>): String? {
        return when {
            users.isEmpty() -> null
            users.size == 1 -> "${users[0].userName} is typing..."
            users.size == 2 -> "${users[0].userName} and ${users[1].userName} are typing..."
            else -> "${users.size} people are typing..."
        }
    }

    private fun loadProjectInfo(projectId: String) {
        viewModelScope.launch {
            val result = chatRepository.getProjectChatInfo(projectId)
            if (result.isSuccess) {
                _projectInfo.value = result.getOrNull()
            }
        }
    }

    /**
     * Load messages for project chat - real-time updates
     * Real-time listener gets last 50 messages, older messages loaded via pagination
     * 
     * CACHE-FIRST: Only shows loading if cache is empty
     * Updates cache automatically for next visit
     * 
     * INSTANT TICKS: Marks incoming messages as DELIVERED/READ immediately
     */
    private fun loadProjectMessages(projectId: String) {
        viewModelScope.launch {
            // Only show loading if we don't have cached data
            if (_allMessages.value.isEmpty()) {
                _projectMessagesState.value = UiState.Loading
            }
            
            var previousMessageIds = setOf<String>()
            
            chatRepository.observeProjectMessages(projectId)
                .catch { e ->
                    // Only show error if we don't have cached data to display
                    if (_allMessages.value.isEmpty()) {
                        _projectMessagesState.value = UiState.Error(e.message ?: "Failed to load messages")
                    }
                    android.util.Log.e("ProjectChatVM", "Error loading messages: ${e.message}")
                }
                .collect { realtimeMessages ->
                    // Merge real-time messages with any older paginated messages
                    val oldestRealtimeTimestamp = realtimeMessages.minOfOrNull { it.timestamp } ?: Long.MAX_VALUE
                    val olderMessages = _allMessages.value.filter { it.timestamp < oldestRealtimeTimestamp }
                    
                    val mergedMessages = (olderMessages + realtimeMessages)
                        .distinctBy { it.messageId }
                        .sortedBy { it.timestamp }
                    
                    _allMessages.value = mergedMessages
                    
                    _projectMessagesState.value = if (mergedMessages.isEmpty()) {
                        UiState.Empty
                    } else {
                        UiState.Success(mergedMessages)
                    }
                    
                    // ═══════════════════════════════════════════════════════════════════════════════════════════════
                    // INSTANT TICK UPDATES: Mark NEW incoming messages as DELIVERED then READ
                    // This gives sender instant feedback when recipient's chat is open
                    // ═══════════════════════════════════════════════════════════════════════════════════════════════
                    val currentMessageIds = realtimeMessages.map { it.messageId }.toSet()
                    val newMessageIds = currentMessageIds - previousMessageIds
                    val currentUserId = getCurrentUserId()
                    
                    if (newMessageIds.isNotEmpty() && previousMessageIds.isNotEmpty()) {
                        // Filter to only messages NOT sent by current user
                        val incomingNewMessages = realtimeMessages
                            .filter { it.messageId in newMessageIds && it.senderId != currentUserId }
                            .map { it.messageId }
                        
                        if (incomingNewMessages.isNotEmpty()) {
                            // Mark as READ immediately (since chat is open)
                            // This will show blue tick to sender instantly
                            readReceiptService.markAllProjectMessagesAsReadAsync(projectId, currentUserId)
                            android.util.Log.d("ProjectChatVM", "⚡ Instant: Marked ${incomingNewMessages.size} new messages as READ")
                        }
                    }
                    
                    previousMessageIds = currentMessageIds
                    
                    // ═══════════════════════════════════════════════════════════════════════════════════════════════
                    // UPDATE CACHE - Store messages for instant display on next visit
                    // ═══════════════════════════════════════════════════════════════════════════════════════════════
                    if (mergedMessages.isNotEmpty()) {
                        chatCacheManager.updateProjectChatCache(projectId, mergedMessages)
                        android.util.Log.d("ProjectChatVM", "✅ Cache updated with ${mergedMessages.size} messages")
                    }
                }
        }
    }
    
    /**
     * Load older messages (pagination)
     * Called when user scrolls to top of message list
     */
    fun loadMoreMessages() {
        val projectId = currentProjectId ?: return
        
        // Prevent multiple simultaneous loads
        if (_isLoadingMore.value || !_hasMoreMessages.value) return
        
        val oldestMessage = _allMessages.value.minByOrNull { it.timestamp }
        val beforeTimestamp = oldestMessage?.timestamp ?: return
        
        viewModelScope.launch {
            _isLoadingMore.value = true
            
            try {
                val olderMessages = firestoreDataSource.loadMoreProjectMessages(
                    projectId = projectId,
                    beforeTimestamp = beforeTimestamp,
                    pageSize = pageSize.toLong()
                )
                
                if (olderMessages.isEmpty()) {
                    _hasMoreMessages.value = false
                } else {
                    // Prepend older messages
                    val currentMessages = _allMessages.value
                    val mergedMessages = (olderMessages + currentMessages)
                        .distinctBy { it.messageId }
                        .sortedBy { it.timestamp }
                    
                    _allMessages.value = mergedMessages
                    _projectMessagesState.value = UiState.Success(mergedMessages)
                    
                    // If we got fewer than requested, no more messages available
                    if (olderMessages.size < pageSize) {
                        _hasMoreMessages.value = false
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("ProjectChatVM", "Error loading more messages: ${e.message}")
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    /**
     * Mark project chat as read
     * Uses ReadReceiptService for proper WhatsApp-style blue ticks
     */
    private fun markAsRead(projectId: String) {
        viewModelScope.launch {
            // Update user's unread count (legacy)
            chatRepository.markProjectMessagesAsRead(projectId)
            
            // NEW: Mark individual messages as read for blue tick support
            val userId = getCurrentUserId()
            if (userId.isNotEmpty()) {
                readReceiptService.markAllProjectMessagesAsReadAsync(projectId, userId)
            }
        }
    }

    /**
     * Handle text input with typing indicator
     */
    fun onMessageChange(text: String) {
        _inputText.value = text
        
        if (currentProjectId == null) return
        
        // Typing indicator with debounce
        // NOTE: enterChat() is already called in initializePresenceTracking()
        if (text.isNotEmpty()) {
            presenceService.startTyping()
            typingJob?.cancel()
            typingJob = viewModelScope.launch {
                delay(typingDebounceMs)
                presenceService.stopTyping()
            }
        } else {
            presenceService.stopTyping()
            typingJob?.cancel()
        }
    }

    /**
     * Send message to project chat
     * 
     * WHATSAPP-STYLE: Clears input INSTANTLY before sending for smooth UX
     */
    fun onSendProjectMessage() {
        val text = _inputText.value
        val projectId = currentProjectId
        
        android.util.Log.d("ProjectChatVM", "onSendProjectMessage called - text: '$text', projectId: $projectId")
        
        if (text.isBlank()) {
            android.util.Log.w("ProjectChatVM", "Message is blank, not sending")
            return
        }
        if (projectId == null) {
            android.util.Log.w("ProjectChatVM", "ProjectId is null, not sending")
            return
        }

        // ═══════════════════════════════════════════════════════════════════════════════════════════════
        // WHATSAPP-STYLE INSTANT CLEAR: Clear input IMMEDIATELY for snappy UX
        // Don't wait for network - user sees input clear instantly like WhatsApp
        // ═══════════════════════════════════════════════════════════════════════════════════════════════
        _inputText.value = "" // Clear input INSTANTLY before sending
        android.util.Log.d("ProjectChatVM", "✅ Input cleared instantly (WhatsApp-style)")
        
        // Stop typing indicator immediately
        presenceService.stopTyping()
        typingJob?.cancel()

        viewModelScope.launch {
            _sendMessageState.value = UiState.Loading
            android.util.Log.d("ProjectChatVM", "Calling chatRepository.sendProjectMessage...")
            
            val result = chatRepository.sendProjectMessage(projectId, text)
            
            android.util.Log.d("ProjectChatVM", "sendProjectMessage result: isSuccess=${result.isSuccess}, error=${result.exceptionOrNull()?.message}")
            
            _sendMessageState.value = if (result.isSuccess) {
                android.util.Log.d("ProjectChatVM", "Message sent successfully")
                UiState.Success(Unit)
            } else {
                // On failure, restore the text so user can retry
                _inputText.value = text
                android.util.Log.e("ProjectChatVM", "Failed to send message, restoring input: ${result.exceptionOrNull()?.message}")
                UiState.Error(result.exceptionOrNull()?.message ?: "Failed to send message")
            }
        }
    }

    fun resetSendMessageState() {
        _sendMessageState.value = UiState.Empty
    }

    /**
     * Get current user ID - supports both Firebase Auth (managers) and Companion Session (workers)
     */
    fun getCurrentUserId(): String {
        // First try Firebase Auth (for managers)
        val firebaseUid = auth.currentUser?.uid
        if (!firebaseUid.isNullOrEmpty()) {
            return firebaseUid
        }
        // Fallback to Companion Session (for workers logged in via OTP)
        return companionSessionManager.getWorkerId() ?: ""
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE DELETION - WhatsApp Style
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private val _deletionState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val deletionState: StateFlow<UiState<Unit>> = _deletionState.asStateFlow()
    
    /**
     * Delete messages for the current user only
     * Messages will be hidden only for this user, others can still see them
     * 
     * @param messageIds List of message IDs to delete
     */
    fun deleteMessagesForMe(messageIds: List<String>) {
        val projectId = currentProjectId ?: return
        val userId = getCurrentUserId()
        if (userId.isEmpty()) return
        
        viewModelScope.launch {
            _deletionState.value = UiState.Loading
            
            var successCount = 0
            var failCount = 0
            
            // Process deletions sequentially for simplicity
            messageIds.forEach { messageId ->
                val result = messageDeletionService.deleteProjectMessageForMe(
                    projectId = projectId,
                    messageId = messageId,
                    userId = userId
                )
                if (result.isSuccess) successCount++ else failCount++
            }
            
            _deletionState.value = if (failCount == 0) {
                // Update local state immediately for smooth UX
                filterDeletedMessages(messageIds, userId)
                UiState.Success(Unit)
            } else {
                UiState.Error("Failed to delete $failCount message(s)")
            }
            
            android.util.Log.d("ProjectChatVM", "✅ Deleted $successCount messages for me, $failCount failed")
        }
    }
    
    /**
     * Delete messages for everyone (only works for own messages)
     * Shows "This message was deleted" placeholder for all users
     * 
     * SECURITY: Only the sender can delete for everyone
     * 
     * @param messages List of messages to delete (must be sent by current user)
     */
    fun deleteMessagesForEveryone(messages: List<Message>) {
        val projectId = currentProjectId ?: return
        val userId = getCurrentUserId()
        if (userId.isEmpty()) return
        
        // SECURITY: Filter to only messages sent by current user
        val ownMessages = messages.filter { it.senderId == userId }
        
        if (ownMessages.isEmpty()) {
            _deletionState.value = UiState.Error("You can only delete your own messages for everyone")
            return
        }
        
        viewModelScope.launch {
            _deletionState.value = UiState.Loading
            
            var successCount = 0
            var failCount = 0
            
            // Process deletions sequentially
            ownMessages.forEach { message ->
                val result = messageDeletionService.deleteProjectMessageForEveryone(
                    projectId = projectId,
                    messageId = message.messageId,
                    senderId = userId
                )
                if (result.isSuccess) successCount++ else failCount++
            }
            
            _deletionState.value = if (failCount == 0) {
                UiState.Success(Unit)
            } else {
                UiState.Error("Failed to delete $failCount message(s) for everyone")
            }
            
            android.util.Log.d("ProjectChatVM", "✅ Deleted $successCount messages for everyone, $failCount failed")
        }
    }
    
    /**
     * Check if user can delete messages for everyone
     * Only returns true if ALL selected messages are sent by current user
     */
    fun canDeleteForEveryone(messages: List<Message>): Boolean {
        val userId = getCurrentUserId()
        return messages.isNotEmpty() && messages.all { it.senderId == userId }
    }
    
    /**
     * Filter out deleted messages from local state (optimistic update)
     */
    private fun filterDeletedMessages(messageIds: List<String>, userId: String) {
        val currentMessages = _allMessages.value
        val updatedMessages = currentMessages.map { message ->
            if (message.messageId in messageIds) {
                message.copy(deletedFor = message.deletedFor + userId)
            } else {
                message
            }
        }.filter { it.isVisibleTo(userId) }
        
        _allMessages.value = updatedMessages
        _projectMessagesState.value = if (updatedMessages.isEmpty()) {
            UiState.Empty
        } else {
            UiState.Success(updatedMessages)
        }
    }
    
    /**
     * Reset deletion state after handling
     */
    fun resetDeletionState() {
        _deletionState.value = UiState.Empty
    }

    override fun onCleared() {
        super.onCleared()
        typingJob?.cancel()
        typingObserverJob?.cancel()
        presenceService.stopTyping()
        presenceService.leaveChat()
        
        // Clear active chat (allow notifications again)
        projectChatNotificationService.setActiveChat(null)
    }
}
