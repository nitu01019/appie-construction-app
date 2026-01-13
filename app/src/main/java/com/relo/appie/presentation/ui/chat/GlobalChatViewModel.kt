package com.relo.appie.presentation.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.data.remote.FirestoreChatDataSource
import com.relo.appie.data.remote.TypingUser
import com.relo.appie.data.service.PresenceService
import com.relo.appie.data.session.CompanionSessionManager
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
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
    private val firestoreDataSource: FirestoreChatDataSource,
    private val auth: FirebaseAuth,
    private val companionSessionManager: CompanionSessionManager
) : ViewModel() {

    companion object {
        const val GLOBAL_CHAT_ID = "global_chat"
        private const val PAGE_SIZE = 50
    }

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

    // Observe messages in global chat - real-time from Firestore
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
    private val _typingUsers = firestoreDataSource.observeTypingUsers(GLOBAL_CHAT_ID)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState = combine(
        _messages,
        _messageInput,
        _isLoading,
        _error,
        combine(_unreadCount, _typingUsers, _olderMessages) { unread, typing, older -> Triple(unread, typing, older) }
    ) { realtimeMessages, input, loading, error, (unread, typingUsers, olderMessages) ->
        // Merge real-time messages with older paginated messages
        val oldestRealtimeTimestamp = realtimeMessages.minOfOrNull { it.timestamp } ?: Long.MAX_VALUE
        val filteredOlder = olderMessages.filter { it.timestamp < oldestRealtimeTimestamp }
        val allMessages = (filteredOlder + realtimeMessages)
            .distinctBy { it.messageId }
            .sortedBy { it.timestamp }
        
        // Filter out current user from typing list
        val othersTyping = typingUsers.filter { it.userId != currentUserId }
        GlobalChatUiState(
            messages = allMessages,
            inputText = input,
            currentUserId = currentUserId,
            isLoading = loading,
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
        // Enter global chat - for presence tracking
        presenceService.enterChat(GLOBAL_CHAT_ID)
        
        // Mark messages as read when entering chat
        markAsRead()
    }

    /**
     * Mark all global chat messages as read
     */
    private fun markAsRead() {
        viewModelScope.launch {
            chatRepository.markGlobalMessagesAsRead()
        }
    }

    /**
     * Handle text input changes with typing indicator
     */
    fun onMessageChange(text: String) {
        _messageInput.value = text
        
        // Typing indicator with debounce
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
     * Send message to global chat
     * Uses OPTIMISTIC UI - clears input INSTANTLY before server confirms
     * This gives WhatsApp-like instant feedback to the user
     */
    fun onSendMessage() {
        val text = _messageInput.value
        if (text.isBlank()) return

        // OPTIMISTIC UI: Clear input IMMEDIATELY (no delay)
        // This is how WhatsApp achieves instant send feel
        _messageInput.value = ""
        
        // Stop typing indicator immediately
        presenceService.stopTyping()
        typingJob?.cancel()

        viewModelScope.launch {
            _error.value = null
            
            // Send message to global chat (happens in background)
            val result = chatRepository.sendGlobalMessage(text)
            
            if (result.isFailure) {
                // Only show error if send failed - don't restore text to avoid confusion
                _error.value = result.exceptionOrNull()?.message ?: "Failed to send message"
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
