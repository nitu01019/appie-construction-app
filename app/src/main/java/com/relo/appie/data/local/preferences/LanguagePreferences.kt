package com.relo.appie.data.local.preferences

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Language Preferences
 * Stores selected app language for Worker Dashboard
 */
@Singleton
class LanguagePreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    companion object {
        private const val PREFS_NAME = "language_prefs"
        private const val KEY_LANGUAGE_CODE = "selected_language"
        private const val KEY_IS_SELECTED = "language_selected"
    }
    
    /**
     * Save selected language
     */
    fun setLanguage(languageCode: String) {
        prefs.edit().apply {
            putString(KEY_LANGUAGE_CODE, languageCode)
            putBoolean(KEY_IS_SELECTED, true)
        }.apply()
    }
    
    /**
     * Get selected language code
     */
    fun getLanguageCode(): String {
        return prefs.getString(KEY_LANGUAGE_CODE, "en") ?: "en"
    }
    
    /**
     * Check if language has been selected
     */
    fun isLanguageSelected(): Boolean {
        return prefs.getBoolean(KEY_IS_SELECTED, false)
    }
    
    /**
     * Clear language selection
     */
    fun clearLanguage() {
        prefs.edit().clear().apply()
    }
}
