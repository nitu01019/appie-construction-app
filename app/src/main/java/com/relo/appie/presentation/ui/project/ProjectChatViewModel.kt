package com.relo.appie.presentation.ui.project

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.remote.FirestoreChatDataSource
import com.relo.appie.data.remote.TypingUser
import com.relo.appie.data.service.PresenceService
import com.relo.appie.data.session.CompanionSessionManager
import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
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
 * 
 * AUTHENTICATION:
 * - Managers: Use Firebase Auth (auth.currentUser.uid)
 * - Companions: Use CompanionSessionManager (workerId from OTP login)
 */
@HiltViewModel
class ProjectChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val presenceService: PresenceService,
    private val firestoreDataSource: FirestoreChatDataSource,
    private val auth: com.google.firebase.auth.FirebaseAuth,
    private val companionSessionManager: CompanionSessionManager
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
     */
    fun initializeProjectChat(projectId: String) {
        currentProjectId = projectId
        
        // Enter chat for presence tracking
        presenceService.enterChat("project_$projectId")
        
        // Load project info
        loadProjectInfo(projectId)
        
        // Load and observe messages
        loadProjectMessages(projectId)
        
        // Observe typing users
        observeTypingUsers(projectId)
        
        // Mark as read
        markAsRead(projectId)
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
     */
    private fun loadProjectMessages(projectId: String) {
        viewModelScope.launch {
            _projectMessagesState.value = UiState.Loading
            
            chatRepository.observeProjectMessages(projectId)
                .catch { e ->
                    _projectMessagesState.value = UiState.Error(e.message ?: "Failed to load messages")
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
     */
    private fun markAsRead(projectId: String) {
        viewModelScope.launch {
            chatRepository.markProjectMessagesAsRead(projectId)
        }
    }

    /**
     * Handle text input with typing indicator
     */
    fun onMessageChange(text: String) {
        _inputText.value = text
        
        val projectId = currentProjectId ?: return
        
        // Typing indicator with debounce - use project-specific chat ID
        if (text.isNotEmpty()) {
            presenceService.enterChat("project_$projectId")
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

        viewModelScope.launch {
            // Stop typing
            presenceService.stopTyping()
            typingJob?.cancel()
            
            _sendMessageState.value = UiState.Loading
            android.util.Log.d("ProjectChatVM", "Calling chatRepository.sendProjectMessage...")
            
            val result = chatRepository.sendProjectMessage(projectId, text)
            
            android.util.Log.d("ProjectChatVM", "sendProjectMessage result: isSuccess=${result.isSuccess}, error=${result.exceptionOrNull()?.message}")
            
            _sendMessageState.value = if (result.isSuccess) {
                _inputText.value = "" // Clear input
                android.util.Log.d("ProjectChatVM", "Message sent successfully, input cleared")
                UiState.Success(Unit)
            } else {
                android.util.Log.e("ProjectChatVM", "Failed to send message: ${result.exceptionOrNull()?.message}")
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

    override fun onCleared() {
        super.onCleared()
        typingJob?.cancel()
        typingObserverJob?.cancel()
        presenceService.stopTyping()
        presenceService.leaveChat()
    }
}
