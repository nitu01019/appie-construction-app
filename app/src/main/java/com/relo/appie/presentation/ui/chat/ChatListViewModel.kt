package com.relo.appie.presentation.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.cache.CacheManager
import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.repository.ChatRepository
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ChatListViewModel - Manages the list of chat folders for Manager
 * 
 * Shows:
 * 1. Global Chat (always first) - broadcasts to all companions
 * 2. Project Chats - one per project with assigned companions
 * 
 * Features:
 * - REAL-TIME updates via Firestore listeners
 * - PERSISTENT CACHE - chats load instantly from cache
 * - Unread count badges (WhatsApp-style green)
 */
@HiltViewModel
class ChatListViewModel @Inject constructor(
    private val workerRepository: WorkerRepository,
    private val chatRepository: ChatRepository,
    private val auth: com.google.firebase.auth.FirebaseAuth,
    private val cacheManager: CacheManager
) : ViewModel() {

    companion object {
        private const val CACHE_KEY_WORKERS = "chat_list_workers"
        private const val CACHE_KEY_CHAT_FOLDERS = "manager_chat_folders"
    }

    private val _uiState = MutableStateFlow<ChatListUiState>(ChatListUiState.Loading)
    val uiState: StateFlow<ChatListUiState> = _uiState.asStateFlow()

    init {
        loadChatFolders()
    }

    /**
     * Load chat folders (Global + Project chats) with real-time updates
     * 
     * CRITICAL: Also fetches companion count to determine if Global Chat should be shown
     * Global chat is ONLY visible when companionCount >= 1
     */
    private fun loadChatFolders() {
        val currentUserId = auth.currentUser?.uid
        if (currentUserId == null) {
            _uiState.value = ChatListUiState.Error("User not logged in")
            return
        }

        viewModelScope.launch {
            // Fetch companion count first - this determines if Global Chat is visible
            var companionCount = 0
            try {
                workerRepository.getAllWorkers(currentUserId).collect { result ->
                    if (result is Resource.Success) {
                        companionCount = result.data?.size ?: 0
                        android.util.Log.d("ChatListVM", "📊 Companion count: $companionCount")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("ChatListVM", "Failed to get companion count: ${e.message}")
            }
            
            // Load from cache first for instant display
            val cachedFolders = cacheManager.get<List<ChatFolder>>(CACHE_KEY_CHAT_FOLDERS)
            if (cachedFolders != null && cachedFolders.isNotEmpty()) {
                // Global chat removed - only project chats
                val projectFolders = cachedFolders.filter { it.type == ChatFolderType.PROJECT }
                
                _uiState.value = ChatListUiState.Success(
                    workers = emptyList(),
                    projectChats = projectFolders.map { folder ->
                        ManagerProjectChatItem(
                            projectId = folder.projectId ?: folder.id,
                            projectName = folder.name,
                            lastMessage = folder.lastMessage.takeIf { it.isNotEmpty() },
                            lastMessageTime = folder.lastMessageTime.takeIf { it > 0 },
                            unreadCount = folder.unreadCount
                        )
                    },
                    companionCount = companionCount
                )
                android.util.Log.d("ChatListVM", "✅ Loaded ${cachedFolders.size} chat folders from cache")
            }
            
            // Start real-time listener for chat folders
            chatRepository.observeChatFolders()
                .catch { e ->
                    android.util.Log.e("ChatListVM", "Error loading chat folders: ${e.message}")
                    if (cachedFolders.isNullOrEmpty()) {
                        _uiState.value = ChatListUiState.Error("Failed to load chats")
                    }
                }
                .collect { folders ->
                    // Global chat removed - only project chats
                    val projectFolders = folders.filter { it.type == ChatFolderType.PROJECT }
                    
                    // Update cache
                    if (folders.isNotEmpty()) {
                        cacheManager.put(CACHE_KEY_CHAT_FOLDERS, folders)
                    }
                    
                    _uiState.value = ChatListUiState.Success(
                        workers = emptyList(),
                        projectChats = projectFolders.map { folder ->
                            ManagerProjectChatItem(
                                projectId = folder.projectId ?: folder.id,
                                projectName = folder.name,
                                lastMessage = folder.lastMessage.takeIf { it.isNotEmpty() },
                                lastMessageTime = folder.lastMessageTime.takeIf { it > 0 },
                                unreadCount = folder.unreadCount
                            )
                        },
                        companionCount = companionCount
                    )
                    
                    android.util.Log.d("ChatListVM", "✅ Real-time update: ${folders.size} chat folders, companions: $companionCount")
                }
        }
    }

    fun loadWorkers() {
        val currentContractorId = auth.currentUser?.uid
        if (currentContractorId == null) {
            _uiState.value = ChatListUiState.Error("User not logged in")
            return
        }

        viewModelScope.launch {
            // ═══════════════════════════════════════════════════════════════════════════════════════════════
            // CACHE-FIRST: Load from cache immediately for instant display
            // ═══════════════════════════════════════════════════════════════════════════════════════════════
            val cachedWorkers = cacheManager.get<List<Worker>>(CACHE_KEY_WORKERS)
            if (cachedWorkers != null && cachedWorkers.isNotEmpty()) {
                _uiState.value = ChatListUiState.Success(cachedWorkers)
                android.util.Log.d("ChatListVM", "✅ Loaded ${cachedWorkers.size} workers from cache (instant display)")
            } else {
                _uiState.value = ChatListUiState.Loading
            }
            
            // Fetch fresh data in background
            workerRepository.getAllWorkers(currentContractorId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        val workers = result.data ?: emptyList()
                        
                        // Update cache
                        if (workers.isNotEmpty()) {
                            cacheManager.put(CACHE_KEY_WORKERS, workers)
                            android.util.Log.d("ChatListVM", "✅ Cache updated with ${workers.size} workers")
                        }
                        
                        _uiState.value = if (workers.isEmpty()) {
                            ChatListUiState.Empty
                        } else {
                            ChatListUiState.Success(workers)
                        }
                    }
                    is Resource.Error -> {
                        // Only show error if we don't have cached data
                        if (cachedWorkers.isNullOrEmpty()) {
                            _uiState.value = ChatListUiState.Error(result.message ?: "Failed to load companions")
                        }
                    }
                    is Resource.Loading -> {
                        // Only show loading if we don't have cached data
                        if (cachedWorkers.isNullOrEmpty()) {
                            _uiState.value = ChatListUiState.Loading
                        }
                    }
                }
            }
        }
    }
    
    /**
     * Refresh chat folders
     */
    fun refresh() {
        loadChatFolders()
    }
}

/**
 * Data class for Manager's project chat item
 */
data class ManagerProjectChatItem(
    val projectId: String,
    val projectName: String,
    val lastMessage: String?,
    val lastMessageTime: Long?,
    val unreadCount: Int
)

sealed class ChatListUiState {
    object Loading : ChatListUiState()
    object Empty : ChatListUiState()
    data class Success(
        val workers: List<Worker> = emptyList(),
        // Global chat removed - only project chats
        val projectChats: List<ManagerProjectChatItem> = emptyList(),
        val companionCount: Int = 0
    ) : ChatListUiState()
    data class Error(val message: String) : ChatListUiState()
}
