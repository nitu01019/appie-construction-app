package com.relo.appie.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * SAFE CLICK - Debounced click handler to prevent crashes from rapid clicks
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Prevents multiple rapid clicks from causing navigation issues or crashes.
 * Default debounce interval is 400ms.
 */

// Global click timestamp tracker
private var lastClickTime = 0L
private const val DEFAULT_DEBOUNCE_INTERVAL = 400L

/**
 * Extension function for safe clickable with debouncing
 */
fun Modifier.safeClickable(
    debounceInterval: Long = DEFAULT_DEBOUNCE_INTERVAL,
    onClick: () -> Unit
): Modifier = composed {
    clickable(
        indication = null,
        interactionSource = remember { MutableInteractionSource() }
    ) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClickTime >= debounceInterval) {
            lastClickTime = currentTime
            onClick()
        }
    }
}

/**
 * Extension function for safe clickable with ripple effect
 */
fun Modifier.safeClickableWithRipple(
    debounceInterval: Long = DEFAULT_DEBOUNCE_INTERVAL,
    onClick: () -> Unit
): Modifier = composed {
    clickable {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClickTime >= debounceInterval) {
            lastClickTime = currentTime
            onClick()
        }
    }
}

/**
 * Wrapper function for safe onClick handling
 * Use this to wrap any onClick lambda
 */
@Composable
fun rememberSafeOnClick(
    debounceInterval: Long = DEFAULT_DEBOUNCE_INTERVAL,
    onClick: () -> Unit
): () -> Unit {
    var lastClick = remember { 0L }
    return {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClick >= debounceInterval) {
            lastClick = currentTime
            onClick()
        }
    }
}

/**
 * Multi-click safe wrapper - each button gets its own debounce state
 */
class SafeClickHandler(private val debounceInterval: Long = DEFAULT_DEBOUNCE_INTERVAL) {
    private var lastClickTime = 0L
    
    fun onClick(action: () -> Unit) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClickTime >= debounceInterval) {
            lastClickTime = currentTime
            action()
        }
    }
}

/**
 * Remember a SafeClickHandler instance
 */
@Composable
fun rememberSafeClickHandler(debounceInterval: Long = DEFAULT_DEBOUNCE_INTERVAL): SafeClickHandler {
    return remember { SafeClickHandler(debounceInterval) }
}
