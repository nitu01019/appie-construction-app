package com.relo.appie.presentation.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.local.preferences.ChatTheme
import com.relo.appie.data.local.preferences.ChatThemePreferences
import com.relo.appie.data.local.preferences.ChatThemes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * CHAT THEME VIEW MODEL
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 
 * Manages chat theme selection and persistence.
 * 
 * Features:
 * - Load current theme (global or per-chat)
 * - Select and save theme
 * - Reactive updates via StateFlow
 * 
 * Scalability:
 * - Can be extended to fetch themes from backend
 * - Supports per-chat theme overrides
 * - Efficient Flow-based state management
 * ═══════════════════════════════════════════════════════════════════════════════════════
 */
@HiltViewModel
class ChatThemeViewModel @Inject constructor(
    private val chatThemePreferences: ChatThemePreferences
) : ViewModel() {
    
    // Current selected theme
    private val _currentTheme = MutableStateFlow(ChatThemes.DEFAULT)
    val currentTheme: StateFlow<ChatTheme> = _currentTheme.asStateFlow()
    
    // Loading state
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    // Current chat ID (null = global theme)
    private var currentChatId: String? = null
    
    /**
     * Initialize the ViewModel with optional chatId
     * If chatId is provided, loads per-chat theme
     * If chatId is null, loads global theme
     */
    fun initialize(chatId: String? = null) {
        currentChatId = chatId
        loadCurrentTheme(chatId)
    }
    
    /**
     * Load current theme based on context
     */
    private fun loadCurrentTheme(chatId: String?) {
        viewModelScope.launch {
            _isLoading.value = true
            
            val themeFlow = if (chatId != null) {
                chatThemePreferences.getThemeForChat(chatId)
            } else {
                chatThemePreferences.globalTheme
            }
            
            themeFlow.collect { theme ->
                _currentTheme.value = theme
                _isLoading.value = false
            }
        }
    }
    
    /**
     * Select a theme
     * If chatId is provided, saves as per-chat theme
     * If chatId is null, saves as global theme
     */
    fun selectTheme(themeId: String, chatId: String? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            
            try {
                if (chatId != null) {
                    // Save per-chat theme
                    chatThemePreferences.saveThemeForChat(chatId, themeId)
                    android.util.Log.d("ChatThemeVM", "✅ Saved theme '$themeId' for chat: $chatId")
                } else {
                    // Save global theme
                    chatThemePreferences.saveGlobalTheme(themeId)
                    android.util.Log.d("ChatThemeVM", "✅ Saved global theme: $themeId")
                }
                
                // Update UI immediately
                _currentTheme.value = ChatThemes.getThemeById(themeId)
                
            } catch (e: Exception) {
                android.util.Log.e("ChatThemeVM", "❌ Error saving theme: ${e.message}")
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    /**
     * Reset chat to global theme
     */
    fun resetToGlobalTheme(chatId: String) {
        viewModelScope.launch {
            try {
                chatThemePreferences.clearThemeForChat(chatId)
                android.util.Log.d("ChatThemeVM", "✅ Reset chat $chatId to global theme")
                
                // Reload theme
                loadCurrentTheme(chatId)
            } catch (e: Exception) {
                android.util.Log.e("ChatThemeVM", "❌ Error resetting theme: ${e.message}")
            }
        }
    }
    
    /**
     * Get all available themes
     */
    fun getAllThemes(): List<ChatTheme> = ChatThemes.ALL_THEMES
}
