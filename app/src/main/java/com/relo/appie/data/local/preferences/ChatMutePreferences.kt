package com.relo.appie.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CHAT MUTE PREFERENCES - Manages mute settings for individual chats
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Stores mute settings for:
 * - Global Chat (manager broadcasts)
 * - Project-specific chats
 * 
 * Mute Duration Options:
 * - 8 hours
 * - 1 week
 * - Always (until unmuted)
 * ═══════════════════════════════════════════════════════════════════════════════
 */

private val Context.chatMuteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chat_mute_preferences"
)

@Singleton
class ChatMutePreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val gson = Gson()
    
    companion object {
        private val MUTED_CHATS_JSON = stringPreferencesKey("muted_chats_json")
        
        // Special chat IDs
        const val GLOBAL_CHAT_ID = "global_chat"
        
        // Mute durations in milliseconds
        const val MUTE_8_HOURS = 8 * 60 * 60 * 1000L
        const val MUTE_1_WEEK = 7 * 24 * 60 * 60 * 1000L
        const val MUTE_FOREVER = Long.MAX_VALUE
    }
    
    /**
     * Data class representing a muted chat
     */
    data class MutedChat(
        val chatId: String,
        val chatName: String,
        val muteUntil: Long, // Timestamp when mute expires, Long.MAX_VALUE for forever
        val mutedAt: Long = System.currentTimeMillis()
    ) {
        fun isMuted(): Boolean {
            return System.currentTimeMillis() < muteUntil
        }
    }
    
    enum class MuteDuration(val displayName: String, val durationMs: Long) {
        EIGHT_HOURS("8 hours", MUTE_8_HOURS),
        ONE_WEEK("1 week", MUTE_1_WEEK),
        ALWAYS("Always", MUTE_FOREVER)
    }
    
    /**
     * Get all muted chats as Flow
     */
    val mutedChats: Flow<List<MutedChat>> = context.chatMuteDataStore.data
        .map { preferences ->
            val json = preferences[MUTED_CHATS_JSON] ?: "[]"
            try {
                val type = object : TypeToken<List<MutedChat>>() {}.type
                val chats: List<MutedChat> = gson.fromJson(json, type) ?: emptyList()
                // Filter out expired mutes
                chats.filter { it.isMuted() }
            } catch (e: Exception) {
                android.util.Log.e("ChatMutePrefs", "Error parsing muted chats: ${e.message}")
                emptyList()
            }
        }
    
    /**
     * Check if a specific chat is muted
     */
    fun isChatMuted(chatId: String): Flow<Boolean> = context.chatMuteDataStore.data
        .map { preferences ->
            val json = preferences[MUTED_CHATS_JSON] ?: "[]"
            try {
                val type = object : TypeToken<List<MutedChat>>() {}.type
                val chats: List<MutedChat> = gson.fromJson(json, type) ?: emptyList()
                chats.any { it.chatId == chatId && it.isMuted() }
            } catch (e: Exception) {
                false
            }
        }
    
    /**
     * Check if global chat is muted
     */
    fun isGlobalChatMuted(): Flow<Boolean> = isChatMuted(GLOBAL_CHAT_ID)
    
    /**
     * Check if a project chat is muted
     */
    fun isProjectChatMuted(projectId: String): Flow<Boolean> = isChatMuted(projectId)
    
    /**
     * Mute a chat
     */
    suspend fun muteChat(chatId: String, chatName: String, duration: MuteDuration) {
        context.chatMuteDataStore.edit { preferences ->
            val json = preferences[MUTED_CHATS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<MutedChat>>() {}.type
            val list: MutableList<MutedChat> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            // Remove existing mute for this chat if any
            list.removeAll { it.chatId == chatId }
            
            // Add new mute
            val muteUntil = if (duration.durationMs == MUTE_FOREVER) {
                Long.MAX_VALUE
            } else {
                System.currentTimeMillis() + duration.durationMs
            }
            
            list.add(MutedChat(
                chatId = chatId,
                chatName = chatName,
                muteUntil = muteUntil
            ))
            
            preferences[MUTED_CHATS_JSON] = gson.toJson(list)
            android.util.Log.d("ChatMutePrefs", "Muted chat: $chatName for ${duration.displayName}")
        }
    }
    
    /**
     * Unmute a chat
     */
    suspend fun unmuteChat(chatId: String) {
        context.chatMuteDataStore.edit { preferences ->
            val json = preferences[MUTED_CHATS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<MutedChat>>() {}.type
            val list: MutableList<MutedChat> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            val chatName = list.find { it.chatId == chatId }?.chatName ?: chatId
            list.removeAll { it.chatId == chatId }
            
            preferences[MUTED_CHATS_JSON] = gson.toJson(list)
            android.util.Log.d("ChatMutePrefs", "Unmuted chat: $chatName")
        }
    }
    
    /**
     * Mute global chat
     */
    suspend fun muteGlobalChat(duration: MuteDuration) {
        muteChat(GLOBAL_CHAT_ID, "Global Chat", duration)
    }
    
    /**
     * Unmute global chat
     */
    suspend fun unmuteGlobalChat() {
        unmuteChat(GLOBAL_CHAT_ID)
    }
    
    /**
     * Get mute info for a chat (returns null if not muted)
     */
    fun getMuteInfo(chatId: String): Flow<MutedChat?> = context.chatMuteDataStore.data
        .map { preferences ->
            val json = preferences[MUTED_CHATS_JSON] ?: "[]"
            try {
                val type = object : TypeToken<List<MutedChat>>() {}.type
                val chats: List<MutedChat> = gson.fromJson(json, type) ?: emptyList()
                chats.find { it.chatId == chatId && it.isMuted() }
            } catch (e: Exception) {
                null
            }
        }
    
    /**
     * Toggle mute for a chat - if muted, unmute; if not muted, mute for 8 hours
     */
    suspend fun toggleMute(chatId: String, chatName: String): Boolean {
        var wasMuted = false
        context.chatMuteDataStore.edit { preferences ->
            val json = preferences[MUTED_CHATS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<MutedChat>>() {}.type
            val list: MutableList<MutedChat> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            val existingMute = list.find { it.chatId == chatId && it.isMuted() }
            wasMuted = existingMute != null
            
            if (wasMuted) {
                // Unmute
                list.removeAll { it.chatId == chatId }
                android.util.Log.d("ChatMutePrefs", "Unmuted chat: $chatName")
            } else {
                // Mute for 8 hours by default
                list.add(MutedChat(
                    chatId = chatId,
                    chatName = chatName,
                    muteUntil = System.currentTimeMillis() + MUTE_8_HOURS
                ))
                android.util.Log.d("ChatMutePrefs", "Muted chat: $chatName for 8 hours")
            }
            
            preferences[MUTED_CHATS_JSON] = gson.toJson(list)
        }
        return !wasMuted // Returns true if now muted, false if now unmuted
    }
    
    /**
     * Check if notifications should be shown for a chat (inverse of isMuted)
     */
    fun shouldShowNotification(chatId: String): Flow<Boolean> = isChatMuted(chatId).map { !it }
    
    /**
     * Clean up expired mutes
     */
    suspend fun cleanupExpiredMutes() {
        context.chatMuteDataStore.edit { preferences ->
            val json = preferences[MUTED_CHATS_JSON] ?: "[]"
            val type = object : TypeToken<MutableList<MutedChat>>() {}.type
            val list: MutableList<MutedChat> = try {
                gson.fromJson(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
            
            val activeMutes = list.filter { it.isMuted() }
            if (activeMutes.size != list.size) {
                preferences[MUTED_CHATS_JSON] = gson.toJson(activeMutes)
                android.util.Log.d("ChatMutePrefs", "Cleaned up ${list.size - activeMutes.size} expired mutes")
            }
        }
    }
}
