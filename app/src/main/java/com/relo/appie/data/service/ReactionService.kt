package com.relo.appie.data.service

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.relo.appie.domain.model.Reaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * REACTION SERVICE - Handles message reactions with scalability to millions
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Architecture for scalability:
 * 
 * OPTION 1 (Embedded - for messages with <100 reactions):
 *   messages/{messageId}
 *     reactions: { "👍": ["user1", "user2"], "❤️": ["user3"] }
 *     reactionCount: { "👍": 2, "❤️": 1 }
 * 
 * OPTION 2 (Subcollection - for messages with >100 reactions):
 *   messages/{messageId}/reactions/{emoji}/users/{userId}
 *     - Allows unlimited reactions per emoji
 *     - Aggregation via Cloud Functions
 * 
 * Current implementation uses OPTION 1 for simplicity and speed.
 * Migrate to OPTION 2 when reaction counts exceed thresholds.
 * 
 * FEATURES:
 * - Add/remove reactions with optimistic updates
 * - Real-time reaction sync
 * - Atomic operations to prevent race conditions
 * - Batch updates for efficiency
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class ReactionService @Inject constructor() {
    
    private val firestore = FirebaseFirestore.getInstance()
    
    /**
     * Add or update a reaction on a message
     * 
     * Uses Firestore transactions for atomicity:
     * 1. Add userId to reactions[emoji] array
     * 2. Increment reactionCount[emoji]
     * 3. If user had different reaction, remove old one
     * 
     * @param chatPath Firestore path to chat (e.g., "managers/{id}/global_chat_messages" or "projects/{id}/chat_messages")
     * @param messageId Message to react to
     * @param userId User adding reaction
     * @param userName User's display name
     * @param emoji Emoji to add
     * @return Result indicating success or failure
     */
    @Suppress("UNUSED_PARAMETER")
    suspend fun addReaction(
        chatPath: String,
        messageId: String,
        userId: String,
        userName: String,
        emoji: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val messageRef = firestore.collection(chatPath).document(messageId)
            
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(messageRef)
                
                // Get current reactions
                @Suppress("UNCHECKED_CAST")
                val currentReactions = (snapshot.get("reactions") as? Map<String, List<String>>)?.toMutableMap()
                    ?: mutableMapOf()
                @Suppress("UNCHECKED_CAST")
                val currentCounts = (snapshot.get("reactionCount") as? Map<String, Long>)?.toMutableMap()
                    ?: mutableMapOf()
                
                // Check if user already reacted with different emoji
                var oldEmoji: String? = null
                currentReactions.forEach { (existingEmoji, users) ->
                    if (users.contains(userId) && existingEmoji != emoji) {
                        oldEmoji = existingEmoji
                    }
                }
                
                // Remove old reaction if exists
                oldEmoji?.let { old ->
                    val oldUsers = currentReactions[old]?.toMutableList() ?: mutableListOf()
                    oldUsers.remove(userId)
                    if (oldUsers.isEmpty()) {
                        currentReactions.remove(old)
                        currentCounts.remove(old)
                    } else {
                        currentReactions[old] = oldUsers
                        currentCounts[old] = oldUsers.size.toLong()
                    }
                }
                
                // Add new reaction
                val emojiUsers = currentReactions[emoji]?.toMutableList() ?: mutableListOf()
                if (!emojiUsers.contains(userId)) {
                    emojiUsers.add(userId)
                    currentReactions[emoji] = emojiUsers
                    currentCounts[emoji] = emojiUsers.size.toLong()
                }
                
                // Update document
                transaction.update(messageRef, mapOf(
                    "reactions" to currentReactions,
                    "reactionCount" to currentCounts
                ))
            }.await()
            
            android.util.Log.d("ReactionService", "✅ Added $emoji to message $messageId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("ReactionService", "❌ Failed to add reaction: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * Remove a reaction from a message
     * 
     * @param chatPath Firestore path to chat
     * @param messageId Message to remove reaction from
     * @param userId User removing reaction
     * @param emoji Emoji to remove
     */
    suspend fun removeReaction(
        chatPath: String,
        messageId: String,
        userId: String,
        emoji: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val messageRef = firestore.collection(chatPath).document(messageId)
            
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(messageRef)
                
                @Suppress("UNCHECKED_CAST")
                val currentReactions = (snapshot.get("reactions") as? Map<String, List<String>>)?.toMutableMap()
                    ?: return@runTransaction
                @Suppress("UNCHECKED_CAST")
                val currentCounts = (snapshot.get("reactionCount") as? Map<String, Long>)?.toMutableMap()
                    ?: mutableMapOf()
                
                // Remove user from emoji list
                val emojiUsers = currentReactions[emoji]?.toMutableList() ?: return@runTransaction
                emojiUsers.remove(userId)
                
                if (emojiUsers.isEmpty()) {
                    currentReactions.remove(emoji)
                    currentCounts.remove(emoji)
                } else {
                    currentReactions[emoji] = emojiUsers
                    currentCounts[emoji] = emojiUsers.size.toLong()
                }
                
                transaction.update(messageRef, mapOf(
                    "reactions" to currentReactions,
                    "reactionCount" to currentCounts
                ))
            }.await()
            
            android.util.Log.d("ReactionService", "✅ Removed $emoji from message $messageId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("ReactionService", "❌ Failed to remove reaction: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * Get all reactions for a message with user details
     * Used for showing "who reacted" bottom sheet
     */
    suspend fun getReactionDetails(
        chatPath: String,
        messageId: String
    ): Result<Map<String, List<Reaction>>> = withContext(Dispatchers.IO) {
        try {
            val messageRef = firestore.collection(chatPath).document(messageId)
            val snapshot = messageRef.get().await()
            
            @Suppress("UNCHECKED_CAST")
            val reactions = snapshot.get("reactions") as? Map<String, List<String>> ?: emptyMap()
            
            // Convert to Reaction objects (in production, fetch user details)
            val result = reactions.mapValues { (emoji, userIds) ->
                userIds.map { userId ->
                    Reaction(
                        reactionId = "${messageId}_${emoji}_$userId",
                        messageId = messageId,
                        userId = userId,
                        userName = "User", // TODO: Fetch actual user names
                        emoji = emoji,
                        timestamp = System.currentTimeMillis()
                    )
                }
            }
            
            Result.success(result)
        } catch (e: Exception) {
            android.util.Log.e("ReactionService", "❌ Failed to get reactions: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * Observe reactions on a message in real-time
     */
    fun observeReactions(
        chatPath: String,
        messageId: String
    ): Flow<Map<String, Int>> = callbackFlow {
        val messageRef = firestore.collection(chatPath).document(messageId)
        
        val listener = messageRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                android.util.Log.e("ReactionService", "Reaction listener error: ${error.message}")
                return@addSnapshotListener
            }
            
            @Suppress("UNCHECKED_CAST")
            val reactionCount = (snapshot?.get("reactionCount") as? Map<String, Long>)
                ?.mapValues { it.value.toInt() }
                ?: emptyMap()
            
            trySend(reactionCount)
        }
        
        awaitClose { listener.remove() }
    }
    
    /**
     * Batch add reactions (for migration or testing)
     */
    suspend fun batchAddReactions(
        chatPath: String,
        reactions: List<Triple<String, String, String>> // messageId, userId, emoji
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val batch = firestore.batch()
            
            reactions.groupBy { it.first }.forEach { (messageId, userReactions) ->
                val messageRef = firestore.collection(chatPath).document(messageId)
                
                val reactionMap = mutableMapOf<String, MutableList<String>>()
                userReactions.forEach { (_, userId, emoji) ->
                    reactionMap.getOrPut(emoji) { mutableListOf() }.add(userId)
                }
                
                val countMap = reactionMap.mapValues { it.value.size }
                
                batch.set(messageRef, mapOf(
                    "reactions" to reactionMap,
                    "reactionCount" to countMap
                ), SetOptions.merge())
            }
            
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
