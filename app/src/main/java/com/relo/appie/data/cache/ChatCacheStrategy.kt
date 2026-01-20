package com.relo.appie.data.cache

import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.Message
import kotlinx.coroutines.flow.Flow

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 📦 CHAT CACHE STRATEGY - Interface for Modular Cache Implementations
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Defines the contract for chat caching strategies.
 * Supports multiple implementations:
 * - RoomChatCache: Persistent SQLite storage
 * - MemoryChatCache: Fast in-memory LRU cache
 * - EncryptedChatCache: Encrypted persistent storage
 * 
 * DESIGN PRINCIPLES:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │ • Interface Segregation: Small, focused methods                                                 │
 * │ • Dependency Inversion: Depend on abstractions, not concretions                                │
 * │ • Open/Closed: Open for extension, closed for modification                                      │
 * │ • Single Responsibility: Each implementation has one job                                        │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
interface ChatCacheStrategy {
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Observe global chat messages as a Flow
     * Returns messages in chronological order (oldest first)
     */
    fun observeGlobalMessages(): Flow<List<Message>>
    
    /**
     * Observe global messages with limit for pagination
     */
    fun observeGlobalMessagesLimited(limit: Int): Flow<List<Message>>
    
    /**
     * Observe project chat messages as a Flow
     */
    fun observeProjectMessages(projectId: String): Flow<List<Message>>
    
    /**
     * Observe project messages with limit for pagination
     */
    fun observeProjectMessagesLimited(projectId: String, limit: Int): Flow<List<Message>>
    
    /**
     * Get a single message by ID
     */
    suspend fun getMessageById(messageId: String): Message?
    
    /**
     * Save a single message
     */
    suspend fun saveMessage(message: Message)
    
    /**
     * Save multiple messages efficiently (batch operation)
     */
    suspend fun saveMessages(messages: List<Message>)
    
    /**
     * Update message status (sent, delivered, read)
     */
    suspend fun updateMessageStatus(messageId: String, status: com.relo.appie.domain.model.MessageStatus)
    
    /**
     * Delete a message (soft delete - marks as deleted)
     */
    suspend fun deleteMessage(messageId: String)
    
    /**
     * Hard delete a message (permanent removal)
     */
    suspend fun hardDeleteMessage(messageId: String)
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CHAT FOLDER OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Observe all chat folders (Global + Project chats)
     */
    fun observeChatFolders(userId: String): Flow<List<ChatFolder>>
    
    /**
     * Save chat folder metadata
     */
    suspend fun saveChatFolder(folder: ChatFolder)
    
    /**
     * Update unread count for a chat
     */
    suspend fun updateUnreadCount(chatId: String, count: Int)
    
    /**
     * Mark chat as read (reset unread count)
     */
    suspend fun markChatAsRead(chatId: String)
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Search messages across all chats
     */
    suspend fun searchMessages(query: String, limit: Int = 50): List<Message>
    
    /**
     * Search messages within a specific project
     */
    suspend fun searchProjectMessages(projectId: String, query: String): List<Message>
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PENDING MESSAGE QUEUE (for offline support)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Get all pending messages (not yet synced to server)
     */
    suspend fun getPendingMessages(): List<Message>
    
    /**
     * Mark message as synced
     */
    suspend fun markMessageSynced(messageId: String, serverTimestamp: Long)
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE MANAGEMENT
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Clear all cached messages for a chat
     */
    suspend fun clearChat(chatId: String)
    
    /**
     * Clear all cached data
     */
    suspend fun clearAll()
    
    /**
     * Get cache statistics
     */
    suspend fun getCacheStats(): ChatCacheStats
    
    /**
     * Cleanup expired messages (older than retention period)
     */
    suspend fun cleanupExpiredMessages(retentionDays: Int = 90)
    
    /**
     * Get last sync timestamp for a chat
     */
    suspend fun getLastSyncTime(chatId: String): Long?
    
    /**
     * Update last sync timestamp
     */
    suspend fun updateLastSyncTime(chatId: String, timestamp: Long)
}

/**
 * Chat cache statistics for monitoring and debugging
 */
data class ChatCacheStats(
    val totalMessages: Int,
    val globalMessages: Int,
    val projectMessages: Map<String, Int>,
    val pendingMessages: Int,
    val cacheSize: Long, // bytes
    val lastCleanup: Long,
    val oldestMessage: Long?,
    val newestMessage: Long?
)

/**
 * Configuration for cache behavior
 */
data class CacheConfig(
    val maxMessagesPerChat: Int = 1000,
    val maxTotalMessages: Int = 10000,
    val retentionDays: Int = 90,
    val enableCompression: Boolean = true,
    val enableEncryption: Boolean = true,
    val cleanupIntervalHours: Int = 24
)
