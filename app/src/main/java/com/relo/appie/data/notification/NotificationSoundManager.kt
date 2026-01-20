package com.relo.appie.data.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.relo.appie.domain.model.notification.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION SOUND MANAGER - Sound & Vibration Patterns
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Manages notification sound and vibration with:
 * - Different sound patterns per notification type
 * - Different vibration patterns per notification type
 * - User preference management (mute, custom patterns)
 * - DND (Do Not Disturb) respect
 * - Volume control integration
 * ═══════════════════════════════════════════════════════════════════════════════
 */

private val Context.soundPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notification_sound_prefs"
)

@Singleton
class NotificationSoundManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    
    companion object {
        private val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        private val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        private val CUSTOM_SOUND_URI = stringPreferencesKey("custom_sound_uri")
        private val MUTED_CATEGORIES = stringPreferencesKey("muted_categories")
        private val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        private val QUIET_HOURS_START = intPreferencesKey("quiet_hours_start") // Hour of day
        private val QUIET_HOURS_END = intPreferencesKey("quiet_hours_end")
    }
    
    private val vibrator: Vibrator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }
    
    private val audioManager: AudioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    
    /**
     * Sound preferences data class
     */
    data class SoundPreferences(
        val soundEnabled: Boolean = true,
        val vibrationEnabled: Boolean = true,
        val customSoundUri: String? = null,
        val mutedCategories: Set<NotificationCategory> = emptySet(),
        val quietHoursEnabled: Boolean = false,
        val quietHoursStart: Int = 22, // 10 PM
        val quietHoursEnd: Int = 7 // 7 AM
    )
    
    /**
     * Get current sound preferences
     */
    val soundPreferences: Flow<SoundPreferences> = context.soundPrefsDataStore.data.map { prefs ->
        val mutedCategoriesStr = prefs[MUTED_CATEGORIES] ?: ""
        val mutedSet = if (mutedCategoriesStr.isNotEmpty()) {
            mutedCategoriesStr.split(",").mapNotNull { name ->
                try { NotificationCategory.valueOf(name) } catch (e: Exception) { null }
            }.toSet()
        } else emptySet()
        
        SoundPreferences(
            soundEnabled = prefs[SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[VIBRATION_ENABLED] ?: true,
            customSoundUri = prefs[CUSTOM_SOUND_URI],
            mutedCategories = mutedSet,
            quietHoursEnabled = prefs[QUIET_HOURS_ENABLED] ?: false,
            quietHoursStart = prefs[QUIET_HOURS_START] ?: 22,
            quietHoursEnd = prefs[QUIET_HOURS_END] ?: 7
        )
    }
    
    /**
     * Play notification sound for a category
     */
    suspend fun playNotificationSound(category: NotificationCategory) {
        val prefs = soundPreferences.first()
        
        // Check if sound should play
        if (!shouldPlaySound(prefs, category)) return
        
        val soundPattern = SoundPattern.forCategory(category)
        val soundUri = getSoundUri(soundPattern, prefs.customSoundUri)
        
        try {
            val ringtone = RingtoneManager.getRingtone(context, soundUri)
            ringtone?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    it.isLooping = false
                    it.volume = getNotificationVolume()
                }
                it.play()
            }
        } catch (e: Exception) {
            android.util.Log.e("SoundManager", "Error playing sound: ${e.message}")
        }
    }
    
    /**
     * Trigger vibration for a category
     * 
     * Uses modern VibratorManager API on Android 12+ (API 31+) for better performance
     * Falls back to legacy Vibrator API on older devices
     */
    suspend fun vibrate(category: NotificationCategory) {
        val prefs = soundPreferences.first()
        
        // Check if vibration should occur
        if (!shouldVibrate(prefs, category)) return
        
        val pattern = VibrationPattern.forCategory(category)
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Android 12+ (API 31+): Use modern vibration API
                val vibrationEffect = VibrationEffect.createWaveform(pattern.pattern, -1)
                vibrator.vibrate(vibrationEffect)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Android 8-11 (API 26-30): Use VibrationEffect with AudioAttributes
                @Suppress("DEPRECATION")
                vibrator.vibrate(
                    VibrationEffect.createWaveform(pattern.pattern, -1),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            } else {
                // Android 7 and below: Legacy API
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern.pattern, -1)
            }
        } catch (e: Exception) {
            android.util.Log.e("SoundManager", "Error vibrating: ${e.message}")
        }
    }
    
    /**
     * Play sound and vibrate together
     */
    suspend fun notifyWithSoundAndVibration(category: NotificationCategory) {
        playNotificationSound(category)
        vibrate(category)
    }
    
    /**
     * Check if sound should play based on preferences and system state
     */
    private fun shouldPlaySound(prefs: SoundPreferences, category: NotificationCategory): Boolean {
        // Check if sound is enabled
        if (!prefs.soundEnabled) return false
        
        // Check if category is muted
        if (prefs.mutedCategories.contains(category)) return false
        
        // Check quiet hours
        if (prefs.quietHoursEnabled && isInQuietHours(prefs)) return false
        
        // Check system ringer mode
        val ringerMode = audioManager.ringerMode
        if (ringerMode == AudioManager.RINGER_MODE_SILENT) return false
        
        // Check DND mode
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val notificationManager = context.getSystemService(
                Context.NOTIFICATION_SERVICE
            ) as android.app.NotificationManager
            
            val filter = notificationManager.currentInterruptionFilter
            if (filter == android.app.NotificationManager.INTERRUPTION_FILTER_NONE) {
                return false
            }
        }
        
        return true
    }
    
    /**
     * Check if vibration should occur
     */
    private fun shouldVibrate(prefs: SoundPreferences, category: NotificationCategory): Boolean {
        if (!prefs.vibrationEnabled) return false
        if (prefs.mutedCategories.contains(category)) return false
        if (prefs.quietHoursEnabled && isInQuietHours(prefs)) return false
        
        // Check if device has vibrator
        if (!vibrator.hasVibrator()) return false
        
        // Check ringer mode
        val ringerMode = audioManager.ringerMode
        return ringerMode != AudioManager.RINGER_MODE_SILENT
    }
    
    /**
     * Check if current time is within quiet hours
     */
    private fun isInQuietHours(prefs: SoundPreferences): Boolean {
        val calendar = java.util.Calendar.getInstance()
        val currentHour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        
        return if (prefs.quietHoursStart > prefs.quietHoursEnd) {
            // Quiet hours span midnight (e.g., 22:00 - 07:00)
            currentHour >= prefs.quietHoursStart || currentHour < prefs.quietHoursEnd
        } else {
            // Quiet hours within same day (e.g., 13:00 - 14:00)
            currentHour >= prefs.quietHoursStart && currentHour < prefs.quietHoursEnd
        }
    }
    
    /**
     * Get sound URI for a pattern
     */
    private fun getSoundUri(pattern: SoundPattern, customUri: String?): Uri {
        return when (pattern) {
            SoundPattern.SILENT -> Uri.EMPTY
            else -> {
                customUri?.let { Uri.parse(it) }
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
        }
    }
    
    /**
     * Get current notification volume (0.0 - 1.0)
     */
    private fun getNotificationVolume(): Float {
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION)
        val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION)
        return if (maxVolume > 0) currentVolume.toFloat() / maxVolume else 1f
    }
    
    // Settings update methods
    
    suspend fun setSoundEnabled(enabled: Boolean) {
        context.soundPrefsDataStore.edit { it[SOUND_ENABLED] = enabled }
    }
    
    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.soundPrefsDataStore.edit { it[VIBRATION_ENABLED] = enabled }
    }
    
    suspend fun setCustomSoundUri(uri: String?) {
        context.soundPrefsDataStore.edit { 
            if (uri != null) it[CUSTOM_SOUND_URI] = uri
            else it.remove(CUSTOM_SOUND_URI)
        }
    }
    
    suspend fun muteCategory(category: NotificationCategory) {
        context.soundPrefsDataStore.edit { prefs ->
            val current = prefs[MUTED_CATEGORIES] ?: ""
            val categories = current.split(",").filter { it.isNotEmpty() }.toMutableSet()
            categories.add(category.name)
            prefs[MUTED_CATEGORIES] = categories.joinToString(",")
        }
    }
    
    suspend fun unmuteCategory(category: NotificationCategory) {
        context.soundPrefsDataStore.edit { prefs ->
            val current = prefs[MUTED_CATEGORIES] ?: ""
            val categories = current.split(",").filter { it.isNotEmpty() && it != category.name }
            prefs[MUTED_CATEGORIES] = categories.joinToString(",")
        }
    }
    
    suspend fun setQuietHours(enabled: Boolean, startHour: Int = 22, endHour: Int = 7) {
        context.soundPrefsDataStore.edit { prefs ->
            prefs[QUIET_HOURS_ENABLED] = enabled
            prefs[QUIET_HOURS_START] = startHour
            prefs[QUIET_HOURS_END] = endHour
        }
    }
}
