package com.relo.appie.presentation.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.local.ThemePreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ThemeViewModel @Inject constructor(
    private val themePreferences: ThemePreferences
) : ViewModel() {

    // Expose theme state as StateFlow (Hot flow)
    val isDarkMode: StateFlow<Boolean> = themePreferences.isDarkMode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false // Default initial value until DataStore loads
        )

    fun toggleTheme() {
        val current = isDarkMode.value
        viewModelScope.launch {
            themePreferences.saveTheme(!current)
        }
    }
    
    fun setTheme(isDark: Boolean) {
        viewModelScope.launch {
            themePreferences.saveTheme(isDark)
        }
    }
}
