package com.relo.appie.presentation.ui.companion

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * ViewModel for Companion Chat List Screen
 * 
 * Shows:
 * 1. Global Chat (always first) - broadcasts from manager
 * 2. Project Chats - one per assigned project
 * 
 * Features:
 * - REAL-TIME updates via Firestore listeners (instant when manager adds to project)
 * - PERSISTENT CACHE - chats load instantly from cache, no skeleton on revisit
 * - Auto-removal when manager removes companion from project
 */
@HiltViewModel
class CompanionChatListViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val auth: FirebaseAuth,
    private val companionSessionManager: com.relo.appie.data.session.CompanionSessionManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    /**
     * Get current user ID - supports both Firebase Auth (managers) and Companion Session (workers)
     * Priority: Firebase Auth > Companion Session (for OTP-logged workers)
     */
    private val currentUserId: String
        get() {
            // First try Firebase Auth
            val firebaseUid = auth.currentUser?.uid
            if (!firebaseUid.isNullOrEmpty()) {
                return firebaseUid
            }
            // Fallback to Companion Session (for workers logged in via OTP)
            return companionSessionManager.getWorkerId() ?: ""
        }
    
    // Persistent cache using SharedPreferences
    private val prefs by lazy { 
        context.getSharedPreferences("companion_chat_cache", Context.MODE_PRIVATE) 
    }
    private val gson = Gson()

    private val _uiState = MutableStateFlow(CompanionChatListUiState())
    val uiState: StateFlow<CompanionChatListUiState> = _uiState.asStateFlow()

    init {
        // Load from cache first (instant display)
        loadFromCache()
        // Then start real-time listener (updates in background)
        loadChatFolders()
    }
    
    /**
     * Load cached chat list instantly (no skeleton loading on revisit)
     */
    private fun loadFromCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    val cachedJson = prefs.getString("project_chats", null)
                    // Global chat removed - no longer caching global chat data
                    
                    if (cachedJson != null) {
                        val type = object : TypeToken<List<ProjectChatItem>>() {}.type
                        val cachedChats: List<ProjectChatItem> = gson.fromJson(cachedJson, type)
                        
                        // Show cached data immediately (no loading state)
                        _uiState.value = CompanionChatListUiState(
                            isLoading = false, // No skeleton - show cached data
                            projectChats = cachedChats
                        )
                        android.util.Log.d("CompanionChatList", "Loaded ${cachedChats.size} chats from cache")
                    }
                } catch (e: Exception) {
                    android.util.Log.w("CompanionChatList", "Cache load error: ${e.message}")
                }
            }
        }
    }
    
    /**
     * Save chat list to persistent cache
     */
    private fun saveToCache(state: CompanionChatListUiState) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    val json = gson.toJson(state.projectChats)
                    prefs.edit()
                        .putString("project_chats", json)
                        .apply()
                    android.util.Log.d("CompanionChatList", "Saved ${state.projectChats.size} chats to cache")
                } catch (e: Exception) {
                    android.util.Log.w("CompanionChatList", "Cache save error: ${e.message}")
                }
            }
        }
    }

    /**
     * Load all chat folders (Global + Project chats)
     * REAL-TIME updates via Flow - instant updates when manager adds/removes companion
     */
    private fun loadChatFolders() {
        viewModelScope.launch {
            // Only show loading if cache is empty
            if (_uiState.value.projectChats.isEmpty()) {
                _uiState.value = _uiState.value.copy(isLoading = true)
            }
            
            chatRepository.observeChatFolders()
                .catch { e ->
                    android.util.Log.e("CompanionChatList", "Error loading chats: ${e.message}")
                    _uiState.value = _uiState.value.copy(isLoading = false)
                }
                .collect { folders ->
                    // Only project chats (global chat removed)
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
                    
                    val newState = CompanionChatListUiState(
                        isLoading = false,
                        projectChats = projectChats
                    )
                    
                    _uiState.value = newState
                    
                    // Save to persistent cache for instant loading next time
                    saveToCache(newState)
                }
        }
    }

    /**
     * Refresh chat list manually
     */
    fun refresh() {
        loadChatFolders()
    }
    
    /**
     * Mark chat as read - clears unread count badge
     * Called when user opens a specific chat
     * Note: Global chat removed - only project chats supported
     */
    @Suppress("UNUSED_PARAMETER")
    fun markChatAsRead(chatId: String, isGlobalChat: Boolean = false) {
        viewModelScope.launch {
            try {
                val userId = currentUserId
                if (userId.isEmpty()) return@launch
                
                val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                
                // Clear project chat unread count (global chat removed)
                firestore.collection("chat_unread")
                    .document(userId)
                    .update("projectChatsUnread.$chatId", com.google.firebase.firestore.FieldValue.delete())
                    .addOnSuccessListener {
                        android.util.Log.d("CompanionChatList", "✅ Marked project chat $chatId as read")
                        // Update local state immediately
                        _uiState.value = _uiState.value.copy(
                            projectChats = _uiState.value.projectChats.map { chat ->
                                if (chat.projectId == chatId) chat.copy(unreadCount = 0) else chat
                            }
                        )
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("CompanionChatList", "Failed to mark project chat as read: ${e.message}")
                    }
            } catch (e: Exception) {
                android.util.Log.e("CompanionChatList", "Error marking chat as read: ${e.message}")
            }
        }
    }
}
