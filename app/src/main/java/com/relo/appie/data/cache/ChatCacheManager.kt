package com.relo.appie.data.cache

import com.relo.appie.domain.model.Message
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * CHAT CACHE MANAGER - In-Memory Cache for Chat Messages
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * PURPOSE:
 * - Prevents skeleton loading every time user opens a chat
 * - Reduces Firebase reads (saves costs & bandwidth)
 * - Provides instant UI display while background sync happens
 * - Supports real-time updates via Firestore listeners
 * 
 * CACHE STRATEGY:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │ 1. CACHE-FIRST: Show cached data immediately (no skeleton)                                      │
 * │ 2. BACKGROUND SYNC: Firestore listener updates cache in real-time                               │
 * │ 3. SMART REFRESH: Only fetch if cache is empty or stale                                        │
 * │ 4. INCREMENTAL UPDATE: New messages are added to cache, not full refresh                       │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * CACHE TYPES:
 * - Global Chat: managers/{managerId}/global_chat_messages
 * - Project Chat: projects/{projectId}/chat_messages
 * - Chat List: List of all chats with last message preview
 * 
 * SCALABILITY:
 * - LRU eviction for old messages (keeps last 100 per chat)
 * - Separate cache per chat ID
 * - Thread-safe with Mutex
 * - Memory-efficient with message count limits
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class ChatCacheManager @Inject constructor() {
    
    companion object {
        private const val TAG = "ChatCacheManager"
        
        // Cache configuration
        private const val MAX_MESSAGES_PER_CHAT = 100  // Keep last 100 messages in memory
        private const val CACHE_TTL_MS = 30 * 60 * 1000L  // 30 minutes TTL
        private const val MAX_CACHED_CHATS = 20  // Max number of chats to keep in memory
    }
    
    private val mutex = Mutex()
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // GLOBAL CHAT CACHE
    // Key: managerId
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private val globalChatCache = mutableMapOf<String, ChatCacheEntry>()
    private val _globalChatFlow = MutableStateFlow<Map<String, List<Message>>>(emptyMap())
    val globalChatFlow: StateFlow<Map<String, List<Message>>> = _globalChatFlow.asStateFlow()
    
    /**
     * Get cached global chat messages
     * Returns immediately if cache is valid
     */
    suspend fun getGlobalChatMessages(managerId: String): List<Message>? {
        return mutex.withLock {
            val entry = globalChatCache[managerId]
            if (entry != null && !entry.isExpired()) {
                android.util.Log.d(TAG, "✅ Global chat cache HIT for $managerId (${entry.messages.size} messages)")
                entry.messages
            } else {
                android.util.Log.d(TAG, "❌ Global chat cache MISS for $managerId")
                globalChatCache.remove(managerId)
                null
            }
        }
    }
    
    /**
     * Check if global chat has valid cache
     */
    suspend fun hasValidGlobalChatCache(managerId: String): Boolean {
        return mutex.withLock {
            val entry = globalChatCache[managerId]
            entry != null && !entry.isExpired() && entry.messages.isNotEmpty()
        }
    }
    
    /**
     * Update global chat cache with new messages
     * Called by Firestore listener for real-time updates
     */
    suspend fun updateGlobalChatCache(managerId: String, messages: List<Message>) {
        mutex.withLock {
            // Keep only last MAX_MESSAGES_PER_CHAT messages
            val trimmedMessages = messages.takeLast(MAX_MESSAGES_PER_CHAT)
            
            globalChatCache[managerId] = ChatCacheEntry(
                messages = trimmedMessages,
                timestamp = System.currentTimeMillis()
            )
            
            // Update flow for reactive UI
            _globalChatFlow.value = _globalChatFlow.value.toMutableMap().apply {
                this[managerId] = trimmedMessages
            }
            
            android.util.Log.d(TAG, "✅ Global chat cache UPDATED for $managerId (${trimmedMessages.size} messages)")
            
            // Evict old caches if too many
            evictOldCaches(globalChatCache)
        }
    }
    
    /**
     * Add a single message to global chat cache (for optimistic UI updates)
     */
    suspend fun addMessageToGlobalCache(managerId: String, message: Message) {
        mutex.withLock {
            val entry = globalChatCache[managerId]
            if (entry != null) {
                val updatedMessages = (entry.messages + message).takeLast(MAX_MESSAGES_PER_CHAT)
                globalChatCache[managerId] = entry.copy(
                    messages = updatedMessages,
                    timestamp = System.currentTimeMillis()
                )
                
                _globalChatFlow.value = _globalChatFlow.value.toMutableMap().apply {
                    this[managerId] = updatedMessages
                }
                
                android.util.Log.d(TAG, "✅ Added message to global cache: ${message.messageId}")
            }
        }
    }
    
    /**
     * Update a single message in global chat cache
     */
    suspend fun updateMessageInGlobalCache(managerId: String, updatedMessage: Message) {
        mutex.withLock {
            val entry = globalChatCache[managerId]
            if (entry != null) {
                val updatedMessages = entry.messages.map { 
                    if (it.messageId == updatedMessage.messageId) updatedMessage else it 
                }
                globalChatCache[managerId] = entry.copy(
                    messages = updatedMessages,
                    timestamp = System.currentTimeMillis()
                )
                
                _globalChatFlow.value = _globalChatFlow.value.toMutableMap().apply {
                    this[managerId] = updatedMessages
                }
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PROJECT CHAT CACHE
    // Key: projectId
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private val projectChatCache = mutableMapOf<String, ChatCacheEntry>()
    private val _projectChatFlow = MutableStateFlow<Map<String, List<Message>>>(emptyMap())
    val projectChatFlow: StateFlow<Map<String, List<Message>>> = _projectChatFlow.asStateFlow()
    
    /**
     * Get cached project chat messages
     * Returns immediately if cache is valid
     */
    suspend fun getProjectChatMessages(projectId: String): List<Message>? {
        return mutex.withLock {
            val entry = projectChatCache[projectId]
            if (entry != null && !entry.isExpired()) {
                android.util.Log.d(TAG, "✅ Project chat cache HIT for $projectId (${entry.messages.size} messages)")
                entry.messages
            } else {
                android.util.Log.d(TAG, "❌ Project chat cache MISS for $projectId")
                projectChatCache.remove(projectId)
                null
            }
        }
    }
    
    /**
     * Check if project chat has valid cache
     */
    suspend fun hasValidProjectChatCache(projectId: String): Boolean {
        return mutex.withLock {
            val entry = projectChatCache[projectId]
            entry != null && !entry.isExpired() && entry.messages.isNotEmpty()
        }
    }
    
    /**
     * Update project chat cache with new messages
     * Called by Firestore listener for real-time updates
     */
    suspend fun updateProjectChatCache(projectId: String, messages: List<Message>) {
        mutex.withLock {
            // Keep only last MAX_MESSAGES_PER_CHAT messages
            val trimmedMessages = messages.takeLast(MAX_MESSAGES_PER_CHAT)
            
            projectChatCache[projectId] = ChatCacheEntry(
                messages = trimmedMessages,
                timestamp = System.currentTimeMillis()
            )
            
            // Update flow for reactive UI
            _projectChatFlow.value = _projectChatFlow.value.toMutableMap().apply {
                this[projectId] = trimmedMessages
            }
            
            android.util.Log.d(TAG, "✅ Project chat cache UPDATED for $projectId (${trimmedMessages.size} messages)")
            
            // Evict old caches if too many
            evictOldCaches(projectChatCache)
        }
    }
    
    /**
     * Add a single message to project chat cache (for optimistic UI updates)
     */
    suspend fun addMessageToProjectCache(projectId: String, message: Message) {
        mutex.withLock {
            val entry = projectChatCache[projectId]
            if (entry != null) {
                val updatedMessages = (entry.messages + message).takeLast(MAX_MESSAGES_PER_CHAT)
                projectChatCache[projectId] = entry.copy(
                    messages = updatedMessages,
                    timestamp = System.currentTimeMillis()
                )
                
                _projectChatFlow.value = _projectChatFlow.value.toMutableMap().apply {
                    this[projectId] = updatedMessages
                }
                
                android.util.Log.d(TAG, "✅ Added message to project cache: ${message.messageId}")
            }
        }
    }
    
    /**
     * Update a single message in project chat cache
     */
    suspend fun updateMessageInProjectCache(projectId: String, updatedMessage: Message) {
        mutex.withLock {
            val entry = projectChatCache[projectId]
            if (entry != null) {
                val updatedMessages = entry.messages.map { 
                    if (it.messageId == updatedMessage.messageId) updatedMessage else it 
                }
                projectChatCache[projectId] = entry.copy(
                    messages = updatedMessages,
                    timestamp = System.currentTimeMillis()
                )
                
                _projectChatFlow.value = _projectChatFlow.value.toMutableMap().apply {
                    this[projectId] = updatedMessages
                }
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CHAT LIST CACHE (for ChatListScreen - shows all chats with preview)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    data class ChatPreview(
        val chatId: String,
        val chatType: String, // "global" or "project"
        val name: String,
        val lastMessage: String?,
        val lastMessageTime: Long?,
        val unreadCount: Int,
        val photoUrl: String?
    )
    
    private var chatListCache: List<ChatPreview>? = null
    private var chatListCacheTime: Long = 0L
    private val _chatListFlow = MutableStateFlow<List<ChatPreview>>(emptyList())
    val chatListFlow: StateFlow<List<ChatPreview>> = _chatListFlow.asStateFlow()
    
    /**
     * Get cached chat list
     */
    suspend fun getChatList(): List<ChatPreview>? {
        return mutex.withLock {
            if (chatListCache != null && System.currentTimeMillis() - chatListCacheTime < CACHE_TTL_MS) {
                android.util.Log.d(TAG, "✅ Chat list cache HIT (${chatListCache?.size} chats)")
                chatListCache
            } else {
                android.util.Log.d(TAG, "❌ Chat list cache MISS")
                null
            }
        }
    }
    
    /**
     * Update chat list cache
     */
    suspend fun updateChatListCache(chats: List<ChatPreview>) {
        mutex.withLock {
            chatListCache = chats
            chatListCacheTime = System.currentTimeMillis()
            _chatListFlow.value = chats
            android.util.Log.d(TAG, "✅ Chat list cache UPDATED (${chats.size} chats)")
        }
    }
    
    /**
     * Check if chat list has valid cache
     */
    suspend fun hasValidChatListCache(): Boolean {
        return mutex.withLock {
            chatListCache != null && 
            chatListCache!!.isNotEmpty() && 
            System.currentTimeMillis() - chatListCacheTime < CACHE_TTL_MS
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE MANAGEMENT
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Invalidate specific chat cache
     */
    suspend fun invalidateGlobalChat(managerId: String) {
        mutex.withLock {
            globalChatCache.remove(managerId)
            _globalChatFlow.value = _globalChatFlow.value.toMutableMap().apply {
                remove(managerId)
            }
            android.util.Log.d(TAG, "🗑️ Invalidated global chat cache for $managerId")
        }
    }
    
    suspend fun invalidateProjectChat(projectId: String) {
        mutex.withLock {
            projectChatCache.remove(projectId)
            _projectChatFlow.value = _projectChatFlow.value.toMutableMap().apply {
                remove(projectId)
            }
            android.util.Log.d(TAG, "🗑️ Invalidated project chat cache for $projectId")
        }
    }
    
    suspend fun invalidateChatList() {
        mutex.withLock {
            chatListCache = null
            chatListCacheTime = 0L
            _chatListFlow.value = emptyList()
            android.util.Log.d(TAG, "🗑️ Invalidated chat list cache")
        }
    }
    
    /**
     * Clear all chat caches (on logout)
     */
    suspend fun clearAll() {
        mutex.withLock {
            globalChatCache.clear()
            projectChatCache.clear()
            chatListCache = null
            chatListCacheTime = 0L
            
            _globalChatFlow.value = emptyMap()
            _projectChatFlow.value = emptyMap()
            _chatListFlow.value = emptyList()
            
            android.util.Log.d(TAG, "🗑️ Cleared ALL chat caches")
        }
    }
    
    /**
     * Evict oldest caches if exceeding MAX_CACHED_CHATS
     * Uses LRU (Least Recently Used) strategy
     */
    private fun evictOldCaches(cache: MutableMap<String, ChatCacheEntry>) {
        if (cache.size > MAX_CACHED_CHATS) {
            val sortedByTime = cache.entries.sortedBy { it.value.timestamp }
            val toRemove = sortedByTime.take(cache.size - MAX_CACHED_CHATS)
            toRemove.forEach { entry ->
                cache.remove(entry.key)
                android.util.Log.d(TAG, "🗑️ Evicted old cache: ${entry.key}")
            }
        }
    }
    
    /**
     * Get cache statistics (for debugging)
     */
    suspend fun getCacheStats(): String {
        return mutex.withLock {
            """
            |═══════════════════════════════════════
            |CHAT CACHE STATISTICS
            |═══════════════════════════════════════
            |Global Chats Cached: ${globalChatCache.size}
            |Project Chats Cached: ${projectChatCache.size}
            |Chat List Cached: ${chatListCache?.size ?: 0}
            |═══════════════════════════════════════
            """.trimMargin()
        }
    }
}

/**
 * Cache entry for chat messages
 */
data class ChatCacheEntry(
    val messages: List<Message>,
    val timestamp: Long,
    val ttlMs: Long = 30 * 60 * 1000L // 30 minutes default
) {
    fun isExpired(): Boolean {
        return System.currentTimeMillis() - timestamp > ttlMs
    }
}
