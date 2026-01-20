package com.relo.appie.data.local.preferences

import android.content.Context
import androidx.compose.ui.graphics.Color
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
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * CHAT THEME SYSTEM - WhatsApp-Style Theme Customization
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 
 * Architecture:
 * - ChatTheme: Combines wallpaper + chat colors as a single preset
 * - ChatWallpaper: Background style (solid color, gradient, pattern)
 * - ChatColorScheme: Sent/received bubble colors, accent colors
 * 
 * Scalability:
 * - Themes can be fetched from backend (Firebase) for dynamic updates
 * - User preferences stored locally in DataStore
 * - Per-chat themes possible (chatId -> themeId mapping)
 * 
 * Security:
 * - No sensitive data stored
 * - Themes are purely cosmetic
 * - Backend can control available themes
 * 
 * Backend Integration:
 * - Theme IDs are strings for easy Firebase mapping
 * - JSON-serializable structure for API sync
 * - Default themes work offline
 * ═══════════════════════════════════════════════════════════════════════════════════════
 */

// ═══════════════════════════════════════════════════════════════════════════════════════
// DATA MODELS
// ═══════════════════════════════════════════════════════════════════════════════════════

/**
 * Wallpaper types for chat background
 */
enum class WallpaperType {
    SOLID,      // Single solid color
    GRADIENT,   // Two-color gradient
    PATTERN,    // WhatsApp-style doodle pattern with color
    IMAGE       // Custom image (future feature)
}

/**
 * Chat wallpaper configuration
 * 
 * @param type Type of wallpaper (solid, gradient, pattern)
 * @param primaryColor Main background color (hex string)
 * @param secondaryColor Secondary color for gradients (hex string, nullable)
 * @param patternOpacity Opacity of pattern overlay (0.0 - 1.0)
 */
data class ChatWallpaper(
    val type: WallpaperType = WallpaperType.PATTERN,
    val primaryColor: String = "#ECE5DD",      // WhatsApp default
    val secondaryColor: String? = null,
    val patternOpacity: Float = 0.15f
) {
    fun getPrimaryColorValue(): Color = parseColor(primaryColor)
    fun getSecondaryColorValue(): Color? = secondaryColor?.let { parseColor(it) }
    
    private fun parseColor(hex: String): Color {
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (e: Exception) {
            Color(0xFFECE5DD) // Fallback to WhatsApp default
        }
    }
}

/**
 * Color scheme for chat bubbles and UI elements
 * 
 * @param sentBubbleColor Color of sent message bubbles (hex)
 * @param receivedBubbleColor Color of received message bubbles (hex)
 * @param accentColor Primary accent color (header, icons)
 * @param textOnSent Text color on sent bubbles
 * @param textOnReceived Text color on received bubbles
 */
data class ChatColorScheme(
    val sentBubbleColor: String = "#DCF8C6",       // WhatsApp green
    val receivedBubbleColor: String = "#FFFFFF",   // White
    val accentColor: String = "#075E54",           // WhatsApp dark green
    val accentColorLight: String = "#25D366",      // WhatsApp light green
    val textOnSent: String = "#000000",
    val textOnReceived: String = "#000000"
) {
    fun getSentBubbleColorValue(): Color = parseColor(sentBubbleColor)
    fun getReceivedBubbleColorValue(): Color = parseColor(receivedBubbleColor)
    fun getAccentColorValue(): Color = parseColor(accentColor)
    fun getAccentColorLightValue(): Color = parseColor(accentColorLight)
    fun getTextOnSentValue(): Color = parseColor(textOnSent)
    fun getTextOnReceivedValue(): Color = parseColor(textOnReceived)
    
    private fun parseColor(hex: String): Color {
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (e: Exception) {
            Color.Black
        }
    }
}

/**
 * Complete chat theme combining wallpaper and colors
 * 
 * @param id Unique theme identifier (for backend sync)
 * @param name Display name of the theme
 * @param wallpaper Wallpaper configuration
 * @param colorScheme Color scheme for bubbles/UI
 * @param isPremium Whether theme requires premium (future feature)
 */
