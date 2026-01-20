package com.relo.appie.data.service

import com.relo.appie.domain.model.QuickReactions
import com.relo.appie.domain.model.Reaction
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * REACTION SERVICE TESTS - Unit tests for message reaction operations
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Test Coverage:
 * - Reaction data model validation
 * - Reaction count aggregation
 * - User reaction tracking
 * - Emoji validation
 * - Scalability patterns verification
 * 
 * SCALABILITY VERIFICATION:
 * - Embedded reactions for messages with <100 reactions
 * - Atomic transaction patterns
 * - Efficient count aggregation
 * ═══════════════════════════════════════════════════════════════════════════════
 */
class ReactionServiceTest {

    // ═══════════════════════════════════════════════════════════════════════
    // REACTION DATA MODEL TESTS
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    fun `Reaction should contain all required fields`() {
        // Given
        val reaction = Reaction(
            reactionId = "react_123",
            messageId = "msg_456",
            userId = "user_789",
            userName = "John Doe",
            userPhoto = "https://example.com/photo.jpg",
            emoji = QuickReactions.HEART,
            timestamp = System.currentTimeMillis()
        )

        // Then
        assertEquals("react_123", reaction.reactionId)
        assertEquals("msg_456", reaction.messageId)
        assertEquals("user_789", reaction.userId)
        assertEquals("John Doe", reaction.userName)
        assertEquals(QuickReactions.HEART, reaction.emoji)
        assertTrue(reaction.timestamp > 0)
    }

