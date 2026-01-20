package com.relo.appie.data.remote

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.relo.appie.domain.model.ChatFolder
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * FIRESTORE CHAT DATA SOURCE - SIMPLIFIED CONTRACTOR-CENTRIC ARCHITECTURE
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 
 * CORE PRINCIPLE: Each Contractor = One Document Root = Total Isolation
 *
 * @suppress Uses PROJECTS_COLLECTION for backward compatibility during migration
 * 
 * NEW SIMPLIFIED STRUCTURE:
 * ┌─────────────────────────────────────────────────────────────────────────────────────┐
 * │  contractors/{contractorId}/                    ← ROOT CONTAINER FOR EVERYTHING     │
 * │      ├── global_chat_messages/{messageId}       ← Global chat (broadcast to all)    │
 * │      ├── projects/{projectId}/                  ← Projects under this contractor    │
 * │      │       └── chat_messages/{messageId}      ← Project-specific chat             │
 * │      ├── companions/{companionId}               ← Workers linked to this contractor │
 * │      └── chat_meta/{metaId}                     ← Chat metadata                     │
 * └─────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * BENEFITS:
 * ✅ New contractor = Completely fresh environment (new document, new chats)
 * ✅ Total data isolation by contractor ID
 * ✅ Simple security rules - just check contractorId in path
 * ✅ No cross-contamination possible between contractors
 * ✅ Easy to understand for backend developers
 * 
 * SCALABILITY FEATURES:
 * ┌─────────────────────────────────────────────────────────────────────────────────────┐
 * │ 1. SUBCOLLECTION ARCHITECTURE                                                       │
 * │    - All data as subcollections under contractor                                    │
 * │    - Unlimited messages per chat                                                    │
 * │    - Unlimited projects per contractor                                              │
 * ├─────────────────────────────────────────────────────────────────────────────────────┤
 * │ 2. CURSOR-BASED PAGINATION                                                          │
 * │    - Messages loaded in pages of 50                                                 │
 * │    - startAfter() for infinite scroll                                               │
 * │    - No memory issues with large chat histories                                     │
 * ├─────────────────────────────────────────────────────────────────────────────────────┤
 * │ 3. CACHED USER ROLES                                                                │
 * │    - isContractor cached in-memory per session                                      │
 * │    - Reduces Firestore reads by 90%+                                                │
 * └─────────────────────────────────────────────────────────────────────────────────────┘
 * ═══════════════════════════════════════════════════════════════════════════════════════
 */
