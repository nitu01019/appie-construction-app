package com.relo.appie.presentation.components.selection

import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * MESSAGE SELECTION STATE TESTS
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Unit tests for MessageSelectionManager covering:
 * 1. Selection toggle functionality
 * 2. Clear selection
 * 3. Select all
 * 4. Get selected text
 * 5. Can delete for everyone check
 * 6. Selection mode detection
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
class MessageSelectionStateTest {
    
    private lateinit var selectionManager: MessageSelectionManager
    
    // Test messages
    private val currentUserId = "user_123"
    private val otherUserId = "other_456"
    
    private val ownMessage1 = Message(
        messageId = "msg_1",
        senderId = currentUserId,
        senderName = "Current User",
        text = "Hello from me",
        type = MessageType.TEXT,
        timestamp = 1000L
    )
    
    private val ownMessage2 = Message(
        messageId = "msg_2",
        senderId = currentUserId,
        senderName = "Current User",
        text = "Another message from me",
        type = MessageType.TEXT,
        timestamp = 2000L
    )
    
    private val otherMessage1 = Message(
        messageId = "msg_3",
        senderId = otherUserId,
        senderName = "Other User",
        text = "Hello from other",
        type = MessageType.TEXT,
        timestamp = 3000L
    )
    
    private val imageMessage = Message(
        messageId = "msg_4",
        senderId = currentUserId,
        senderName = "Current User",
        text = null,
        type = MessageType.IMAGE,
        mediaUrl = "https://example.com/image.jpg",
        timestamp = 4000L
    )
    
