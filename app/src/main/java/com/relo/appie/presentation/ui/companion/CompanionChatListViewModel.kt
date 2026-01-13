package com.relo.appie.presentation.ui.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for Companion Chat List Screen
 * 
 * Shows:
 * 1. Global Chat (always first) - broadcasts from manager
 * 2. Project Chats - one per assigned project
 * 
 * Uses the new ChatRepository which handles:
 * - Real-time updates via Firestore listeners
 * - Automatic folder creation when companion is added to project
 */
@HiltViewModel
class CompanionChatListViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val currentUserId: String
        get() = auth.currentUser?.uid ?: ""

    private val _uiState = MutableStateFlow(CompanionChatListUiState())
    val uiState: StateFlow<CompanionChatListUiState> = _uiState.asStateFlow()

    init {
        loadChatFolders()
    }

    /**
     * Load all chat folders (Global + Project chats)
     * Real-time updates via Flow
     */
    private fun loadChatFolders() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            chatRepository.observeChatFolders()
                .catch { e ->
                    android.util.Log.e("CompanionChatList", "Error loading chats: ${e.message}")
                    _uiState.value = _uiState.value.copy(isLoading = false)
                }
                .collect { folders ->
                    // Separate global chat from project chats
                    val globalFolder = folders.firstOrNull { it.type == ChatFolderType.GLOBAL }
                    val projectFolders = folders.filter { it.type == ChatFolderType.PROJECT }
                    
                    // Convert to UI model
                    val projectChats = projectFolders.map { folder ->
                        ProjectChatItem(
                            projectId = folder.projectId ?: folder.id,
                            projectName = folder.name,
                            lastMessage = folder.lastMessage.takeIf { it.isNotEmpty() },
                            lastMessageTime = folder.lastMessageTime.takeIf { it > 0 },
                            unreadCount = folder.unreadCount
                        )
                    }
                    
                    _uiState.value = CompanionChatListUiState(
                        isLoading = false,
                        globalChatUnreadCount = globalFolder?.unreadCount ?: 0,
                        globalChatLastMessage = globalFolder?.lastMessage,
                        globalChatLastMessageTime = globalFolder?.lastMessageTime?.takeIf { it > 0 },
                        projectChats = projectChats
                    )
                }
        }
    }

    /**
     * Refresh chat list manually
     */
    fun refresh() {
        loadChatFolders()
    }
}
