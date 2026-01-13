package com.relo.appie.data.service

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.relo.appie.data.remote.FirestoreChatDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Presence Service - Manages online/offline status and typing indicator
 * 
 * This service:
 * 1. Sets user ONLINE when app is in foreground
 * 2. Sets user OFFLINE when app goes to background
 * 3. Manages typing indicator for active chats
 * 
 * Uses ProcessLifecycleOwner to detect app foreground/background transitions.
 */
@Singleton
class PresenceService @Inject constructor(
    private val chatDataSource: FirestoreChatDataSource,
    private val application: Application
) : DefaultLifecycleObserver {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var currentUserId: String? = null
    private var currentUserName: String? = null
    private var currentChatId: String? = null

    /**
     * Initialize presence tracking for a user.
     * Call this after successful login.
     * @param userId The user's unique ID
     * @param userName The user's display name (for typing indicator)
     */
    fun startTracking(userId: String, userName: String? = null) {
        currentUserId = userId
        currentUserName = userName
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        setOnline()
    }

    /**
     * Stop presence tracking.
     * Call this on logout.
     */
    fun stopTracking() {
        setOffline()
        ProcessLifecycleOwner.get().lifecycle.removeObserver(this)
        currentUserId = null
    }

    // ═══════════════════════════════════════════════════════════════════════
    // LIFECYCLE CALLBACKS (App foreground/background detection)
    // ═══════════════════════════════════════════════════════════════════════

    override fun onStart(owner: LifecycleOwner) {
        // App came to foreground
        setOnline()
    }

    override fun onStop(owner: LifecycleOwner) {
        // App went to background
        setOffline()
    }

    // ═══════════════════════════════════════════════════════════════════════
    // ONLINE/OFFLINE STATUS
    // ═══════════════════════════════════════════════════════════════════════

    private fun setOnline() {
        val userId = currentUserId ?: return
        serviceScope.launch {
            chatDataSource.setPresence(userId, online = true)
        }
    }

    private fun setOffline() {
        val userId = currentUserId ?: return
        serviceScope.launch {
            chatDataSource.setPresence(userId, online = false)
            // Also clear typing indicator
            currentChatId?.let { chatId ->
                chatDataSource.setTyping(userId, chatId, typing = false)
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // TYPING INDICATOR
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Call when user enters a chat screen
     */
    fun enterChat(chatId: String) {
        currentChatId = chatId
    }

    /**
     * Call when user leaves a chat screen
     */
    fun leaveChat() {
        val userId = currentUserId ?: return
        val chatId = currentChatId ?: return
        
        serviceScope.launch {
            chatDataSource.setTyping(userId, chatId, typing = false)
        }
        currentChatId = null
    }

    /**
     * Call when user starts typing
     */
    fun startTyping() {
        val userId = currentUserId ?: return
        val chatId = currentChatId ?: return
        
        serviceScope.launch {
            chatDataSource.setTyping(userId, chatId, typing = true, userName = currentUserName)
        }
    }

    /**
     * Call when user stops typing (after debounce)
     */
    fun stopTyping() {
        val userId = currentUserId ?: return
        val chatId = currentChatId ?: return
        
        serviceScope.launch {
            chatDataSource.setTyping(userId, chatId, typing = false, userName = null)
        }
    }
    
    /**
     * Update the current user's display name
     * Useful when profile is loaded after login
     */
    fun updateUserName(userName: String) {
        currentUserName = userName
    }

    /**
     * Get current user ID (for ACK operations)
     */
    fun getCurrentUserId(): String? = currentUserId
}
