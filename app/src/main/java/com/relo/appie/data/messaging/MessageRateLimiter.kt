package com.relo.appie.data.messaging

import android.util.Log
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🚦 MESSAGE RATE LIMITER - PREVENTS ABUSE AT MILLION-USER SCALE
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * PROBLEM: Without rate limiting, malicious or buggy clients can:
 * - Flood chats with messages (spam)
 * - Cause Firestore hot spots
 * - Exhaust quota and incur massive costs
 * - Degrade experience for other users
 * 
 * SOLUTION: Multi-level rate limiting with token bucket algorithm
 * 
 * RATE LIMITS:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │ LEVEL 1: Per-user message rate                                                                  │
 * │   • 10 messages per 10 seconds (burst)                                                          │
 * │   • 60 messages per minute (sustained)                                                          │
 * │   • 500 messages per hour (daily limit check)                                                   │
 * ├─────────────────────────────────────────────────────────────────────────────────────────────────┤
 * │ LEVEL 2: Per-chat rate                                                                          │
 * │   • 100 messages per minute per chat                                                            │
 * │   • Prevents single chat from being flooded                                                     │
 * ├─────────────────────────────────────────────────────────────────────────────────────────────────┤
 * │ LEVEL 3: Media rate                                                                             │
 * │   • 5 media messages per minute                                                                 │
 * │   • Prevents storage/bandwidth abuse                                                            │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * ALGORITHM: Token Bucket
 * - Bucket fills with tokens at a constant rate
 * - Each message consumes a token
 * - If no tokens available, message is rate limited
 * - Allows bursts while enforcing sustained rate
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class MessageRateLimiter @Inject constructor() {
    
    companion object {
        private const val TAG = "MessageRateLimiter"
        
        // User message limits
        private const val USER_BURST_LIMIT = 10           // Max messages in burst window
        private const val USER_BURST_WINDOW_MS = 10_000L  // 10 seconds
        private const val USER_MINUTE_LIMIT = 60          // Max messages per minute
        private const val USER_MINUTE_WINDOW_MS = 60_000L // 1 minute
        private const val USER_HOUR_LIMIT = 500           // Max messages per hour
        private const val USER_HOUR_WINDOW_MS = 3_600_000L // 1 hour
        
        // Per-chat limits
        private const val CHAT_MINUTE_LIMIT = 100         // Max messages per chat per minute
        private const val CHAT_MINUTE_WINDOW_MS = 60_000L
        
        // Media limits (more restrictive)
        private const val MEDIA_MINUTE_LIMIT = 5          // Max media per minute
        private const val MEDIA_MINUTE_WINDOW_MS = 60_000L
        
        // Cleanup interval
        private const val CLEANUP_INTERVAL_MS = 300_000L  // 5 minutes
    }
    
    // Rate limit buckets
    private val userBurstBuckets = ConcurrentHashMap<String, TokenBucket>()
    private val userMinuteBuckets = ConcurrentHashMap<String, TokenBucket>()
    private val userHourBuckets = ConcurrentHashMap<String, TokenBucket>()
    private val chatBuckets = ConcurrentHashMap<String, TokenBucket>()
    private val mediaBuckets = ConcurrentHashMap<String, TokenBucket>()
    
    // Cleanup tracking
    private var lastCleanup = System.currentTimeMillis()
    private val cleanupMutex = Mutex()
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PUBLIC API
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Check if a text message can be sent
     * 
     * @param userId The sender's user ID
     * @param chatId The chat ID (global_{managerId} or project_{projectId})
     * @return RateLimitResult indicating if allowed or rate limited
     */
    suspend fun checkTextMessage(userId: String, chatId: String): RateLimitResult {
        maybeCleanup()
        
        // Check user burst limit
        val userBurst = getOrCreateBucket(userBurstBuckets, userId, USER_BURST_LIMIT, USER_BURST_WINDOW_MS)
        if (!userBurst.tryConsume()) {
            Log.w(TAG, "🚫 User $userId burst rate limited")
            return RateLimitResult.RateLimited(
                reason = "Too many messages. Please slow down.",
                retryAfterMs = userBurst.timeUntilRefill()
            )
        }
        
        // Check user minute limit
        val userMinute = getOrCreateBucket(userMinuteBuckets, userId, USER_MINUTE_LIMIT, USER_MINUTE_WINDOW_MS)
        if (!userMinute.tryConsume()) {
            Log.w(TAG, "🚫 User $userId minute rate limited")
            return RateLimitResult.RateLimited(
                reason = "Message limit reached. Try again in a minute.",
                retryAfterMs = userMinute.timeUntilRefill()
            )
        }
        
        // Check user hour limit
        val userHour = getOrCreateBucket(userHourBuckets, userId, USER_HOUR_LIMIT, USER_HOUR_WINDOW_MS)
        if (!userHour.tryConsume()) {
            Log.w(TAG, "🚫 User $userId hour rate limited")
            return RateLimitResult.RateLimited(
                reason = "Hourly message limit reached. Please try again later.",
                retryAfterMs = userHour.timeUntilRefill()
            )
        }
        
        // Check chat limit
        val chat = getOrCreateBucket(chatBuckets, chatId, CHAT_MINUTE_LIMIT, CHAT_MINUTE_WINDOW_MS)
        if (!chat.tryConsume()) {
            Log.w(TAG, "🚫 Chat $chatId rate limited")
            return RateLimitResult.RateLimited(
                reason = "This chat is very active. Please wait a moment.",
                retryAfterMs = chat.timeUntilRefill()
            )
        }
        
        Log.d(TAG, "✅ Message allowed for user=$userId, chat=$chatId")
        return RateLimitResult.Allowed
    }
    
    /**
     * Check if a media message can be sent (more restrictive)
     * 
     * @param userId The sender's user ID
     * @param chatId The chat ID
     * @return RateLimitResult indicating if allowed or rate limited
     */
    suspend fun checkMediaMessage(userId: String, chatId: String): RateLimitResult {
        // First check text limits
        val textResult = checkTextMessage(userId, chatId)
        if (textResult !is RateLimitResult.Allowed) {
            return textResult
        }
        
        // Then check media-specific limit
        val media = getOrCreateBucket(mediaBuckets, userId, MEDIA_MINUTE_LIMIT, MEDIA_MINUTE_WINDOW_MS)
        if (!media.tryConsume()) {
            Log.w(TAG, "🚫 User $userId media rate limited")
            return RateLimitResult.RateLimited(
                reason = "Too many media files. Please wait before sending more.",
                retryAfterMs = media.timeUntilRefill()
            )
        }
        
        Log.d(TAG, "✅ Media message allowed for user=$userId")
        return RateLimitResult.Allowed
    }
    
    /**
     * Get current rate limit status for a user
     */
    fun getUserStatus(userId: String): UserRateLimitStatus {
        val burst = userBurstBuckets[userId]
        val minute = userMinuteBuckets[userId]
        val hour = userHourBuckets[userId]
        val media = mediaBuckets[userId]
        
        return UserRateLimitStatus(
            burstRemaining = burst?.tokensRemaining() ?: USER_BURST_LIMIT,
            burstLimit = USER_BURST_LIMIT,
            minuteRemaining = minute?.tokensRemaining() ?: USER_MINUTE_LIMIT,
            minuteLimit = USER_MINUTE_LIMIT,
            hourRemaining = hour?.tokensRemaining() ?: USER_HOUR_LIMIT,
            hourLimit = USER_HOUR_LIMIT,
            mediaRemaining = media?.tokensRemaining() ?: MEDIA_MINUTE_LIMIT,
            mediaLimit = MEDIA_MINUTE_LIMIT
        )
    }
    
    /**
     * Reset rate limits for a user (admin function)
     */
    fun resetUserLimits(userId: String) {
        userBurstBuckets.remove(userId)
        userMinuteBuckets.remove(userId)
        userHourBuckets.remove(userId)
        mediaBuckets.remove(userId)
        Log.d(TAG, "🔄 Reset limits for user $userId")
    }
    
    /**
     * Clear all rate limit data (call on logout)
     */
    fun clearAll() {
        userBurstBuckets.clear()
        userMinuteBuckets.clear()
        userHourBuckets.clear()
        chatBuckets.clear()
        mediaBuckets.clear()
        Log.d(TAG, "🧹 All rate limit data cleared")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // INTERNAL HELPERS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private fun getOrCreateBucket(
        map: ConcurrentHashMap<String, TokenBucket>,
        key: String,
        capacity: Int,
        windowMs: Long
    ): TokenBucket {
        return map.getOrPut(key) { TokenBucket(capacity, windowMs) }
    }
    
    private suspend fun maybeCleanup() {
        val now = System.currentTimeMillis()
        if (now - lastCleanup < CLEANUP_INTERVAL_MS) return
        
        cleanupMutex.withLock {
            if (now - lastCleanup < CLEANUP_INTERVAL_MS) return
            
            // Remove stale buckets
            val staleThreshold = now - USER_HOUR_WINDOW_MS * 2
            
            cleanupMap(userBurstBuckets, staleThreshold)
            cleanupMap(userMinuteBuckets, staleThreshold)
            cleanupMap(userHourBuckets, staleThreshold)
            cleanupMap(chatBuckets, staleThreshold)
            cleanupMap(mediaBuckets, staleThreshold)
            
            lastCleanup = now
            Log.d(TAG, "🧹 Cleanup complete")
        }
    }
    
    private fun cleanupMap(map: ConcurrentHashMap<String, TokenBucket>, threshold: Long) {
        val iterator = map.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.value.lastAccess < threshold) {
                iterator.remove()
            }
        }
    }
}

