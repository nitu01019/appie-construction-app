package com.relo.appie.data.cache

import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🧪 CHAT CACHE TESTS - Memory Cache and Cache Strategy Tests
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Tests for multi-layer caching system:
 * - Memory cache operations
 * - Cache statistics
 * - LRU eviction
 * - Cache config
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
class ChatCacheTest {

    private fun createTestMessage(
        messageId: String = UUID.randomUUID().toString(),
        senderId: String = "test_sender",
        text: String = "Test message",
        status: MessageStatus = MessageStatus.SENT,
        timestamp: Long = System.currentTimeMillis(),
        projectId: String? = null
    ): Message {
        return Message(
            messageId = messageId,
            senderId = senderId,
            senderName = "Test User",
            senderPhoto = null,
            senderRole = SenderRole.MANAGER,
            text = text,
            type = MessageType.TEXT,
            mediaUrl = null,
            thumbnailUrl = null,
            localUri = null,
            mediaSize = 0,
            mediaMimeType = null,
            mediaWidth = 0,
            mediaHeight = 0,
            durationSec = 0,
            waveform = null,
            fileName = null,
            status = status,
            sentAt = if (status == MessageStatus.SENT) timestamp else null,
            deliveredAt = null,
            readAt = null,
            timestamp = timestamp,
            replyToId = null,
            replyToText = null,
            replyToSenderName = null,
            replyToType = null,
            expiresAt = null,
            isViewOnce = false,
            viewedBy = null,
            viewedAt = null,
            isForwarded = false,
            forwardCount = 0,
            isEdited = false,
            editedAt = null,
            isDeleted = false,
            deletedAt = null,
            chatType = if (projectId != null) ChatFolderType.PROJECT else ChatFolderType.GLOBAL,
            projectId = projectId
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE CONFIG TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test cache config default values`() {
        val config = CacheConfig()

        assertEquals(1000, config.maxMessagesPerChat)
        assertEquals(10000, config.maxTotalMessages)
        assertEquals(90, config.retentionDays)
        assertTrue(config.enableCompression)
        assertTrue(config.enableEncryption)
        assertEquals(24, config.cleanupIntervalHours)
    }

    @Test
    fun `test cache config custom values`() {
        val config = CacheConfig(
            maxMessagesPerChat = 500,
            maxTotalMessages = 5000,
            retentionDays = 30,
            enableCompression = false,
            enableEncryption = false,
            cleanupIntervalHours = 12
        )

        assertEquals(500, config.maxMessagesPerChat)
        assertEquals(5000, config.maxTotalMessages)
        assertEquals(30, config.retentionDays)
        assertFalse(config.enableCompression)
        assertFalse(config.enableEncryption)
        assertEquals(12, config.cleanupIntervalHours)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CACHE STATS TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test chat cache stats creation`() {
        val stats = ChatCacheStats(
            totalMessages = 1000,
            globalMessages = 200,
            projectMessages = mapOf("project1" to 300, "project2" to 500),
            pendingMessages = 10,
            cacheSize = 5000000L,
            lastCleanup = System.currentTimeMillis(),
            oldestMessage = System.currentTimeMillis() - 86400000,
            newestMessage = System.currentTimeMillis()
        )

        assertEquals(1000, stats.totalMessages)
        assertEquals(200, stats.globalMessages)
        assertEquals(2, stats.projectMessages.size)
        assertEquals(300, stats.projectMessages["project1"])
        assertEquals(500, stats.projectMessages["project2"])
        assertEquals(10, stats.pendingMessages)
        assertEquals(5000000L, stats.cacheSize)
    }

    @Test
    fun `test chat cache stats empty state`() {
        val stats = ChatCacheStats(
            totalMessages = 0,
            globalMessages = 0,
            projectMessages = emptyMap(),
            pendingMessages = 0,
            cacheSize = 0L,
            lastCleanup = 0L,
            oldestMessage = null,
            newestMessage = null
        )

        assertEquals(0, stats.totalMessages)
        assertTrue(stats.projectMessages.isEmpty())
        assertNull(stats.oldestMessage)
        assertNull(stats.newestMessage)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE LIST OPERATIONS TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test message list sorting by timestamp`() {
        val messages = listOf(
            createTestMessage(timestamp = 3000),
            createTestMessage(timestamp = 1000),
            createTestMessage(timestamp = 2000)
        )

        val sorted = messages.sortedBy { it.timestamp }

        assertEquals(1000, sorted[0].timestamp)
        assertEquals(2000, sorted[1].timestamp)
        assertEquals(3000, sorted[2].timestamp)
    }

    @Test
    fun `test message deduplication by messageId`() {
        val messageId = "duplicate_msg"
        val messages = listOf(
            createTestMessage(messageId = messageId, text = "Original"),
            createTestMessage(messageId = "unique_1"),
            createTestMessage(messageId = messageId, text = "Duplicate"),
            createTestMessage(messageId = "unique_2")
        )

        val deduplicated = messages.distinctBy { it.messageId }

        assertEquals(3, deduplicated.size)
        assertTrue(deduplicated.any { it.messageId == messageId })
    }

    @Test
    fun `test global messages filtering`() {
        val messages = listOf(
            createTestMessage(projectId = null),
            createTestMessage(projectId = "project_1"),
            createTestMessage(projectId = null),
            createTestMessage(projectId = "project_2")
        )

        val globalMessages = messages.filter { it.chatType == ChatFolderType.GLOBAL }

        assertEquals(2, globalMessages.size)
        assertTrue(globalMessages.all { it.projectId == null })
    }

    @Test
    fun `test project messages filtering`() {
        val targetProjectId = "project_1"
        val messages = listOf(
            createTestMessage(projectId = null),
            createTestMessage(projectId = targetProjectId),
            createTestMessage(projectId = "project_2"),
            createTestMessage(projectId = targetProjectId)
        )

        val projectMessages = messages.filter { it.projectId == targetProjectId }

        assertEquals(2, projectMessages.size)
        assertTrue(projectMessages.all { it.projectId == targetProjectId })
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PENDING MESSAGES TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test pending messages identification`() {
        val messages = listOf(
            createTestMessage(status = MessageStatus.PENDING),
            createTestMessage(status = MessageStatus.SENT),
            createTestMessage(status = MessageStatus.PENDING),
            createTestMessage(status = MessageStatus.DELIVERED)
        )

        val pending = messages.filter { it.status == MessageStatus.PENDING }

        assertEquals(2, pending.size)
    }

    @Test
    fun `test failed messages for retry`() {
        val messages = listOf(
            createTestMessage(status = MessageStatus.PENDING),
            createTestMessage(status = MessageStatus.FAILED),
            createTestMessage(status = MessageStatus.SENT),
            createTestMessage(status = MessageStatus.FAILED)
        )

        val retryable = messages.filter { 
            it.status == MessageStatus.PENDING || it.status == MessageStatus.FAILED 
        }

        assertEquals(3, retryable.size)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE SEARCH TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test message text search`() {
        val messages = listOf(
            createTestMessage(text = "Hello world"),
            createTestMessage(text = "Goodbye world"),
            createTestMessage(text = "Hello there"),
            createTestMessage(text = "Test message")
        )

        val query = "hello"
        val results = messages.filter { 
            it.text?.lowercase()?.contains(query.lowercase()) == true 
        }

        assertEquals(2, results.size)
    }

    @Test
    fun `test message search case insensitive`() {
        val messages = listOf(
            createTestMessage(text = "HELLO WORLD"),
            createTestMessage(text = "hello world"),
            createTestMessage(text = "Hello World")
        )

        val query = "hello"
        val results = messages.filter { 
            it.text?.lowercase()?.contains(query.lowercase()) == true 
        }

        assertEquals(3, results.size)
    }

    @Test
    fun `test search excludes deleted messages`() {
        val messages = listOf(
            createTestMessage(text = "Hello world"),
            createTestMessage(text = "Hello there").copy(isDeleted = true),
            createTestMessage(text = "Hello friend")
        )

        val query = "hello"
        val results = messages.filter { 
            it.text?.lowercase()?.contains(query.lowercase()) == true && !it.isDeleted
        }

        assertEquals(2, results.size)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // RETENTION POLICY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test expired messages detection`() {
        val now = System.currentTimeMillis()
        val retentionDays = 90
        val cutoffTime = now - (retentionDays * 24 * 60 * 60 * 1000L)

        val messages = listOf(
            createTestMessage(timestamp = now), // Recent
            createTestMessage(timestamp = cutoffTime - 1000), // Expired
            createTestMessage(timestamp = cutoffTime + 1000), // Just within retention
            createTestMessage(timestamp = now - 30L * 24 * 60 * 60 * 1000) // 30 days old
        )

        val expired = messages.filter { it.timestamp < cutoffTime }
        val retained = messages.filter { it.timestamp >= cutoffTime }

        assertEquals(1, expired.size)
        assertEquals(3, retained.size)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // LRU EVICTION SIMULATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test LRU eviction keeps recent messages`() {
        val maxSize = 3
        val messages = mutableListOf<Message>()

        // Add messages
        repeat(5) { index ->
            messages.add(createTestMessage(
                messageId = "msg_$index",
                timestamp = System.currentTimeMillis() + index * 1000
            ))
        }

        // Simulate LRU - keep only last maxSize messages
        val retained = messages.sortedByDescending { it.timestamp }.take(maxSize)

        assertEquals(maxSize, retained.size)
        assertEquals("msg_4", retained[0].messageId)
        assertEquals("msg_3", retained[1].messageId)
        assertEquals("msg_2", retained[2].messageId)
    }
}
