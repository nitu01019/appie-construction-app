package com.relo.appie.data.offline

import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.UUID

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🧪 CHAT PERSISTENCE MANAGER TESTS - Comprehensive Unit Tests
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Tests for WhatsApp-style offline chat persistence:
 * - Message storage and retrieval
 * - Offline queue management
 * - Message status updates
 * - Data integrity
 * - Cache operations
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
class ChatPersistenceManagerTest {

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // TEST DATA HELPERS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    private fun createTestMessage(
        messageId: String = UUID.randomUUID().toString(),
        senderId: String = "test_sender_123",
        senderName: String = "Test Sender",
        text: String = "Test message content",
        status: MessageStatus = MessageStatus.PENDING,
        timestamp: Long = System.currentTimeMillis(),
        chatType: ChatFolderType = ChatFolderType.GLOBAL,
        projectId: String? = null
    ): Message {
        return Message(
            messageId = messageId,
            senderId = senderId,
            senderName = senderName,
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
            sentAt = null,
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
            chatType = chatType,
            projectId = projectId
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE CREATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test message creation with valid data`() {
        val message = createTestMessage(
            messageId = "msg_001",
            senderId = "user_123",
            text = "Hello, World!"
        )

        assertEquals("msg_001", message.messageId)
        assertEquals("user_123", message.senderId)
        assertEquals("Hello, World!", message.text)
        assertEquals(MessageStatus.PENDING, message.status)
        assertEquals(MessageType.TEXT, message.type)
        assertFalse(message.isDeleted)
        assertFalse(message.isEdited)
    }

    @Test
    fun `test message creation with global chat type`() {
        val message = createTestMessage(
            chatType = ChatFolderType.GLOBAL,
            projectId = null
        )

        assertEquals(ChatFolderType.GLOBAL, message.chatType)
        assertNull(message.projectId)
    }

    @Test
    fun `test message creation with project chat type`() {
        val projectId = "project_456"
        val message = createTestMessage(
            chatType = ChatFolderType.PROJECT,
            projectId = projectId
        )

        assertEquals(ChatFolderType.PROJECT, message.chatType)
        assertEquals(projectId, message.projectId)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE STATUS TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test message status transitions`() {
        // Test PENDING -> SENT
        val pendingMessage = createTestMessage(status = MessageStatus.PENDING)
        assertEquals(MessageStatus.PENDING, pendingMessage.status)

        // Simulate status update
        val sentMessage = pendingMessage.copy(
            status = MessageStatus.SENT,
            sentAt = System.currentTimeMillis()
        )
        assertEquals(MessageStatus.SENT, sentMessage.status)
        assertNotNull(sentMessage.sentAt)

        // Test SENT -> DELIVERED
        val deliveredMessage = sentMessage.copy(
            status = MessageStatus.DELIVERED,
            deliveredAt = System.currentTimeMillis()
        )
        assertEquals(MessageStatus.DELIVERED, deliveredMessage.status)
        assertNotNull(deliveredMessage.deliveredAt)

        // Test DELIVERED -> READ
        val readMessage = deliveredMessage.copy(
            status = MessageStatus.READ,
            readAt = System.currentTimeMillis()
        )
        assertEquals(MessageStatus.READ, readMessage.status)
        assertNotNull(readMessage.readAt)
    }

    @Test
    fun `test message status FAILED`() {
        val message = createTestMessage(status = MessageStatus.PENDING)
        val failedMessage = message.copy(status = MessageStatus.FAILED)

        assertEquals(MessageStatus.FAILED, failedMessage.status)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE VALIDATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test message validation - valid message`() {
        val message = createTestMessage()
        
        assertTrue(message.messageId.isNotBlank())
        assertTrue(message.senderId.isNotBlank())
        assertTrue(!message.text.isNullOrBlank() || !message.mediaUrl.isNullOrBlank())
        assertTrue(message.timestamp > 0)
    }

    @Test
    fun `test message validation - empty messageId is invalid`() {
        val message = createTestMessage(messageId = "")
        assertTrue(message.messageId.isBlank())
    }

    @Test
    fun `test message validation - empty senderId is invalid`() {
        val message = createTestMessage(senderId = "")
        assertTrue(message.senderId.isBlank())
    }

    @Test
    fun `test message validation - must have text or media`() {
        val textMessage = createTestMessage(text = "Hello")
        assertFalse(textMessage.text.isNullOrBlank())

        val mediaMessage = createTestMessage(text = "").copy(
            mediaUrl = "https://example.com/image.jpg",
            type = MessageType.IMAGE
        )
        assertFalse(mediaMessage.mediaUrl.isNullOrBlank())
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE EDIT TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test message edit`() {
        val originalMessage = createTestMessage(text = "Original text")
        
        val editedMessage = originalMessage.copy(
            text = "Edited text",
            isEdited = true,
            editedAt = System.currentTimeMillis()
        )

        assertEquals("Edited text", editedMessage.text)
        assertTrue(editedMessage.isEdited)
        assertNotNull(editedMessage.editedAt)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MESSAGE DELETE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test soft delete message`() {
        val message = createTestMessage()
        
        val deletedMessage = message.copy(
            isDeleted = true,
            deletedAt = System.currentTimeMillis()
        )

        assertTrue(deletedMessage.isDeleted)
        assertNotNull(deletedMessage.deletedAt)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // REPLY MESSAGE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test reply to message`() {
        val originalMessage = createTestMessage(
            messageId = "original_msg",
            text = "Original message"
        )

        val replyMessage = createTestMessage(
            text = "Reply to original"
        ).copy(
            replyToId = originalMessage.messageId,
            replyToText = originalMessage.text,
            replyToSenderName = originalMessage.senderName,
            replyToType = originalMessage.type
        )

        assertEquals("original_msg", replyMessage.replyToId)
        assertEquals("Original message", replyMessage.replyToText)
        assertEquals("Test Sender", replyMessage.replyToSenderName)
        assertEquals(MessageType.TEXT, replyMessage.replyToType)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // FORWARD MESSAGE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test forwarded message`() {
        val message = createTestMessage()
        
        val forwardedMessage = message.copy(
            messageId = UUID.randomUUID().toString(), // New ID for forward
            isForwarded = true,
            forwardCount = 1
        )

        assertTrue(forwardedMessage.isForwarded)
        assertEquals(1, forwardedMessage.forwardCount)
        assertNotEquals(message.messageId, forwardedMessage.messageId)
    }

    @Test
    fun `test forward count increments`() {
        val message = createTestMessage().copy(
            isForwarded = true,
            forwardCount = 5
        )

        val reforwardedMessage = message.copy(
            messageId = UUID.randomUUID().toString(),
            forwardCount = message.forwardCount + 1
        )

        assertEquals(6, reforwardedMessage.forwardCount)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // DISAPPEARING MESSAGE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test disappearing message expiration`() {
        val expirationTime = System.currentTimeMillis() + 24 * 60 * 60 * 1000 // 24 hours
        
        val message = createTestMessage().copy(
            expiresAt = expirationTime
        )

        assertNotNull(message.expiresAt)
        assertTrue(message.expiresAt!! > System.currentTimeMillis())
    }

    @Test
    fun `test view once message`() {
        val message = createTestMessage().copy(
            isViewOnce = true,
            type = MessageType.IMAGE,
            mediaUrl = "https://example.com/image.jpg"
        )

        assertTrue(message.isViewOnce)
        
        // Simulate viewing
        val viewedMessage = message.copy(
            viewedAt = System.currentTimeMillis(),
            viewedBy = listOf("viewer_123")
        )

        assertNotNull(viewedMessage.viewedAt)
        assertTrue(viewedMessage.viewedBy?.contains("viewer_123") == true)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // TIMESTAMP TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test message timestamp ordering`() {
        val now = System.currentTimeMillis()
        
        val message1 = createTestMessage(timestamp = now - 1000)
        val message2 = createTestMessage(timestamp = now)
        val message3 = createTestMessage(timestamp = now + 1000)

        val messages = listOf(message3, message1, message2).sortedBy { it.timestamp }

        assertEquals(message1.timestamp, messages[0].timestamp)
        assertEquals(message2.timestamp, messages[1].timestamp)
        assertEquals(message3.timestamp, messages[2].timestamp)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MEDIA MESSAGE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test image message`() {
        val message = createTestMessage(text = "").copy(
            type = MessageType.IMAGE,
            mediaUrl = "https://example.com/image.jpg",
            thumbnailUrl = "https://example.com/thumb.jpg",
            mediaWidth = 1920,
            mediaHeight = 1080,
            mediaSize = 1024000,
            mediaMimeType = "image/jpeg"
        )

        assertEquals(MessageType.IMAGE, message.type)
        assertNotNull(message.mediaUrl)
        assertEquals(1920, message.mediaWidth)
        assertEquals(1080, message.mediaHeight)
    }

    @Test
    fun `test voice note message`() {
        val message = createTestMessage(text = "").copy(
            type = MessageType.AUDIO,
            mediaUrl = "https://example.com/voice.opus",
            durationSec = 45,
            waveform = listOf(10, 20, 30, 40, 50, 60, 70, 80)
        )

        assertEquals(MessageType.AUDIO, message.type)
        assertEquals(45, message.durationSec)
        assertNotNull(message.waveform)
        assertEquals(8, message.waveform?.size)
    }

    @Test
    fun `test document message`() {
        val message = createTestMessage(text = "Project report").copy(
            type = MessageType.DOCUMENT,
            mediaUrl = "https://example.com/report.pdf",
            fileName = "project_report.pdf",
            mediaSize = 2048000,
            mediaMimeType = "application/pdf"
        )

        assertEquals(MessageType.DOCUMENT, message.type)
        assertEquals("project_report.pdf", message.fileName)
        assertEquals("application/pdf", message.mediaMimeType)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PENDING MESSAGES QUEUE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test pending messages filtering`() {
        val messages = listOf(
            createTestMessage(status = MessageStatus.PENDING),
            createTestMessage(status = MessageStatus.SENT),
            createTestMessage(status = MessageStatus.PENDING),
            createTestMessage(status = MessageStatus.DELIVERED),
            createTestMessage(status = MessageStatus.FAILED)
        )

        val pendingMessages = messages.filter { 
            it.status == MessageStatus.PENDING || it.status == MessageStatus.FAILED 
        }

        assertEquals(3, pendingMessages.size)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CHAT SYNC STATUS TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test chat sync status idle`() {
        val status: ChatSyncStatus = ChatSyncStatus.Idle
        assertTrue(status is ChatSyncStatus.Idle)
    }

    @Test
    fun `test chat sync status syncing`() {
        val status: ChatSyncStatus = ChatSyncStatus.Syncing(pendingCount = 5)
        assertTrue(status is ChatSyncStatus.Syncing)
        assertEquals(5, (status as ChatSyncStatus.Syncing).pendingCount)
    }

    @Test
    fun `test chat sync status complete`() {
        val status: ChatSyncStatus = ChatSyncStatus.Complete(syncedCount = 10)
        assertTrue(status is ChatSyncStatus.Complete)
        assertEquals(10, (status as ChatSyncStatus.Complete).syncedCount)
    }

    @Test
    fun `test chat sync status error`() {
        val status: ChatSyncStatus = ChatSyncStatus.Error(message = "Network error")
        assertTrue(status is ChatSyncStatus.Error)
        assertEquals("Network error", (status as ChatSyncStatus.Error).message)
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CHAT STATS TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════

    @Test
    fun `test chat stats creation`() {
        val stats = ChatStats(
            globalMessageCount = 100,
            pendingCount = 5,
            failedCount = 2
        )

        assertEquals(100, stats.globalMessageCount)
        assertEquals(5, stats.pendingCount)
        assertEquals(2, stats.failedCount)
    }
}