/**
 * Token bucket implementation for rate limiting
 * 
 * Tokens refill over time up to capacity.
 * Each operation consumes one token.
 * If no tokens available, operation is rate limited.
 */
private class TokenBucket(
    private val capacity: Int,
    private val windowMs: Long
) {
    private var tokens: Int = capacity
    private var lastRefill: Long = System.currentTimeMillis()
    var lastAccess: Long = System.currentTimeMillis()
        private set
    
    @Synchronized
    fun tryConsume(): Boolean {
        refill()
        lastAccess = System.currentTimeMillis()
        
        return if (tokens > 0) {
            tokens--
            true
        } else {
            false
        }
    }
    
    @Synchronized
    fun tokensRemaining(): Int {
        refill()
        return tokens
    }
    
    @Synchronized
    fun timeUntilRefill(): Long {
        val now = System.currentTimeMillis()
        val elapsed = now - lastRefill
        return (windowMs - elapsed).coerceAtLeast(0)
    }
    
    private fun refill() {
        val now = System.currentTimeMillis()
        val elapsed = now - lastRefill
        
        if (elapsed >= windowMs) {
            // Full refill
            tokens = capacity
            lastRefill = now
        } else {
            // Partial refill (token bucket with gradual refill)
            val tokensToAdd = ((elapsed.toDouble() / windowMs) * capacity).toInt()
            if (tokensToAdd > 0) {
                tokens = (tokens + tokensToAdd).coerceAtMost(capacity)
                lastRefill = now
            }
        }
    }
}

/**
 * Rate limit check result
 */
sealed class RateLimitResult {
    object Allowed : RateLimitResult()
    
    data class RateLimited(
        val reason: String,
        val retryAfterMs: Long
    ) : RateLimitResult()
}

/**
 * User's current rate limit status
 */
data class UserRateLimitStatus(
    val burstRemaining: Int,
    val burstLimit: Int,
    val minuteRemaining: Int,
    val minuteLimit: Int,
    val hourRemaining: Int,
    val hourLimit: Int,
    val mediaRemaining: Int,
    val mediaLimit: Int
) {
    val isNearLimit: Boolean
        get() = burstRemaining < 3 || minuteRemaining < 10 || hourRemaining < 50
    
    val isLimited: Boolean
        get() = burstRemaining <= 0 || minuteRemaining <= 0 || hourRemaining <= 0
}
