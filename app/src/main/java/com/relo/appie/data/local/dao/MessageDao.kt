package com.relo.appie.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.relo.appie.data.local.entity.MessageEntity
import com.relo.appie.domain.model.MessageStatus
import kotlinx.coroutines.flow.Flow

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * MESSAGE DAO - Room Database Access Object
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Used for:
 * - Offline message cache
 * - Pending message queue (for retry on network failure)
 * - Fast local reads while Firestore syncs
 * - Local search functionality
 * - Disappearing messages cleanup
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Dao
interface MessageDao {

    // ═══════════════════════════════════════════════════════════════════════════
    // GLOBAL CHAT MESSAGES
    // ═══════════════════════════════════════════════════════════════════════════

    @Query("SELECT * FROM messages WHERE chatType = 'GLOBAL' AND projectId IS NULL AND isDeleted = 0 ORDER BY timestamp ASC")
    fun getGlobalMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatType = 'GLOBAL' AND projectId IS NULL AND isDeleted = 0 ORDER BY timestamp DESC LIMIT :limit")
    fun getGlobalMessagesLimited(limit: Int): Flow<List<MessageEntity>>

    // ═══════════════════════════════════════════════════════════════════════════
    // PROJECT CHAT MESSAGES
    // ═══════════════════════════════════════════════════════════════════════════

    @Query("SELECT * FROM messages WHERE chatType = 'PROJECT' AND projectId = :projectId AND isDeleted = 0 ORDER BY timestamp ASC")
    fun getProjectMessages(projectId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatType = 'PROJECT' AND projectId = :projectId AND isDeleted = 0 ORDER BY timestamp DESC LIMIT :limit")
    fun getProjectMessagesLimited(projectId: String, limit: Int): Flow<List<MessageEntity>>

    // ═══════════════════════════════════════════════════════════════════════════
    // GENERAL QUERIES
    // ═══════════════════════════════════════════════════════════════════════════

    @Query("SELECT * FROM messages WHERE messageId = :messageId")
    suspend fun getMessageById(messageId: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE status IN (:statuses)")
    suspend fun getMessagesByStatus(statuses: List<MessageStatus>): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE status = :status")
    suspend fun getMessagesByStatus(status: MessageStatus): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE senderId = :senderId ORDER BY timestamp DESC")
    suspend fun getMessagesBySender(senderId: String): List<MessageEntity>

    // ═══════════════════════════════════════════════════════════════════════════
    // SEARCH
    // ═══════════════════════════════════════════════════════════════════════════

    @Query("SELECT * FROM messages WHERE text LIKE '%' || :query || '%' AND isDeleted = 0 ORDER BY timestamp DESC LIMIT :limit")
    suspend fun searchMessages(query: String, limit: Int = 50): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE projectId = :projectId AND text LIKE '%' || :query || '%' AND isDeleted = 0 ORDER BY timestamp DESC")
    suspend fun searchProjectMessages(projectId: String, query: String): List<MessageEntity>

    // ═══════════════════════════════════════════════════════════════════════════
    // INSERT / UPDATE
    // ═══════════════════════════════════════════════════════════════════════════

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<MessageEntity>)

    @Update
    suspend fun updateMessage(message: MessageEntity)

    @Query("UPDATE messages SET status = :status WHERE messageId = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: MessageStatus)

    @Query("UPDATE messages SET status = :status, sentAt = :sentAt WHERE messageId = :messageId")
    suspend fun updateMessageSent(messageId: String, status: MessageStatus, sentAt: Long)

    @Query("UPDATE messages SET status = :status, deliveredAt = :deliveredAt WHERE messageId = :messageId")
    suspend fun updateMessageDelivered(messageId: String, status: MessageStatus, deliveredAt: Long)

    @Query("UPDATE messages SET status = :status, readAt = :readAt WHERE messageId = :messageId")
    suspend fun updateMessageRead(messageId: String, status: MessageStatus, readAt: Long)
    
    @Query("UPDATE messages SET mediaUrl = :url, thumbnailUrl = :thumbnailUrl, status = :newStatus WHERE messageId = :messageId")
    suspend fun updateMediaUrlAndStatus(messageId: String, url: String, thumbnailUrl: String?, newStatus: MessageStatus)

    @Query("UPDATE messages SET isEdited = 1, editedAt = :editedAt, text = :newText WHERE messageId = :messageId")
    suspend fun updateMessageText(messageId: String, newText: String, editedAt: Long)

    // ═══════════════════════════════════════════════════════════════════════════
    // DELETE / SOFT DELETE
    // ═══════════════════════════════════════════════════════════════════════════

    @Query("UPDATE messages SET isDeleted = 1, deletedAt = :deletedAt WHERE messageId = :messageId")
    suspend fun softDeleteMessage(messageId: String, deletedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM messages WHERE messageId = :messageId")
    suspend fun hardDeleteMessage(messageId: String)

    @Query("DELETE FROM messages WHERE projectId = :projectId")
    suspend fun deleteProjectMessages(projectId: String)

    @Query("DELETE FROM messages WHERE chatType = 'GLOBAL'")
    suspend fun deleteGlobalMessages()

    @Query("DELETE FROM messages")
    suspend fun deleteAllMessages()

    // ═══════════════════════════════════════════════════════════════════════════
    // DISAPPEARING MESSAGES
    // ═══════════════════════════════════════════════════════════════════════════

    @Query("DELETE FROM messages WHERE expiresAt IS NOT NULL AND expiresAt < :currentTime")
    suspend fun deleteExpiredMessages(currentTime: Long = System.currentTimeMillis())

    @Query("SELECT * FROM messages WHERE expiresAt IS NOT NULL AND expiresAt < :currentTime")
    suspend fun getExpiredMessages(currentTime: Long = System.currentTimeMillis()): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE isViewOnce = 1 AND viewedAt IS NOT NULL")
    suspend fun getViewedViewOnceMessages(): List<MessageEntity>

    // ═══════════════════════════════════════════════════════════════════════════
    // STATISTICS
    // ═══════════════════════════════════════════════════════════════════════════

    @Query("SELECT COUNT(*) FROM messages WHERE chatType = 'GLOBAL' AND isDeleted = 0")
    suspend fun getGlobalMessageCount(): Int

    @Query("SELECT COUNT(*) FROM messages WHERE projectId = :projectId AND isDeleted = 0")
    suspend fun getProjectMessageCount(projectId: String): Int

    @Query("SELECT COUNT(*) FROM messages WHERE status = :status")
    suspend fun getMessageCountByStatus(status: MessageStatus): Int
}
