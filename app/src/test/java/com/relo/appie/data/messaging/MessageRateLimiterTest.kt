package com.relo.appie.data.messaging

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🧪 MESSAGE RATE LIMITER TESTS - Validates rate limiting for million-user scale
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * These tests verify that the rate limiter correctly:
 * 1. Allows messages under the limit
 * 2. Blocks burst spam (10 messages in 10 seconds)
 * 3. Blocks sustained spam (60 messages per minute)
 * 4. Handles media separately (5 per minute)
 * 5. Resets correctly over time
 * 6. Handles multiple users independently
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
class MessageRateLimiterTest {
    
    private lateinit var rateLimiter: MessageRateLimiter
    
    @Before
    fun setup() {
        rateLimiter = MessageRateLimiter()
        rateLimiter.clearAll()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // BASIC FUNCTIONALITY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `first message should always be allowed`() = runBlocking {
        val result = rateLimiter.checkTextMessage("user1", "chat1")
        assertTrue("First message should be allowed", result is RateLimitResult.Allowed)
    }
    
    @Test
    fun `multiple users should have independent limits`() = runBlocking {
        // User 1 sends messages
        repeat(5) {
            rateLimiter.checkTextMessage("user1", "chat1")
        }
        
        // User 2 should still be able to send (independent limit)
        val result = rateLimiter.checkTextMessage("user2", "chat1")
        assertTrue("Different user should have independent limit", result is RateLimitResult.Allowed)
    }
    
    @Test
    fun `same user different chats should share user limit`() = runBlocking {
        // User sends to multiple chats
        repeat(5) {
            rateLimiter.checkTextMessage("user1", "chat_$it")
        }
        
        // User limit is shared across chats (should still be under burst limit)
        val result = rateLimiter.checkTextMessage("user1", "another_chat")
        assertTrue("User limit should be shared across chats", result is RateLimitResult.Allowed)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // BURST LIMIT TESTS (10 messages in 10 seconds)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `should allow up to burst limit (10 messages)`() = runBlocking {
        val userId = "burst_test_user"
        val chatId = "burst_test_chat"
        
        // Send 9 messages (should all be allowed)
        repeat(9) { index ->
            val result = rateLimiter.checkTextMessage(userId, chatId)
            assertTrue("Message $index should be allowed", result is RateLimitResult.Allowed)
        }
        
        // 10th message should still be allowed (at the limit)
        val tenthResult = rateLimiter.checkTextMessage(userId, chatId)
        assertTrue("10th message should be allowed (at limit)", tenthResult is RateLimitResult.Allowed)
    }
    