data class ChatTheme(
    val id: String,
    val name: String,
    val wallpaper: ChatWallpaper,
    val colorScheme: ChatColorScheme,
    val isPremium: Boolean = false
)

// ═══════════════════════════════════════════════════════════════════════════════════════
// PRESET THEMES - WhatsApp-Style Collection
// ═══════════════════════════════════════════════════════════════════════════════════════

object ChatThemes {
    
    /**
     * Default WhatsApp theme - Classic look
     */
    val DEFAULT = ChatTheme(
        id = "default",
        name = "Default",
        wallpaper = ChatWallpaper(
            type = WallpaperType.PATTERN,
            primaryColor = "#ECE5DD",
            patternOpacity = 0.15f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#DCF8C6",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#075E54",
            accentColorLight = "#25D366"
        )
    )
    
    /**
     * Light Purple theme
     */
    val PURPLE_LIGHT = ChatTheme(
        id = "purple_light",
        name = "Lavender",
        wallpaper = ChatWallpaper(
            type = WallpaperType.PATTERN,
            primaryColor = "#F3E8FF",
            patternOpacity = 0.12f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#DDD6FE",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#7C3AED",
            accentColorLight = "#A78BFA"
        )
    )
    
    /**
     * Soft Pink theme
     */
    val PINK_SOFT = ChatTheme(
        id = "pink_soft",
        name = "Blush",
        wallpaper = ChatWallpaper(
            type = WallpaperType.PATTERN,
            primaryColor = "#FCE7F3",
            patternOpacity = 0.12f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#FBCFE8",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#DB2777",
            accentColorLight = "#F472B6"
        )
    )
    
    /**
     * Warm Cream theme
     */
    val CREAM_WARM = ChatTheme(
        id = "cream_warm",
        name = "Cream",
        wallpaper = ChatWallpaper(
            type = WallpaperType.PATTERN,
            primaryColor = "#FEF3C7",
            patternOpacity = 0.12f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#FDE68A",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#D97706",
            accentColorLight = "#F59E0B"
        )
    )
    
    /**
     * Sunset Orange gradient theme
     */
    val SUNSET_ORANGE = ChatTheme(
        id = "sunset_orange",
        name = "Sunset",
        wallpaper = ChatWallpaper(
            type = WallpaperType.GRADIENT,
            primaryColor = "#FED7AA",
            secondaryColor = "#FECACA",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#FDBA74",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#EA580C",
            accentColorLight = "#F97316"
        )
    )
    
    /**
     * Beach/Ocean theme
     */
    val BEACH_OCEAN = ChatTheme(
        id = "beach_ocean",
        name = "Beach",
        wallpaper = ChatWallpaper(
            type = WallpaperType.GRADIENT,
            primaryColor = "#CFFAFE",
            secondaryColor = "#FEE2E2",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#99F6E4",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#0D9488",
            accentColorLight = "#14B8A6"
        )
    )
    
    /**
     * Sky Blue theme
     */
    val SKY_BLUE = ChatTheme(
        id = "sky_blue",
        name = "Sky",
        wallpaper = ChatWallpaper(
            type = WallpaperType.SOLID,
            primaryColor = "#DBEAFE",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#93C5FD",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#1D4ED8",
            accentColorLight = "#3B82F6"
        )
    )
    
    /**
     * Ocean Deep theme
     */
    val OCEAN_DEEP = ChatTheme(
        id = "ocean_deep",
        name = "Ocean",
        wallpaper = ChatWallpaper(
            type = WallpaperType.GRADIENT,
            primaryColor = "#BFDBFE",
            secondaryColor = "#A5F3FC",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#0EA5E9",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#0369A1",
            accentColorLight = "#0EA5E9",
            textOnSent = "#FFFFFF"
        )
    )
    
    // ═══════════════════════════════════════════════════════════════════════
    // ADDITIONAL THEMES - More variety for users
    // ═══════════════════════════════════════════════════════════════════════
    
