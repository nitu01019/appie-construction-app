package com.relo.appie.util

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalContext

fun Context.showToast(message: String, duration: Int = Toast.LENGTH_SHORT) {
    Toast.makeText(this, message, duration).show()
}

@Composable
fun ShowToast(message: String) {
    val context = LocalContext.current
    context.showToast(message)
}

fun String.isValidEmail(): Boolean {
    val emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$".toRegex()
    return this.matches(emailRegex)
}

fun String.truncate(maxLength: Int): String {
    return if (this.length > maxLength) {
        "${this.substring(0, maxLength)}..."
    } else {
        this
    }
}

/**
 * Debounced click modifier to prevent rapid clicks from causing crashes.
 * Ignores clicks within 300ms of the previous click.
 */
fun Modifier.debouncedClickable(
    debounceTime: Long = 300L,
    onClick: () -> Unit
): Modifier = composed {
    var lastClickTime = remember { 0L }
    
    this.clickable(
        indication = null,
        interactionSource = remember { MutableInteractionSource() }
    ) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClickTime >= debounceTime) {
            lastClickTime = currentTime
            onClick()
        }
    }
}

/**
 * Inline debounce function for lambdas
 */
inline fun debounced(debounceMs: Long = 300L, crossinline action: () -> Unit): () -> Unit {
    var lastTime = 0L
    return {
        val now = System.currentTimeMillis()
        if (now - lastTime >= debounceMs) {
            lastTime = now
            action()
        }
    }
}
