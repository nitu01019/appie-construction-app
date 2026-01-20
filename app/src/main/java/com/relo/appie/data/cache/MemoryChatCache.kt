package com.relo.appie.data.cache

import android.util.Log
import android.util.LruCache
import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * ⚡ MEMORY CHAT CACHE - Fast In-Memory LRU Cache Layer
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * High-performance in-memory cache for frequently accessed messages.
 * Used as L1 cache in front of Room (L2) for instant message display.
 * 
 * ARCHITECTURE:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │                                                                                                 │
 * │    UI Request ──▶ MemoryCache (L1) ──miss──▶ RoomCache (L2) ──miss──▶ Firestore                │
 * │                         │                          │                       │                    │
 * │                         └────────hit───────────────┴───────────────────────┘                    │
 * │                                  │                                                              │
 * │                                  ▼                                                              │
 * │                           Instant Response                                                      │
 * │                                                                                                 │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * FEATURES:
 * • LRU eviction policy (Least Recently Used)
 * • Configurable max size per chat
 * • Thread-safe operations
 * • Automatic invalidation on updates
 * • Memory-efficient storage
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class MemoryChatCache @Inject constructor() : ChatCacheStrategy {
    
    companion object {
        private const val TAG = "MemoryChatCache"
        
        // Cache size configuration
        private const val MAX_MESSAGES_PER_CHAT = 200
        private const val MAX_CHATS = 50
        private const val MAX_TOTAL_MESSAGES = 5000
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE STORAGE
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    // Global messages cache
    private val globalMessagesCache = MutableStateFlow<List<Message>>(emptyList())
    
    // Project messages cache (projectId -> messages)
    private val projectMessagesCache = object : LruCache<String, MutableStateFlow<List<Message>>>(MAX_CHATS) {
        override fun entryRemoved(
            evicted: Boolean,
            key: String?,
            oldValue: MutableStateFlow<List<Message>>?,
            newValue: MutableStateFlow<List<Message>>?
        ) {
            if (evicted) {
                Log.d(TAG, "📤 Evicted project cache: $key")
            }
        }
    }
    
    // Individual message cache for quick lookups
    private val messageCache = object : LruCache<String, Message>(MAX_TOTAL_MESSAGES) {
        override fun sizeOf(key: String?, value: Message?): Int {
            // Approximate size in "units" - text length + metadata
            return (value?.text?.length ?: 0) + 100
        }
    }
    
    // Chat folders cache
    private val chatFoldersCache = MutableStateFlow<List<ChatFolder>>(emptyList())
    
    // Pending messages
    private val pendingMessagesCache = mutableListOf<Message>()
    
    // Sync timestamps
    private val syncTimestamps = mutableMapOf<String, Long>()
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override fun observeGlobalMessages(): Flow<List<Message>> {
        return globalMessagesCache
    }
    
    override fun observeGlobalMessagesLimited(limit: Int): Flow<List<Message>> {
        return globalMessagesCache.map { messages ->
            messages.takeLast(limit)
        }
    }
    
    override fun observeProjectMessages(projectId: String): Flow<List<Message>> {
        return getOrCreateProjectFlow(projectId)
    }
    
    override fun observeProjectMessagesLimited(projectId: String, limit: Int): Flow<List<Message>> {
        return getOrCreateProjectFlow(projectId).map { messages ->
            messages.takeLast(limit)
        }
    }
    
    private fun getOrCreateProjectFlow(projectId: String): MutableStateFlow<List<Message>> {
        synchronized(projectMessagesCache) {
            return projectMessagesCache.get(projectId) ?: MutableStateFlow<List<Message>>(emptyList()).also {
                projectMessagesCache.put(projectId, it)
            }
        }
    }
    
    override suspend fun getMessageById(messageId: String): Message? {
        return messageCache.get(messageId)
    }
    
    override suspend fun saveMessage(message: Message) {
        // Add to individual message cache
        messageCache.put(message.messageId, message)
        
        // Add to appropriate chat cache
        if (message.projectId != null) {
            val flow = getOrCreateProjectFlow(message.projectId)
            val currentList = flow.value.toMutableList()
            
            // Check if message already exists (update) or is new (add)
            val existingIndex = currentList.indexOfFirst { it.messageId == message.messageId }
            if (existingIndex >= 0) {
                currentList[existingIndex] = message
            } else {
                currentList.add(message)
                // Trim if exceeds max size
                if (currentList.size > MAX_MESSAGES_PER_CHAT) {
                    currentList.removeAt(0)
                }
            }
            
            // Sort by timestamp
            currentList.sortBy { it.timestamp }
            flow.value = currentList
        } else {
            // Global message
            val currentList = globalMessagesCache.value.toMutableList()
            
            val existingIndex = currentList.indexOfFirst { it.messageId == message.messageId }
            if (existingIndex >= 0) {
                currentList[existingIndex] = message
            } else {
                currentList.add(message)
                if (currentList.size > MAX_MESSAGES_PER_CHAT) {
                    currentList.removeAt(0)
                }
            }
            
            currentList.sortBy { it.timestamp }
            globalMessagesCache.value = currentList
        }
        
        // Track pending messages
        if (message.status == MessageStatus.PENDING) {
            synchronized(pendingMessagesCache) {
                if (pendingMessagesCache.none { it.messageId == message.messageId }) {
                    pendingMessagesCache.add(message)
                }
            }
        }
        
        Log.d(TAG, "⚡ Cached message: ${message.messageId}")
    }
    
    override suspend fun saveMessages(messages: List<Message>) {
        messages.forEach { saveMessage(it) }
        Log.d(TAG, "⚡ Cached ${messages.size} messages")
    }
    
    override suspend fun updateMessageStatus(messageId: String, status: MessageStatus) {
        // Update in message cache
        messageCache.get(messageId)?.let { message ->
            val updated = message.copy(
                status = status,
                sentAt = if (status == MessageStatus.SENT) System.currentTimeMillis() else message.sentAt,
                deliveredAt = if (status == MessageStatus.DELIVERED) System.currentTimeMillis() else message.deliveredAt,
                readAt = if (status == MessageStatus.READ) System.currentTimeMillis() else message.readAt
            )
            messageCache.put(messageId, updated)
            
            // Update in chat list
            if (updated.projectId != null) {
                val flow = getOrCreateProjectFlow(updated.projectId)
                flow.value = flow.value.map { 
                    if (it.messageId == messageId) updated else it 
                }
            } else {
                globalMessagesCache.value = globalMessagesCache.value.map {
                    if (it.messageId == messageId) updated else it
                }
            }
            
            // Remove from pending if synced
            if (status != MessageStatus.PENDING) {
                synchronized(pendingMessagesCache) {
                    pendingMessagesCache.removeAll { it.messageId == messageId }
                }
            }
        }
    }
    
    override suspend fun deleteMessage(messageId: String) {
        messageCache.get(messageId)?.let { message ->
            val deleted = message.copy(isDeleted = true, deletedAt = System.currentTimeMillis())
            messageCache.put(messageId, deleted)
            
            // Update in chat list (keep but mark deleted)
            if (deleted.projectId != null) {
                val flow = getOrCreateProjectFlow(deleted.projectId)
                flow.value = flow.value.map { 
                    if (it.messageId == messageId) deleted else it 
                }
            } else {
                globalMessagesCache.value = globalMessagesCache.value.map {
                    if (it.messageId == messageId) deleted else it
                }
            }
        }
    }
    
    override suspend fun hardDeleteMessage(messageId: String) {
        val message = messageCache.get(messageId)
        messageCache.remove(messageId)
        
        message?.let {
            if (it.projectId != null) {
                val flow = getOrCreateProjectFlow(it.projectId)
                flow.value = flow.value.filter { msg -> msg.messageId != messageId }
            } else {
                globalMessagesCache.value = globalMessagesCache.value.filter { msg -> 
                    msg.messageId != messageId 
                }
            }
        }
        
        synchronized(pendingMessagesCache) {
            pendingMessagesCache.removeAll { it.messageId == messageId }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CHAT FOLDER OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override fun observeChatFolders(userId: String): Flow<List<ChatFolder>> {
        return chatFoldersCache
    }
    
    override suspend fun saveChatFolder(folder: ChatFolder) {
        val currentList = chatFoldersCache.value.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.id == folder.id }
        
        if (existingIndex >= 0) {
            currentList[existingIndex] = folder
        } else {
            currentList.add(folder)
        }
        
        chatFoldersCache.value = currentList
    }
    
    override suspend fun updateUnreadCount(chatId: String, count: Int) {
        chatFoldersCache.value = chatFoldersCache.value.map { folder ->
            if (folder.id == chatId) folder.copy(unreadCount = count) else folder
        }
    }
    
    override suspend fun markChatAsRead(chatId: String) {
        updateUnreadCount(chatId, 0)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override suspend fun searchMessages(query: String, limit: Int): List<Message> {
        val lowerQuery = query.lowercase()
        val results = mutableListOf<Message>()
        
        // Search global messages
        results.addAll(
            globalMessagesCache.value.filter { 
                it.text?.lowercase()?.contains(lowerQuery) == true && !it.isDeleted
            }
        )
        
        // Search project messages
        synchronized(projectMessagesCache) {
            projectMessagesCache.snapshot().values.forEach { flow ->
                results.addAll(
                    flow.value.filter { 
                        it.text?.lowercase()?.contains(lowerQuery) == true && !it.isDeleted
                    }
                )
            }
        }
        
        return results
            .sortedByDescending { it.timestamp }
            .take(limit)
    }
    
    override suspend fun searchProjectMessages(projectId: String, query: String): List<Message> {
        val lowerQuery = query.lowercase()
        return getOrCreateProjectFlow(projectId).value.filter {
            it.text?.lowercase()?.contains(lowerQuery) == true && !it.isDeleted
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PENDING MESSAGE QUEUE
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override suspend fun getPendingMessages(): List<Message> {
        synchronized(pendingMessagesCache) {
            return pendingMessagesCache.toList()
        }
    }
    
    override suspend fun markMessageSynced(messageId: String, serverTimestamp: Long) {
        updateMessageStatus(messageId, MessageStatus.SENT)
        
        // Update timestamp
        messageCache.get(messageId)?.let { message ->
            val updated = message.copy(sentAt = serverTimestamp)
            messageCache.put(messageId, updated)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE MANAGEMENT
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override suspend fun clearChat(chatId: String) {
        if (chatId == "global" || chatId.isEmpty()) {
            globalMessagesCache.value = emptyList()
        } else {
            synchronized(projectMessagesCache) {
                projectMessagesCache.remove(chatId)
            }
        }
        Log.d(TAG, "🗑️ Cleared memory cache for: $chatId")
    }
    
    override suspend fun clearAll() {
        globalMessagesCache.value = emptyList()
        synchronized(projectMessagesCache) {
            projectMessagesCache.evictAll()
        }
        messageCache.evictAll()
        chatFoldersCache.value = emptyList()
        synchronized(pendingMessagesCache) {
            pendingMessagesCache.clear()
        }
        syncTimestamps.clear()
        Log.d(TAG, "🗑️ Cleared all memory caches")
    }
    
    override suspend fun getCacheStats(): ChatCacheStats {
        val projectCounts = mutableMapOf<String, Int>()
        synchronized(projectMessagesCache) {
            projectMessagesCache.snapshot().forEach { (key, flow) ->
                projectCounts[key] = flow.value.size
            }
        }
        
        return ChatCacheStats(
            totalMessages = messageCache.size(),
            globalMessages = globalMessagesCache.value.size,
            projectMessages = projectCounts,
            pendingMessages = pendingMessagesCache.size,
            cacheSize = messageCache.size().toLong() * 500, // Approximate
            lastCleanup = System.currentTimeMillis(),
            oldestMessage = globalMessagesCache.value.minOfOrNull { it.timestamp },
            newestMessage = globalMessagesCache.value.maxOfOrNull { it.timestamp }
        )
    }
    
    override suspend fun cleanupExpiredMessages(retentionDays: Int) {
        val cutoffTime = System.currentTimeMillis() - (retentionDays * 24 * 60 * 60 * 1000L)
        
        // Clean global messages
        globalMessagesCache.value = globalMessagesCache.value.filter { it.timestamp >= cutoffTime }
        
        // Clean project messages
        synchronized(projectMessagesCache) {
            projectMessagesCache.snapshot().forEach { (_, flow) ->
                flow.value = flow.value.filter { it.timestamp >= cutoffTime }
            }
        }
        
        Log.d(TAG, "🧹 Cleaned up expired messages from memory cache")
    }
    
    override suspend fun getLastSyncTime(chatId: String): Long? {
        return syncTimestamps[chatId]
    }
    
    override suspend fun updateLastSyncTime(chatId: String, timestamp: Long) {
        syncTimestamps[chatId] = timestamp
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // BULK OPERATIONS (for initial load)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Preload global messages from Room cache
     */
    fun preloadGlobalMessages(messages: List<Message>) {
        globalMessagesCache.value = messages.sortedBy { it.timestamp }.takeLast(MAX_MESSAGES_PER_CHAT)
        messages.forEach { messageCache.put(it.messageId, it) }
        Log.d(TAG, "⚡ Preloaded ${messages.size} global messages")
    }
    
    /**
     * Preload project messages from Room cache
     */
    fun preloadProjectMessages(projectId: String, messages: List<Message>) {
        val flow = getOrCreateProjectFlow(projectId)
        flow.value = messages.sortedBy { it.timestamp }.takeLast(MAX_MESSAGES_PER_CHAT)
        messages.forEach { messageCache.put(it.messageId, it) }
        Log.d(TAG, "⚡ Preloaded ${messages.size} messages for project: $projectId")
    }
    
    /**
     * Check if cache has data for a chat
     */
    fun hasCachedData(chatId: String): Boolean {
        return if (chatId == "global" || chatId.isEmpty()) {
            globalMessagesCache.value.isNotEmpty()
        } else {
            synchronized(projectMessagesCache) {
                projectMessagesCache.get(chatId)?.value?.isNotEmpty() == true
            }
        }
    }
}
