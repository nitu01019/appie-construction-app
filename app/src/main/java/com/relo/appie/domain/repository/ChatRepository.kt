package com.relo.appie.domain.repository

import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageType
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CHAT REPOSITORY INTERFACE - SCALABLE TO MILLIONS
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Supports TWO chat types only:
 * 1. GLOBAL CHAT - Manager broadcasts to all companions
 * 2. PROJECT CHAT - Group chat within a project (manager + assigned companions)
 * 
 * NO 1:1 private chats - all communication is either broadcast or project-scoped.
 * 
 * SCALABILITY FEATURES:
 * ┌─────────────────────────────────────────────────────────────────────────────┐
 * │ • Cursor-based pagination for infinite scroll                               │
 * │ • Batched queries for unlimited projects per user                           │
 * │ • Project members in subcollection (unlimited members)                      │
 * │ • Sharded presence system (no hot spots)                                    │
 * │ • Cached user profiles and roles                                            │
 * └─────────────────────────────────────────────────────────────────────────────┘
 * ═══════════════════════════════════════════════════════════════════════════════
 */
interface ChatRepository {

    // ═══════════════════════════════════════════════════════════════════════════
    // CHAT FOLDER LIST (WhatsApp-style folder view)
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Observe all chat folders for current user
     * Returns: Global Chat + all assigned Project chats
     * 
     * For Manager: Shows Global Chat + all their projects
     * For Companion: Shows Global Chat + projects they're assigned to
     */
    fun observeChatFolders(): Flow<List<ChatFolder>>
    
    /**
     * Get manager ID for the current user
     * - If user is Manager: returns their own ID
     * - If user is Companion: returns their linked manager's ID
     */
    suspend fun getManagerId(): String

    // ═══════════════════════════════════════════════════════════════════════════
    // GLOBAL CHAT (Broadcast - Manager to ALL Companions)
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Observe messages in global chat (REAL-TIME)
     * Returns last 50 messages with real-time updates.
     * 
     * Path: managers/{managerId}/global_chat_messages
     */
    fun observeGlobalMessages(): Flow<List<Message>>
    
    /**
     * Load older global messages (PAGINATION)
     * Use for infinite scroll - loads page before given timestamp.
     */
    suspend fun loadMoreGlobalMessages(beforeTimestamp: Long, pageSize: Int = 50): List<Message>
    
    /**
     * Send message to global chat
     * - Manager: Broadcasts to all companions
     * - Companion: Sends to manager (visible to all in global chat)
     */
    suspend fun sendGlobalMessage(text: String): Result<String>
    
    /**
     * Send media to global chat (image, video, audio, document)
     */
    suspend fun sendGlobalMedia(
        file: File,
        type: MessageType,
        durationSec: Int = 0,
        waveform: List<Int>? = null
    ): Result<String>

    // ═══════════════════════════════════════════════════════════════════════════
    // PROJECT CHAT (Group Chat - Manager + Assigned Companions)
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Observe messages in a project chat (REAL-TIME)
     * Returns last 50 messages with real-time updates.
     * 
     * Path: projects/{projectId}/chat_messages
     */
    fun observeProjectMessages(projectId: String): Flow<List<Message>>
    
    /**
     * Load older project messages (PAGINATION)
     * Use for infinite scroll - loads page before given timestamp.
     */
    suspend fun loadMoreProjectMessages(projectId: String, beforeTimestamp: Long, pageSize: Int = 50): List<Message>
    
    /**
     * Send message to project chat
     */
    suspend fun sendProjectMessage(projectId: String, text: String): Result<String>
    
    /**
     * Send media to project chat
     */
    suspend fun sendProjectMedia(
        projectId: String,
        file: File,
        type: MessageType,
        durationSec: Int = 0,
        waveform: List<Int>? = null
    ): Result<String>
    
    /**
     * Get project chat details (name, participants, etc.)
     */
    suspend fun getProjectChatInfo(projectId: String): Result<ChatFolder>
    
    // ═══════════════════════════════════════════════════════════════════════════
    // PROJECT MEMBERS (Scalable subcollection)
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Add member to project (uses subcollection for scale)
     */
    suspend fun addProjectMember(projectId: String, workerId: String, workerName: String = ""): Result<Unit>
    
    /**
     * Remove member from project
     */
    suspend fun removeProjectMember(projectId: String, workerId: String): Result<Unit>

    // ═══════════════════════════════════════════════════════════════════════════
    // MESSAGE STATUS & READ RECEIPTS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Mark messages as read in global chat
     */
    suspend fun markGlobalMessagesAsRead(): Result<Unit>
    
    /**
     * Mark messages as read in project chat
     */
    suspend fun markProjectMessagesAsRead(projectId: String): Result<Unit>
    
    /**
     * Get unread count for global chat
     */
    fun observeGlobalUnreadCount(): Flow<Int>
    
    /**
     * Get unread count for project chat
     */
    fun observeProjectUnreadCount(projectId: String): Flow<Int>

    // ═══════════════════════════════════════════════════════════════════════════
    // OFFLINE SUPPORT
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Sync pending messages from offline queue
     * Called when network becomes available
     */
    suspend fun syncOfflineQueue(): Result<Unit>
}
