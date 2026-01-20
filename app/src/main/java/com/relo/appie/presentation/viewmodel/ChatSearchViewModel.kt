package com.relo.appie.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.search.ChatSearchManager
import com.relo.appie.data.search.SearchFilters
import com.relo.appie.data.search.SearchResults
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🔍 CHAT SEARCH VIEWMODEL - Reusable Search Logic for All Chat Screens
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Provides a unified, modular search interface that can be used across:
 * - Manager Global Chat
 * - Manager Project Chat
 * - Companion Global Chat
 * - Companion Project Chat
 * 
 * DESIGN PRINCIPLES:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │ • SCALABILITY: Handles large message volumes efficiently                                        │
 * │ • MODULARITY: Single ViewModel works across all chat screens                                    │
 * │ • REUSABILITY: Common search logic, customizable per screen                                     │
 * │ • PERFORMANCE: Debounced queries, cached results                                                │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@HiltViewModel
class ChatSearchViewModel @Inject constructor(
    private val searchManager: ChatSearchManager
) : ViewModel() {
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH STATE
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    // Search UI state
    private val _isSearchExpanded = MutableStateFlow(false)
    val isSearchExpanded: StateFlow<Boolean> = _isSearchExpanded.asStateFlow()
    
    // Search query
    val searchQuery: StateFlow<String> = searchManager.searchQuery
    
    // Search results
    val searchResults: StateFlow<SearchResults> = searchManager.searchResults
    
    // Loading state
    val isSearching: StateFlow<Boolean> = searchManager.isSearching
    
    // Recent searches
    val recentSearches: StateFlow<List<String>> = searchManager.recentSearches
    
    // Current filters
    val searchFilters: StateFlow<SearchFilters> = searchManager.searchFilters
    
    // Current search context (for scoped searches)
    private val _searchContext = MutableStateFlow<SearchContext>(SearchContext.Global)
    val searchContext: StateFlow<SearchContext> = _searchContext.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH ACTIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Expand/collapse search bar
     */
    fun toggleSearch() {
        _isSearchExpanded.value = !_isSearchExpanded.value
        if (!_isSearchExpanded.value) {
            clearSearch()
        }
    }
    
    /**
     * Open search
     */
    fun openSearch() {
        _isSearchExpanded.value = true
    }
    
    /**
     * Close search
     */
    fun closeSearch() {
        _isSearchExpanded.value = false
        clearSearch()
    }
    
    /**
     * Update search query
     */
    fun updateQuery(query: String) {
        searchManager.updateSearchQuery(query)
    }
    
    /**
     * Clear search
     */
    fun clearSearch() {
        searchManager.clearSearch()
    }
    
    /**
     * Search immediately (bypass debounce)
     */
    fun searchNow(query: String) {
        viewModelScope.launch {
            searchManager.searchNow(query)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // SEARCH CONTEXT (for scoped searches)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Set search context for Global Chat
     */
    fun setGlobalChatContext() {
        _searchContext.value = SearchContext.Global
        searchManager.updateFilters(
            SearchFilters(chatType = ChatFolderType.GLOBAL)
        )
    }
    
    /**
     * Set search context for Project Chat
     */
    fun setProjectChatContext(projectId: String) {
        _searchContext.value = SearchContext.Project(projectId)
        searchManager.updateFilters(
            SearchFilters(
                chatType = ChatFolderType.PROJECT,
                projectId = projectId
            )
        )
    }
    
    /**
     * Set search context for all chats (no filter)
     */
    fun setAllChatsContext() {
        _searchContext.value = SearchContext.AllChats
        searchManager.clearFilters()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // FILTER ACTIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Filter by message types (images, videos, documents, etc.)
     */
    fun filterByMessageTypes(types: List<MessageType>) {
        val currentFilters = searchFilters.value
        searchManager.updateFilters(currentFilters.copy(messageTypes = types))
    }
    
    /**
     * Filter by date range
     */
    fun filterByDateRange(startDate: Long?, endDate: Long?) {
        val currentFilters = searchFilters.value
        searchManager.updateFilters(currentFilters.copy(startDate = startDate, endDate = endDate))
    }
    
    /**
     * Filter by sender
     */
    fun filterBySender(senderId: String?) {
        val currentFilters = searchFilters.value
        searchManager.updateFilters(currentFilters.copy(senderId = senderId))
    }
    
    /**
     * Clear all filters (keep context)
     */
    fun clearFilters() {
        when (val ctx = _searchContext.value) {
            is SearchContext.Global -> setGlobalChatContext()
            is SearchContext.Project -> setProjectChatContext(ctx.projectId)
            is SearchContext.AllChats -> setAllChatsContext()
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // RECENT SEARCHES
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Use a recent search
     */
    fun useRecentSearch(query: String) {
        updateQuery(query)
    }
    
    /**
     * Clear recent searches
     */
    fun clearRecentSearches() {
        searchManager.clearRecentSearches()
    }
    
    /**
     * Remove a specific recent search
     */
    fun removeRecentSearch(query: String) {
        searchManager.removeRecentSearch(query)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CLEANUP
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    override fun onCleared() {
        super.onCleared()
        clearSearch()
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// SEARCH CONTEXT - Defines the scope of search
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

/**
 * Search context for scoped searches
 */
sealed class SearchContext {
    /** Search across all chats */
    object AllChats : SearchContext()
    
    /** Search only in global chat */
    object Global : SearchContext()
    
    /** Search only in a specific project */
    data class Project(val projectId: String) : SearchContext()
}
