package com.relo.appie.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * UI Style Options for Dashboard
 */
enum class UIStyle {
    CLASSIC,      // Original dark purple theme
    GLASS,        // Glassmorphism/Frosted glass effect
    NEON,         // Neon/Cyberpunk style
    MINIMAL,      // Clean minimal white theme
    GRADIENT,     // Colorful gradient cards
    COMPACT       // Information-dense compact layout
}

// DataStore extension for UI style
private val Context.uiStyleDataStore: DataStore<Preferences> by preferencesDataStore(name = "ui_style_preferences")

@Singleton
class UIStylePreferences @Inject constructor(
    private val context: Context
) {
    private val UI_STYLE_KEY = stringPreferencesKey("ui_style")

    /**
     * Get current UI style as Flow
     */
    val uiStyle: Flow<UIStyle> = context.uiStyleDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val styleName = preferences[UI_STYLE_KEY] ?: UIStyle.CLASSIC.name
            try {
                UIStyle.valueOf(styleName)
            } catch (e: IllegalArgumentException) {
                UIStyle.CLASSIC
            }
        }

    /**
     * Save UI style preference
     */
    suspend fun saveUIStyle(style: UIStyle) {
        context.uiStyleDataStore.edit { preferences ->
            preferences[UI_STYLE_KEY] = style.name
        }
    }
    
    /**
     * Clear all UI style preferences (for logout)
     */
    suspend fun clearAll() {
        context.uiStyleDataStore.edit { preferences ->
            preferences.clear()
        }
    }
}
