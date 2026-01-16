package com.relo.appie.presentation.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.remote.PresenceState
import com.relo.appie.data.service.PresenceService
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
 * ChatViewModel - DEPRECATED: Use GlobalChatViewModel or ProjectChatViewModel
 * 
 * This ViewModel is kept for backward compatibility but redirects to Global Chat.
 * 1:1 private chats are no longer supported - use Global or Project chats instead.
 */
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val repository: ChatRepository,
    private val presenceService: PresenceService,
    private val auth: com.google.firebase.auth.FirebaseAuth,
    savedStateHandle: androidx.lifecycle.SavedStateHandle
) : ViewModel() {

    private val companionName: String = savedStateHandle["companionName"] ?: "Global Chat"

    private val _messageInput = MutableStateFlow("")
    val messageInput = _messageInput.asStateFlow()

    private val _otherUserPresence = MutableStateFlow(PresenceState(online = false, typing = false))

    // Redirect to global messages
    private val _messages = repository.observeGlobalMessages()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val currentUserId: String
        get() = auth.currentUser?.uid ?: ""

    val uiState = combine(_messages, _messageInput, _otherUserPresence) { messages, input, presence ->
        ChatUiState(
            messages = messages,
            inputText = input,
            chatName = companionName,
            isOnline = presence.online,
            isTyping = presence.typing,
            currentUserId = currentUserId
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChatUiState())

    private var typingJob: Job? = null
    private val typingDebounceMs = 2000L

    init {
        // Note: ChatViewModel is DEPRECATED - use GlobalChatViewModel instead
        // Using a generic chatId for backward compatibility
        presenceService.enterChat("global_chat_legacy")
        markMessagesAsRead()
    }

    private fun markMessagesAsRead() {
        viewModelScope.launch {
            repository.markGlobalMessagesAsRead()
        }
    }

    fun onMessageChange(text: String) {
        _messageInput.value = text
        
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

    fun onSendMessage() {
        val text = _messageInput.value
        if (text.isBlank()) return

        viewModelScope.launch {
            presenceService.stopTyping()
            typingJob?.cancel()
            
            // Send to global chat
            repository.sendGlobalMessage(text)
            _messageInput.value = ""
        }
    }

    override fun onCleared() {
        super.onCleared()
        presenceService.leaveChat()
    }
}

data class ChatUiState(
    val messages: List<Message> = emptyList(),
    val inputText: String = "",
    val chatName: String = "Global Chat",
    val isOnline: Boolean = false,
    val isTyping: Boolean = false,
    val currentUserId: String = ""
)