    /**
     * Mint Fresh theme - Cool and refreshing
     */
    val MINT_FRESH = ChatTheme(
        id = "mint_fresh",
        name = "Mint",
        wallpaper = ChatWallpaper(
            type = WallpaperType.PATTERN,
            primaryColor = "#D1FAE5",
            patternOpacity = 0.1f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#6EE7B7",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#059669",
            accentColorLight = "#10B981"
        )
    )
    
    /**
     * Rose Gold theme - Elegant and sophisticated
     */
    val ROSE_GOLD = ChatTheme(
        id = "rose_gold",
        name = "Rose Gold",
        wallpaper = ChatWallpaper(
            type = WallpaperType.GRADIENT,
            primaryColor = "#FDF2F8",
            secondaryColor = "#FEF3C7",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#F9A8D4",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#BE185D",
            accentColorLight = "#EC4899"
        )
    )
    
    /**
     * Forest theme - Nature inspired
     */
    val FOREST = ChatTheme(
        id = "forest",
        name = "Forest",
        wallpaper = ChatWallpaper(
            type = WallpaperType.PATTERN,
            primaryColor = "#DCFCE7",
            patternOpacity = 0.12f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#86EFAC",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#166534",
            accentColorLight = "#22C55E"
        )
    )
    
    /**
     * Coral theme - Warm and vibrant
     */
    val CORAL = ChatTheme(
        id = "coral",
        name = "Coral",
        wallpaper = ChatWallpaper(
            type = WallpaperType.SOLID,
            primaryColor = "#FFF1F2",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#FDA4AF",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#E11D48",
            accentColorLight = "#FB7185"
        )
    )
    
    /**
     * Twilight theme - Evening mood
     */
    val TWILIGHT = ChatTheme(
        id = "twilight",
        name = "Twilight",
        wallpaper = ChatWallpaper(
            type = WallpaperType.GRADIENT,
            primaryColor = "#EDE9FE",
            secondaryColor = "#FCE7F3",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#C4B5FD",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#6D28D9",
            accentColorLight = "#8B5CF6"
        )
    )
    
    /**
     * Slate/Dark mode theme - Modern and sleek
     */
    val SLATE_DARK = ChatTheme(
        id = "slate_dark",
        name = "Slate",
        wallpaper = ChatWallpaper(
            type = WallpaperType.SOLID,
            primaryColor = "#1E293B",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#3B82F6",
            receivedBubbleColor = "#334155",
            accentColor = "#60A5FA",
            accentColorLight = "#93C5FD",
            textOnSent = "#FFFFFF",
            textOnReceived = "#E2E8F0"
        )
    )
    
    /**
     * Amber Glow theme - Warm golden tones
     */
    val AMBER_GLOW = ChatTheme(
        id = "amber_glow",
        name = "Amber",
        wallpaper = ChatWallpaper(
            type = WallpaperType.GRADIENT,
            primaryColor = "#FEF3C7",
            secondaryColor = "#FFEDD5",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#FCD34D",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#B45309",
            accentColorLight = "#F59E0B"
        )
    )
    
    /**
     * Aqua theme - Deep water feel
     */
    val AQUA = ChatTheme(
        id = "aqua",
        name = "Aqua",
        wallpaper = ChatWallpaper(
            type = WallpaperType.GRADIENT,
            primaryColor = "#CFFAFE",
            secondaryColor = "#E0F2FE",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#22D3EE",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#0891B2",
            accentColorLight = "#06B6D4"
        )
    )
    
    /**
     * Graphite Dark theme - True dark mode
     */
    val GRAPHITE_DARK = ChatTheme(
        id = "graphite_dark",
        name = "Graphite",
        wallpaper = ChatWallpaper(
            type = WallpaperType.SOLID,
            primaryColor = "#111827",
            patternOpacity = 0f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#10B981",
            receivedBubbleColor = "#1F2937",
            accentColor = "#34D399",
            accentColorLight = "#6EE7B7",
            textOnSent = "#FFFFFF",
            textOnReceived = "#F3F4F6"
        )
    )
    
