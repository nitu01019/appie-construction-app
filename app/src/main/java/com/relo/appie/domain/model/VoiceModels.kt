package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * VOICE MESSAGE MODELS - State management for voice recording and playback
 * @Immutable - Compose stability optimization for voice UI components
 * ═══════════════════════════════════════════════════════════════════════════════
 */

/**
 * State for voice message playback
 */
@Immutable
data class VoiceMessageState(
    val messageId: String = "",
    val isPlaying: Boolean = false,
    val currentPosition: Int = 0,         // Current playback position in ms
    val duration: Int = 0,                 // Total duration in ms
    val playbackSpeed: Float = 1.0f,       // Playback speed (1x, 1.5x, 2x)
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val error: String? = null
) {
    val progress: Float
        get() = if (duration > 0) currentPosition.toFloat() / duration else 0f
    
    val remainingTime: Int
        get() = (duration - currentPosition).coerceAtLeast(0)
    
    /**
     * Format current position as MM:SS
     */
    fun formatCurrentPosition(): String {
        val totalSeconds = currentPosition / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%d:%02d".format(minutes, seconds)
    }
}

/**
 * State for voice recording
 */
@Immutable
data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val isLocked: Boolean = false,        // Locked for hands-free recording
    val durationMs: Long = 0L,            // Recording duration in ms
    val amplitudes: List<Int> = emptyList(), // Waveform data
    val outputPath: String? = null,       // Path to recorded file
    val error: String? = null
) {
    val durationSeconds: Int
        get() = (durationMs / 1000).toInt()
    
    val formattedDuration: String
        get() {
            val seconds = durationSeconds
            val minutes = seconds / 60
            val remainingSeconds = seconds % 60
            return "%d:%02d".format(minutes, remainingSeconds)
        }
}