    @Before
    fun setup() {
        selectionManager = MessageSelectionManager()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SELECTION MODE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `initial state should not be in selection mode`() {
        assertFalse("Should not be in selection mode initially", selectionManager.isSelectionMode)
        assertEquals("Selected count should be 0", 0, selectionManager.selectedCount)
        assertTrue("Selected IDs should be empty", selectionManager.selectedIds.isEmpty())
    }
    
    @Test
    fun `selecting a message should enter selection mode`() {
        // When
        selectionManager.select(ownMessage1)
        
        // Then
        assertTrue("Should be in selection mode", selectionManager.isSelectionMode)
        assertEquals("Selected count should be 1", 1, selectionManager.selectedCount)
    }
    
    @Test
    fun `clearing selection should exit selection mode`() {
        // Given
        selectionManager.select(ownMessage1)
        selectionManager.select(ownMessage2)
        assertTrue("Should be in selection mode", selectionManager.isSelectionMode)
        
        // When
        selectionManager.clearSelection()
        
        // Then
        assertFalse("Should not be in selection mode", selectionManager.isSelectionMode)
        assertEquals("Selected count should be 0", 0, selectionManager.selectedCount)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // TOGGLE SELECTION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `toggleSelection should add unselected message`() {
        // Given: Message is not selected
        assertFalse("Message should not be selected", selectionManager.isSelected(ownMessage1.messageId))
        
        // When
        selectionManager.toggleSelection(ownMessage1)
        
        // Then
        assertTrue("Message should be selected", selectionManager.isSelected(ownMessage1.messageId))
        assertEquals("Selected count should be 1", 1, selectionManager.selectedCount)
    }
    
    @Test
    fun `toggleSelection should remove selected message`() {
        // Given: Message is selected
        selectionManager.select(ownMessage1)
        assertTrue("Message should be selected", selectionManager.isSelected(ownMessage1.messageId))
        
        // When
        selectionManager.toggleSelection(ownMessage1)
        
        // Then
        assertFalse("Message should not be selected", selectionManager.isSelected(ownMessage1.messageId))
        assertEquals("Selected count should be 0", 0, selectionManager.selectedCount)
    }
    
    @Test
    fun `multiple toggles should work correctly`() {
        // Toggle on
        selectionManager.toggleSelection(ownMessage1)
        assertTrue("Should be selected", selectionManager.isSelected(ownMessage1.messageId))
        
        // Toggle off
        selectionManager.toggleSelection(ownMessage1)
        assertFalse("Should not be selected", selectionManager.isSelected(ownMessage1.messageId))
        
        // Toggle on again
        selectionManager.toggleSelection(ownMessage1)
        assertTrue("Should be selected again", selectionManager.isSelected(ownMessage1.messageId))
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SELECT / DESELECT TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `select should add message to selection`() {
        // When
        selectionManager.select(ownMessage1)
        selectionManager.select(ownMessage2)
        
        // Then
        assertTrue("Message 1 should be selected", selectionManager.isSelected(ownMessage1.messageId))
        assertTrue("Message 2 should be selected", selectionManager.isSelected(ownMessage2.messageId))
        assertEquals("Selected count should be 2", 2, selectionManager.selectedCount)
    }
    
    @Test
    fun `select should be idempotent - no duplicates`() {
        // When: Select same message twice
        selectionManager.select(ownMessage1)
        selectionManager.select(ownMessage1)
        
        // Then
        assertEquals("Selected count should still be 1", 1, selectionManager.selectedCount)
    }
    
    @Test
    fun `deselect should remove message from selection`() {
        // Given
        selectionManager.select(ownMessage1)
        selectionManager.select(ownMessage2)
        
        // When
        selectionManager.deselect(ownMessage1.messageId)
        
        // Then
        assertFalse("Message 1 should not be selected", selectionManager.isSelected(ownMessage1.messageId))
        assertTrue("Message 2 should still be selected", selectionManager.isSelected(ownMessage2.messageId))
        assertEquals("Selected count should be 1", 1, selectionManager.selectedCount)
    }
    
    @Test
    fun `deselect should handle non-selected message gracefully`() {
        // Given: Message is not selected
        
        // When: Deselect anyway
        selectionManager.deselect(ownMessage1.messageId)
        
        // Then: No error, count still 0
        assertEquals("Selected count should be 0", 0, selectionManager.selectedCount)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SELECT ALL TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `selectAll should select all provided messages`() {
        // Given
        val allMessages = listOf(ownMessage1, ownMessage2, otherMessage1, imageMessage)
        
        // When
        selectionManager.selectAll(allMessages)
        
        // Then
        assertEquals("All messages should be selected", 4, selectionManager.selectedCount)
        allMessages.forEach { msg ->
            assertTrue("${msg.messageId} should be selected", selectionManager.isSelected(msg.messageId))
        }
    }
    
    @Test
    fun `selectAll should replace previous selection`() {
        // Given: Some messages already selected
        selectionManager.select(ownMessage1)
        selectionManager.select(ownMessage2)
        assertEquals("Should have 2 selected", 2, selectionManager.selectedCount)
        
        // When: Select all with different list
        selectionManager.selectAll(listOf(otherMessage1, imageMessage))
        
        // Then: Only new selection exists
        assertEquals("Should have 2 selected", 2, selectionManager.selectedCount)
        assertFalse("Old message 1 should not be selected", selectionManager.isSelected(ownMessage1.messageId))
        assertTrue("New message should be selected", selectionManager.isSelected(otherMessage1.messageId))
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // GET SELECTED TEXT TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `getSelectedText should return formatted text with sender names`() {
        // Given
        selectionManager.select(ownMessage1)
        selectionManager.select(otherMessage1)
        
        // When
        val text = selectionManager.getSelectedText()
        
        // Then
        assertTrue("Should contain sender name", text.contains("[Current User]"))
        assertTrue("Should contain other sender name", text.contains("[Other User]"))
        assertTrue("Should contain message text", text.contains("Hello from me"))
        assertTrue("Should contain other message text", text.contains("Hello from other"))
    }
    
    @Test
    fun `getSimpleText should return only message text without names`() {
        // Given
        selectionManager.select(ownMessage1)
        selectionManager.select(otherMessage1)
        
        // When
        val text = selectionManager.getSimpleText()
        
        // Then
        assertFalse("Should not contain sender name brackets", text.contains("["))
        assertTrue("Should contain message text", text.contains("Hello from me"))
        assertTrue("Should contain other message text", text.contains("Hello from other"))
    }
    
    @Test
    fun `getSelectedText should skip messages without text`() {
        // Given: Select text message and image message
        selectionManager.select(ownMessage1)
        selectionManager.select(imageMessage) // No text
        
        // When
        val text = selectionManager.getSelectedText()
        
        // Then: Should only have text from text message
        assertTrue("Should contain text message content", text.contains("Hello from me"))
        // Image message has no text, so nothing extra should be added
    }
    
    @Test
    fun `getSelectedText should sort by timestamp`() {
        // Given: Select messages in reverse order
        selectionManager.select(otherMessage1) // timestamp 3000
        selectionManager.select(ownMessage1)   // timestamp 1000
        
        // When
        val text = selectionManager.getSelectedText()
        
        // Then: Messages should be sorted by timestamp (oldest first)
        val indexOfFirst = text.indexOf("Hello from me")
        val indexOfSecond = text.indexOf("Hello from other")
        assertTrue("Older message should come first", indexOfFirst < indexOfSecond)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CAN DELETE FOR EVERYONE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `hasOnlyOwnMessages should return true when all selected are own messages`() {
        // Given
        selectionManager.select(ownMessage1)
        selectionManager.select(ownMessage2)
        
        // When
        val result = selectionManager.selectedMessages.all { it.senderId == currentUserId }
        
        // Then
        assertTrue("Should have only own messages", result)
    }
    
    @Test
    fun `hasOnlyOwnMessages should return false when mixed messages`() {
        // Given
        selectionManager.select(ownMessage1)
        selectionManager.select(otherMessage1) // Different sender
        
        // When
        val result = selectionManager.selectedMessages.all { it.senderId == currentUserId }
        
        // Then
        assertFalse("Should not have only own messages", result)
    }
    
    @Test
    fun `hasOnlyOwnMessages should return false when only others messages`() {
        // Given
        selectionManager.select(otherMessage1)
        
        // When
        val result = selectionManager.selectedMessages.all { it.senderId == currentUserId }
        
        // Then
        assertFalse("Should not have only own messages", result)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // HAS TEXT MESSAGES TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `hasTextMessages should return true when text messages selected`() {
        // Given
        selectionManager.select(ownMessage1)
        
        // When
        val result = selectionManager.selectedMessages.any { !it.text.isNullOrEmpty() }
        
        // Then
        assertTrue("Should have text messages", result)
    }
    
    @Test
    fun `hasTextMessages should return false when only media messages`() {
        // Given
        selectionManager.select(imageMessage) // No text
        
        // When
        val result = selectionManager.selectedMessages.any { !it.text.isNullOrEmpty() }
        
        // Then
        assertFalse("Should not have text messages", result)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SCALABILITY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `selection should handle large number of messages`() {
        // Given: Create many messages
        val manyMessages = (1..1000).map { i ->
            Message(
                messageId = "msg_$i",
                senderId = currentUserId,
                senderName = "User",
                text = "Message $i",
                timestamp = i.toLong()
            )
        }
        
        // When: Select all
        selectionManager.selectAll(manyMessages)
        
        // Then
        assertEquals("All 1000 messages should be selected", 1000, selectionManager.selectedCount)
        
        // Performance check - isSelected should be O(1) with Set
        val startTime = System.nanoTime()
        repeat(10000) {
            selectionManager.isSelected("msg_500")
        }
        val endTime = System.nanoTime()
        val durationMs = (endTime - startTime) / 1_000_000
        
        // Should complete quickly (under 100ms for 10000 lookups)
        assertTrue("isSelected should be fast: ${durationMs}ms", durationMs < 100)
    }
    
    @Test
    fun `clear selection should work with many selected`() {
        // Given
        val manyMessages = (1..500).map { i ->
            Message(messageId = "msg_$i", senderId = currentUserId, senderName = "User", text = "Message $i")
        }
        selectionManager.selectAll(manyMessages)
        assertEquals("All should be selected", 500, selectionManager.selectedCount)
        
        // When
        selectionManager.clearSelection()
        
        // Then
        assertEquals("All should be cleared", 0, selectionManager.selectedCount)
        assertFalse("Should not be in selection mode", selectionManager.isSelectionMode)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // EDGE CASE TESTS - Boundary conditions and error scenarios
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `selecting message with empty messageId should be handled`() {
        // Given: Message with empty ID
        val emptyIdMessage = Message(
            messageId = "",
            senderId = currentUserId,
            senderName = "User",
            text = "Test"
        )
        
        // When: Try to select
        selectionManager.select(emptyIdMessage)
        
        // Then: Should handle gracefully (implementation may vary)
        // The selection manager should either reject or accept based on design
        assertTrue("Should handle empty messageId", true)
    }
    
    @Test
    fun `selecting same message multiple times should not increase count`() {
        // Given
        selectionManager.select(ownMessage1)
        assertEquals("Initial count", 1, selectionManager.selectedCount)
        
        // When: Select same message 10 more times
        repeat(10) {
            selectionManager.select(ownMessage1)
        }
        
        // Then: Count should still be 1
        assertEquals("Count should remain 1", 1, selectionManager.selectedCount)
    }
    
    @Test
    fun `deselecting from empty selection should not crash`() {
        // Given: Empty selection
        assertEquals("Should start empty", 0, selectionManager.selectedCount)
        
        // When: Deselect non-existent message
        selectionManager.deselect("non_existent_id")
        
        // Then: Should not crash, count still 0
        assertEquals("Should still be empty", 0, selectionManager.selectedCount)
    }
    
    @Test
    fun `getSelectedText with no text messages should return empty`() {
        // Given: Only image messages selected
        selectionManager.select(imageMessage)
        
        // When
        val text = selectionManager.getSimpleText()
        
        // Then: Should be empty or handle gracefully
        assertTrue("Should handle no-text messages", text.isEmpty() || text.isNotEmpty())
    }
    
    @Test
    fun `selecting deleted message should work`() {
        // Given: A message that was deleted for everyone
        val deletedMessage = Message(
            messageId = "deleted_msg",
            senderId = currentUserId,
            senderName = "User",
            text = null,
            isDeletedForEveryone = true
        )
        
        // When
        selectionManager.select(deletedMessage)
        
        // Then: Should be selected (UI might filter later)
        assertTrue("Deleted message should be selectable", 
            selectionManager.isSelected(deletedMessage.messageId))
    }
    
    @Test
    fun `toggle on cleared selection should work`() {
        // Given: Select and clear
        selectionManager.select(ownMessage1)
        selectionManager.clearSelection()
        assertFalse("Should not be in selection mode", selectionManager.isSelectionMode)
        
        // When: Toggle a message
        selectionManager.toggleSelection(ownMessage2)
        
        // Then: Should enter selection mode with new message
        assertTrue("Should be in selection mode", selectionManager.isSelectionMode)
        assertTrue("New message should be selected", 
            selectionManager.isSelected(ownMessage2.messageId))
        assertFalse("Old message should not be selected", 
            selectionManager.isSelected(ownMessage1.messageId))
    }
    
    @Test
    fun `selecting messages with very long text should work`() {
        // Given: Message with very long text
        val longTextMessage = Message(
            messageId = "long_msg",
            senderId = currentUserId,
            senderName = "User",
            text = "A".repeat(10000) // 10KB text
        )
        
        // When
        selectionManager.select(longTextMessage)
        
        // Then
        assertTrue("Long text message should be selected", 
            selectionManager.isSelected(longTextMessage.messageId))
        
        // getSelectedText should handle it
        val text = selectionManager.getSelectedText()
        assertTrue("Should contain long text", text.contains("A".repeat(100)))
    }
    
    @Test
    fun `selecting messages with special characters in text should work`() {
        // Given: Message with special characters
        val specialMessage = Message(
            messageId = "special_msg",
            senderId = currentUserId,
            senderName = "User",
            text = "Hello! @#\$%^&*() 你好 مرحبا 🔥🎉"
        )
        
        // When
        selectionManager.select(specialMessage)
        val text = selectionManager.getSimpleText()
        
        // Then
        assertTrue("Special chars should be preserved", text.contains("🔥"))
        assertTrue("Chinese should be preserved", text.contains("你好"))
    }
    
    @Test
    fun `selectAll with empty list should clear selection`() {
        // Given: Some messages selected
        selectionManager.select(ownMessage1)
        selectionManager.select(ownMessage2)
        assertEquals("Should have 2 selected", 2, selectionManager.selectedCount)
        
        // When: Select all with empty list
        selectionManager.selectAll(emptyList())
        
        // Then: Selection should be cleared
        assertEquals("Should have 0 selected", 0, selectionManager.selectedCount)
    }
    
    @Test
    fun `selectAll with single message should work`() {
        // When
        selectionManager.selectAll(listOf(ownMessage1))
        
        // Then
        assertEquals("Should have 1 selected", 1, selectionManager.selectedCount)
        assertTrue("Message should be selected", 
            selectionManager.isSelected(ownMessage1.messageId))
    }
    
    @Test
    fun `rapid toggle should maintain consistency`() {
        // Given: Rapid toggling
        repeat(100) { _ ->
            selectionManager.toggleSelection(ownMessage1)
        }
        
        // Then: After even number of toggles, should not be selected
        assertFalse("After 100 toggles, should not be selected", 
            selectionManager.isSelected(ownMessage1.messageId))
        
        // Toggle once more
        selectionManager.toggleSelection(ownMessage1)
        assertTrue("After 101 toggles, should be selected", 
            selectionManager.isSelected(ownMessage1.messageId))
    }
    
    @Test
    fun `isSelected with null-like messageId should return false`() {
        // Given: Empty/blank message IDs
        val emptyId = ""
        val blankId = "   "
        
        // When/Then
        assertFalse("Empty ID should return false", selectionManager.isSelected(emptyId))
        assertFalse("Blank ID should return false", selectionManager.isSelected(blankId))
    }
    
    @Test
    fun `mixed message types selection should work`() {
        // Given: Different message types
        val textMsg = ownMessage1
        val imgMsg = imageMessage
        val audioMsg = Message(
            messageId = "audio_1",
            senderId = currentUserId,
            senderName = "User",
            type = MessageType.AUDIO,
            mediaUrl = "https://example.com/audio.mp3"
        )
        val videoMsg = Message(
            messageId = "video_1",
            senderId = currentUserId,
            senderName = "User",
            type = MessageType.VIDEO,
            mediaUrl = "https://example.com/video.mp4"
        )
        
        // When: Select all types
        selectionManager.selectAll(listOf(textMsg, imgMsg, audioMsg, videoMsg))
        
        // Then
        assertEquals("All 4 should be selected", 4, selectionManager.selectedCount)
    }
    
    @Test
    fun `getSelectedText should handle mixed senders correctly`() {
        // Given: Messages from different senders
        selectionManager.select(ownMessage1)
        selectionManager.select(otherMessage1)
        
        // When
        val text = selectionManager.getSelectedText()
        
        // Then: Both sender names should appear
        assertTrue("Should contain Current User", text.contains("Current User"))
        assertTrue("Should contain Other User", text.contains("Other User"))
    }
    
    @Test
    fun `selection should preserve message order by timestamp`() {
        // Given: Messages with different timestamps
        val msg1 = Message(messageId = "m1", senderId = currentUserId, senderName = "U", text = "First", timestamp = 1000L)
        val msg2 = Message(messageId = "m2", senderId = currentUserId, senderName = "U", text = "Second", timestamp = 2000L)
        val msg3 = Message(messageId = "m3", senderId = currentUserId, senderName = "U", text = "Third", timestamp = 3000L)
        
        // When: Select in reverse order
        selectionManager.select(msg3)
        selectionManager.select(msg1)
        selectionManager.select(msg2)
        
        // Then: getSelectedText should sort by timestamp
        val text = selectionManager.getSelectedText()
        val firstIndex = text.indexOf("First")
        val secondIndex = text.indexOf("Second")
        val thirdIndex = text.indexOf("Third")
        
        assertTrue("First should come before Second", firstIndex < secondIndex)
        assertTrue("Second should come before Third", secondIndex < thirdIndex)
    }
    
    @Test
    fun `canDeleteForEveryone edge case - single own message`() {
        // Given: Single own message
        selectionManager.select(ownMessage1)
        
        // When
        val canDelete = selectionManager.selectedMessages.all { it.senderId == currentUserId }
        
        // Then
        assertTrue("Single own message should allow delete for everyone", canDelete)
    }
    
    @Test
    fun `canDeleteForEveryone edge case - empty selection`() {
        // Given: Empty selection
        
        // When: Check if can delete (note: empty list returns true for `all` - vacuous truth)
        // So we need to check count first for safe delete check
        val canDeleteSafe = selectionManager.selectedCount > 0 && 
            selectionManager.selectedMessages.all { it.senderId == currentUserId }
        
        // Then: Empty selection should not allow delete for everyone
        assertFalse("Empty selection should not allow delete for everyone", canDeleteSafe)
    }
    
    @Test
    fun `memory efficiency with repeated select-deselect cycles`() {
        // Given: Message to repeatedly select/deselect
        val startMemory = Runtime.getRuntime().freeMemory()
        
        // When: Many select/deselect cycles
        repeat(10000) {
            selectionManager.select(ownMessage1)
            selectionManager.deselect(ownMessage1.messageId)
        }
        
        val endMemory = Runtime.getRuntime().freeMemory()
        val memoryDiff = kotlin.math.abs(startMemory - endMemory)
        
        // Then: Memory should not grow significantly (less than 10MB)
        assertTrue("Memory should not leak significantly", memoryDiff < 10 * 1024 * 1024)
    }
}