    /**
     * Peach theme - Soft and gentle
     */
    val PEACH = ChatTheme(
        id = "peach",
        name = "Peach",
        wallpaper = ChatWallpaper(
            type = WallpaperType.PATTERN,
            primaryColor = "#FFF7ED",
            patternOpacity = 0.1f
        ),
        colorScheme = ChatColorScheme(
            sentBubbleColor = "#FDBA74",
            receivedBubbleColor = "#FFFFFF",
            accentColor = "#C2410C",
            accentColorLight = "#F97316"
        )
    )
    
    /**
     * All available themes - easily extensible
     * Backend can add more themes by syncing to this list
     */
    val ALL_THEMES = listOf(
        DEFAULT,
        PURPLE_LIGHT,
        PINK_SOFT,
        CREAM_WARM,
        SUNSET_ORANGE,
        BEACH_OCEAN,
        SKY_BLUE,
        OCEAN_DEEP,
        // New themes
        MINT_FRESH,
        ROSE_GOLD,
        FOREST,
        CORAL,
        TWILIGHT,
        SLATE_DARK,
        AMBER_GLOW,
        AQUA,
        GRAPHITE_DARK,
        PEACH
    )
    
    /**
     * Get theme by ID
     */
    fun getThemeById(id: String): ChatTheme {
        return ALL_THEMES.find { it.id == id } ?: DEFAULT
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════
// DATA STORE PREFERENCES
// ═══════════════════════════════════════════════════════════════════════════════════════

private val Context.chatThemeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chat_theme_preferences"
)

/**
 * Chat Theme Preferences Manager
 * 
 * Handles storing and retrieving user's theme preferences.
 * Supports global theme and per-chat overrides.
 */
@Singleton
class ChatThemePreferences @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: Context
) {
    companion object {
        private val GLOBAL_THEME_KEY = stringPreferencesKey("global_theme_id")
        private const val CHAT_THEME_PREFIX = "chat_theme_"
    }
    
    /**
     * Get the global (default) theme as Flow
     */
    val globalTheme: Flow<ChatTheme> = context.chatThemeDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val themeId = preferences[GLOBAL_THEME_KEY] ?: ChatThemes.DEFAULT.id
            ChatThemes.getThemeById(themeId)
        }
    
    /**
     * Save global theme preference
     */
    suspend fun saveGlobalTheme(themeId: String) {
        context.chatThemeDataStore.edit { preferences ->
            preferences[GLOBAL_THEME_KEY] = themeId
        }
    }
    
    /**
     * Get theme for a specific chat (falls back to global if not set)
     */
    fun getThemeForChat(chatId: String): Flow<ChatTheme> {
        val chatThemeKey = stringPreferencesKey("$CHAT_THEME_PREFIX$chatId")
        
        return context.chatThemeDataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                val themeId = preferences[chatThemeKey] 
                    ?: preferences[GLOBAL_THEME_KEY] 
                    ?: ChatThemes.DEFAULT.id
                ChatThemes.getThemeById(themeId)
            }
    }
    
    /**
     * Save theme for a specific chat
     */
    suspend fun saveThemeForChat(chatId: String, themeId: String) {
        val chatThemeKey = stringPreferencesKey("$CHAT_THEME_PREFIX$chatId")
        context.chatThemeDataStore.edit { preferences ->
            preferences[chatThemeKey] = themeId
        }
    }
    
    /**
     * Clear per-chat theme (revert to global)
     */
    suspend fun clearThemeForChat(chatId: String) {
        val chatThemeKey = stringPreferencesKey("$CHAT_THEME_PREFIX$chatId")
        context.chatThemeDataStore.edit { preferences ->
            preferences.remove(chatThemeKey)
        }
    }
    
    /**
     * Clear ALL chat theme preferences (on logout)
     */
    suspend fun clearAll() {
        context.chatThemeDataStore.edit { preferences ->
            preferences.clear()
        }
        android.util.Log.d("ChatThemePrefs", "🧹 Cleared ALL chat theme preferences")
    }
}
