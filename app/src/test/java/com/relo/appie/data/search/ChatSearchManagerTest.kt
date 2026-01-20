package com.relo.appie.data.search

import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🧪 CHAT SEARCH MANAGER TESTS
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Tests for search functionality:
 * - Query matching
 * - Relevance scoring
 * - Filter application
 * - Highlight generation
 * - Search results
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
class ChatSearchManagerTest {
    
    private fun createTestMessage(
        messageId: String = UUID.randomUUID().toString(),
        senderId: String = "sender_123",
        senderName: String = "John Doe",
        text: String = "Test message content",
        timestamp: Long = System.currentTimeMillis(),
        projectId: String? = null,
        type: MessageType = MessageType.TEXT,
        isDeleted: Boolean = false
    ): Message {
        return Message(
            messageId = messageId,
            senderId = senderId,
            senderName = senderName,
            senderPhoto = null,
            senderRole = SenderRole.MANAGER,
            text = text,
            type = type,
            mediaUrl = null,
            thumbnailUrl = null,
            localUri = null,
            mediaSize = 0,
            mediaMimeType = null,
            mediaWidth = 0,
            mediaHeight = 0,
            durationSec = 0,
            waveform = null,
            fileName = if (type == MessageType.DOCUMENT) "document.pdf" else null,
            status = MessageStatus.SENT,
            sentAt = timestamp,
            deliveredAt = null,
            readAt = null,
            timestamp = timestamp,
            replyToId = null,
            replyToText = null,
            replyToSenderName = null,
            replyToType = null,
            expiresAt = null,
            isViewOnce = false,
            viewedBy = null,
            viewedAt = null,
            isForwarded = false,
            forwardCount = 0,
            isEdited = false,
            editedAt = null,
            isDeleted = isDeleted,
            deletedAt = if (isDeleted) timestamp else null,
            chatType = if (projectId != null) ChatFolderType.PROJECT else ChatFolderType.GLOBAL,
            projectId = projectId
        )
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH FILTERS TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test default search filters`() {
        val filters = SearchFilters()
        
        assertNull(filters.chatType)
        assertNull(filters.projectId)
        assertNull(filters.senderId)
        assertTrue(filters.messageTypes.isEmpty())
        assertNull(filters.startDate)
        assertNull(filters.endDate)
        assertFalse(filters.includeDeleted)
    }
    
    @Test
    fun `test search filters with chat type`() {
        val filters = SearchFilters(chatType = ChatFolderType.GLOBAL)
        assertEquals(ChatFolderType.GLOBAL, filters.chatType)
    }
    
    @Test
    fun `test search filters with project id`() {
        val filters = SearchFilters(projectId = "project_123")
        assertEquals("project_123", filters.projectId)
    }
    
    @Test
    fun `test search filters with message types`() {
        val filters = SearchFilters(
            messageTypes = listOf(MessageType.IMAGE, MessageType.VIDEO)
        )
        assertEquals(2, filters.messageTypes.size)
        assertTrue(filters.messageTypes.contains(MessageType.IMAGE))
        assertTrue(filters.messageTypes.contains(MessageType.VIDEO))
    }
    
    @Test
    fun `test search filters with date range`() {
        val now = System.currentTimeMillis()
        val weekAgo = now - 7 * 24 * 60 * 60 * 1000L
        
        val filters = SearchFilters(
            startDate = weekAgo,
            endDate = now
        )
        
        assertEquals(weekAgo, filters.startDate)
        assertEquals(now, filters.endDate)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH RESULTS TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test search results empty state`() {
        val results: SearchResults = SearchResults.Empty
        assertEquals(SearchResults.Empty, results)
    }
    
    @Test
    fun `test search results no results`() {
        val results = SearchResults.NoResults(query = "nonexistent")
        assertEquals("nonexistent", results.query)
    }
    
    @Test
    fun `test search results success`() {
        val message = createTestMessage(text = "Hello world")
        val searchResult = SearchResult(
            message = message,
            relevanceScore = 50f,
            highlights = listOf(HighlightRange("text", 0, 5)),
            source = SearchSource.MEMORY_CACHE
        )
        
        val results = SearchResults.Success(
            query = "Hello",
            results = listOf(searchResult),
            totalCount = 1,
            searchTime = System.currentTimeMillis()
        )
        
        assertEquals("Hello", results.query)
        assertEquals(1, results.totalCount)
        assertEquals(1, results.results.size)
    }
    
    @Test
    fun `test search results error`() {
        val results = SearchResults.Error(message = "Search failed")
        assertEquals("Search failed", results.message)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH RESULT TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test search result creation`() {
        val message = createTestMessage()
        val result = SearchResult(
            message = message,
            relevanceScore = 75.5f,
            highlights = emptyList(),
            source = SearchSource.ROOM_DATABASE
        )
        
        assertEquals(message.messageId, result.message.messageId)
        assertEquals(75.5f, result.relevanceScore, 0.01f)
        assertEquals(SearchSource.ROOM_DATABASE, result.source)
    }
    
    @Test
    fun `test search result with highlights`() {
        val highlights = listOf(
            HighlightRange("text", 0, 5),
            HighlightRange("text", 10, 15)
        )
        
        val result = SearchResult(
            message = createTestMessage(),
            relevanceScore = 50f,
            highlights = highlights,
            source = SearchSource.MEMORY_CACHE
        )
        
        assertEquals(2, result.highlights.size)
        assertEquals(0, result.highlights[0].start)
        assertEquals(5, result.highlights[0].end)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // HIGHLIGHT RANGE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test highlight range creation`() {
        val highlight = HighlightRange(
            field = "text",
            start = 10,
            end = 20
        )
        
        assertEquals("text", highlight.field)
        assertEquals(10, highlight.start)
        assertEquals(20, highlight.end)
    }
    
    @Test
    fun `test highlight range for sender name`() {
        val highlight = HighlightRange(
            field = "senderName",
            start = 0,
            end = 4
        )
        
        assertEquals("senderName", highlight.field)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH SOURCE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test search source enum values`() {
        assertEquals(2, SearchSource.values().size)
        assertTrue(SearchSource.values().contains(SearchSource.MEMORY_CACHE))
        assertTrue(SearchSource.values().contains(SearchSource.ROOM_DATABASE))
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // FILTER APPLICATION TESTS (simulated)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test filter by chat type`() {
        val messages = listOf(
            createTestMessage(projectId = null), // Global
            createTestMessage(projectId = "proj_1"), // Project
            createTestMessage(projectId = null) // Global
        )
        
        val globalMessages = messages.filter { it.chatType == ChatFolderType.GLOBAL }
        assertEquals(2, globalMessages.size)
        
        val projectMessages = messages.filter { it.chatType == ChatFolderType.PROJECT }
        assertEquals(1, projectMessages.size)
    }
    
    @Test
    fun `test filter by project id`() {
        val messages = listOf(
            createTestMessage(projectId = "proj_1"),
            createTestMessage(projectId = "proj_2"),
            createTestMessage(projectId = "proj_1")
        )
        
        val filtered = messages.filter { it.projectId == "proj_1" }
        assertEquals(2, filtered.size)
    }
    
    @Test
    fun `test filter by sender id`() {
        val messages = listOf(
            createTestMessage(senderId = "user_1"),
            createTestMessage(senderId = "user_2"),
            createTestMessage(senderId = "user_1")
        )
        
        val filtered = messages.filter { it.senderId == "user_1" }
        assertEquals(2, filtered.size)
    }
    
    @Test
    fun `test filter by message type`() {
        val messages = listOf(
            createTestMessage(type = MessageType.TEXT),
            createTestMessage(type = MessageType.IMAGE),
            createTestMessage(type = MessageType.TEXT),
            createTestMessage(type = MessageType.DOCUMENT)
        )
        
        val filterTypes = listOf(MessageType.IMAGE, MessageType.DOCUMENT)
        val filtered = messages.filter { it.type in filterTypes }
        assertEquals(2, filtered.size)
    }
    
    @Test
    fun `test filter by date range`() {
        val now = System.currentTimeMillis()
        val messages = listOf(
            createTestMessage(timestamp = now - 1000), // Within range
            createTestMessage(timestamp = now - 100000000), // Too old
            createTestMessage(timestamp = now) // Within range
        )
        
        val startDate = now - 10000
        val filtered = messages.filter { it.timestamp >= startDate }
        assertEquals(2, filtered.size)
    }
    
    @Test
    fun `test filter excludes deleted messages`() {
        val messages = listOf(
            createTestMessage(isDeleted = false),
            createTestMessage(isDeleted = true),
            createTestMessage(isDeleted = false)
        )
        
        val filtered = messages.filter { !it.isDeleted }
        assertEquals(2, filtered.size)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // TEXT SEARCH SIMULATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test case insensitive search`() {
        val messages = listOf(
            createTestMessage(text = "Hello World"),
            createTestMessage(text = "HELLO EVERYONE"),
            createTestMessage(text = "hello there")
        )
        
        val query = "hello"
        val results = messages.filter { 
            it.text?.lowercase()?.contains(query.lowercase()) == true 
        }
        
        assertEquals(3, results.size)
    }
    
    @Test
    fun `test partial word match`() {
        val messages = listOf(
            createTestMessage(text = "construction site"),
            createTestMessage(text = "under construction"),
            createTestMessage(text = "building work")
        )
        
        val query = "construct"
        val results = messages.filter { 
            it.text?.lowercase()?.contains(query.lowercase()) == true 
        }
        
        assertEquals(2, results.size)
    }
    
    @Test
    fun `test search in sender name`() {
        val messages = listOf(
            createTestMessage(senderName = "John Smith", text = "Hello"),
            createTestMessage(senderName = "Jane Doe", text = "Hi there"),
            createTestMessage(senderName = "John Doe", text = "Good morning")
        )
        
        val query = "john"
        val results = messages.filter { 
            it.senderName.lowercase().contains(query.lowercase())
        }
        
        assertEquals(2, results.size)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // RELEVANCE SCORING SIMULATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `test exact match scores higher`() {
        val query = "hello"
        
        val exactMatch = createTestMessage(text = "hello")
        val partialMatch = createTestMessage(text = "hello world")
        val containsMatch = createTestMessage(text = "say hello to everyone")
        
        // Simulate scoring
        fun score(text: String): Float {
            val lower = text.lowercase()
            return when {
                lower == query -> 100f
                lower.startsWith(query) -> 75f
                lower.contains(query) -> 50f
                else -> 0f
            }
        }
        
        assertEquals(100f, score(exactMatch.text!!), 0.01f)
        assertEquals(75f, score(partialMatch.text!!), 0.01f)
        assertEquals(50f, score(containsMatch.text!!), 0.01f)
    }
    
    @Test
    fun `test results sorted by relevance`() {
        val results = listOf(
            SearchResult(createTestMessage(), 30f, emptyList(), SearchSource.MEMORY_CACHE),
            SearchResult(createTestMessage(), 80f, emptyList(), SearchSource.MEMORY_CACHE),
            SearchResult(createTestMessage(), 50f, emptyList(), SearchSource.MEMORY_CACHE)
        )
        
        val sorted = results.sortedByDescending { it.relevanceScore }
        
        assertEquals(80f, sorted[0].relevanceScore, 0.01f)
        assertEquals(50f, sorted[1].relevanceScore, 0.01f)
        assertEquals(30f, sorted[2].relevanceScore, 0.01f)
    }
}
