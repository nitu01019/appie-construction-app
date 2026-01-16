package com.relo.appie.presentation.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.data.cache.ChatCacheManager
import com.relo.appie.data.remote.FirestoreChatDataSource
import com.relo.appie.data.remote.TypingUser
import com.relo.appie.data.service.MessageDeletionService
import com.relo.appie.data.service.PresenceService
import com.relo.appie.data.service.ReadReceiptService
import com.relo.appie.data.session.CompanionSessionManager
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * GlobalChatViewModel - Manages the global chat for Manager ↔ All Companions
 * 
 * Architecture:
 * - Manager broadcasts to ALL companions
 * - Companions can reply (visible to all in global chat)
 * - Messages stored at: managers/{managerId}/global_chat_messages
 * 
 * Features:
 * - Real-time message updates via Firestore listeners
 * - Typing indicator with debounce
 * - Mark as read when chat opened
 * 
 * AUTHENTICATION:
 * - Managers: Use Firebase Auth (auth.currentUser.uid)
 * - Companions: Use CompanionSessionManager (workerId from OTP login)
 */
@HiltViewModel
class GlobalChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val presenceService: PresenceService,
    private val readReceiptService: ReadReceiptService,
    private val firestoreDataSource: FirestoreChatDataSource,
    private val messageDeletionService: MessageDeletionService,
    private val auth: FirebaseAuth,
    private val companionSessionManager: CompanionSessionManager,
    private val chatCacheManager: ChatCacheManager
) : ViewModel() {

    companion object {
        private const val PAGE_SIZE = 50
    }
    
    // Manager ID for this global chat (used for caching and typing indicator)
    private var managerId: String = ""
    
    // Dynamic chat ID for typing indicators - unique per manager's global chat
    private val globalChatId: String
        get() = if (managerId.isNotEmpty()) "global_chat_$managerId" else "global_chat"

    /**
     * Get current user ID - supports both Firebase Auth (managers) and Companion Session (workers)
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

    private val _messageInput = MutableStateFlow("")
    val messageInput = _messageInput.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)
    
    // Pagination state
    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore = _isLoadingMore.asStateFlow()
    
    private val _hasMoreMessages = MutableStateFlow(true)
    val hasMoreMessages = _hasMoreMessages.asStateFlow()
    
    // Store paginated older messages separately
    private val _olderMessages = MutableStateFlow<List<Message>>(emptyList())
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE-FIRST STRATEGY
    // 1. Load from cache immediately (no skeleton)
    // 2. Firestore listener updates cache in real-time
    // 3. UI shows cached data instantly, updates seamlessly
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    // Cached messages - loaded from ChatCacheManager
    private val _cachedMessages = MutableStateFlow<List<Message>>(emptyList())
    
    // Flag to track if we've loaded from cache
    private var cacheLoaded = false

    // Observe messages in global chat - real-time from Firestore
    // Updates cache automatically for next time
    private val _messages = chatRepository.observeGlobalMessages()
        .catch { e ->
            android.util.Log.e("GlobalChatVM", "Error observing messages: ${e.message}")
            _error.value = e.message
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Unread count
    private val _unreadCount = chatRepository.observeGlobalUnreadCount()
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    
    // Observe typing users - shows "X is typing..." (MINIMAL READS)
    // Only queries users who are actively typing in this chat
    // NOTE: This is initialized lazily after managerId is set in loadFromCache()
    private val _typingUsers = MutableStateFlow<List<TypingUser>>(emptyList())

    val uiState = combine(
        _messages,
        _messageInput,
        _isLoading,
        _error,
        combine(_unreadCount, _typingUsers, _olderMessages, _cachedMessages) { unread, typing, older, cached -> 
            listOf(unread, typing, older, cached) 
        }
    ) { realtimeMessages, input, loading, error, combined ->
        val unread = combined[0] as Int
        @Suppress("UNCHECKED_CAST")
        val typingUsers = combined[1] as List<TypingUser>
        @Suppress("UNCHECKED_CAST")
        val olderMessages = combined[2] as List<Message>
        @Suppress("UNCHECKED_CAST")
        val cachedMessages = combined[3] as List<Message>
        
        // ═══════════════════════════════════════════════════════════════════════════════════════════════
        // CACHE-FIRST DISPLAY LOGIC:
        // 1. If real-time messages exist, use them (Firestore listener connected)
        // 2. If real-time is empty but cache exists, use cache (instant display)
        // 3. Merge with older paginated messages
        // ═══════════════════════════════════════════════════════════════════════════════════════════════
        val primaryMessages = if (realtimeMessages.isNotEmpty()) {
            realtimeMessages
        } else {
            cachedMessages
        }
        
        // Merge real-time/cached messages with older paginated messages
        val oldestPrimaryTimestamp = primaryMessages.minOfOrNull { it.timestamp } ?: Long.MAX_VALUE
        val filteredOlder = olderMessages.filter { it.timestamp < oldestPrimaryTimestamp }
        val allMessages = (filteredOlder + primaryMessages)
            .distinctBy { it.messageId }
            .sortedBy { it.timestamp }
        
        // Filter out current user from typing list
        val othersTyping = typingUsers.filter { it.userId != currentUserId }
        
        // Only show loading if no messages at all (not cached, not from Firestore)
        val shouldShowLoading = loading && allMessages.isEmpty()
        
        GlobalChatUiState(
            messages = allMessages,
            inputText = input,
            currentUserId = currentUserId,
            isLoading = shouldShowLoading,
            error = error,
            unreadCount = unread,
            typingUsers = othersTyping,
            typingText = formatTypingText(othersTyping)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GlobalChatUiState())
    
    /**
     * Format typing users into display text
     * - 1 user: "John is typing..."
     * - 2 users: "John, Mary are typing..."
     * - 3+ users: "John, Mary and 2 others are typing..."
     */
    private fun formatTypingText(typingUsers: List<TypingUser>): String? {
        return when {
            typingUsers.isEmpty() -> null
            typingUsers.size == 1 -> "${typingUsers[0].userName} is typing..."
            typingUsers.size == 2 -> "${typingUsers[0].userName}, ${typingUsers[1].userName} are typing..."
            else -> "${typingUsers[0].userName}, ${typingUsers[1].userName} and ${typingUsers.size - 2} others are typing..."
        }
    }

    private var typingJob: Job? = null
    private val typingDebounceMs = 2000L

    init {
        // ═══════════════════════════════════════════════════════════════════════════════════════════════
        // INITIALIZATION - Cache-first approach
        // ═══════════════════════════════════════════════════════════════════════════════════════════════
        
        // 1. Load from cache FIRST (instant display, no skeleton)
        loadFromCache()
        
        // 2. Initialize presence tracking with current user info
        //    NOTE: enterChat is called INSIDE initializePresenceTracking() AFTER startTracking()
        //    This ensures currentUserId is set before typing indicator can be used
        initializePresenceTracking()
        
        // 3. Mark messages as read when entering chat
        markAsRead()
        
        // 4. Observe real-time messages and update cache
        observeAndCacheMessages()
    }
    
    /**
     * Load messages from cache immediately (no skeleton loading)
     * This provides instant UI display while Firestore listener connects
     * Also starts observing typing users after managerId is determined
     */
    private fun loadFromCache() {
        viewModelScope.launch {
            // ═══════════════════════════════════════════════════════════════════════
            // DEBUG: Trace manager ID resolution
            // ═══════════════════════════════════════════════════════════════════════
            val firebaseUid = auth.currentUser?.uid
            val sessionContractorId = companionSessionManager.getContractorId()
            val sessionWorkerId = companionSessionManager.getWorkerId()
            val sessionWorkerName = companionSessionManager.getWorkerName()
            
            android.util.Log.d("GlobalChatVM", "🔍 DEBUG loadFromCache:")
            android.util.Log.d("GlobalChatVM", "   - Firebase UID: $firebaseUid")
            android.util.Log.d("GlobalChatVM", "   - Session contractorId: $sessionContractorId")
            android.util.Log.d("GlobalChatVM", "   - Session workerId: $sessionWorkerId")
            android.util.Log.d("GlobalChatVM", "   - Session workerName: $sessionWorkerName")
            android.util.Log.d("GlobalChatVM", "   - isLoggedIn: ${companionSessionManager.isLoggedIn()}")
            
            // ═══════════════════════════════════════════════════════════════════════
            // CRITICAL: For companions, contractorId MUST be the manager's ID
            // If contractorId == workerId, that's a DATA BUG - companion was saved 
            // without proper contractorId
            // ═══════════════════════════════════════════════════════════════════════
            val resolvedManagerId = if (!firebaseUid.isNullOrEmpty()) {
                // Manager logged in via Firebase Auth
                firebaseUid
            } else if (!sessionContractorId.isNullOrEmpty() && sessionContractorId != sessionWorkerId) {
                // Companion logged in, contractorId is correctly set to manager's ID
                sessionContractorId
            } else if (!sessionContractorId.isNullOrEmpty()) {
                // contractorId equals workerId - DATA BUG but use it anyway with warning
                android.util.Log.w("GlobalChatVM", "⚠️ DATA BUG: contractorId == workerId. Chat may not work correctly!")
                sessionContractorId
            } else {
                // No valid ID found
                ""
            }
            
            android.util.Log.d("GlobalChatVM", "   - Resolved managerId: $resolvedManagerId")
            
            if (resolvedManagerId.isEmpty()) {
                android.util.Log.w("GlobalChatVM", "⚠️ No manager ID found, showing loading...")
                _isLoading.value = true
                return@launch
            }
            
            managerId = resolvedManagerId
            
            // Try to load from cache
            val cached = chatCacheManager.getGlobalChatMessages(managerId)
            if (cached != null && cached.isNotEmpty()) {
                _cachedMessages.value = cached
                cacheLoaded = true
                android.util.Log.d("GlobalChatVM", "✅ Loaded ${cached.size} messages from cache (instant display)")
            } else {
                // No cache, show loading
                _isLoading.value = true
                android.util.Log.d("GlobalChatVM", "❌ No cache found, showing loading...")
            }
            
            // Start observing typing users now that we have managerId
            observeTypingUsers()
        }
    }
    
    /**
     * Observe typing users for this global chat
     * Called after managerId is set to ensure correct chatId
     */
    private fun observeTypingUsers() {
        viewModelScope.launch {
            android.util.Log.d("GlobalChatVM", "👀 Starting typing observer for chat: $globalChatId")
            firestoreDataSource.observeTypingUsers(globalChatId)
                .catch { e ->
                    android.util.Log.e("GlobalChatVM", "Typing observer error: ${e.message}")
                    emit(emptyList())
                }
                .collect { users ->
                    _typingUsers.value = users
                    android.util.Log.d("GlobalChatVM", "✏️ Typing users updated: ${users.size}")
                }
        }
    }
    
    /**
     * Observe real-time messages and update cache
     * Called after cache is loaded for seamless updates
     * 
     * INSTANT TICKS: Also marks incoming messages as DELIVERED/READ immediately
     * so the sender sees ticks in real-time.
     */
    private fun observeAndCacheMessages() {
        viewModelScope.launch {
            var previousMessageIds = setOf<String>()
            
            _messages.collect { messages ->
                if (messages.isNotEmpty() && managerId.isNotEmpty()) {
                    // Update cache with new messages
                    chatCacheManager.updateGlobalChatCache(managerId, messages)
                    
                    // Hide loading if it was showing
                    if (_isLoading.value) {
                        _isLoading.value = false
                    }
                    
                    // ═══════════════════════════════════════════════════════════════════════
                    // INSTANT TICK UPDATES: Mark NEW incoming messages as DELIVERED then READ
                    // This gives sender instant feedback when recipient's chat is open
                    // ═══════════════════════════════════════════════════════════════════════
                    val currentMessageIds = messages.map { it.messageId }.toSet()
                    val newMessageIds = currentMessageIds - previousMessageIds
                    
                    if (newMessageIds.isNotEmpty() && previousMessageIds.isNotEmpty()) {
                        // Filter to only messages NOT sent by current user
                        val incomingNewMessages = messages
                            .filter { it.messageId in newMessageIds && it.senderId != currentUserId }
                            .map { it.messageId }
                        
                        if (incomingNewMessages.isNotEmpty()) {
                            // Mark as READ immediately (since chat is open)
                            // This will show blue tick to sender instantly
                            readReceiptService.markAllGlobalMessagesAsReadAsync(managerId, currentUserId)
                            android.util.Log.d("GlobalChatVM", "⚡ Instant: Marked ${incomingNewMessages.size} new messages as READ")
                        }
                    }
                    
                    previousMessageIds = currentMessageIds
                    android.util.Log.d("GlobalChatVM", "✅ Cache updated with ${messages.size} messages")
                }
            }
        }
    }
    
    /**
     * Initialize presence tracking with user ID and name
     * This MUST be called for typing indicators to work
     * 
     * IMPORTANT: enterChat() is called AFTER startTracking() to ensure
     * currentUserId is set before typing indicator can be used.
     * 
     * NOTE: This waits for managerId to be set before entering chat
     * to ensure the correct globalChatId is used (with timeout safety).
     */
    private fun initializePresenceTracking() {
        viewModelScope.launch {
            val userId = currentUserId
            if (userId.isEmpty()) {
                android.util.Log.w("GlobalChatVM", "Cannot init presence - no user ID")
                return@launch
            }
            
            // Get user name from repository or session
            val userName = try {
                // Try to get from companion session first
                companionSessionManager.getWorkerName()
                    ?: auth.currentUser?.displayName
                    ?: "User"
            } catch (e: Exception) {
                "User"
            }
            
            android.util.Log.d("GlobalChatVM", "Starting presence tracking: userId=$userId, userName=$userName")
            
            // STEP 1: Start tracking FIRST (sets currentUserId in PresenceService)
            presenceService.startTracking(userId, userName)
            
            // STEP 2: Wait for managerId to be set (from loadFromCache) with timeout
            // This ensures we use the correct chatId for typing indicators
            // Max wait: 5 seconds (100 * 50ms) to prevent infinite loop
            var waitCount = 0
            while (managerId.isEmpty() && waitCount < 100) {
                delay(50)
                waitCount++
            }
            
            if (managerId.isEmpty()) {
                android.util.Log.w("GlobalChatVM", "⚠️ Timeout waiting for managerId, using fallback chatId")
            }
            
            // STEP 3: Enter chat AFTER startTracking and managerId is set (or timeout)
            // This ensures typing indicator will work correctly with unique chatId
            presenceService.enterChat(globalChatId)
            
            android.util.Log.d("GlobalChatVM", "✅ Presence initialized: entered chat $globalChatId")
        }
    }

    /**
     * Mark all global chat messages as read
     * Uses ReadReceiptService for proper WhatsApp-style blue ticks
     */
    private fun markAsRead() {
        viewModelScope.launch {
            // Update user's unread count (legacy)
            chatRepository.markGlobalMessagesAsRead()
            
            // NEW: Mark individual messages as read for blue tick support
            val managerId = chatRepository.getManagerId()
            if (managerId.isNotEmpty() && currentUserId.isNotEmpty()) {
                readReceiptService.markAllGlobalMessagesAsReadAsync(managerId, currentUserId)
            }
        }
    }

    /**
     * Handle text input changes with typing indicator
     */
    fun onMessageChange(text: String) {
        _messageInput.value = text
        
        // Typing indicator with debounce
        if (text.isNotEmpty()) {
            android.util.Log.d("GlobalChatVM", "✏️ User typing, calling startTyping()")
            presenceService.startTyping()
            typingJob?.cancel()
            typingJob = viewModelScope.launch {
                delay(typingDebounceMs)
                android.util.Log.d("GlobalChatVM", "⏱️ Typing debounce ended, calling stopTyping()")
                presenceService.stopTyping()
            }
        } else {
            android.util.Log.d("GlobalChatVM", "🛑 Input empty, calling stopTyping()")
            presenceService.stopTyping()
            typingJob?.cancel()
        }
    }

    /**
     * Send message to global chat
     * Uses OPTIMISTIC UI - clears input INSTANTLY before server confirms
     * This gives WhatsApp-like instant feedback to the user
     */
    fun onSendMessage() {
        val text = _messageInput.value
        if (text.isBlank()) {
            android.util.Log.w("GlobalChatVM", "⚠️ onSendMessage: text is blank, returning")
            return
        }

        android.util.Log.d("GlobalChatVM", "📤 onSendMessage: Sending '$text'")
        android.util.Log.d("GlobalChatVM", "   - currentUserId: $currentUserId")
        android.util.Log.d("GlobalChatVM", "   - managerId: $managerId")
        android.util.Log.d("GlobalChatVM", "   - globalChatId: $globalChatId")

        // OPTIMISTIC UI: Clear input IMMEDIATELY (no delay)
        // This is how WhatsApp achieves instant send feel
        _messageInput.value = ""
        
        // Stop typing indicator immediately
        presenceService.stopTyping()
        typingJob?.cancel()

        viewModelScope.launch {
            _error.value = null
            
            android.util.Log.d("GlobalChatVM", "📤 Calling chatRepository.sendGlobalMessage...")
            
            // Send message to global chat (happens in background)
            val result = chatRepository.sendGlobalMessage(text)
            
            if (result.isSuccess) {
                android.util.Log.d("GlobalChatVM", "✅ Message sent successfully: ${result.getOrNull()}")
            } else {
                // Only show error if send failed - don't restore text to avoid confusion
                val errorMsg = result.exceptionOrNull()?.message ?: "Failed to send message"
                android.util.Log.e("GlobalChatVM", "❌ Message send failed: $errorMsg")
                _error.value = errorMsg
            }
            // Note: We don't set isLoading to avoid flicker for fast operations
        }
    }

    /**
     * Clear error message
     */
    fun clearError() {
        _error.value = null
    }
    
    /**
     * Load older messages (pagination)
     * Called when user scrolls to top of message list
     */
    fun loadMoreMessages() {
        // Prevent multiple simultaneous loads
        if (_isLoadingMore.value || !_hasMoreMessages.value) return
        
        // Get the oldest message timestamp from current messages
        val currentMessages = uiState.value.messages
        val oldestMessage = currentMessages.minByOrNull { it.timestamp }
        val beforeTimestamp = oldestMessage?.timestamp ?: return
        
        viewModelScope.launch {
            _isLoadingMore.value = true
            
            try {
                val olderMessages = chatRepository.loadMoreGlobalMessages(
                    beforeTimestamp = beforeTimestamp,
                    pageSize = PAGE_SIZE
                )
                
                if (olderMessages.isEmpty()) {
                    _hasMoreMessages.value = false
                } else {
                    // Prepend older messages
                    val existingOlder = _olderMessages.value
                    _olderMessages.value = (olderMessages + existingOlder)
                        .distinctBy { it.messageId }
                        .sortedBy { it.timestamp }
                    
                    // If we got fewer than requested, no more messages
                    if (olderMessages.size < PAGE_SIZE) {
                        _hasMoreMessages.value = false
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("GlobalChatVM", "Error loading more messages: ${e.message}")
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE DELETION - WhatsApp Style
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private val _deletionState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val deletionState = _deletionState.asStateFlow()
    
    /**
     * Delete messages for the current user only
     * Messages will be hidden only for this user, others can still see them
     * 
     * @param messageIds List of message IDs to delete
     */
    fun deleteMessagesForMe(messageIds: List<String>) {
        if (managerId.isEmpty() || currentUserId.isEmpty()) return
        
        viewModelScope.launch {
            _deletionState.value = UiState.Loading
            
            var successCount = 0
            var failCount = 0
            
            // Process deletions sequentially for simplicity
            messageIds.forEach { messageId ->
                val result = messageDeletionService.deleteGlobalMessageForMe(
                    managerId = managerId,
                    messageId = messageId,
                    userId = currentUserId
                )
                if (result.isSuccess) successCount++ else failCount++
            }
            
            _deletionState.value = if (failCount == 0) {
                // Update local state immediately for smooth UX
                filterDeletedMessages(messageIds)
                UiState.Success(Unit)
            } else {
                UiState.Error("Failed to delete $failCount message(s)")
            }
            
            android.util.Log.d("GlobalChatVM", "✅ Deleted $successCount messages for me, $failCount failed")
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
        if (managerId.isEmpty() || currentUserId.isEmpty()) return
        
        // SECURITY: Filter to only messages sent by current user
        val ownMessages = messages.filter { it.senderId == currentUserId }
        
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
                val result = messageDeletionService.deleteGlobalMessageForEveryone(
                    managerId = managerId,
                    messageId = message.messageId,
                    senderId = currentUserId
                )
                if (result.isSuccess) successCount++ else failCount++
            }
            
            _deletionState.value = if (failCount == 0) {
                UiState.Success(Unit)
            } else {
                UiState.Error("Failed to delete $failCount message(s) for everyone")
            }
            
            android.util.Log.d("GlobalChatVM", "✅ Deleted $successCount messages for everyone, $failCount failed")
        }
    }
    
    /**
     * Check if user can delete messages for everyone
     * Only returns true if ALL selected messages are sent by current user
     */
    fun canDeleteForEveryone(messages: List<Message>): Boolean {
        return messages.isNotEmpty() && messages.all { it.senderId == currentUserId }
    }
    
    /**
     * Filter out deleted messages from local state (optimistic update)
     */
    private fun filterDeletedMessages(messageIds: List<String>) {
        val currentCached = _cachedMessages.value
        val updatedCached = currentCached.map { message ->
            if (message.messageId in messageIds) {
                message.copy(deletedFor = message.deletedFor + currentUserId)
            } else {
                message
            }
        }.filter { it.isVisibleTo(currentUserId) }
        
        _cachedMessages.value = updatedCached
        
        // Also update older messages if any
        val currentOlder = _olderMessages.value
        val updatedOlder = currentOlder.map { message ->
            if (message.messageId in messageIds) {
                message.copy(deletedFor = message.deletedFor + currentUserId)
            } else {
                message
            }
        }.filter { it.isVisibleTo(currentUserId) }
        
        _olderMessages.value = updatedOlder
    }
    
    /**
     * Reset deletion state after handling
     */
    fun resetDeletionState() {
        _deletionState.value = UiState.Empty
    }

    override fun onCleared() {
        super.onCleared()
        // Leave global chat - clear typing indicator
        presenceService.leaveChat()
    }
}

/**
 * UI State for Global Chat Screen
 */
data class GlobalChatUiState(
    val messages: List<Message> = emptyList(),
    val inputText: String = "",
    val currentUserId: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val unreadCount: Int = 0,
    val typingUsers: List<TypingUser> = emptyList(),
    val typingText: String? = null  // "John is typing..." or "John, Mary are typing..."
)