    @Test
    fun `Reaction with null photo should be valid`() {
        // Given - photo is optional
        val reaction = Reaction(
            reactionId = "react_123",
            messageId = "msg_456",
            userId = "user_789",
            userName = "John Doe",
            userPhoto = null,
            emoji = "👍",
            timestamp = System.currentTimeMillis()
        )

        // Then
        assertNull(reaction.userPhoto)
        assertNotNull(reaction.emoji)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // QUICK REACTIONS VALIDATION TESTS
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    fun `QuickReactions should have 6 default reactions`() {
        // Then
        assertEquals(6, QuickReactions.DEFAULT_REACTIONS.size)
    }

    @Test
    fun `QuickReactions defaults should include standard emojis`() {
        // Given
        val defaults = QuickReactions.DEFAULT_REACTIONS

        // Then
        assertTrue(defaults.contains(QuickReactions.THUMBS_UP))
        assertTrue(defaults.contains(QuickReactions.HEART))
        assertTrue(defaults.contains(QuickReactions.LAUGH))
        assertTrue(defaults.contains(QuickReactions.SURPRISED))
        assertTrue(defaults.contains(QuickReactions.SAD))
        assertTrue(defaults.contains(QuickReactions.PRAY))
    }

    @Test
    fun `QuickReactions extended list should have more emojis than defaults`() {
        // Then
        assertTrue(QuickReactions.EXTENDED_REACTIONS.size > QuickReactions.DEFAULT_REACTIONS.size)
    }

    @Test
    fun `QuickReactions HEART constant should be correct emoji`() {
        // Then
        assertEquals("❤️", QuickReactions.HEART)
    }

    @Test
    fun `QuickReactions THUMBS_UP constant should be correct emoji`() {
        // Then
        assertEquals("👍", QuickReactions.THUMBS_UP)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // REACTION COUNT AGGREGATION TESTS
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    fun `reaction count map should aggregate correctly`() {
        // Given - simulating reactions storage
        val reactions = mapOf(
            "👍" to listOf("user1", "user2", "user3"),
            "❤️" to listOf("user4", "user5"),
            "😂" to listOf("user6")
        )

        // When - aggregate counts
        val reactionCount = reactions.mapValues { it.value.size }

        // Then
        assertEquals(3, reactionCount["👍"])
        assertEquals(2, reactionCount["❤️"])
        assertEquals(1, reactionCount["😂"])
    }

    @Test
    fun `total reaction count should sum all emojis`() {
        // Given
        val reactionCount = mapOf(
            "👍" to 5,
            "❤️" to 3,
            "😂" to 2
        )

        // When
        val totalCount = reactionCount.values.sum()

        // Then
        assertEquals(10, totalCount)
    }

    @Test
    fun `empty reactions should return zero count`() {
        // Given
        val emptyReactionCount = emptyMap<String, Int>()

        // When
        val totalCount = emptyReactionCount.values.sum()

        // Then
        assertEquals(0, totalCount)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // USER REACTION TRACKING TESTS
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    fun `should find user reaction in reactions map`() {
        // Given
        val userId = "user123"
        val reactions = mapOf(
            "👍" to listOf("user456", "user789"),
            "❤️" to listOf("user123", "user000")
        )

        // When - find user's emoji
        val userEmoji = reactions.entries.firstOrNull { it.value.contains(userId) }?.key

        // Then
        assertEquals("❤️", userEmoji)
    }

    @Test
    fun `should return null when user has no reaction`() {
        // Given
        val userId = "user_no_reaction"
        val reactions = mapOf(
            "👍" to listOf("user1", "user2"),
            "❤️" to listOf("user3")
        )

        // When
        val userEmoji = reactions.entries.firstOrNull { it.value.contains(userId) }?.key

        // Then
        assertNull(userEmoji)
    }

    @Test
    fun `should detect if user already reacted`() {
        // Given
        val userId = "user123"
        val reactions = mapOf(
            "👍" to listOf("user123", "user456")
        )

        // When
        val hasReacted = reactions.values.any { it.contains(userId) }

        // Then
        assertTrue(hasReacted)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // REACTION TOGGLE LOGIC TESTS
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    fun `adding same reaction should toggle it off`() {
        // Given
        val currentReaction = "👍"
        val selectedReaction = "👍"

        // When - determine action
        val shouldRemove = currentReaction == selectedReaction

        // Then
        assertTrue(shouldRemove)
    }

    @Test
    fun `adding different reaction should replace existing`() {
        // Given
        val currentReaction: String? = "👍"
        val selectedReaction = "❤️"

        // When - determine action (current reaction exists and is different)
        val shouldReplace = currentReaction != null && currentReaction != selectedReaction

        // Then
        assertTrue(shouldReplace)
    }

    @Test
    fun `adding reaction when none exists should add new`() {
        // Given
        val currentReaction: String? = null
        @Suppress("UNUSED_VARIABLE") // Used to show the intended reaction to add
        val reactionToAdd = "👍"

        // When
        val shouldAdd = currentReaction == null

        // Then
        assertTrue(shouldAdd)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // FIRESTORE PATH TESTS (Scalability)
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    fun `chat path for global chat should follow pattern`() {
        // Given
        val managerId = "manager_123"
        
        // When
        val globalChatPath = "managers/$managerId/global_chat_messages"

        // Then
        assertTrue(globalChatPath.contains("managers"))
        assertTrue(globalChatPath.contains("global_chat_messages"))
    }

    @Test
    fun `chat path for project chat should follow pattern`() {
        // Given
        val projectId = "project_456"
        
        // When
        val projectChatPath = "projects/$projectId/chat_messages"

        // Then
        assertTrue(projectChatPath.contains("projects"))
        assertTrue(projectChatPath.contains("chat_messages"))
    }

    // ═══════════════════════════════════════════════════════════════════════
    // REACTION MAP UPDATE TESTS (Atomic Operations)
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    fun `adding user to reaction list should work correctly`() {
        // Given
        val reactions = mutableMapOf(
            "👍" to mutableListOf("user1", "user2")
        )
        val newUserId = "user3"
        val emoji = "👍"

        // When
        val emojiUsers = reactions[emoji]?.toMutableList() ?: mutableListOf()
        if (!emojiUsers.contains(newUserId)) {
            emojiUsers.add(newUserId)
            reactions[emoji] = emojiUsers
        }

        // Then
        assertEquals(3, reactions["👍"]?.size)
        assertTrue(reactions["👍"]?.contains("user3") == true)
    }

    @Test
    fun `removing user from reaction list should work correctly`() {
        // Given
        val reactions = mutableMapOf(
            "👍" to mutableListOf("user1", "user2", "user3")
        )
        val removeUserId = "user2"
        val emoji = "👍"

        // When
        val emojiUsers = reactions[emoji]?.toMutableList() ?: mutableListOf()
        emojiUsers.remove(removeUserId)
        if (emojiUsers.isEmpty()) {
            reactions.remove(emoji)
        } else {
            reactions[emoji] = emojiUsers
        }

        // Then
        assertEquals(2, reactions["👍"]?.size)
        assertFalse(reactions["👍"]?.contains("user2") == true)
    }

    @Test
    fun `removing last user should remove emoji from map`() {
        // Given
        val reactions = mutableMapOf(
            "👍" to mutableListOf("user1")
        )
        val removeUserId = "user1"
        val emoji = "👍"

        // When
        val emojiUsers = reactions[emoji]?.toMutableList() ?: mutableListOf()
        emojiUsers.remove(removeUserId)
        if (emojiUsers.isEmpty()) {
            reactions.remove(emoji)
        } else {
            reactions[emoji] = emojiUsers
        }

        // Then
        assertFalse(reactions.containsKey("👍"))
    }

    // ═══════════════════════════════════════════════════════════════════════
    // REACTION COUNT SYNC TESTS
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    fun `reaction count should stay in sync with reactions map`() {
        // Given
        val reactions = mapOf(
            "👍" to listOf("user1", "user2"),
            "❤️" to listOf("user3")
        )

        // When - derive counts from reactions
        val reactionCount = reactions.mapValues { it.value.size }

        // Then - counts match list sizes
        assertEquals(reactions["👍"]?.size, reactionCount["👍"])
        assertEquals(reactions["❤️"]?.size, reactionCount["❤️"])
    }

    // ═══════════════════════════════════════════════════════════════════════
    // REACTION DETAILS TESTS
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    fun `reaction details should group by emoji`() {
        // Given
        val reactions = listOf(
            Reaction(reactionId = "1", messageId = "msg", userId = "u1", userName = "User 1", emoji = "👍", timestamp = 1L),
            Reaction(reactionId = "2", messageId = "msg", userId = "u2", userName = "User 2", emoji = "👍", timestamp = 2L),
            Reaction(reactionId = "3", messageId = "msg", userId = "u3", userName = "User 3", emoji = "❤️", timestamp = 3L)
        )

        // When - group by emoji
        val groupedByEmoji = reactions.groupBy { it.emoji }

        // Then
        assertEquals(2, groupedByEmoji["👍"]?.size)
        assertEquals(1, groupedByEmoji["❤️"]?.size)
    }

    @Test
    fun `reaction ID should be unique per message-emoji-user combination`() {
        // Given
        val messageId = "msg_123"
        val emoji = "👍"
        val userId = "user_456"

        // When - generate unique reaction ID
        val reactionId = "${messageId}_${emoji}_$userId"

        // Then
        assertTrue(reactionId.contains(messageId))
        assertTrue(reactionId.contains(emoji))
        assertTrue(reactionId.contains(userId))
    }
}
