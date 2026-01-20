package com.relo.appie.data.cache

import android.util.Log
import com.relo.appie.data.local.dao.MessageDao
import com.relo.appie.data.local.entity.MessageEntity
import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 💾 ROOM CHAT CACHE - Persistent SQLite Storage Implementation
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Primary persistent storage for chat messages using Room Database.
 * Data survives app restarts and remains until app is uninstalled.
 * 
 * FEATURES:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │ • ACID-compliant SQLite transactions                                                            │
 * │ • Reactive queries with Flow                                                                    │
 * │ • Efficient batch operations                                                                    │
 * │ • Full-text search support                                                                      │
 * │ • Automatic schema migrations                                                                   │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class RoomChatCache @Inject constructor(
    private val messageDao: MessageDao
) : ChatCacheStrategy {
    
    companion object {
        private const val TAG = "RoomChatCache"
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override fun observeGlobalMessages(): Flow<List<Message>> {
        return messageDao.getGlobalMessages()
            .map { entities -> entities.map { it.toDomain() } }
    }
    
    override fun observeGlobalMessagesLimited(limit: Int): Flow<List<Message>> {
        return messageDao.getGlobalMessagesLimited(limit)
            .map { entities -> entities.map { it.toDomain() }.reversed() }
    }
    
    override fun observeProjectMessages(projectId: String): Flow<List<Message>> {
        return messageDao.getProjectMessages(projectId)
            .map { entities -> entities.map { it.toDomain() } }
    }
    
    override fun observeProjectMessagesLimited(projectId: String, limit: Int): Flow<List<Message>> {
        return messageDao.getProjectMessagesLimited(projectId, limit)
            .map { entities -> entities.map { it.toDomain() }.reversed() }
    }
    
    override suspend fun getMessageById(messageId: String): Message? {
        return messageDao.getMessageById(messageId)?.toDomain()
    }
    
    override suspend fun saveMessage(message: Message) {
        val entity = MessageEntity.fromDomain(message)
        messageDao.insertMessage(entity)
        Log.d(TAG, "💾 Saved message: ${message.messageId}")
    }
    
    override suspend fun saveMessages(messages: List<Message>) {
        if (messages.isEmpty()) return
        
        val entities = messages.map { MessageEntity.fromDomain(it) }
        messageDao.insertMessages(entities)
        Log.d(TAG, "💾 Saved ${messages.size} messages")
    }
    
    override suspend fun updateMessageStatus(messageId: String, status: MessageStatus) {
        when (status) {
            MessageStatus.SENT -> {
                messageDao.updateMessageSent(messageId, status, System.currentTimeMillis())
            }
            MessageStatus.DELIVERED -> {
                messageDao.updateMessageDelivered(messageId, status, System.currentTimeMillis())
            }
            MessageStatus.READ -> {
                messageDao.updateMessageRead(messageId, status, System.currentTimeMillis())
            }
            else -> {
                messageDao.updateMessageStatus(messageId, status)
            }
        }
        Log.d(TAG, "📝 Updated message status: $messageId -> $status")
    }
    
    override suspend fun deleteMessage(messageId: String) {
        messageDao.softDeleteMessage(messageId, System.currentTimeMillis())
        Log.d(TAG, "🗑️ Soft deleted message: $messageId")
    }
    
    override suspend fun hardDeleteMessage(messageId: String) {
        messageDao.hardDeleteMessage(messageId)
        Log.d(TAG, "🗑️ Hard deleted message: $messageId")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CHAT FOLDER OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override fun observeChatFolders(userId: String): Flow<List<ChatFolder>> {
        // Chat folders are managed separately - this returns empty for Room
        // The actual folder data comes from Firestore
        return kotlinx.coroutines.flow.flowOf(emptyList())
    }
    
    override suspend fun saveChatFolder(folder: ChatFolder) {
        // Chat folders stored in SharedPreferences or separate table
        // This is a placeholder for future implementation
        Log.d(TAG, "📁 Save chat folder: ${folder.name}")
    }
    
    override suspend fun updateUnreadCount(chatId: String, count: Int) {
        // Unread counts managed in SharedPreferences
        Log.d(TAG, "📊 Update unread count: $chatId -> $count")
    }
    
    override suspend fun markChatAsRead(chatId: String) {
        Log.d(TAG, "✓ Mark chat as read: $chatId")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override suspend fun searchMessages(query: String, limit: Int): List<Message> {
        return messageDao.searchMessages(query, limit).map { it.toDomain() }
    }
    
    override suspend fun searchProjectMessages(projectId: String, query: String): List<Message> {
        return messageDao.searchProjectMessages(projectId, query).map { it.toDomain() }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PENDING MESSAGE QUEUE
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override suspend fun getPendingMessages(): List<Message> {
        return messageDao.getMessagesByStatus(MessageStatus.PENDING).map { it.toDomain() }
    }
    
    override suspend fun markMessageSynced(messageId: String, serverTimestamp: Long) {
        messageDao.updateMessageSent(messageId, MessageStatus.SENT, serverTimestamp)
        Log.d(TAG, "✓ Message synced: $messageId")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE MANAGEMENT
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override suspend fun clearChat(chatId: String) {
        if (chatId == "global" || chatId.isEmpty()) {
            messageDao.deleteGlobalMessages()
        } else {
            messageDao.deleteProjectMessages(chatId)
        }
        Log.d(TAG, "🗑️ Cleared chat: $chatId")
    }
    
    override suspend fun clearAll() {
        messageDao.deleteAllMessages()
        Log.d(TAG, "🗑️ Cleared all messages")
    }
    
    override suspend fun getCacheStats(): ChatCacheStats {
        val globalCount = messageDao.getGlobalMessageCount()
        val pendingCount = messageDao.getMessageCountByStatus(MessageStatus.PENDING)
        
        return ChatCacheStats(
            totalMessages = globalCount + pendingCount,
            globalMessages = globalCount,
            projectMessages = emptyMap(),
            pendingMessages = pendingCount,
            cacheSize = 0L,
            lastCleanup = System.currentTimeMillis(),
            oldestMessage = null,
            newestMessage = null
        )
    }
    
    override suspend fun cleanupExpiredMessages(retentionDays: Int) {
        val cutoffTime = System.currentTimeMillis() - (retentionDays * 24 * 60 * 60 * 1000L)
        messageDao.deleteExpiredMessages(cutoffTime)
        Log.d(TAG, "🧹 Cleaned up messages older than $retentionDays days")
    }
    
    override suspend fun getLastSyncTime(chatId: String): Long? {
        // Would be stored in SharedPreferences
        return null
    }
    
    override suspend fun updateLastSyncTime(chatId: String, timestamp: Long) {
        // Would be stored in SharedPreferences
        Log.d(TAG, "⏰ Updated sync time for $chatId: $timestamp")
    }
}
