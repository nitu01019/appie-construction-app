package com.relo.appie.presentation.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.data.search.HighlightRange
import com.relo.appie.data.search.SearchResult
import com.relo.appie.data.search.SearchResults
import com.relo.appie.domain.model.Message
import com.relo.appie.domain.model.MessageType
import java.text.SimpleDateFormat
import java.util.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 🔍 CHAT SEARCH BAR - Animated Search Component with Results
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Features:
 * - Animated expand/collapse
 * - Real-time search as you type
 * - Highlighted search results
 * - Recent searches
 * - Filter chips
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

// WhatsApp-style colors
private val SearchBarBg = Color(0xFFF0F2F5)
private val SearchBarActiveBg = Color.White
private val HighlightColor = Color(0xFFFFEB3B)

/**
 * Expandable search bar with animation
 */
@Composable
fun ChatSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    isExpanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    isSearching: Boolean,
    searchResults: SearchResults,
    recentSearches: List<String>,
    onResultClick: (Message) -> Unit,
    onRecentSearchClick: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    
    // Auto-focus when expanded
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            focusRequester.requestFocus()
        }
    }
    
    Column(modifier = modifier) {
        // Search input bar
        AnimatedSearchInput(
            query = query,
            onQueryChange = onQueryChange,
            isExpanded = isExpanded,
            onExpandChange = onExpandChange,
            isSearching = isSearching,
            focusRequester = focusRequester,
            onSearch = { focusManager.clearFocus() }
        )
        
        // Results/Recent searches panel
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            SearchResultsPanel(
                query = query,
                searchResults = searchResults,
                recentSearches = recentSearches,
                onResultClick = onResultClick,
                onRecentSearchClick = onRecentSearchClick,
                onClearRecentSearches = onClearRecentSearches
            )
        }
    }
}

/**
 * Animated search input field
 */
@Composable
private fun AnimatedSearchInput(
    query: String,
    onQueryChange: (String) -> Unit,
    isExpanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    isSearching: Boolean,
    focusRequester: FocusRequester,
    onSearch: () -> Unit
) {
    val animatedWidth by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0.85f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "searchWidth"
    )
    
    val backgroundColor by animateColorAsState(
        targetValue = if (isExpanded) SearchBarActiveBg else SearchBarBg,
        animationSpec = tween(200),
        label = "searchBg"
    )
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Back button when expanded
        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut()
        ) {
            IconButton(
                onClick = {
                    onQueryChange("")
                    onExpandChange(false)
                }
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Close search",
                    tint = Color.Gray
                )
            }
        }
        
        // Search field
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(animatedWidth)
                .clip(RoundedCornerShape(24.dp))
                .background(backgroundColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (!isExpanded) onExpandChange(true)
                }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                if (isExpanded) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = Color.Black
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                        decorationBox = { innerTextField ->
                            Box {
                                if (query.isEmpty()) {
                                    Text(
                                        text = "Search messages...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.Gray
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                } else {
                    Text(
                        text = "Search messages...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                }
                
                // Loading indicator or clear button
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Search results panel
 */
@Composable
private fun SearchResultsPanel(
    query: String,
    searchResults: SearchResults,
    recentSearches: List<String>,
    onResultClick: (Message) -> Unit,
    onRecentSearchClick: (String) -> Unit,
    onClearRecentSearches: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 400.dp),
        color = Color.White,
        shadowElevation = 4.dp
    ) {
        when {
            query.isEmpty() && recentSearches.isNotEmpty() -> {
                // Show recent searches
                RecentSearchesList(
                    recentSearches = recentSearches,
                    onSearchClick = onRecentSearchClick,
                    onClearAll = onClearRecentSearches
                )
            }
            query.isEmpty() -> {
                // Empty state
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = Color.Gray.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Search for messages",
                            color = Color.Gray
                        )
                    }
                }
            }
            else -> {
                // Show results
                when (searchResults) {
                    is SearchResults.Empty -> {
                        // Initial state
                    }
                    is SearchResults.NoResults -> {
                        NoResultsState(query = searchResults.query)
                    }
                    is SearchResults.Success -> {
                        SearchResultsList(
                            results = searchResults.results,
                            query = query,
                            onResultClick = onResultClick
                        )
                    }
                    is SearchResults.Error -> {
                        ErrorState(message = searchResults.message)
                    }
                }
            }
        }
    }
}

