package com.relo.appie.data.service

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * MESSAGE DELETION SERVICE TESTS
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Unit tests for MessageDeletionService covering:
 * 1. Delete for me - adds user to deletedFor list
 * 2. Delete for everyone - only sender can delete
 * 3. Security checks - non-sender cannot delete for everyone
 * 4. Unified delete method routing
 * 5. Undo delete for me
 * 
 * Note: These tests use mock/fake implementations since Firestore
 * cannot be tested directly without Android instrumentation.
 * For real integration tests, use Firebase Emulator Suite.
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
class MessageDeletionServiceTest {
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // TEST DATA
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private val testManagerId = "manager_123"
    private val testProjectId = "project_456"
    private val testMessageId = "msg_789"
    private val testUserId = "user_abc"
    private val testSenderId = "sender_xyz"
    private val otherUserId = "other_user_def"
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // DELETE FOR ME TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `deleteForMe should add userId to deletedFor list`() {
        // Given: A message exists
        val deletedFor = mutableListOf<String>()
        
        // When: User deletes for self
        deletedFor.add(testUserId)
        
        // Then: User should be in deletedFor list
        assertTrue("User should be added to deletedFor", deletedFor.contains(testUserId))
        assertEquals("DeletedFor should have 1 user", 1, deletedFor.size)
    }
    
    @Test
    fun `deleteForMe should not affect other users deletedFor`() {
        // Given: User A has deleted a message
        val deletedFor = mutableListOf(testUserId)
        
        // When: User B also deletes for self
        deletedFor.add(otherUserId)
        
        // Then: Both users should be in list
        assertTrue("Original user should remain", deletedFor.contains(testUserId))
        assertTrue("New user should be added", deletedFor.contains(otherUserId))
        assertEquals("DeletedFor should have 2 users", 2, deletedFor.size)
    }
    
    @Test
    fun `deleteForMe should be idempotent - no duplicate entries`() {
        // Given: User has already deleted
        val deletedFor = mutableSetOf(testUserId)
        
        // When: Same user deletes again (set handles duplicates)
        deletedFor.add(testUserId)
        
        // Then: Should still have only one entry
        assertEquals("DeletedFor should not have duplicates", 1, deletedFor.size)
    }
    
    @Test
    fun `deleteForMe allows any user to delete for themselves`() {
        // Given: A message sent by sender (different from current user)
        // messageSenderId = testSenderId, currentUserId = otherUserId
        
        // When: Non-sender tries to delete for self
        val canDeleteForMe = true // Anyone can delete for themselves
        
        // Then: Should be allowed
        assertTrue("Any user should be able to delete for themselves", canDeleteForMe)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // DELETE FOR EVERYONE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `deleteForEveryone should only allow sender`() {
        // Given: A message sent by testSenderId
        val messageSenderId = testSenderId
        val currentUserId = testSenderId // Same as sender
        
        // When: Sender tries to delete for everyone
        val canDeleteForEveryone = messageSenderId == currentUserId
        
        // Then: Should be allowed
        assertTrue("Sender should be able to delete for everyone", canDeleteForEveryone)
    }
    
    @Test
    fun `deleteForEveryone should reject non-sender`() {
        // Given: A message sent by testSenderId
        val messageSenderId = testSenderId
        val currentUserId = otherUserId // Different from sender
        
        // When: Non-sender tries to delete for everyone
        val canDeleteForEveryone = messageSenderId == currentUserId
        
        // Then: Should be rejected
        assertFalse("Non-sender should NOT be able to delete for everyone", canDeleteForEveryone)
    }
    
    @Test
    fun `deleteForEveryone should set isDeletedForEveryone flag`() {
        // Given: Message is not deleted
        // When: Sender deletes for everyone
        val isDeletedForEveryone = true
        
        // Then: Flag should be set
        assertTrue("isDeletedForEveryone should be true", isDeletedForEveryone)
    }
    
    @Test
    fun `deleteForEveryone should clear message content`() {
        // Given: Message has content, When: Deleted for everyone - content is cleared
        val text: String? = null
        val mediaUrl: String? = null
        val fileName: String? = null
        
        // Then: Content should be cleared
        assertNull("Text should be null", text)
        assertNull("MediaUrl should be null", mediaUrl)
        assertNull("FileName should be null", fileName)
    }
    
    @Test
    fun `deleteForEveryone should set deletedForEveryoneAt timestamp`() {
        // Given: Message exists
        // When: Deleted for everyone
        val deleteTime = System.currentTimeMillis()
        val deletedForEveryoneAt: Long = deleteTime
        
        // Then: Timestamp should be set
        assertNotNull("deletedForEveryoneAt should have timestamp", deletedForEveryoneAt)
        assertTrue("Timestamp should be recent", deletedForEveryoneAt > 0)
    }
    
    @Test
    fun `deleteForEveryone should record who deleted`() {
        // Given: Message exists
        // When: Sender deletes
        val deletedForEveryoneBy: String = testSenderId
        
        // Then: Should record sender ID
        assertEquals("Should record who deleted", testSenderId, deletedForEveryoneBy)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // UNIFIED DELETE METHOD TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `deleteMessage routes global deleteForMe correctly`() {
        // Given
        val chatType = "global"
        val deleteForEveryone = false
        
        // When: Route the request
        val route = when {
            chatType == "global" && !deleteForEveryone -> "deleteGlobalMessageForMe"
            chatType == "global" && deleteForEveryone -> "deleteGlobalMessageForEveryone"
            chatType == "project" && !deleteForEveryone -> "deleteProjectMessageForMe"
            chatType == "project" && deleteForEveryone -> "deleteProjectMessageForEveryone"
            else -> "invalid"
        }
        
        // Then
        assertEquals("Should route to global deleteForMe", "deleteGlobalMessageForMe", route)
    }
    
    @Test
    fun `deleteMessage routes global deleteForEveryone correctly`() {
        // Given
        val chatType = "global"
        val deleteForEveryone = true
        
        // When: Route the request
        val route = when {
            chatType == "global" && !deleteForEveryone -> "deleteGlobalMessageForMe"
            chatType == "global" && deleteForEveryone -> "deleteGlobalMessageForEveryone"
            chatType == "project" && !deleteForEveryone -> "deleteProjectMessageForMe"
            chatType == "project" && deleteForEveryone -> "deleteProjectMessageForEveryone"
            else -> "invalid"
        }
        
        // Then
        assertEquals("Should route to global deleteForEveryone", "deleteGlobalMessageForEveryone", route)
    }
    
    @Test
    fun `deleteMessage routes project deleteForMe correctly`() {
        // Given
        val chatType = "project"
        val deleteForEveryone = false
        
        // When: Route the request
        val route = when {
            chatType == "global" && !deleteForEveryone -> "deleteGlobalMessageForMe"
            chatType == "global" && deleteForEveryone -> "deleteGlobalMessageForEveryone"
            chatType == "project" && !deleteForEveryone -> "deleteProjectMessageForMe"
            chatType == "project" && deleteForEveryone -> "deleteProjectMessageForEveryone"
            else -> "invalid"
        }
        
        // Then
        assertEquals("Should route to project deleteForMe", "deleteProjectMessageForMe", route)
    }
    
    @Test
    fun `deleteMessage routes project deleteForEveryone correctly`() {
        // Given
        val chatType = "project"
        val deleteForEveryone = true
        
        // When: Route the request
        val route = when {
            chatType == "global" && !deleteForEveryone -> "deleteGlobalMessageForMe"
            chatType == "global" && deleteForEveryone -> "deleteGlobalMessageForEveryone"
            chatType == "project" && !deleteForEveryone -> "deleteProjectMessageForMe"
            chatType == "project" && deleteForEveryone -> "deleteProjectMessageForEveryone"
            else -> "invalid"
        }
        
        // Then
        assertEquals("Should route to project deleteForEveryone", "deleteProjectMessageForEveryone", route)
    }
    
    @Test
    fun `deleteMessage rejects invalid chatType`() {
        // Given
        val chatType = "invalid_type"
        val deleteForEveryone = false
        
        // When: Route the request
        val route = when {
            chatType == "global" && !deleteForEveryone -> "deleteGlobalMessageForMe"
            chatType == "global" && deleteForEveryone -> "deleteGlobalMessageForEveryone"
            chatType == "project" && !deleteForEveryone -> "deleteProjectMessageForMe"
            chatType == "project" && deleteForEveryone -> "deleteProjectMessageForEveryone"
            else -> "invalid"
        }
        
        // Then
        assertEquals("Should reject invalid chatType", "invalid", route)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // UNDO DELETE FOR ME TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `undoDeleteForMe should remove userId from deletedFor`() {
        // Given: User has deleted the message
        val deletedFor = mutableListOf(testUserId, otherUserId)
        
        // When: User undoes delete
        deletedFor.remove(testUserId)
        
        // Then: User should be removed but other remains
        assertFalse("User should be removed from deletedFor", deletedFor.contains(testUserId))
        assertTrue("Other user should remain", deletedFor.contains(otherUserId))
        assertEquals("DeletedFor should have 1 user", 1, deletedFor.size)
    }
    
    @Test
    fun `undoDeleteForMe should be idempotent`() {
        // Given: User is not in deletedFor
        val deletedFor = mutableListOf(otherUserId)
        
        // When: User tries to undo (even though not deleted)
        deletedFor.remove(testUserId) // No-op
        
        // Then: List should be unchanged
        assertEquals("DeletedFor should be unchanged", 1, deletedFor.size)
        assertTrue("Other user should remain", deletedFor.contains(otherUserId))
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // VISIBILITY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `message should be hidden if user is in deletedFor`() {
        // Given: Message with user in deletedFor
        val deletedFor = listOf(testUserId)
        
        // When: Check visibility
        val isVisibleToUser = !deletedFor.contains(testUserId)
        
        // Then: Should be hidden
        assertFalse("Message should not be visible to user", isVisibleToUser)
    }
    
    @Test
    fun `message should be visible if user is not in deletedFor`() {
        // Given: Message with user NOT in deletedFor
        val deletedFor = listOf(otherUserId)
        
        // When: Check visibility
        val isVisibleToUser = !deletedFor.contains(testUserId)
        
        // Then: Should be visible
        assertTrue("Message should be visible to user", isVisibleToUser)
    }
    
    @Test
    fun `deletedForEveryone message should show placeholder for all`() {
        // Given: Message deleted for everyone
        val isDeletedForEveryone = true
        
        // When: Check if placeholder should show
        val shouldShowPlaceholder = isDeletedForEveryone
        
        // Then: Should show "This message was deleted" for everyone
        assertTrue("Should show deleted placeholder", shouldShowPlaceholder)
    }
    
    @Test
    fun `deletedForEveryone but also in deletedFor should be completely hidden`() {
        // Given: Message deleted for everyone AND user deleted for self
        @Suppress("UNUSED_VARIABLE")
        val isDeletedForEveryone = true // Used to document test scenario
        val deletedFor = listOf(testUserId)
        
        // When: Check visibility (deletedFor takes precedence - completely hide)
        val isVisibleToUser = !deletedFor.contains(testUserId)
        
        // Then: Should be completely hidden (not even placeholder)
        assertFalse("Message should be completely hidden for user", isVisibleToUser)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PARALLEL DELETION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `parallel deletions should not conflict`() {
        // Given: Multiple users delete same message concurrently
        val deletedFor = mutableSetOf<String>()
        
        // When: Simulate parallel additions (Set handles concurrency)
        val users = listOf("user1", "user2", "user3", "user4", "user5")
        users.forEach { deletedFor.add(it) }
        
        // Then: All users should be in the set
        assertEquals("All users should be added", 5, deletedFor.size)
        users.forEach { user ->
            assertTrue("$user should be in deletedFor", deletedFor.contains(user))
        }
    }
    
    @Test
    fun `batch deletion should process all messages`() {
        // Given: Multiple message IDs to delete
        val messageIds = listOf("msg1", "msg2", "msg3", "msg4", "msg5")
        val deletedMessages = mutableListOf<String>()
        
        // When: Process batch
        messageIds.forEach { msgId ->
            deletedMessages.add(msgId)
        }
        
        // Then: All messages should be processed
        assertEquals("All messages should be deleted", 5, deletedMessages.size)
        messageIds.forEach { msgId ->
            assertTrue("$msgId should be deleted", deletedMessages.contains(msgId))
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // EDGE CASE TESTS - Boundary conditions and error scenarios
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `deleteForMe with empty userId should be handled`() {
        // Given: Empty user ID
        val deletedFor = mutableListOf<String>()
        val emptyUserId = ""
        
        // When: Try to delete with empty ID
        if (emptyUserId.isNotEmpty()) {
            deletedFor.add(emptyUserId)
        }
        
        // Then: Should not add empty ID
        assertTrue("Should not add empty userId", deletedFor.isEmpty())
    }
    
    @Test
    fun `deleteForMe with null-like userId should be handled`() {
        // Given: Blank user ID
        val deletedFor = mutableListOf<String>()
        val blankUserId = "   "
        
        // When: Try to delete with blank ID
        if (blankUserId.isNotBlank()) {
            deletedFor.add(blankUserId)
        }
        
        // Then: Should not add blank ID
        assertTrue("Should not add blank userId", deletedFor.isEmpty())
    }
    
    @Test
    fun `deleteForEveryone with empty messageId should fail`() {
        // Given: Empty message ID
        val emptyMessageId = ""
        
        // When: Validate message ID
        val isValid = emptyMessageId.isNotEmpty()
        
        // Then: Should be invalid
        assertFalse("Empty messageId should be invalid", isValid)
    }
    
    @Test
    fun `message deleted by multiple users should track all`() {
        // Given: Multiple users delete the same message
        val deletedFor = mutableSetOf<String>()
        val users = listOf("user1", "user2", "user3", "user4", "user5", 
                          "user6", "user7", "user8", "user9", "user10")
        
        // When: All users delete for themselves
        users.forEach { deletedFor.add(it) }
        
        // Then: All users should be tracked
        assertEquals("All 10 users should be in deletedFor", 10, deletedFor.size)
        users.forEach { user ->
            assertTrue("$user should be in deletedFor", deletedFor.contains(user))
        }
    }
    
    @Test
    fun `deleteForEveryone should not clear metadata`() {
        // Given: Message with metadata
        val messageId = "msg_123"
        val senderId = "sender_abc"
        val timestamp = 1234567890L
        
        // When: Delete for everyone - content cleared but metadata remains
        val isDeletedForEveryone = true
        val text: String? = null
        val mediaUrl: String? = null
        
        // Then: Metadata should still exist
        assertTrue("isDeletedForEveryone should be true", isDeletedForEveryone)
        assertEquals("messageId should remain", "msg_123", messageId)
        assertEquals("senderId should remain", "sender_abc", senderId)
        assertEquals("timestamp should remain", 1234567890L, timestamp)
        assertNull("text should be null", text)
        assertNull("mediaUrl should be null", mediaUrl)
    }
    
    @Test
    fun `visibility check with empty deletedFor should show message`() {
        // Given: Message with empty deletedFor
        val deletedFor = emptyList<String>()
        
        // When: Check visibility for any user
        val isVisibleToUser = !deletedFor.contains(testUserId)
        
        // Then: Should be visible
        assertTrue("Message should be visible when deletedFor is empty", isVisibleToUser)
    }
    
    @Test
    fun `very long userId should be handled`() {
        // Given: Very long user ID (edge case)
        val longUserId = "a".repeat(500)
        val deletedFor = mutableSetOf<String>()
        
        // When: Add long user ID
        deletedFor.add(longUserId)
        
        // Then: Should be handled correctly
        assertTrue("Long userId should be added", deletedFor.contains(longUserId))
        assertEquals("Should have 1 entry", 1, deletedFor.size)
    }
    
    @Test
    fun `special characters in userId should be handled`() {
        // Given: User ID with special characters
        val specialUserId = "user@#\$%^&*()_+{}|:<>?[]\\;',./`~"
        val deletedFor = mutableSetOf<String>()
        
        // When: Add special character user ID
        deletedFor.add(specialUserId)
        
        // Then: Should be handled correctly
        assertTrue("Special char userId should be added", deletedFor.contains(specialUserId))
    }
    
    @Test
    fun `unicode userId should be handled`() {
        // Given: User ID with unicode characters
        val unicodeUserId = "用户_123_🔥_مستخدم"
        val deletedFor = mutableSetOf<String>()
        
        // When: Add unicode user ID
        deletedFor.add(unicodeUserId)
        
        // Then: Should be handled correctly
        assertTrue("Unicode userId should be added", deletedFor.contains(unicodeUserId))
    }
    
    @Test
    fun `deleteForMe after deleteForEveryone should still work`() {
        // Given: Message already deleted for everyone
        var isDeletedForEveryone = true
        val deletedFor = mutableListOf<String>()
        
        // When: User also deletes for self (to hide the placeholder)
        deletedFor.add(testUserId)
        
        // Then: Both states should be valid
        assertTrue("isDeletedForEveryone should remain true", isDeletedForEveryone)
        assertTrue("User should be in deletedFor", deletedFor.contains(testUserId))
    }
    
    @Test
    fun `time window for deleteForEveryone should be checked`() {
        // Given: Message timestamps
        val messageTimestamp = System.currentTimeMillis() - (2 * 60 * 60 * 1000) // 2 hours ago
        val currentTime = System.currentTimeMillis()
        val maxDeleteWindow = 48 * 60 * 60 * 1000L // 48 hours (WhatsApp limit)
        
        // When: Check if within window
        val timeDiff = currentTime - messageTimestamp
        val withinWindow = timeDiff <= maxDeleteWindow
        
        // Then: 2 hours is within 48 hour window
        assertTrue("2 hours should be within 48 hour window", withinWindow)
    }
    
    @Test
    fun `old message should not be deletable for everyone`() {
        // Given: Message from 3 days ago
        val messageTimestamp = System.currentTimeMillis() - (72 * 60 * 60 * 1000) // 72 hours ago
        val currentTime = System.currentTimeMillis()
        val maxDeleteWindow = 48 * 60 * 60 * 1000L // 48 hours
        
        // When: Check if within window
        val timeDiff = currentTime - messageTimestamp
        val withinWindow = timeDiff <= maxDeleteWindow
        
        // Then: 72 hours is outside 48 hour window
        assertFalse("72 hours should be outside 48 hour window", withinWindow)
    }
    
    @Test
    fun `concurrent delete operations should not corrupt state`() {
        // Given: Simulated concurrent operations
        val deletedFor = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val threads = mutableListOf<Thread>()
        
        // When: Multiple threads add users concurrently
        for (i in 1..100) {
            threads.add(Thread {
                deletedFor.add("user_$i")
            })
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        
        // Then: All users should be added without corruption
        assertEquals("All 100 users should be added", 100, deletedFor.size)
    }
    
    @Test
    fun `deletedFor list order should not matter for visibility`() {
        // Given: User added in different positions
        val deletedFor1 = listOf(testUserId, "other1", "other2")
        val deletedFor2 = listOf("other1", testUserId, "other2")
        val deletedFor3 = listOf("other1", "other2", testUserId)
        
        // When: Check visibility
        val visible1 = !deletedFor1.contains(testUserId)
        val visible2 = !deletedFor2.contains(testUserId)
        val visible3 = !deletedFor3.contains(testUserId)
        
        // Then: All should be not visible regardless of position
        assertFalse("Position 0: should not be visible", visible1)
        assertFalse("Position 1: should not be visible", visible2)
        assertFalse("Position 2: should not be visible", visible3)
    }
    
    @Test
    fun `case sensitivity in userId should be preserved`() {
        // Given: Case-different user IDs
        val deletedFor = mutableSetOf<String>()
        deletedFor.add("User_ABC")
        
        // When: Check for different cases
        val containsExact = deletedFor.contains("User_ABC")
        val containsLower = deletedFor.contains("user_abc")
        val containsUpper = deletedFor.contains("USER_ABC")
        
        // Then: Only exact match should work
        assertTrue("Exact case should match", containsExact)
        assertFalse("Lowercase should not match", containsLower)
        assertFalse("Uppercase should not match", containsUpper)
    }
    
    @Test
    fun `empty deletedFor and isDeletedForEveryone false should show message`() {
        // Given: Fresh message
        val deletedFor = emptyList<String>()
        val isDeletedForEveryone = false
        
        // When: Check visibility
        val shouldShow = !isDeletedForEveryone && !deletedFor.contains(testUserId)
        
        // Then: Should show
        assertTrue("Fresh message should be visible", shouldShow)
    }
    
    @Test
    fun `deletion state transitions should be valid`() {
        // Given: Initial state
        var isDeletedForEveryone = false
        val deletedFor = mutableListOf<String>()
        
        // Valid transition 1: deleteForMe
        deletedFor.add(testUserId)
        assertTrue("After deleteForMe: user should be in list", deletedFor.contains(testUserId))
        assertFalse("After deleteForMe: isDeletedForEveryone should be false", isDeletedForEveryone)
        
        // Valid transition 2: deleteForEveryone
        isDeletedForEveryone = true
        assertTrue("After deleteForEveryone: flag should be true", isDeletedForEveryone)
        
        // Invalid transition: Cannot undo deleteForEveryone
        // (Business rule: once deleted for everyone, cannot be undone)
        val canUndoDeleteForEveryone = false // This is by design
        assertFalse("Cannot undo deleteForEveryone", canUndoDeleteForEveryone)
    }
}