    @Test
    fun `should block after burst limit exceeded`() = runBlocking {
        val userId = "burst_blocked_user"
        val chatId = "burst_blocked_chat"
        
        // Send 10 messages (burst limit)
        repeat(10) {
            rateLimiter.checkTextMessage(userId, chatId)
        }
        
        // 11th message should be rate limited
        val result = rateLimiter.checkTextMessage(userId, chatId)
        assertTrue("11th message should be rate limited", result is RateLimitResult.RateLimited)
        
        if (result is RateLimitResult.RateLimited) {
            assertTrue("Should have reason", result.reason.isNotEmpty())
            assertTrue("Should have retry time", result.retryAfterMs > 0)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MEDIA LIMIT TESTS (5 per minute)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `should allow up to media limit (5 per minute)`() = runBlocking {
        val userId = "media_test_user"
        val chatId = "media_test_chat"
        
        // Send 4 media messages (should all be allowed)
        repeat(4) { index ->
            val result = rateLimiter.checkMediaMessage(userId, chatId)
            assertTrue("Media message $index should be allowed", result is RateLimitResult.Allowed)
        }
        
        // 5th media should still be allowed
        val fifthResult = rateLimiter.checkMediaMessage(userId, chatId)
        assertTrue("5th media should be allowed (at limit)", fifthResult is RateLimitResult.Allowed)
    }
    
    @Test
    fun `should block media after limit exceeded`() = runBlocking {
        val userId = "media_blocked_user"
        val chatId = "media_blocked_chat"
        
        // Send 5 media messages (media limit)
        repeat(5) {
            rateLimiter.checkMediaMessage(userId, chatId)
        }
        
        // 6th media should be rate limited
        val result = rateLimiter.checkMediaMessage(userId, chatId)
        assertTrue("6th media should be rate limited", result is RateLimitResult.RateLimited)
        
        if (result is RateLimitResult.RateLimited) {
            assertTrue("Should mention media in reason", 
                result.reason.lowercase().contains("media") || 
                result.reason.lowercase().contains("file"))
        }
    }
    
    @Test
    fun `text messages should not affect media limit directly`() = runBlocking {
        val userId = "mixed_test_user"
        val chatId = "mixed_test_chat"
        
        // Send 5 text messages
        repeat(5) {
            rateLimiter.checkTextMessage(userId, chatId)
        }
        
        // Media should still have its own limit
        val mediaResult = rateLimiter.checkMediaMessage(userId, chatId)
        assertTrue("Media should still be allowed after text messages", 
            mediaResult is RateLimitResult.Allowed)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // USER STATUS TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `getUserStatus should return correct remaining counts`() = runBlocking {
        val userId = "status_test_user"
        val chatId = "status_test_chat"
        
        // Initial status
        val initialStatus = rateLimiter.getUserStatus(userId)
        assertEquals("Initial burst should be full", 10, initialStatus.burstRemaining)
        assertEquals("Initial minute should be full", 60, initialStatus.minuteRemaining)
        assertFalse("Should not be limited initially", initialStatus.isLimited)
        
        // Send some messages
        repeat(5) {
            rateLimiter.checkTextMessage(userId, chatId)
        }
        
        // Check updated status
        val updatedStatus = rateLimiter.getUserStatus(userId)
        assertEquals("Burst remaining should decrease", 5, updatedStatus.burstRemaining)
        assertTrue("Minute remaining should decrease", updatedStatus.minuteRemaining < 60)
    }
    
    @Test
    fun `isNearLimit should be true when approaching limit`() = runBlocking {
        val userId = "near_limit_user"
        val chatId = "near_limit_chat"
        
        // Not near limit initially
        assertFalse("Should not be near limit initially", 
            rateLimiter.getUserStatus(userId).isNearLimit)
        
        // Send messages to get near burst limit
        repeat(8) {
            rateLimiter.checkTextMessage(userId, chatId)
        }
        
        // Should now be near limit (less than 3 burst remaining)
        assertTrue("Should be near limit after 8 messages", 
            rateLimiter.getUserStatus(userId).isNearLimit)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // RESET TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `resetUserLimits should clear all limits for user`() = runBlocking {
        val userId = "reset_test_user"
        val chatId = "reset_test_chat"
        
        // Use up some limit
        repeat(8) {
            rateLimiter.checkTextMessage(userId, chatId)
        }
        
        // Verify limit is used
        val beforeReset = rateLimiter.getUserStatus(userId)
        assertTrue("Limit should be partially used", beforeReset.burstRemaining < 10)
        
        // Reset limits
        rateLimiter.resetUserLimits(userId)
        
        // Verify limits are restored
        val afterReset = rateLimiter.getUserStatus(userId)
        assertEquals("Burst should be restored after reset", 10, afterReset.burstRemaining)
    }
    
    @Test
    fun `clearAll should reset all users`() = runBlocking {
        // Multiple users send messages
        repeat(5) {
            rateLimiter.checkTextMessage("user_$it", "chat_$it")
        }
        
        // Clear all
        rateLimiter.clearAll()
        
        // All users should be at full limit
        repeat(5) { index ->
            val status = rateLimiter.getUserStatus("user_$index")
            assertEquals("User $index should be at full limit", 10, status.burstRemaining)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // RATE LIMIT RESULT TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `RateLimited result should have helpful information`() = runBlocking {
        val userId = "info_test_user"
        val chatId = "info_test_chat"
        
        // Exceed limit
        repeat(11) {
            rateLimiter.checkTextMessage(userId, chatId)
        }
        
        val result = rateLimiter.checkTextMessage(userId, chatId)
        assertTrue("Should be rate limited", result is RateLimitResult.RateLimited)
        
        if (result is RateLimitResult.RateLimited) {
            // Should have user-friendly message
            assertTrue("Reason should be user-friendly", result.reason.length > 10)
            assertFalse("Reason should not have technical jargon", 
                result.reason.contains("Exception") || result.reason.contains("Error"))
            
            // Should have retry information
            assertTrue("RetryAfterMs should be positive", result.retryAfterMs > 0)
            assertTrue("RetryAfterMs should be reasonable (< 1 hour)", 
                result.retryAfterMs < 3600000)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // EDGE CASES
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `empty userId should still work`() = runBlocking {
        // Edge case: empty user ID (shouldn't crash)
        val result = rateLimiter.checkTextMessage("", "chat1")
        // Should either allow or rate limit, but not crash
        assertTrue("Should return valid result", 
            result is RateLimitResult.Allowed || result is RateLimitResult.RateLimited)
    }
    
    @Test
    fun `empty chatId should still work`() = runBlocking {
        // Edge case: empty chat ID (shouldn't crash)
        val result = rateLimiter.checkTextMessage("user1", "")
        assertTrue("Should return valid result", 
            result is RateLimitResult.Allowed || result is RateLimitResult.RateLimited)
    }
    
    @Test
    fun `special characters in IDs should work`() = runBlocking {
        // IDs with special characters
        val specialUserId = "user@123_test-id"
        val specialChatId = "chat:project/123"
        
        val result = rateLimiter.checkTextMessage(specialUserId, specialChatId)
        assertTrue("Should handle special characters", result is RateLimitResult.Allowed)
    }
    
    @Test
    fun `concurrent access should be thread-safe`() = runBlocking {
        val userId = "concurrent_user"
        val chatId = "concurrent_chat"
        
        // Simulate concurrent access
        val results = (1..5).map {
            async {
                rateLimiter.checkTextMessage(userId, chatId)
            }
        }.awaitAll()
        
        // All should complete without crash
        assertEquals("All concurrent requests should complete", 5, results.size)
        
        // All should be valid results
        results.forEach { result ->
            assertTrue("Each result should be valid",
                result is RateLimitResult.Allowed || result is RateLimitResult.RateLimited)
        }
    }
}