/**
 * Recent searches list
 */
@Composable
private fun RecentSearchesList(
    recentSearches: List<String>,
    onSearchClick: (String) -> Unit,
    onClearAll: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent searches",
                style = MaterialTheme.typography.labelLarge,
                color = Color.Gray
            )
            TextButton(onClick = onClearAll) {
                Text("Clear all", fontSize = 12.sp)
            }
        }
        
        LazyColumn {
            items(recentSearches) { search ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSearchClick(search) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = search,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

/**
 * Search results list with highlighting
 */
@Composable
private fun SearchResultsList(
    results: List<SearchResult>,
    query: String,
    onResultClick: (Message) -> Unit
) {
    LazyColumn {
        item {
            Text(
                text = "${results.size} results found",
                style = MaterialTheme.typography.labelMedium,
                color = Color.Gray,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        
        items(results, key = { it.message.messageId }) { result ->
            SearchResultItem(
                result = result,
                query = query,
                onClick = { onResultClick(result.message) }
            )
            Divider(color = Color.LightGray.copy(alpha = 0.3f))
        }
    }
}

/**
 * Individual search result item
 */
@Composable
private fun SearchResultItem(
    result: SearchResult,
    query: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val message = result.message
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Message type icon
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (message.type) {
                    MessageType.IMAGE -> Icons.Default.Image
                    MessageType.VIDEO -> Icons.Default.Videocam
                    MessageType.AUDIO -> Icons.Default.Mic
                    MessageType.DOCUMENT -> Icons.Default.Description
                    else -> Icons.Default.Message
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            // Sender name
            Text(
                text = message.senderName.ifEmpty { "Unknown" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            
            Spacer(modifier = Modifier.height(2.dp))
            
            // Highlighted text
            Text(
                text = highlightText(message.text ?: "", query),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            // Timestamp
            Text(
                text = formatTimestamp(message.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray
            )
        }
    }
}

/**
 * Highlight search query in text
 */
@Composable
private fun highlightText(text: String, query: String): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    
    return buildAnnotatedString {
        val lowerText = text.lowercase()
        val lowerQuery = query.lowercase()
        var currentIndex = 0
        
        while (currentIndex < text.length) {
            val matchIndex = lowerText.indexOf(lowerQuery, currentIndex)
            
            if (matchIndex == -1) {
                append(text.substring(currentIndex))
                break
            }
            
            // Append text before match
            if (matchIndex > currentIndex) {
                append(text.substring(currentIndex, matchIndex))
            }
            
            // Append highlighted match
            withStyle(
                SpanStyle(
                    background = HighlightColor,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(text.substring(matchIndex, matchIndex + query.length))
            }
            
            currentIndex = matchIndex + query.length
        }
    }
}

/**
 * No results state
 */
@Composable
private fun NoResultsState(query: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.SearchOff,
                contentDescription = null,
                tint = Color.Gray.copy(alpha = 0.5f),
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "No results for \"$query\"",
                color = Color.Gray,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Try different keywords",
                color = Color.Gray.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/**
 * Error state
 */
@Composable
private fun ErrorState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                tint = Color.Red.copy(alpha = 0.7f),
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                color = Color.Red.copy(alpha = 0.7f)
            )
        }
    }
}

/**
 * Format timestamp for display
 */
private fun formatTimestamp(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    
    return when {
        diff < 60 * 1000 -> "Just now"
        diff < 60 * 60 * 1000 -> "${diff / (60 * 1000)} min ago"
        diff < 24 * 60 * 60 * 1000 -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
        diff < 7 * 24 * 60 * 60 * 1000 -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(timestamp))
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// COMPACT SEARCH BAR (for toolbar)
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

/**
 * Compact search icon that expands to full search
 */
@Composable
fun CompactSearchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "Search",
            tint = Color.White
        )
    }
}
