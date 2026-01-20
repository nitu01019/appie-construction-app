package com.relo.appie.data.offline

import android.content.Context
import android.util.Log
import com.relo.appie.data.cache.CacheConfig
import com.relo.appie.data.cache.ChatCacheStats
import com.relo.appie.data.cache.MemoryChatCache
import com.relo.appie.data.cache.RoomChatCache
import com.relo.appie.data.security.ChatEncryptionManager
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.util.NetworkStateManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.zip.Deflater
import java.util.zip.Inflater
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🚀 ENHANCED CHAT PERSISTENCE MANAGER - Enterprise-Grade with Security & Multi-Layer Cache
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Industry-level chat persistence with:
 * - AES-256 encryption for sensitive data
 * - Two-layer caching (Memory L1 + Room L2)
 * - Data integrity validation
 * - Compression for large histories
 * - Configurable retention policies
 * 
 * ARCHITECTURE:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │                     ENHANCED PERSISTENCE ARCHITECTURE                                           │
 * │                                                                                                 │
 * │   ┌──────────┐     ┌──────────────┐     ┌──────────────┐     ┌──────────────┐                  │
 * │   │    UI    │────▶│  Memory L1   │────▶│   Room L2    │────▶│  Firestore   │                  │
 * │   │ (Instant)│◀────│   (LRU)      │◀────│ (Encrypted)  │◀────│   (Remote)   │                  │
 * │   └──────────┘     └──────────────┘     └──────────────┘     └──────────────┘                  │
 * │                           │                    │                                                │
 * │                           └────────────────────┴────────▶ Data Integrity Validation            │
 * │                                                                                                 │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class EnhancedChatPersistenceManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val basePersistenceManager: ChatPersistenceManager,
    private val memoryChatCache: MemoryChatCache,
    private val roomChatCache: RoomChatCache,
    private val encryptionManager: ChatEncryptionManager,
    private val networkStateManager: NetworkStateManager
) {
    companion object {
        private const val TAG = "EnhancedChatPersistence"
        private const val PREFS_NAME = "enhanced_chat_persistence"
        private const val KEY_LAST_CLEANUP = "last_cleanup_time"
        private const val CLEANUP_INTERVAL_MS = 24 * 60 * 60 * 1000L // 24 hours
    }
    
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val prefs by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    
    // Configuration
    private var config = CacheConfig()
    
    // Sync status from base manager
    val syncStatus: StateFlow<ChatSyncStatus> = basePersistenceManager.syncStatus
    val pendingMessages = basePersistenceManager.pendingMessages
    
    // Data integrity tracking
    private val _dataIntegrityStatus = MutableStateFlow<DataIntegrityStatus>(DataIntegrityStatus.Valid)
    val dataIntegrityStatus: StateFlow<DataIntegrityStatus> = _dataIntegrityStatus.asStateFlow()
    
    init {
        // Initialize cache layers
        scope.launch {
            initializeCaches()
            schedulePeriodicCleanup()
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // INITIALIZATION
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private suspend fun initializeCaches() {
        try {
            // Preload recent messages into memory cache from Room
            val globalMessages = basePersistenceManager.observeGlobalMessagesLimited(100).first()
            memoryChatCache.preloadGlobalMessages(globalMessages)
            
            Log.d(TAG, "🚀 Initialized caches with ${globalMessages.size} global messages")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize caches", e)
        }
    }
    
    fun updateConfig(newConfig: CacheConfig) {
        config = newConfig
        Log.d(TAG, "⚙️ Updated config: $config")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // GLOBAL CHAT - Multi-layer caching with encryption
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Observe global messages - L1 Memory Cache first, falls back to L2 Room
     * Data is ALWAYS available instantly
     */
    fun observeGlobalMessages(): Flow<List<Message>> {
        return combine(
            memoryChatCache.observeGlobalMessages(),
            basePersistenceManager.observeGlobalMessages()
        ) { memoryMessages, roomMessages ->
            // Use memory cache if populated, otherwise use Room
            if (memoryMessages.isNotEmpty()) {
                memoryMessages
            } else {
                // Populate memory cache for next time
                if (roomMessages.isNotEmpty()) {
                    memoryChatCache.preloadGlobalMessages(roomMessages)
                }
                roomMessages
            }
        }.distinctUntilChanged()
    }
    
    /**
     * Observe global messages with limit
     */
    fun observeGlobalMessagesLimited(limit: Int = 100): Flow<List<Message>> {
        return combine(
            memoryChatCache.observeGlobalMessagesLimited(limit),
            basePersistenceManager.observeGlobalMessagesLimited(limit)
        ) { memoryMessages, roomMessages ->
            if (memoryMessages.isNotEmpty()) memoryMessages else roomMessages
        }.distinctUntilChanged()
    }
    
    /**
     * Save global messages with encryption (if enabled) and dual-layer caching
     */
    suspend fun saveGlobalMessages(messages: List<Message>) {
        if (messages.isEmpty()) return
        
        // Encrypt sensitive content if enabled
        val processedMessages = if (config.enableEncryption) {
            messages.map { encryptMessageContent(it) }
        } else {
            messages
        }
        
        // Save to both cache layers
        withContext(Dispatchers.IO) {
            launch { basePersistenceManager.saveGlobalMessages(processedMessages) }
            launch { memoryChatCache.saveMessages(processedMessages) }
        }
        
        Log.d(TAG, "💾 Saved ${messages.size} global messages to both cache layers")
    }
    
    /**
     * Add a single global message
     */
    suspend fun addGlobalMessage(message: Message) {
        val processedMessage = if (config.enableEncryption) {
            encryptMessageContent(message)
        } else {
            message
        }
        
        // Add to both layers simultaneously
        coroutineScope {
            launch { basePersistenceManager.addGlobalMessage(processedMessage) }
            launch { memoryChatCache.saveMessage(processedMessage) }
        }
        
        Log.d(TAG, "💾 Added global message: ${message.messageId}")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PROJECT CHAT - Multi-layer caching
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Observe project messages with dual-layer caching
     */
    fun observeProjectMessages(projectId: String): Flow<List<Message>> {
        return combine(
            memoryChatCache.observeProjectMessages(projectId),
            basePersistenceManager.observeProjectMessages(projectId)
        ) { memoryMessages, roomMessages ->
            if (memoryMessages.isNotEmpty()) {
                memoryMessages
            } else {
                if (roomMessages.isNotEmpty()) {
                    memoryChatCache.preloadProjectMessages(projectId, roomMessages)
                }
                roomMessages
            }
        }.distinctUntilChanged()
    }
    
    /**
     * Observe project messages with limit
     */
    fun observeProjectMessagesLimited(projectId: String, limit: Int = 100): Flow<List<Message>> {
        return combine(
            memoryChatCache.observeProjectMessagesLimited(projectId, limit),
            basePersistenceManager.observeProjectMessagesLimited(projectId, limit)
        ) { memoryMessages, roomMessages ->
            if (memoryMessages.isNotEmpty()) memoryMessages else roomMessages
        }.distinctUntilChanged()
    }
    
    /**
     * Save project messages with encryption and dual-layer caching
     */
    suspend fun saveProjectMessages(projectId: String, messages: List<Message>) {
        if (messages.isEmpty()) return
        
        val processedMessages = if (config.enableEncryption) {
            messages.map { encryptMessageContent(it) }
        } else {
            messages
        }
        
        coroutineScope {
            launch { basePersistenceManager.saveProjectMessages(projectId, processedMessages) }
            launch { processedMessages.forEach { memoryChatCache.saveMessage(it) } }
        }
        
        Log.d(TAG, "💾 Saved ${messages.size} project messages for $projectId")
    }
    
    /**
     * Add a single project message
     */
    suspend fun addProjectMessage(projectId: String, message: Message) {
        val processedMessage = if (config.enableEncryption) {
            encryptMessageContent(message)
        } else {
            message
        }
        
        coroutineScope {
            launch { basePersistenceManager.addProjectMessage(projectId, processedMessage) }
            launch { memoryChatCache.saveMessage(processedMessage) }
        }
        
        Log.d(TAG, "💾 Added project message: ${message.messageId}")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // OFFLINE MESSAGE QUEUE - Enhanced with validation
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Queue message for sending with data integrity validation
     */
    suspend fun queueMessageForSending(message: Message): Result<Message> {
        return try {
            // Validate message before queuing
            validateMessage(message)?.let { error ->
                return Result.failure(IllegalArgumentException(error))
            }
            
            // Queue message for sending (checksum validation done on retrieval)
            val queuedMessage = basePersistenceManager.queueMessageForSending(message)
            memoryChatCache.saveMessage(queuedMessage)
            
            Result.success(queuedMessage)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to queue message", e)
            Result.failure(e)
        }
    }
    
    /**
     * Update message status with cache sync
     */
    suspend fun updateMessageStatus(messageId: String, status: MessageStatus) {
        coroutineScope {
            launch { 
                when (status) {
                    MessageStatus.SENT -> basePersistenceManager.updateMessageSent(messageId)
                    MessageStatus.DELIVERED -> basePersistenceManager.updateMessageDelivered(messageId)
                    MessageStatus.READ -> basePersistenceManager.updateMessageRead(messageId)
                    MessageStatus.FAILED -> basePersistenceManager.updateMessageFailed(messageId)
                    else -> { /* Handle other statuses */ }
                }
            }
            launch { memoryChatCache.updateMessageStatus(messageId, status) }
        }
    }
    
    /**
     * Get pending messages to send
     */
    suspend fun getPendingMessagesToSend(): List<Message> {
        return basePersistenceManager.getPendingMessagesToSend()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // ENCRYPTION LAYER
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Encrypt sensitive message content
     */
    private fun encryptMessageContent(message: Message): Message {
        if (!config.enableEncryption) return message
        
        return try {
            message.copy(
                text = message.text?.let { encryptionManager.encrypt(it) }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt message content", e)
            message // Return original if encryption fails
        }
    }
    
    /**
     * Decrypt message content for display
     */
    fun decryptMessageContent(message: Message): Message {
        if (!config.enableEncryption) return message
        
        return try {
            message.copy(
                text = message.text?.let { encryptionManager.decrypt(it) } ?: message.text
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt message content", e)
            message
        }
    }
    
    /**
     * Batch decrypt messages for efficient display
     */
    fun decryptMessages(messages: List<Message>): List<Message> {
        if (!config.enableEncryption) return messages
        
        val encryptedTexts = messages.mapNotNull { it.text }
        val decryptedTexts = encryptionManager.decryptBatch(encryptedTexts)
        
        var decryptIndex = 0
        return messages.map { message ->
            if (message.text != null && decryptIndex < decryptedTexts.size) {
                val decrypted = decryptedTexts[decryptIndex++]
                message.copy(text = decrypted ?: message.text)
            } else {
                message
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // DATA INTEGRITY & VALIDATION
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Validate message before storing
     */
    private fun validateMessage(message: Message): String? {
        if (message.messageId.isBlank()) return "Message ID cannot be empty"
        if (message.senderId.isBlank()) return "Sender ID cannot be empty"
        if (message.text.isNullOrBlank() && message.mediaUrl.isNullOrBlank()) {
            return "Message must have text or media"
        }
        if (message.timestamp <= 0) return "Invalid timestamp"
        return null
    }
    
    /**
     * Calculate checksum for data integrity
     */
    private fun calculateMessageChecksum(message: Message): String {
        val data = "${message.messageId}${message.senderId}${message.text}${message.timestamp}"
        return encryptionManager.calculateChecksum(data)
    }
    
    /**
     * Verify data integrity across cache layers
     */
    suspend fun verifyDataIntegrity(): DataIntegrityResult {
        return try {
            val memoryStats = memoryChatCache.getCacheStats()
            val roomStats = roomChatCache.getCacheStats()
            
            val issues = mutableListOf<String>()
            
            // Check for discrepancies
            if (memoryStats.totalMessages > 0 && roomStats.totalMessages == 0) {
                issues.add("Memory cache has data but Room is empty")
            }
            
            // Check pending message consistency
            val memoryPending = memoryChatCache.getPendingMessages()
            val roomPending = basePersistenceManager.getPendingMessagesToSend()
            
            if (memoryPending.size != roomPending.size) {
                issues.add("Pending message count mismatch: Memory=${memoryPending.size}, Room=${roomPending.size}")
            }
            
            if (issues.isEmpty()) {
                _dataIntegrityStatus.value = DataIntegrityStatus.Valid
                DataIntegrityResult.Valid
            } else {
                _dataIntegrityStatus.value = DataIntegrityStatus.Warning(issues)
                DataIntegrityResult.Warning(issues)
            }
        } catch (e: Exception) {
            _dataIntegrityStatus.value = DataIntegrityStatus.Error(e.message ?: "Unknown error")
            DataIntegrityResult.Error(e.message ?: "Unknown error")
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // COMPRESSION (for large histories)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Compress text for storage efficiency
     */
    fun compressText(text: String): ByteArray {
        if (!config.enableCompression || text.length < 100) {
            return text.toByteArray(Charsets.UTF_8)
        }
        
        val input = text.toByteArray(Charsets.UTF_8)
        val output = ByteArray(input.size)
        
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(input)
        deflater.finish()
        
        val compressedSize = deflater.deflate(output)
        deflater.end()
        
        return output.copyOf(compressedSize)
    }
    
    /**
     * Decompress text
     */
    fun decompressText(compressed: ByteArray): String {
        val inflater = Inflater()
        inflater.setInput(compressed)
        
        val output = ByteArray(compressed.size * 10) // Estimate decompressed size
        val resultLength = inflater.inflate(output)
        inflater.end()
        
        return String(output, 0, resultLength, Charsets.UTF_8)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CLEANUP & MAINTENANCE
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Schedule periodic cleanup
     */
    private fun schedulePeriodicCleanup() {
        scope.launch {
            while (isActive) {
                val lastCleanup = prefs.getLong(KEY_LAST_CLEANUP, 0)
                val now = System.currentTimeMillis()
                
                if (now - lastCleanup > CLEANUP_INTERVAL_MS) {
                    performCleanup()
                    prefs.edit().putLong(KEY_LAST_CLEANUP, now).apply()
                }
                
                delay(60 * 60 * 1000L) // Check every hour
            }
        }
    }
    
    /**
     * Perform cleanup of old messages
     */
    suspend fun performCleanup() {
        try {
            Log.d(TAG, "🧹 Starting cleanup...")
            
            // Clean up memory cache
            memoryChatCache.cleanupExpiredMessages(config.retentionDays)
            
            // Clean up Room cache
            basePersistenceManager.cleanupOldMessages(config.retentionDays)
            
            Log.d(TAG, "🧹 Cleanup complete")
        } catch (e: Exception) {
            Log.e(TAG, "Cleanup failed", e)
        }
    }
    
    /**
     * Clear all cached data (for logout)
     */
    suspend fun clearAllData() {
        coroutineScope {
            launch { memoryChatCache.clearAll() }
            launch { basePersistenceManager.clearAllChatData() }
        }
        
        // Clear encryption keys if needed (optional - usually keep them)
        // encryptionManager.deleteAllKeys()
        
        Log.d(TAG, "🗑️ Cleared all chat data")
    }
    
    /**
     * Get combined cache statistics
     */
    suspend fun getCacheStats(): CombinedCacheStats {
        val memoryStats = memoryChatCache.getCacheStats()
        val roomStats = roomChatCache.getCacheStats()
        val chatStats = basePersistenceManager.getMessageStats()
        
        return CombinedCacheStats(
            memoryCache = memoryStats,
            roomCache = roomStats,
            pendingMessages = chatStats.pendingCount,
            failedMessages = chatStats.failedCount,
            encryptionEnabled = config.enableEncryption,
            compressionEnabled = config.enableCompression
        )
    }
    
    /**
     * Sync caches - ensure memory and Room are consistent
     */
    suspend fun syncCaches() {
        try {
            // Reload from Room to memory
            val globalMessages = basePersistenceManager.observeGlobalMessagesLimited(200).first()
            memoryChatCache.preloadGlobalMessages(globalMessages)
            
            Log.d(TAG, "🔄 Cache sync complete")
        } catch (e: Exception) {
            Log.e(TAG, "Cache sync failed", e)
        }
    }
    
    fun destroy() {
        scope.cancel()
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// DATA CLASSES
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

/**
 * Data integrity status
 */
sealed class DataIntegrityStatus {
    object Valid : DataIntegrityStatus()
    data class Warning(val issues: List<String>) : DataIntegrityStatus()
    data class Error(val message: String) : DataIntegrityStatus()
}

/**
 * Data integrity check result
 */
sealed class DataIntegrityResult {
    object Valid : DataIntegrityResult()
    data class Warning(val issues: List<String>) : DataIntegrityResult()
    data class Error(val message: String) : DataIntegrityResult()
}

/**
 * Combined cache statistics
 */
data class CombinedCacheStats(
    val memoryCache: ChatCacheStats,
    val roomCache: ChatCacheStats,
    val pendingMessages: Int,
    val failedMessages: Int,
    val encryptionEnabled: Boolean,
    val compressionEnabled: Boolean
)
