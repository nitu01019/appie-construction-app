package com.relo.appie.data.search

import android.content.Context
import android.util.Log
import com.relo.appie.data.local.dao.MessageDao
import com.relo.appie.data.cache.MemoryChatCache
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🔍 CHAT SEARCH MANAGER - Enterprise-Grade Message Search
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Provides fast, accurate search across all chat messages with:
 * - Real-time search as you type (debounced)
 * - Multi-field search (text, sender name, file name)
 * - Filter by chat type, date range, message type
 * - Search highlighting support
 * - Recent searches history
 * - Search suggestions
 * 
 * ARCHITECTURE:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │                                                                                                 │
 * │   User Input ──▶ Debounce (300ms) ──▶ Memory Cache ──▶ Room DB ──▶ Results                    │
 * │                                              │              │                                   │
 * │                                              └──────────────┴──▶ Merged & Ranked               │
 * │                                                                                                 │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class ChatSearchManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val messageDao: MessageDao,
    private val memoryChatCache: MemoryChatCache
) {
    companion object {
        private const val TAG = "ChatSearchManager"
        private const val DEBOUNCE_MS = 300L
        private const val MAX_RESULTS = 100
        private const val MAX_RECENT_SEARCHES = 10
        private const val PREFS_NAME = "chat_search_prefs"
        private const val KEY_RECENT_SEARCHES = "recent_searches"
    }
    
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val prefs by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    
    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    
    private val _searchResults = MutableStateFlow<SearchResults>(SearchResults.Empty)
    val searchResults: StateFlow<SearchResults> = _searchResults.asStateFlow()
    
    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()
    
    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()
    
    // Search filters
    private val _searchFilters = MutableStateFlow(SearchFilters())
    val searchFilters: StateFlow<SearchFilters> = _searchFilters.asStateFlow()
    
    init {
        loadRecentSearches()
        setupSearchDebounce()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Update search query - triggers debounced search
     */
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }
    
    /**
     * Execute search immediately (bypasses debounce)
     */
    suspend fun searchNow(query: String): SearchResults {
        if (query.isBlank()) {
            return SearchResults.Empty
        }
        
        _isSearching.value = true
        
        return try {
            val filters = _searchFilters.value
            val results = performSearch(query.trim(), filters)
            
            // Save to recent searches
            saveToRecentSearches(query.trim())
            
            results
        } catch (e: Exception) {
            Log.e(TAG, "Search failed", e)
            SearchResults.Error(e.message ?: "Search failed")
        } finally {
            _isSearching.value = false
        }
    }
    
    /**
     * Perform the actual search across all sources
     */
    private suspend fun performSearch(query: String, filters: SearchFilters): SearchResults {
        val normalizedQuery = query.lowercase()
        val results = mutableListOf<SearchResult>()
        
        // Search in memory cache first (fast)
        val memoryResults = searchMemoryCache(normalizedQuery, filters)
        results.addAll(memoryResults)
        
        // Search in Room database
        val roomResults = searchRoomDatabase(normalizedQuery, filters)
        
        // Merge results (deduplicate by messageId)
        val seenIds = results.map { it.message.messageId }.toMutableSet()
        roomResults.forEach { result ->
            if (result.message.messageId !in seenIds) {
                results.add(result)
                seenIds.add(result.message.messageId)
            }
        }
        
        // Sort by relevance and timestamp
        val sortedResults = results
            .sortedWith(compareByDescending<SearchResult> { it.relevanceScore }
                .thenByDescending { it.message.timestamp })
            .take(MAX_RESULTS)
        
        return if (sortedResults.isEmpty()) {
            SearchResults.NoResults(query)
        } else {
            SearchResults.Success(
                query = query,
                results = sortedResults,
                totalCount = sortedResults.size,
                searchTime = System.currentTimeMillis()
            )
        }
    }
    
    /**
     * Search in memory cache
     */
    private suspend fun searchMemoryCache(query: String, filters: SearchFilters): List<SearchResult> {
        val results = mutableListOf<SearchResult>()
        
        // Search in memory cache
        val cachedResults = memoryChatCache.searchMessages(query, MAX_RESULTS)
        
        cachedResults
            .filter { applyFilters(it, filters) }
            .forEach { message ->
                val relevance = calculateRelevance(message, query)
                val highlights = findHighlights(message, query)
                results.add(SearchResult(message, relevance, highlights, SearchSource.MEMORY_CACHE))
            }
        
        return results
    }
    
    /**
     * Search in Room database
     */
    private suspend fun searchRoomDatabase(query: String, filters: SearchFilters): List<SearchResult> {
        val results = mutableListOf<SearchResult>()
        
        // Use DAO search method
        val dbResults = messageDao.searchMessages(query, MAX_RESULTS)
        
        dbResults
            .map { it.toDomain() }
            .filter { applyFilters(it, filters) }
            .forEach { message ->
                val relevance = calculateRelevance(message, query)
                val highlights = findHighlights(message, query)
                results.add(SearchResult(message, relevance, highlights, SearchSource.ROOM_DATABASE))
            }
        
        return results
    }
    
    /**
     * Apply search filters to a message
     */
    private fun applyFilters(message: Message, filters: SearchFilters): Boolean {
        // Filter by chat type
        if (filters.chatType != null && message.chatType != filters.chatType) {
            return false
        }
        
        // Filter by project ID
        if (filters.projectId != null && message.projectId != filters.projectId) {
            return false
        }
        
        // Filter by sender ID
        if (filters.senderId != null && message.senderId != filters.senderId) {
            return false
        }
        
        // Filter by message type
        if (filters.messageTypes.isNotEmpty() && message.type !in filters.messageTypes) {
            return false
        }
        
        // Filter by date range
        if (filters.startDate != null && message.timestamp < filters.startDate) {
            return false
        }
        if (filters.endDate != null && message.timestamp > filters.endDate) {
            return false
        }
        
        // Exclude deleted messages
        if (!filters.includeDeleted && message.isDeleted) {
            return false
        }
        
        return true
    }
    
    /**
     * Calculate relevance score for ranking
     */
    private fun calculateRelevance(message: Message, query: String): Float {
        var score = 0f
        val lowerQuery = query.lowercase()
        
        // Exact match in text (highest score)
        message.text?.let { text ->
            val lowerText = text.lowercase()
            if (lowerText == lowerQuery) {
                score += 100f
            } else if (lowerText.contains(lowerQuery)) {
                // Partial match - score based on position
                val position = lowerText.indexOf(lowerQuery)
                score += 50f - (position * 0.1f).coerceAtMost(20f)
                
                // Bonus for word boundary match
                if (position == 0 || lowerText[position - 1].isWhitespace()) {
                    score += 20f
                }
            }
        }
        
        // Match in sender name
        if (message.senderName.lowercase().contains(lowerQuery)) {
            score += 30f
        }
        
        // Match in file name (for documents)
        message.fileName?.let { fileName ->
            if (fileName.lowercase().contains(lowerQuery)) {
                score += 25f
            }
        }
        
        // Recency bonus (newer messages rank higher)
        val ageHours = (System.currentTimeMillis() - message.timestamp) / (1000 * 60 * 60)
        if (ageHours < 24) {
            score += 10f
        } else if (ageHours < 168) { // Within a week
            score += 5f
        }
        
        return score
    }
    
    /**
     * Find highlight ranges for search term in message
     */
    private fun findHighlights(message: Message, query: String): List<HighlightRange> {
        val highlights = mutableListOf<HighlightRange>()
        val lowerQuery = query.lowercase()
        
        message.text?.let { text ->
            val lowerText = text.lowercase()
            var startIndex = 0
            
            while (true) {
                val index = lowerText.indexOf(lowerQuery, startIndex)
                if (index == -1) break
                
                highlights.add(HighlightRange(
                    field = "text",
                    start = index,
                    end = index + query.length
                ))
                startIndex = index + 1
            }
        }
        
        return highlights
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH FILTERS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Update search filters
     */
    fun updateFilters(filters: SearchFilters) {
        _searchFilters.value = filters
        // Re-run search with new filters
        if (_searchQuery.value.isNotBlank()) {
            scope.launch {
                val results = performSearch(_searchQuery.value, filters)
                _searchResults.value = results
            }
        }
    }
    
    /**
     * Clear all filters
     */
    fun clearFilters() {
        _searchFilters.value = SearchFilters()
    }
    
    /**
     * Filter by chat type
     */
    fun filterByChatType(chatType: ChatFolderType?) {
        _searchFilters.value = _searchFilters.value.copy(chatType = chatType)
    }
    
    /**
     * Filter by project
     */
    fun filterByProject(projectId: String?) {
        _searchFilters.value = _searchFilters.value.copy(projectId = projectId)
    }
    
    /**
     * Filter by message types
     */
    fun filterByMessageTypes(types: List<MessageType>) {
        _searchFilters.value = _searchFilters.value.copy(messageTypes = types)
    }
    
    /**
     * Filter by date range
     */
    fun filterByDateRange(startDate: Long?, endDate: Long?) {
        _searchFilters.value = _searchFilters.value.copy(startDate = startDate, endDate = endDate)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // RECENT SEARCHES
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private fun loadRecentSearches() {
        val saved = prefs.getString(KEY_RECENT_SEARCHES, "") ?: ""
        _recentSearches.value = saved.split("|").filter { it.isNotBlank() }.take(MAX_RECENT_SEARCHES)
    }
    
    private fun saveToRecentSearches(query: String) {
        if (query.length < 2) return
        
        val current = _recentSearches.value.toMutableList()
        current.remove(query) // Remove if exists
        current.add(0, query) // Add to front
        
        val limited = current.take(MAX_RECENT_SEARCHES)
        _recentSearches.value = limited
        
        prefs.edit().putString(KEY_RECENT_SEARCHES, limited.joinToString("|")).apply()
    }
    
    /**
     * Clear recent searches
     */
    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        prefs.edit().remove(KEY_RECENT_SEARCHES).apply()
    }
    
    /**
     * Remove a specific recent search
     */
    fun removeRecentSearch(query: String) {
        val updated = _recentSearches.value.filter { it != query }
        _recentSearches.value = updated
        prefs.edit().putString(KEY_RECENT_SEARCHES, updated.joinToString("|")).apply()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH SUGGESTIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Get search suggestions based on current input
     */
    suspend fun getSuggestions(partialQuery: String): List<String> {
        if (partialQuery.length < 2) return emptyList()
        
        val suggestions = mutableListOf<String>()
        
        // Add matching recent searches
        suggestions.addAll(
            _recentSearches.value.filter { 
                it.lowercase().contains(partialQuery.lowercase()) 
            }
        )
        
        // Add sender names that match
        // This could be enhanced with a separate sender name cache
        
        return suggestions.distinct().take(5)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH DEBOUNCE
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun setupSearchDebounce() {
        scope.launch {
            _searchQuery
                .debounce(DEBOUNCE_MS)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.isBlank()) {
                        _searchResults.value = SearchResults.Empty
                    } else {
                        _isSearching.value = true
                        try {
                            val results = performSearch(query, _searchFilters.value)
                            _searchResults.value = results
                        } catch (e: Exception) {
                            _searchResults.value = SearchResults.Error(e.message ?: "Search failed")
                        } finally {
                            _isSearching.value = false
                        }
                    }
                }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CLEANUP
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Clear current search
     */
    fun clearSearch() {
        _searchQuery.value = ""
        _searchResults.value = SearchResults.Empty
    }
    
    fun destroy() {
        scope.cancel()
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// DATA CLASSES
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

/**
 * Search results sealed class
 */
sealed class SearchResults {
    object Empty : SearchResults()
    data class NoResults(val query: String) : SearchResults()
    data class Success(
        val query: String,
        val results: List<SearchResult>,
        val totalCount: Int,
        val searchTime: Long
    ) : SearchResults()
    data class Error(val message: String) : SearchResults()
}

/**
 * Individual search result with relevance
 */
data class SearchResult(
    val message: Message,
    val relevanceScore: Float,
    val highlights: List<HighlightRange>,
    val source: SearchSource
)

/**
 * Highlight range for UI
 */
data class HighlightRange(
    val field: String, // "text", "senderName", "fileName"
    val start: Int,
    val end: Int
)

/**
 * Search source for debugging
 */
enum class SearchSource {
    MEMORY_CACHE,
    ROOM_DATABASE
}

/**
 * Search filters
 */
data class SearchFilters(
    val chatType: ChatFolderType? = null,
    val projectId: String? = null,
    val senderId: String? = null,
    val messageTypes: List<MessageType> = emptyList(),
    val startDate: Long? = null,
    val endDate: Long? = null,
    val includeDeleted: Boolean = false
)
