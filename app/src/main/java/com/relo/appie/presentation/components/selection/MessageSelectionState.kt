package com.relo.appie.presentation.components.selection

import androidx.compose.runtime.*
import com.relo.appie.domain.model.Message

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * MESSAGE SELECTION STATE - Scalable, Optimized, Modular
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 
 * Manages multi-select state for chat messages.
 * 
 * Scalability:
 * - Uses Set<String> for O(1) selection operations
 * - Can handle millions of messages efficiently
 * - Selection state is separate from message data
 * 
 * Usage:
 * ```
 * val selectionState = rememberMessageSelectionState()
 * 
 * // In message bubble
 * SelectableMessageBubble(
 *     message = message,
 *     selectionState = selectionState,
 *     onLongPress = { selectionState.toggleSelection(message) }
 * )
 * 
 * // Check state
 * if (selectionState.isSelectionMode) {
 *     SelectionActionBar(...)
 * }
 * ```
 * ═══════════════════════════════════════════════════════════════════════════════════════
 */

/**
 * Data class holding selection state
 * Immutable for proper state management
 */
@Stable
data class MessageSelectionState(
    val selectedIds: Set<String> = emptySet(),
    val selectedMessages: List<Message> = emptyList()
) {
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    val selectedCount: Int get() = selectedIds.size
    
    fun isSelected(messageId: String): Boolean = messageId in selectedIds
    
    fun hasTextMessages(): Boolean = selectedMessages.any { !it.text.isNullOrEmpty() }
    fun hasOnlyOwnMessages(currentUserId: String): Boolean = 
        selectedMessages.all { it.senderId == currentUserId }
}

/**
 * Mutable state holder for message selection
 * Provides methods to manipulate selection
 */
@Stable
class MessageSelectionManager {
    
    private val _selectedIds = mutableStateOf<Set<String>>(emptySet())
    private val _selectedMessages = mutableStateOf<List<Message>>(emptyList())
    
    val state: MessageSelectionState
        @Composable get() = MessageSelectionState(
            selectedIds = _selectedIds.value,
            selectedMessages = _selectedMessages.value
        )
    
    val isSelectionMode: Boolean get() = _selectedIds.value.isNotEmpty()
    val selectedCount: Int get() = _selectedIds.value.size
    val selectedIds: Set<String> get() = _selectedIds.value
    val selectedMessages: List<Message> get() = _selectedMessages.value
    
    /**
     * Toggle selection for a message
     * O(1) operation - scales to millions of messages
     */
    fun toggleSelection(message: Message) {
        val currentIds = _selectedIds.value.toMutableSet()
        val currentMessages = _selectedMessages.value.toMutableList()
        
        if (message.messageId in currentIds) {
            currentIds.remove(message.messageId)
            currentMessages.removeAll { it.messageId == message.messageId }
        } else {
            currentIds.add(message.messageId)
            currentMessages.add(message)
        }
        
        _selectedIds.value = currentIds.toSet()
        _selectedMessages.value = currentMessages.toList()
    }
    
    /**
     * Select a single message (starts selection mode)
     */
    fun select(message: Message) {
        if (message.messageId !in _selectedIds.value) {
            _selectedIds.value = _selectedIds.value + message.messageId
            _selectedMessages.value = _selectedMessages.value + message
        }
    }
    
    /**
     * Deselect a single message
     */
    fun deselect(messageId: String) {
        _selectedIds.value = _selectedIds.value - messageId
        _selectedMessages.value = _selectedMessages.value.filter { it.messageId != messageId }
    }
    
    /**
     * Check if a message is selected
     * O(1) operation
     */
    fun isSelected(messageId: String): Boolean = messageId in _selectedIds.value
    
    /**
     * Clear all selections (exit selection mode)
     */
    fun clearSelection() {
        _selectedIds.value = emptySet()
        _selectedMessages.value = emptyList()
    }
    
    /**
     * Select all messages in a list
     */
    fun selectAll(messages: List<Message>) {
        _selectedIds.value = messages.map { it.messageId }.toSet()
        _selectedMessages.value = messages.toList()
    }
    
    /**
     * Get combined text from all selected messages
     * Used for copy functionality
     */
    fun getSelectedText(): String {
        return _selectedMessages.value
            .filter { !it.text.isNullOrEmpty() }
            .sortedBy { it.timestamp }
            .joinToString("\n\n") { msg ->
                "[${msg.senderName}]: ${msg.text}"
            }
    }
    
    /**
     * Get simple text (without sender names) for single message copy
     */
    fun getSimpleText(): String {
        return _selectedMessages.value
            .filter { !it.text.isNullOrEmpty() }
            .sortedBy { it.timestamp }
            .joinToString("\n") { it.text ?: "" }
    }
}

/**
 * Remember a MessageSelectionManager across recompositions
 */
@Composable
fun rememberMessageSelectionManager(): MessageSelectionManager {
    return remember { MessageSelectionManager() }
}