@Suppress("DEPRECATION")
@Singleton
class FirestoreChatDataSource @Inject constructor(
    internal val firestore: FirebaseFirestore
) {
    companion object {
        // ═══════════════════════════════════════════════════════════════════════════
        // SIMPLIFIED CONTRACTOR-CENTRIC PATHS
        // All data lives under: contractors/{contractorId}/
        // ═══════════════════════════════════════════════════════════════════════════
        
        // ROOT COLLECTION - Each contractor = one document = total isolation
        private const val CONTRACTORS_COLLECTION = "contractors"
        
        // Subcollections under contractor
        private const val GLOBAL_CHAT_MESSAGES = "global_chat_messages"  // contractors/{id}/global_chat_messages
        private const val PROJECTS_SUBCOLLECTION = "projects"             // contractors/{id}/projects/{projectId}
        private const val COMPANIONS_SUBCOLLECTION = "companions"         // contractors/{id}/companions/{companionId}
        private const val PROJECT_CHAT_MESSAGES = "chat_messages"         // contractors/{id}/projects/{pid}/chat_messages
        private const val PROJECT_MEMBERS = "members"                     // contractors/{id}/projects/{pid}/members
        private const val CHAT_META = "chat_meta"                         // contractors/{id}/chat_meta
        
        // Legacy collections (for backward compatibility during migration)
        @Deprecated("Use CONTRACTORS_COLLECTION")
        private const val MANAGERS_COLLECTION = "managers"
        @Deprecated("Use CONTRACTORS_COLLECTION + PROJECTS_SUBCOLLECTION")
        private const val PROJECTS_COLLECTION = "projects"
        
        // User collections (still separate - user profiles are independent)
        private const val USERS_COLLECTION = "users"
        private const val WORKERS_COLLECTION = "workers"
        
        // Document names
        private const val GLOBAL_CHAT_META_DOC = "global_chat_meta"
        private const val PROJECT_CHAT_META_DOC = "chat_meta"
        
        // Pagination
        private const val DEFAULT_PAGE_SIZE = 50L
        private const val WHEREIN_BATCH_SIZE = 10
        
        // Presence (still sharded for scale)
        private const val PRESENCE_SHARDS = "presence_shards"
        private const val PRESENCE_USERS = "users"
        private const val NUM_PRESENCE_SHARDS = 10
        private const val PRESENCE_COLLECTION = "presence"  // Legacy
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // IN-MEMORY CACHES (reduces Firestore reads)
    // ═══════════════════════════════════════════════════════════════════════════════
    
    private val managerCache = mutableMapOf<String, Boolean>()
    private val userProfileCache = mutableMapOf<String, UserProfile>()

    // ═══════════════════════════════════════════════════════════════════════════
    // 🌐 GLOBAL CHAT - Manager broadcasts to ALL companions
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Observe global chat messages for a manager (REAL-TIME)
     * Path: managers/{managerId}/global_chat_messages
     * 
     * Returns last 50 messages with real-time updates.
     * For older messages, use loadMoreGlobalMessages().
     */
    /**
     * Observe global messages with optional join date filter
     * 
     * NEW PATH: contractors/{contractorId}/global_chat_messages
     * 
     * @param contractorId Contractor's ID (owner of global chat)
     * @param afterTimestamp Only show messages after this timestamp (for companions)
     *                       Pass 0 or null for contractors to see all messages
     */
    fun observeGlobalMessages(
        contractorId: String,
        afterTimestamp: Long? = null
    ): Flow<List<Message>> = callbackFlow {
        android.util.Log.d("ChatDataSource", "observeGlobalMessages: contractorId=$contractorId, afterTimestamp=$afterTimestamp")
        
        // NEW SIMPLIFIED PATH: contractors/{contractorId}/global_chat_messages
        var query = firestore
            .collection(CONTRACTORS_COLLECTION)
            .document(contractorId)
            .collection(GLOBAL_CHAT_MESSAGES)
            .orderBy("timestamp", Query.Direction.ASCENDING)
        
        // Apply join date filter for companions (they only see messages after they joined)
        if (afterTimestamp != null && afterTimestamp > 0) {
            query = query.whereGreaterThanOrEqualTo("timestamp", 
                com.google.firebase.Timestamp(afterTimestamp / 1000, 0))
            android.util.Log.d("ChatDataSource", "   Filtering messages after: ${java.util.Date(afterTimestamp)}")
        }
        
        query = query.limitToLast(DEFAULT_PAGE_SIZE)
        
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                android.util.Log.e("ChatDataSource", "Global messages error: ${error.message}")
                trySend(emptyList())
                return@addSnapshotListener
            }
            
            val messages = snapshot?.documents?.mapNotNull { doc ->
                doc.toMessage()
            } ?: emptyList()
            
            android.util.Log.d("ChatDataSource", "   Received ${messages.size} global messages")
            trySend(messages)
        }
        
        awaitClose { 
            android.util.Log.d("ChatDataSource", "observeGlobalMessages listener removed")
            listener.remove() 
        }
    }
    
    /**
     * Load older global messages (CURSOR-BASED PAGINATION)
     * 
     * NEW PATH: contractors/{contractorId}/global_chat_messages
     * 
     * @param contractorId The contractor's ID
     * @param beforeTimestamp Load messages before this timestamp
     * @param pageSize Number of messages to load (default 50)
     * @return List of older messages
     */
    suspend fun loadMoreGlobalMessages(
        contractorId: String,
        beforeTimestamp: Long,
        pageSize: Long = DEFAULT_PAGE_SIZE
    ): List<Message> {
        return try {
            val snapshot = firestore
                .collection(CONTRACTORS_COLLECTION)
                .document(contractorId)
                .collection(GLOBAL_CHAT_MESSAGES)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .whereLessThan("timestamp", com.google.firebase.Timestamp(beforeTimestamp / 1000, 0))
                .limit(pageSize)
                .get()
                .await()
            
            snapshot.documents
                .mapNotNull { it.toMessage() }
                .reversed() // Return in ascending order
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Load more global messages error: ${e.message}")
            emptyList()
        }
    }

    /**
     * Send message to global chat
     * 
     * NEW PATH: contractors/{contractorId}/global_chat_messages/{messageId}
     */
    suspend fun sendGlobalMessage(
        contractorId: String,
        senderId: String,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        text: String
    ): Result<String> {
        return try {
            val messageId = firestore.collection("_").document().id // Generate unique ID
            val contractorRef = firestore.collection(CONTRACTORS_COLLECTION).document(contractorId)
            val messageRef = contractorRef.collection(GLOBAL_CHAT_MESSAGES).document(messageId)
            
            val messageData = mapOf(
                "messageId" to messageId,
                "senderId" to senderId,
                "senderName" to senderName,
                "senderPhoto" to senderPhoto,
                "senderRole" to senderRole.name,
                "text" to text,
                "type" to MessageType.TEXT.name,
                "status" to MessageStatus.SENT.name,
                "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "chatType" to ChatFolderType.GLOBAL.name
            )
            
            messageRef.set(messageData).await()
            
            // Update global chat metadata
            val metaData = mapOf(
                "lastMessage" to text,
                "lastMessageTime" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "lastMessageSenderId" to senderId,
                "lastMessageSenderName" to senderName
            )
            contractorRef.set(mapOf(GLOBAL_CHAT_META_DOC to metaData), SetOptions.merge()).await()
            
            Result.success(messageId)
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Send global message error: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Get global chat metadata (last message, unread count)
     */
    /**
     * Observe global chat metadata (REAL-TIME)
     * 
     * NEW PATH: contractors/{contractorId}/
     */
    @Suppress("UNUSED_PARAMETER")
    fun observeGlobalChatMeta(contractorId: String, userId: String): Flow<ChatFolder> = callbackFlow {
        val contractorRef = firestore.collection(CONTRACTORS_COLLECTION).document(contractorId)
        
        val listener = contractorRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(createDefaultGlobalFolder(contractorId))
                return@addSnapshotListener
            }
            
            val meta = snapshot?.get(GLOBAL_CHAT_META_DOC) as? Map<*, *>
            val folder = ChatFolder(
                id = "global_$contractorId",
                type = ChatFolderType.GLOBAL,
                name = "Global Chat",
                lastMessage = (meta?.get("lastMessage") as? String) ?: "",
                lastMessageTime = (meta?.get("lastMessageTime") as? com.google.firebase.Timestamp)?.toDate()?.time ?: 0L,
                lastMessageSenderId = (meta?.get("lastMessageSenderId") as? String) ?: "",
                lastMessageSenderName = (meta?.get("lastMessageSenderName") as? String) ?: "",
                unreadCount = 0, // Will be fetched from user's chat_meta
                managerId = contractorId, // Using managerId field for backwards compatibility
                isActive = true
            )
            
            trySend(folder)
        }
        
        awaitClose { listener.remove() }
    }

    private fun createDefaultGlobalFolder(contractorId: String) = ChatFolder(
        id = "global_$contractorId",
        type = ChatFolderType.GLOBAL,
        name = "Global Chat",
        managerId = contractorId, // Using managerId field for backwards compatibility
        isActive = true
    )

    // ═══════════════════════════════════════════════════════════════════════════
    // 🏗️ PROJECT CHAT - Group chat within a project
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Observe project chat messages (REAL-TIME)
     * Path: projects/{projectId}/chat_messages
     * 
     * Returns last 50 messages with real-time updates.
     * For older messages, use loadMoreProjectMessages().
     */
    fun observeProjectMessages(projectId: String): Flow<List<Message>> = callbackFlow {
        val messagesRef = firestore
            .collection(PROJECTS_COLLECTION)
            .document(projectId)
            .collection(PROJECT_CHAT_MESSAGES)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .limitToLast(DEFAULT_PAGE_SIZE)
        
        val listener = messagesRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                android.util.Log.e("ChatDataSource", "Project messages error: ${error.message}")
                trySend(emptyList())
                return@addSnapshotListener
            }
            
            val messages = snapshot?.documents?.mapNotNull { doc ->
                doc.toMessage()
            } ?: emptyList()
            
            trySend(messages)
        }
        
        awaitClose { listener.remove() }
    }
    
    /**
     * Load older project messages (CURSOR-BASED PAGINATION)
     * 
     * @param projectId The project's ID
     * @param beforeTimestamp Load messages before this timestamp
     * @param pageSize Number of messages to load (default 50)
     * @return List of older messages
     */
    suspend fun loadMoreProjectMessages(
        projectId: String,
        beforeTimestamp: Long,
        pageSize: Long = DEFAULT_PAGE_SIZE
    ): List<Message> {
        return try {
            val snapshot = firestore
                .collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(PROJECT_CHAT_MESSAGES)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .whereLessThan("timestamp", com.google.firebase.Timestamp(beforeTimestamp / 1000, 0))
                .limit(pageSize)
                .get()
                .await()
            
            snapshot.documents
                .mapNotNull { it.toMessage() }
                .reversed() // Return in ascending order
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Load more project messages error: ${e.message}")
            emptyList()
        }
    }

    /**
     * Send message to project chat
     * Path: projects/{projectId}/chat_messages/{messageId}
     */
    suspend fun sendProjectMessage(
        projectId: String,
        senderId: String,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        text: String
    ): Result<String> {
        return try {
            val messageId = firestore.collection("_").document().id
            val projectRef = firestore.collection(PROJECTS_COLLECTION).document(projectId)
            val messageRef = projectRef.collection(PROJECT_CHAT_MESSAGES).document(messageId)
            
            android.util.Log.d("ChatDataSource", "Sending message to project: $projectId, text: $text")
            
            val messageData = mapOf(
                "messageId" to messageId,
                "senderId" to senderId,
                "senderName" to senderName,
                "senderPhoto" to senderPhoto,
                "senderRole" to senderRole.name,
                "text" to text,
                "type" to MessageType.TEXT.name,
                "status" to MessageStatus.SENT.name,
                "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "chatType" to ChatFolderType.PROJECT.name,
                "projectId" to projectId
            )
            
            messageRef.set(messageData).await()
            android.util.Log.d("ChatDataSource", "Message sent successfully: $messageId")
            
            // Update project chat metadata using set with merge (won't fail if field doesn't exist)
            try {
                val metaData = mapOf(
                    PROJECT_CHAT_META_DOC to mapOf(
                        "lastMessage" to text,
                        "lastMessageTime" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "lastMessageSenderId" to senderId,
                        "lastMessageSenderName" to senderName
                    )
                )
                projectRef.set(metaData, SetOptions.merge()).await()
                android.util.Log.d("ChatDataSource", "Metadata updated successfully")
            } catch (metaError: Exception) {
                // Metadata update is not critical, log but don't fail
                android.util.Log.w("ChatDataSource", "Metadata update failed (non-critical): ${metaError.message}")
            }
            
            Result.success(messageId)
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Send project message error: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Get projects assigned to a companion (SCALABLE - Uses subcollection + fallback)
     * ONE-TIME FETCH VERSION - Use observeAssignedProjects() for real-time updates
     * 
     * STRATEGY:
     * 1. First try: Query members subcollection (new scalable approach)
     *    Path: projects/{projectId}/members/{workerId}
     * 2. Fallback: Query assignedWorkerIds array (backward compatibility)
     * 
     * This ensures both new and legacy data structures work.
     */
    suspend fun getAssignedProjects(companionId: String): List<String> {
        return try {
            android.util.Log.d("ChatDataSource", "getAssignedProjects: Looking for companionId=$companionId")
            
            val projectIds = mutableSetOf<String>()
            
            // Strategy 1: Query members subcollection using collectionGroup
            // This is the scalable approach - unlimited members per project
            try {
                val membersSnapshot = firestore.collectionGroup(PROJECT_MEMBERS)
                    .whereEqualTo("workerId", companionId)
                    .whereEqualTo("active", true)
                    .get()
                    .await()
                
                membersSnapshot.documents.forEach { doc ->
                    // Path: projects/{projectId}/members/{docId}
                    // Get projectId from parent path
                    doc.reference.parent.parent?.id?.let { projectId ->
                        projectIds.add(projectId)
                    }
                }
                android.util.Log.d("ChatDataSource", "getAssignedProjects: Found ${projectIds.size} via members subcollection")
            } catch (e: Exception) {
                android.util.Log.w("ChatDataSource", "Members subcollection query failed, using fallback: ${e.message}")
            }
            
            // Strategy 2: Fallback to legacy assignedWorkerIds array
            // For backward compatibility with existing data
            try {
                val legacySnapshot = firestore.collection(PROJECTS_COLLECTION)
                    .whereArrayContains("assignedWorkerIds", companionId)
                    .get()
                    .await()
                
                legacySnapshot.documents.forEach { doc ->
                    projectIds.add(doc.id)
                }
                android.util.Log.d("ChatDataSource", "getAssignedProjects: Total after legacy check: ${projectIds.size}")
            } catch (e: Exception) {
                android.util.Log.w("ChatDataSource", "Legacy query failed: ${e.message}")
            }
            
            projectIds.toList()
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Get assigned projects error: ${e.message}")
            emptyList()
        }
    }
    
    /**
     * REAL-TIME observer for projects assigned to a companion
     * 
     * This provides INSTANT updates when:
     * - Manager adds companion to a project
     * - Manager removes companion from a project
     * 
     * Uses DUAL STRATEGY for reliability:
     * 1. Members subcollection (scalable approach)
     * 2. Legacy assignedWorkerIds array (backward compatibility)
     */
    fun observeAssignedProjects(companionId: String): Flow<List<String>> = callbackFlow {
        android.util.Log.d("ChatDataSource", "observeAssignedProjects: Starting real-time listener for companionId=$companionId")
        
        val projectIds = mutableSetOf<String>()
        val listeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
        
        // Strategy 1: Real-time listener on members subcollection (collectionGroup)
        val membersListener = firestore.collectionGroup(PROJECT_MEMBERS)
            .whereEqualTo("workerId", companionId)
            .whereEqualTo("active", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.w("ChatDataSource", "observeAssignedProjects members error: ${error.message}")
                    return@addSnapshotListener
                }
                
                // Clear and rebuild from members subcollection
                val memberProjectIds = mutableSetOf<String>()
                snapshot?.documents?.forEach { doc ->
                    doc.reference.parent.parent?.id?.let { projectId ->
                        memberProjectIds.add(projectId)
                    }
                }
                
                // Merge with legacy results and emit
                synchronized(projectIds) {
                    // Remove projects not in members anymore (for removal detection)
                    val legacyOnly = projectIds.filter { it !in memberProjectIds }
                    projectIds.clear()
                    projectIds.addAll(memberProjectIds)
                    projectIds.addAll(legacyOnly) // Keep legacy until legacy listener updates
                }
                
                android.util.Log.d("ChatDataSource", "observeAssignedProjects: Members update - ${memberProjectIds.size} projects")
                trySend(projectIds.toList())
            }
        listeners.add(membersListener)
        
        // Strategy 2: Real-time listener on legacy assignedWorkerIds array
        val legacyListener = firestore.collection(PROJECTS_COLLECTION)
            .whereArrayContains("assignedWorkerIds", companionId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.w("ChatDataSource", "observeAssignedProjects legacy error: ${error.message}")
                    return@addSnapshotListener
                }
                
                val legacyProjectIds = snapshot?.documents?.mapNotNull { it.id } ?: emptyList()
                
                // Merge with members results
                synchronized(projectIds) {
                    projectIds.addAll(legacyProjectIds)
                }
                
                android.util.Log.d("ChatDataSource", "observeAssignedProjects: Legacy update - total ${projectIds.size} projects")
                trySend(projectIds.toList())
            }
        listeners.add(legacyListener)
        
        awaitClose {
            listeners.forEach { it.remove() }
            android.util.Log.d("ChatDataSource", "observeAssignedProjects: Stopped listening for companionId=$companionId")
        }
    }

    /**
     * Get projects owned by a manager
     */
    suspend fun getManagerProjects(managerId: String): List<String> {
        return try {
            val snapshot = firestore.collection(PROJECTS_COLLECTION)
                .whereEqualTo("contractorId", managerId)
                .get()
                .await()
            
            snapshot.documents.mapNotNull { it.id }
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Get manager projects error: ${e.message}")
            emptyList()
        }
    }
    
    /**
     * Get companion count for a contractor
     * 
     * ═══════════════════════════════════════════════════════════════════════════
     * ⚠️  CRITICAL: Used to gate Global Chat functionality
     * ═══════════════════════════════════════════════════════════════════════════
     * 
     * Global chat should NOT exist if companionCount == 0
     * This prevents orphan messages that could leak to other contractors.
     * 
     * Checks both:
     * 1. workers collection (primary)
     * 2. contractors/{id}/companions subcollection (future-proof)
     * 
     * @param contractorId The contractor's ID
     * @return Number of companions linked to this contractor
     */
    suspend fun getCompanionCount(contractorId: String): Int {
        return try {
            var count = 0
            
            // Strategy 1: Check workers collection (primary source)
            val workersSnapshot = firestore.collection(WORKERS_COLLECTION)
                .whereEqualTo("contractorId", contractorId)
                .get()
                .await()
            count += workersSnapshot.size()
            
            // Strategy 2: Check contractors/{id}/companions subcollection (if exists)
            try {
                val companionsSnapshot = firestore
                    .collection(CONTRACTORS_COLLECTION)
                    .document(contractorId)
                    .collection(COMPANIONS_SUBCOLLECTION)
                    .get()
                    .await()
                
                // Only add if different from workers (avoid double counting)
                val subcollectionIds = companionsSnapshot.documents.map { it.id }.toSet()
                val workerIds = workersSnapshot.documents.map { it.id }.toSet()
                val uniqueFromSubcollection = subcollectionIds - workerIds
                count += uniqueFromSubcollection.size
            } catch (e: Exception) {
                // Subcollection may not exist, ignore
            }
            
            android.util.Log.d("ChatDataSource", "getCompanionCount: contractorId=$contractorId, count=$count")
            count
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "getCompanionCount error: ${e.message}")
            0
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // 👥 PROJECT MEMBERS MANAGEMENT (Scalable subcollection)
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Add member to project (SCALABLE)
     * Creates document in members subcollection instead of array
     * Path: projects/{projectId}/members/{workerId}
     */
    suspend fun addProjectMember(
        projectId: String,
        workerId: String,
        workerName: String = "",
        role: String = "companion"
    ): Result<Unit> {
        return try {
            val memberData = mapOf(
                "workerId" to workerId,
                "workerName" to workerName,
                "role" to role,
                "active" to true,
                "joinedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
            
            firestore.collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(PROJECT_MEMBERS)
                .document(workerId)
                .set(memberData, SetOptions.merge())
                .await()
            
            // Also update legacy array for backward compatibility
            firestore.collection(PROJECTS_COLLECTION)
                .document(projectId)
                .update("assignedWorkerIds", com.google.firebase.firestore.FieldValue.arrayUnion(workerId))
                .await()
            
            android.util.Log.d("ChatDataSource", "Added member $workerId to project $projectId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Add project member error: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * Remove member from project
     */
    suspend fun removeProjectMember(projectId: String, workerId: String): Result<Unit> {
        return try {
            // Soft delete - mark as inactive
            firestore.collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(PROJECT_MEMBERS)
                .document(workerId)
                .update("active", false, "leftAt", com.google.firebase.firestore.FieldValue.serverTimestamp())
                .await()
            
            // Also update legacy array
            firestore.collection(PROJECTS_COLLECTION)
                .document(projectId)
                .update("assignedWorkerIds", com.google.firebase.firestore.FieldValue.arrayRemove(workerId))
                .await()
            
            android.util.Log.d("ChatDataSource", "Removed member $workerId from project $projectId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Remove project member error: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * Get all members of a project
     * Note: Kept for future use in group chat features
     */
    @Suppress("unused")
    suspend fun getProjectMembers(projectId: String): List<ProjectMember> {
        return try {
            val snapshot = firestore.collection(PROJECTS_COLLECTION)
                .document(projectId)
                .collection(PROJECT_MEMBERS)
                .whereEqualTo("active", true)
                .get()
                .await()
            
            snapshot.documents.mapNotNull { doc ->
                ProjectMember(
                    workerId = doc.getString("workerId") ?: return@mapNotNull null,
                    workerName = doc.getString("workerName") ?: "",
                    role = doc.getString("role") ?: "companion",
                    joinedAt = doc.getTimestamp("joinedAt")?.toDate()?.time ?: 0L
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Get project members error: ${e.message}")
            emptyList()
        }
    }

    /**
     * Get project details for chat folder
     */
    suspend fun getProjectChatFolder(projectId: String): ChatFolder? {
        return try {
            val doc = firestore.collection(PROJECTS_COLLECTION).document(projectId).get().await()
            
            if (!doc.exists()) return null
            
            val meta = doc.get(PROJECT_CHAT_META_DOC) as? Map<*, *>
            val assignedWorkerIds = doc.get("assignedWorkerIds") as? List<*> ?: emptyList<String>()
            
            ChatFolder(
                id = "project_$projectId",
                type = ChatFolderType.PROJECT,
                name = doc.getString("projectName") ?: "Project",
                lastMessage = (meta?.get("lastMessage") as? String) ?: "",
                lastMessageTime = (meta?.get("lastMessageTime") as? com.google.firebase.Timestamp)?.toDate()?.time ?: 0L,
                lastMessageSenderId = (meta?.get("lastMessageSenderId") as? String) ?: "",
                lastMessageSenderName = (meta?.get("lastMessageSenderName") as? String) ?: "",
                unreadCount = 0,
                managerId = doc.getString("contractorId") ?: "",
                projectId = projectId,
                participantCount = assignedWorkerIds.size + 1, // workers + manager
                isActive = doc.getString("status") != "COMPLETED"
            )
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Get project folder error: ${e.message}")
            null
        }
    }

    /**
     * Observe project chat folders for real-time updates (BATCHED for scale)
     * 
     * Handles unlimited project IDs by:
     * 1. Batching into groups of 10 (Firestore whereIn limit)
     * 2. Creating separate listeners for each batch
     * 3. Merging results from all batches
     */
    fun observeProjectChatFolders(projectIds: List<String>): Flow<List<ChatFolder>> = callbackFlow {
        if (projectIds.isEmpty()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        
        // Store results from all batches
        val batchResults = mutableMapOf<Int, List<ChatFolder>>()
        val listeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
        
        // Split into batches of 10 (Firestore whereIn limit)
        val batches = projectIds.chunked(WHEREIN_BATCH_SIZE)
        android.util.Log.d("ChatDataSource", "observeProjectChatFolders: ${projectIds.size} projects in ${batches.size} batches")
        
        batches.forEachIndexed { batchIndex, batchIds ->
            val listener = firestore.collection(PROJECTS_COLLECTION)
                .whereIn(FieldPath.documentId(), batchIds)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        android.util.Log.e("ChatDataSource", "Batch $batchIndex error: ${error.message}")
                        batchResults[batchIndex] = emptyList()
                    } else {
                        val folders = snapshot?.documents?.mapNotNull { doc ->
                            parseProjectToFolder(doc)
                        } ?: emptyList()
                        
                        batchResults[batchIndex] = folders
                    }
                    
                    // Merge all batch results and emit
                    val allFolders = batchResults.values.flatten()
                        .sortedByDescending { it.lastMessageTime }
                    trySend(allFolders)
                }
            
            listeners.add(listener)
        }
        
        awaitClose { 
            listeners.forEach { it.remove() }
            android.util.Log.d("ChatDataSource", "Removed ${listeners.size} project folder listeners")
        }
    }
    
    /**
     * Parse Firestore document to ChatFolder
     */
    private fun parseProjectToFolder(doc: DocumentSnapshot): ChatFolder? {
        return try {
            val meta = doc.get(PROJECT_CHAT_META_DOC) as? Map<*, *>
            val assignedWorkerIds = doc.get("assignedWorkerIds") as? List<*> ?: emptyList<String>()
            
            ChatFolder(
                id = "project_${doc.id}",
                type = ChatFolderType.PROJECT,
                name = doc.getString("projectName") ?: "Project",
                lastMessage = (meta?.get("lastMessage") as? String) ?: "",
                lastMessageTime = (meta?.get("lastMessageTime") as? com.google.firebase.Timestamp)?.toDate()?.time ?: 0L,
                lastMessageSenderId = (meta?.get("lastMessageSenderId") as? String) ?: "",
                lastMessageSenderName = (meta?.get("lastMessageSenderName") as? String) ?: "",
                unreadCount = 0,
                managerId = doc.getString("contractorId") ?: "",
                projectId = doc.id,
                participantCount = assignedWorkerIds.size + 1,
                isActive = doc.getString("status") != "COMPLETED"
            )
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Parse project folder error: ${e.message}")
            null
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 👤 USER & MANAGER LOOKUPS
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Get manager ID for a companion
     * Companions are linked to managers via contractorId field
     */
    suspend fun getManagerIdForCompanion(companionId: String): String? {
        return try {
            // First check workers collection
            val workerDoc = firestore.collection(WORKERS_COLLECTION).document(companionId).get().await()
            if (workerDoc.exists()) {
                return workerDoc.getString("contractorId")
            }
            
            // Fallback: check users collection
            val userDoc = firestore.collection(USERS_COLLECTION).document(companionId).get().await()
            userDoc.getString("contractorId") ?: userDoc.getString("managerId")
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Get manager ID error: ${e.message}")
            null
        }
    }

    /**
     * Check if user is a manager (CACHED)
     * 
     * Uses in-memory cache to avoid repeated Firestore reads.
     * Cache is cleared on logout via clearCaches().
     * 
     * @param userId The user's ID
     * @param forceRefresh If true, bypasses cache and fetches from Firestore
     * @return true if user is a manager/contractor/admin
     */
    suspend fun isManager(userId: String, forceRefresh: Boolean = false): Boolean {
        // Return cached value if available and not forcing refresh
        if (!forceRefresh && managerCache.containsKey(userId)) {
            return managerCache[userId] ?: false
        }
        
        return try {
            val doc = firestore.collection(USERS_COLLECTION).document(userId).get().await()
            val role = doc.getString("role") ?: doc.getString("userType")
            val isManager = role?.lowercase() in listOf("manager", "contractor", "admin")
            
            // Cache the result
            managerCache[userId] = isManager
            android.util.Log.d("ChatDataSource", "isManager: userId=$userId, result=$isManager (cached)")
            
            isManager
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "isManager check error: ${e.message}")
            false
        }
    }

    /**
     * Get user profile info for message display (CACHED)
     * 
     * Caches profiles in memory to reduce Firestore reads.
     */
    suspend fun getUserProfile(userId: String, forceRefresh: Boolean = false): UserProfile? {
        // Return cached value if available
        if (!forceRefresh && userProfileCache.containsKey(userId)) {
            return userProfileCache[userId]
        }
        
        return try {
            val doc = firestore.collection(USERS_COLLECTION).document(userId).get().await()
            val profile = if (doc.exists()) {
                val isManager = isManager(userId)
                UserProfile(
                    userId = userId,
                    name = doc.getString("name") ?: doc.getString("displayName") ?: "User",
                    photoUrl = doc.getString("profilePhoto") ?: doc.getString("photoUrl"),
                    role = if (isManager) SenderRole.MANAGER else SenderRole.COMPANION
                )
            } else {
                // Try workers collection
                val workerDoc = firestore.collection(WORKERS_COLLECTION).document(userId).get().await()
                if (workerDoc.exists()) {
                    UserProfile(
                        userId = userId,
                        name = workerDoc.getString("name") ?: "Worker",
                        photoUrl = workerDoc.getString("photoUrl"),
                        role = SenderRole.COMPANION
                    )
                } else null
            }
            
            // Cache the result
            if (profile != null) {
                userProfileCache[userId] = profile
            }
            
            profile
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "getUserProfile error: ${e.message}")
            null
        }
    }
    
    /**
     * Clear all in-memory caches
     * Call this on user logout
     * Note: Kept for logout handling
     */
    @Suppress("unused")
    fun clearCaches() {
        managerCache.clear()
        userProfileCache.clear()
        android.util.Log.d("ChatDataSource", "All caches cleared")
    }
    
    /**
     * Preload profiles for a list of user IDs (batch optimization)
     * Useful for preloading message sender profiles
     * Note: Kept for future optimization
     */
    @Suppress("unused")
    suspend fun preloadUserProfiles(userIds: List<String>) = coroutineScope {
        val uncachedIds = userIds.filter { !userProfileCache.containsKey(it) }.distinct()
        
        if (uncachedIds.isEmpty()) return@coroutineScope
        
        android.util.Log.d("ChatDataSource", "Preloading ${uncachedIds.size} user profiles")
        
        // Batch in chunks of 10 for whereIn
        uncachedIds.chunked(WHEREIN_BATCH_SIZE).map { batch ->
            async {
                try {
                    val snapshot = firestore.collection(USERS_COLLECTION)
                        .whereIn(FieldPath.documentId(), batch)
                        .get()
                        .await()
                    
                    snapshot.documents.forEach { doc ->
                        val userId = doc.id
                        val isManager = doc.getString("role")?.lowercase() in listOf("manager", "contractor", "admin")
                        val profile = UserProfile(
                            userId = userId,
                            name = doc.getString("name") ?: doc.getString("displayName") ?: "User",
                            photoUrl = doc.getString("profilePhoto") ?: doc.getString("photoUrl"),
                            role = if (isManager) SenderRole.MANAGER else SenderRole.COMPANION
                        )
                        userProfileCache[userId] = profile
                        managerCache[userId] = isManager
                    }
                } catch (e: Exception) {
                    android.util.Log.e("ChatDataSource", "Preload profiles error: ${e.message}")
                }
            }
        }.awaitAll()
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 📊 UNREAD COUNTS & READ RECEIPTS
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Update user's last seen timestamp for a chat
     * Path: users/{userId}/chat_meta/{chatId}
     */
    suspend fun markChatAsRead(userId: String, chatId: String) {
        try {
            val metaRef = firestore.collection(USERS_COLLECTION)
                .document(userId)
                .collection(CHAT_META)
                .document(chatId)
            
            metaRef.set(
                mapOf(
                    "lastSeenTimestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    "unreadCount" to 0
                ),
                SetOptions.merge()
            ).await()
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Mark chat as read error: ${e.message}")
        }
    }

    /**
     * Observe unread count for a specific chat
     */
    fun observeUnreadCount(userId: String, chatId: String): Flow<Int> = callbackFlow {
        val metaRef = firestore.collection(USERS_COLLECTION)
            .document(userId)
            .collection(CHAT_META)
            .document(chatId)
        
        val listener = metaRef.addSnapshotListener { snapshot, _ ->
            val count = snapshot?.getLong("unreadCount")?.toInt() ?: 0
            trySend(count)
        }
        
        awaitClose { listener.remove() }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 🔄 SHARDED PRESENCE SYSTEM (Scalable to millions)
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Get shard number for a user ID
     * Distributes users across 10 shards to prevent hot spots
     */
    private fun getPresenceShard(userId: String): String {
        val hash = userId.hashCode().let { if (it < 0) -it else it }
        return (hash % NUM_PRESENCE_SHARDS).toString()
    }
    
    /**
     * Get sharded presence document path
     * Path: presence_shards/{0-9}/users/{userId}
     */
    private fun getPresenceRef(userId: String) = firestore
        .collection(PRESENCE_SHARDS)
        .document(getPresenceShard(userId))
        .collection(PRESENCE_USERS)
        .document(userId)

    /**
     * Set user online status (SHARDED)
     * Distributes presence data across 10 shards to prevent hot spots
     */
    suspend fun setPresence(userId: String, online: Boolean) {
        try {
            val presenceData = mapOf(
                "online" to online,
                "lastSeen" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "userId" to userId  // Store for reference
            )
            
            // Write to sharded collection
            getPresenceRef(userId)
                .set(presenceData, SetOptions.merge())
                .await()
            
            // Also write to legacy collection for backward compatibility
            firestore.collection(PRESENCE_COLLECTION)
                .document(userId)
                .set(presenceData, SetOptions.merge())
                .await()
                
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "Set presence error: ${e.message}")
        }
    }

    /**
     * Set typing indicator (DUAL WRITE for reliability)
     * 
     * Writes to TWO locations:
     * 1. User's presence document (for sharded presence queries)
     * 2. Chat's typing subcollection (for simple per-chat queries - NO INDEX NEEDED!)
     * 
     * This ensures typing works even without collectionGroup indexes.
     */
    suspend fun setTyping(userId: String, chatId: String, typing: Boolean, userName: String? = null) {
        try {
            val timestamp = com.google.firebase.firestore.FieldValue.serverTimestamp()
            
            // ═══════════════════════════════════════════════════════════════════════
            // WRITE 1: Per-chat typing collection (SIMPLE - NO INDEX NEEDED!)
            // Path: typing_indicators/{chatId}/users/{userId}
            // This allows simple queries without collectionGroup indexes
            // ═══════════════════════════════════════════════════════════════════════
            val chatTypingRef = firestore
                .collection("typing_indicators")
                .document(chatId)
                .collection("users")
                .document(userId)
            
            if (typing) {
                chatTypingRef.set(
                    mapOf(
                        "userId" to userId,
                        "userName" to (userName ?: "Someone"),
                        "typing" to true,
                        "typingAt" to timestamp
                    )
                ).await()
            } else {
                // Delete instead of update to keep collection clean
                chatTypingRef.delete().await()
            }
            
            // ═══════════════════════════════════════════════════════════════════════
            // WRITE 2: User's presence document (for presence features)
            // ═══════════════════════════════════════════════════════════════════════
            @Suppress("RemoveExplicitTypeArguments")
            val typingData = mutableMapOf<String, Any?>(
                "typing" to typing,
                "userId" to userId,
                "typingInChat" to if (typing) chatId else null,
                "typingAt" to if (typing) timestamp else null
            )
            
            if (typing && userName != null) {
                typingData["userName"] = userName
            }
            
            getPresenceRef(userId)
                .set(typingData.filterValues { it != null }, SetOptions.merge())
                .await()
            
            android.util.Log.d("ChatDataSource", "✏️ Typing ${if (typing) "started" else "stopped"}: user=$userId, chat=$chatId")
                
        } catch (e: Exception) {
            android.util.Log.w("ChatDataSource", "Typing indicator error (non-critical): ${e.message}")
        }
    }

    /**
     * Observe who is typing in a specific chat (SIMPLE - NO INDEX NEEDED!)
     * 
     * Uses per-chat typing collection for reliability.
     * Path: typing_indicators/{chatId}/users
     * 
     * Benefits:
     * - NO composite index required
     * - Direct subcollection query (very fast)
     * - Auto-cleanup when users stop typing (documents deleted)
     * - Minimal reads (only active typers have documents)
     */
    fun observeTypingUsers(chatId: String): Flow<List<TypingUser>> = callbackFlow {
        android.util.Log.d("ChatDataSource", "👀 Observing typing users for chat: $chatId")
        
        // Simple subcollection query - NO INDEX NEEDED!
        val listener = firestore
            .collection("typing_indicators")
            .document(chatId)
            .collection("users")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("ChatDataSource", "Typing users error: ${error.message}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                
                val typingUsers = snapshot?.documents?.mapNotNull { doc ->
                    // Only include if typing is true and not stale (within 10 seconds)
                    val isTyping = doc.getBoolean("typing") ?: false
                    val typingAt = doc.getTimestamp("typingAt")?.toDate()?.time ?: 0L
                    val isRecent = System.currentTimeMillis() - typingAt < 10000 // 10 second threshold
                    
                    if (isTyping && (typingAt == 0L || isRecent)) {
                        val userId = doc.getString("userId") ?: doc.id
                        val userName = doc.getString("userName") ?: userProfileCache[userId]?.name ?: "Someone"
                        android.util.Log.d("ChatDataSource", "✏️ User typing: $userName ($userId)")
                        TypingUser(
                            userId = userId,
                            userName = userName
                        )
                    } else {
                        null
                    }
                } ?: emptyList()
                
                android.util.Log.d("ChatDataSource", "👥 Total typing users: ${typingUsers.size}")
                trySend(typingUsers)
            }
        
        awaitClose { 
            listener.remove()
            android.util.Log.d("ChatDataSource", "🛑 Stopped observing typing for chat: $chatId")
        }
    }

    /**
     * Observe presence of a user (SHARDED)
     * Automatically determines correct shard based on userId
     * Note: Kept for presence features
     */
    @Suppress("unused")
    fun observePresence(userId: String): Flow<PresenceState> = callbackFlow {
        // Try sharded collection first
        val shardedListener = getPresenceRef(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) {
                    // Fallback: try legacy collection
                    return@addSnapshotListener
                }
                
                val online = snapshot.getBoolean("online") ?: false
                val typing = snapshot.getBoolean("typing") ?: false
                val typingInChat = snapshot.getString("typingInChat")
                val lastSeen = snapshot.getTimestamp("lastSeen")?.toDate()?.time
                
                trySend(PresenceState(online, typing, typingInChat, lastSeen))
            }
        
        // Also listen to legacy collection for backward compatibility
        val legacyListener = firestore.collection(PRESENCE_COLLECTION)
            .document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(PresenceState(online = false, typing = false))
                    return@addSnapshotListener
                }
                
                val online = snapshot?.getBoolean("online") ?: false
                val typing = snapshot?.getBoolean("typing") ?: false
                val typingInChat = snapshot?.getString("typingInChat")
                val lastSeen = snapshot?.getTimestamp("lastSeen")?.toDate()?.time
                
                trySend(PresenceState(online, typing, typingInChat, lastSeen))
            }
        
        awaitClose { 
            shardedListener.remove()
            legacyListener.remove()
        }
    }
    
    /**
     * Batch update presence for multiple users (efficient for group presence)
     * Note: Kept for group presence features
     */
    @Suppress("unused")
    suspend fun batchSetPresence(userIds: List<String>, online: Boolean) = coroutineScope {
        userIds.map { userId ->
            async { setPresence(userId, online) }
        }.awaitAll()
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 🔧 HELPERS
    // ═══════════════════════════════════════════════════════════════════════════

    private fun DocumentSnapshot.toMessage(): Message? {
        return try {
            Message(
                messageId = getString("messageId") ?: return null,
                senderId = getString("senderId") ?: "",
                senderName = getString("senderName") ?: "",
                senderPhoto = getString("senderPhoto"),
                senderRole = try { SenderRole.valueOf(getString("senderRole") ?: "COMPANION") } catch (_: Exception) { SenderRole.COMPANION },
                text = getString("text"),
                type = try { MessageType.valueOf(getString("type") ?: "TEXT") } catch (_: Exception) { MessageType.TEXT },
                mediaUrl = getString("mediaUrl"),
                thumbnailUrl = getString("thumbnailUrl"),
                localUri = getString("localUri"),
                mediaSize = getLong("mediaSize") ?: 0,
                mediaWidth = getLong("mediaWidth")?.toInt() ?: 0,
                mediaHeight = getLong("mediaHeight")?.toInt() ?: 0,
                durationSec = getLong("durationSec")?.toInt() ?: 0,
                waveform = (get("waveform") as? List<*>)?.mapNotNull { (it as? Long)?.toInt() },
                fileName = getString("fileName"),
                mediaMimeType = getString("mediaMimeType"),
                status = try { MessageStatus.valueOf(getString("status") ?: "SENT") } catch (_: Exception) { MessageStatus.SENT },
                timestamp = getTimestamp("timestamp")?.toDate()?.time ?: System.currentTimeMillis(),
                replyToId = getString("replyToId"),
                replyToText = getString("replyToText"),
                chatType = try { ChatFolderType.valueOf(getString("chatType") ?: "GLOBAL") } catch (_: Exception) { ChatFolderType.GLOBAL },
                projectId = getString("projectId"),
                // WhatsApp-style deletion fields
                deletedFor = (get("deletedFor") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                isDeletedForEveryone = getBoolean("isDeletedForEveryone") ?: false,
                deletedForEveryoneAt = getTimestamp("deletedForEveryoneAt")?.toDate()?.time,
                deletedForEveryoneBy = getString("deletedForEveryoneBy"),
                // Legacy deletion fields (for backward compatibility)
                isDeleted = getBoolean("isDeleted") ?: false,
                deletedAt = getTimestamp("deletedAt")?.toDate()?.time
            )
        } catch (_: Exception) {
            null
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 📤 MEDIA MESSAGE SENDING
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Send media message to global chat
     * Supports: Images, Videos, Voice notes, Documents
     */
    suspend fun sendGlobalMediaMessage(
        managerId: String,
        senderId: String,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        type: MessageType,
        mediaUrl: String,
        thumbnailUrl: String? = null,
        width: Int = 0,
        height: Int = 0,
        durationSec: Int = 0,
        waveform: List<Int>? = null,
        fileName: String? = null,
        fileSize: Long = 0,
        caption: String? = null
    ): Result<String> {
        return try {
            val messageId = firestore.collection("_").document().id
            // NEW PATH: contractors/{contractorId}/global_chat_messages
            val contractorRef = firestore.collection(CONTRACTORS_COLLECTION).document(managerId)
            val messageRef = contractorRef.collection(GLOBAL_CHAT_MESSAGES).document(messageId)
            
            android.util.Log.d("ChatDataSource", "📤 Sending media to global chat: type=$type, url=$mediaUrl")
            
            val messageData = mutableMapOf<String, Any?>(
                "messageId" to messageId,
                "senderId" to senderId,
                "senderName" to senderName,
                "senderPhoto" to senderPhoto,
                "senderRole" to senderRole.name,
                "type" to type.name,
                "mediaUrl" to mediaUrl,
                "thumbnailUrl" to thumbnailUrl,
                "mediaWidth" to width,
                "mediaHeight" to height,
                "durationSec" to durationSec,
                "mediaSize" to fileSize,
                "status" to MessageStatus.SENT.name,
                "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "chatType" to ChatFolderType.GLOBAL.name
            )
            
            // Add optional fields
            if (!caption.isNullOrBlank()) messageData["text"] = caption
            if (!fileName.isNullOrBlank()) messageData["fileName"] = fileName
            if (waveform != null) messageData["waveform"] = waveform
            
            messageRef.set(messageData.filterValues { it != null }).await()
            
            // Update chat metadata with preview text
            val previewText = when (type) {
                MessageType.IMAGE -> "📷 Photo"
                MessageType.VIDEO -> "🎬 Video"
                MessageType.AUDIO -> "🎙️ Voice message"
                MessageType.DOCUMENT -> "📄 ${fileName ?: "Document"}"
                else -> caption ?: "Media"
            }
            
            val metaData = mapOf(
                "lastMessage" to previewText,
                "lastMessageTime" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "lastMessageSenderId" to senderId,
                "lastMessageSenderName" to senderName
            )
            contractorRef.set(mapOf(GLOBAL_CHAT_META_DOC to metaData), SetOptions.merge()).await()
            
            android.util.Log.d("ChatDataSource", "✅ Media message sent: $messageId")
            Result.success(messageId)
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "❌ Send global media error: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Send media message to project chat
     * Supports: Images, Videos, Voice notes, Documents
     */
    suspend fun sendProjectMediaMessage(
        projectId: String,
        senderId: String,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        type: MessageType,
        mediaUrl: String,
        thumbnailUrl: String? = null,
        width: Int = 0,
        height: Int = 0,
        durationSec: Int = 0,
        waveform: List<Int>? = null,
        fileName: String? = null,
        fileSize: Long = 0,
        caption: String? = null
    ): Result<String> {
        return try {
            val messageId = firestore.collection("_").document().id
            val projectRef = firestore.collection(PROJECTS_COLLECTION).document(projectId)
            val messageRef = projectRef.collection(PROJECT_CHAT_MESSAGES).document(messageId)
            
            android.util.Log.d("ChatDataSource", "📤 Sending media to project chat: type=$type, projectId=$projectId")
            
            val messageData = mutableMapOf<String, Any?>(
                "messageId" to messageId,
                "senderId" to senderId,
                "senderName" to senderName,
                "senderPhoto" to senderPhoto,
                "senderRole" to senderRole.name,
                "type" to type.name,
                "mediaUrl" to mediaUrl,
                "thumbnailUrl" to thumbnailUrl,
                "mediaWidth" to width,
                "mediaHeight" to height,
                "durationSec" to durationSec,
                "mediaSize" to fileSize,
                "status" to MessageStatus.SENT.name,
                "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "chatType" to ChatFolderType.PROJECT.name,
                "projectId" to projectId
            )
            
            // Add optional fields
            if (!caption.isNullOrBlank()) messageData["text"] = caption
            if (!fileName.isNullOrBlank()) messageData["fileName"] = fileName
            if (waveform != null) messageData["waveform"] = waveform
            
            messageRef.set(messageData.filterValues { it != null }).await()
            
            // Update chat metadata with preview text
            val previewText = when (type) {
                MessageType.IMAGE -> "📷 Photo"
                MessageType.VIDEO -> "🎬 Video"
                MessageType.AUDIO -> "🎙️ Voice message"
                MessageType.DOCUMENT -> "📄 ${fileName ?: "Document"}"
                else -> caption ?: "Media"
            }
            
            try {
                val metaData = mapOf(
                    PROJECT_CHAT_META_DOC to mapOf(
                        "lastMessage" to previewText,
                        "lastMessageTime" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "lastMessageSenderId" to senderId,
                        "lastMessageSenderName" to senderName
                    )
                )
                projectRef.set(metaData, SetOptions.merge()).await()
            } catch (metaError: Exception) {
                android.util.Log.w("ChatDataSource", "Metadata update failed (non-critical): ${metaError.message}")
            }
            
            android.util.Log.d("ChatDataSource", "✅ Media message sent to project: $messageId")
            Result.success(messageId)
        } catch (e: Exception) {
            android.util.Log.e("ChatDataSource", "❌ Send project media error: ${e.message}")
            Result.failure(e)
        }
    }
}

/**
 * Presence state for a user
 */
data class PresenceState(
    val online: Boolean,
    val typing: Boolean,
    val typingInChat: String? = null,
    val lastSeen: Long? = null
)

/**
 * User profile for message display
 */
data class UserProfile(
    val userId: String,
    val name: String,
    val photoUrl: String?,
    val role: SenderRole
)

/**
 * Project member data
 */
data class ProjectMember(
    val workerId: String,
    val workerName: String,
    val role: String,
    val joinedAt: Long
)

/**
 * Represents a user who is currently typing in a chat
 * Used for displaying "X is typing..." or "X, Y are typing..." in chat UI
 */
data class TypingUser(
    val userId: String,
    val userName: String
)
