package com.relo.appie.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 📳 HAPTIC FEEDBACK UTILS - Industry-Grade Tactile Feedback
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Provides premium haptic feedback like iOS and top-tier Android apps.
 * Makes interactions feel more physical and responsive.
 * 
 * HAPTIC TYPES:
 * 1. LIGHT - Subtle tap feedback (button taps, toggles)
 * 2. MEDIUM - Standard click feedback (list item taps)  
 * 3. HEAVY - Strong feedback (confirmations, important actions)
 * 4. SELECTION - Selection changed (picker, slider)
 * 5. SUCCESS - Positive feedback (task complete)
 * 6. WARNING - Alert feedback (error, warning)
 * 7. ERROR - Error feedback (failure, invalid action)
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

/**
 * Haptic feedback types for different interactions
 */
enum class HapticType {
    LIGHT,      // Subtle tap
    MEDIUM,     // Standard click
    HEAVY,      // Strong tap
    SELECTION,  // Selection changed
    SUCCESS,    // Task complete
    WARNING,    // Alert
    ERROR       // Error/failure
}

/**
 * Extension function to perform haptic feedback on View
 */
fun View.performHaptic(type: HapticType = HapticType.LIGHT) {
    val feedbackConstant = when (type) {
        HapticType.LIGHT -> HapticFeedbackConstants.KEYBOARD_TAP
        HapticType.MEDIUM -> HapticFeedbackConstants.VIRTUAL_KEY
        HapticType.HEAVY -> HapticFeedbackConstants.LONG_PRESS
        HapticType.SELECTION -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        HapticType.SUCCESS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        HapticType.WARNING -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        HapticType.ERROR -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
    }
    
    performHapticFeedback(feedbackConstant)
}

/**
 * Composable helper to perform haptic feedback
 */
@Composable
fun rememberHapticFeedback(): HapticFeedbackHelper {
    val view = LocalView.current
    val hapticFeedback = LocalHapticFeedback.current
    
    return remember(view, hapticFeedback) {
        HapticFeedbackHelper(view, hapticFeedback)
    }
}

/**
 * Helper class for haptic feedback in Compose
 */
class HapticFeedbackHelper(
    private val view: View,
    private val hapticFeedback: HapticFeedback
) {
    /**
     * Perform light haptic feedback (for button taps)
     */
    fun light() {
        view.performHaptic(HapticType.LIGHT)
    }
    
    /**
     * Perform medium haptic feedback (for list item taps)
     */
    fun medium() {
        view.performHaptic(HapticType.MEDIUM)
    }
    
    /**
     * Perform heavy haptic feedback (for confirmations)
     */
    fun heavy() {
        view.performHaptic(HapticType.HEAVY)
    }
    
    /**
     * Perform selection changed haptic feedback
     */
    fun selection() {
        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    
    /**
     * Perform success haptic feedback
     */
    fun success() {
        view.performHaptic(HapticType.SUCCESS)
    }
    
    /**
     * Perform warning haptic feedback
     */
    fun warning() {
        view.performHaptic(HapticType.WARNING)
    }
    
    /**
     * Perform error haptic feedback
     */
    fun error() {
        view.performHaptic(HapticType.ERROR)
    }
    
    /**
     * Perform custom haptic feedback
     */
    fun perform(type: HapticType) {
        view.performHaptic(type)
    }
}

/**
 * Modifier that adds haptic feedback on click
 */
fun Modifier.clickableWithHaptic(
    hapticType: HapticType = HapticType.LIGHT,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val view = LocalView.current
    
    this.clickable(
        enabled = enabled,
        onClick = {
            view.performHaptic(hapticType)
            onClick()
        }
    )
}

/**
 * Modifier that adds haptic feedback on press (for visual + haptic combined)
 */
fun Modifier.pressableWithHaptic(
    hapticType: HapticType = HapticType.LIGHT,
    enabled: Boolean = true,
    onPress: () -> Unit = {},
    onClick: () -> Unit
): Modifier = composed {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    
    // Trigger haptic on press
    LaunchedEffect(isPressed) {
        if (isPressed) {
            view.performHaptic(hapticType)
            onPress()
        }
    }
    
    this.clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        onClick = onClick
    )
}

/**
 * Custom vibration for special effects (requires VIBRATE permission)
 */
object CustomVibration {
    
    /**
     * Double tap vibration pattern
     */
    fun doubleTap(context: Context) {
        vibrate(context, longArrayOf(0, 30, 50, 30))
    }
    
    /**
     * Success pattern - short-long
     */
    fun success(context: Context) {
        vibrate(context, longArrayOf(0, 50, 100, 100))
    }
    
    /**
     * Error pattern - three short bursts
     */
    fun error(context: Context) {
        vibrate(context, longArrayOf(0, 50, 50, 50, 50, 50))
    }
    
    /**
     * Warning pattern - two medium bursts
     */
    fun warning(context: Context) {
        vibrate(context, longArrayOf(0, 100, 100, 100))
    }
    
    /**
     * Notification pattern
     */
    fun notification(context: Context) {
        vibrate(context, longArrayOf(0, 200, 100, 200))
    }
    
    /**
     * Generic vibration with custom pattern
     */
    @Suppress("DEPRECATION")
    private fun vibrate(context: Context, pattern: LongArray) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                vibrator.vibrate(pattern, -1)
            }
        } catch (e: Exception) {
            // Ignore vibration errors (permission denied, no vibrator, etc.)
        }
    }
    
    /**
     * Single vibration with duration
     */
    @Suppress("DEPRECATION")
    fun single(context: Context, durationMs: Long = 50) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator.vibrate(durationMs)
            }
        } catch (e: Exception) {
            // Ignore vibration errors
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// COMPOSE HAPTIC EXTENSIONS
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

/**
 * Composable side effect to trigger haptic on state change
 */
@Composable
fun HapticOnChange(
    value: Any?,
    hapticType: HapticType = HapticType.SELECTION
) {
    val view = LocalView.current
    
    LaunchedEffect(value) {
        if (value != null) {
            view.performHaptic(hapticType)
        }
    }
}

/**
 * Composable side effect to trigger haptic on boolean toggle
 */
@Composable
fun HapticOnToggle(
    enabled: Boolean,
    hapticType: HapticType = HapticType.SELECTION
) {
    val view = LocalView.current
    var previousValue by remember { mutableStateOf(enabled) }
    
    LaunchedEffect(enabled) {
        if (enabled != previousValue) {
            view.performHaptic(hapticType)
            previousValue = enabled
        }
    }
}
