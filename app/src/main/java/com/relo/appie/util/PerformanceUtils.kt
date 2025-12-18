package com.relo.appie.util

import androidx.compose.runtime.*
import androidx.compose.runtime.DisallowComposableCalls
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Performance Utilities for Compose
 * Optimizations for smooth rendering and state management
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */

/**
 * Collect flow with lifecycle awareness for better performance
 */
@Composable
fun <T> Flow<T>.collectAsStateWithLifecycle(
    initialValue: T,
    lifecycle: Lifecycle = LocalLifecycleOwner.current.lifecycle,
    minActiveState: Lifecycle.State = Lifecycle.State.STARTED
): State<T> {
    val state = remember { mutableStateOf(initialValue) }
    
    LaunchedEffect(this, lifecycle) {
        lifecycle.repeatOnLifecycle(minActiveState) {
            this@collectAsStateWithLifecycle.collect {
                state.value = it
            }
        }
    }
    
    return state
}

/**
 * Remember state with key for proper recomposition
 */
@Composable
inline fun <T> rememberMutableStateOf(
    key: Any? = null,
    crossinline init: @DisallowComposableCalls () -> T
): MutableState<T> {
    return remember(key) { mutableStateOf(init()) }
}

/**
 * Stable wrapper for lambda functions to prevent recomposition
 */
@Stable
fun interface StableCallback {
    fun invoke()
}

/**
 * Create stable callback
 */
@Composable
fun rememberStableCallback(callback: () -> Unit): StableCallback {
    return remember { StableCallback(callback) }
}

/**
 * Debounce state updates for search/filter scenarios
 */
@Composable
fun <T> debounce(
    value: T,
    delayMillis: Long = 300L
): T {
    val debouncedValue = remember { mutableStateOf(value) }
    
    LaunchedEffect(value) {
        kotlinx.coroutines.delay(delayMillis)
        debouncedValue.value = value
    }
    
    return debouncedValue.value
}

/**
 * Prevent rapid clicks on buttons
 */
@Composable
fun rememberThrottledClick(
    delayMillis: Long = 500L,
    onClick: () -> Unit
): () -> Unit {
    var lastClickTime by remember { mutableStateOf(0L) }
    
    return remember {
        {
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastClickTime >= delayMillis) {
                lastClickTime = currentTime
                onClick()
            }
        }
    }
}

/**
 * Immutable data class wrapper for stable composition
 */
@Immutable
data class ImmutableList<T>(val items: List<T>)

/**
 * Convert List to ImmutableList for Compose stability
 */
fun <T> List<T>.toImmutableList(): ImmutableList<T> = ImmutableList(this)

/**
 * LazyColumn key function for better performance
 */
inline fun <T> lazyListKey(item: T, crossinline keySelector: (T) -> Any): Any {
    return keySelector(item)
}

/**
 * Conditional modifier for cleaner code
 */
fun androidx.compose.ui.Modifier.conditional(
    condition: Boolean,
    modifier: androidx.compose.ui.Modifier.() -> androidx.compose.ui.Modifier
): androidx.compose.ui.Modifier {
    return if (condition) {
        then(modifier(androidx.compose.ui.Modifier))
    } else {
        this
    }
}

/**
 * Safe navigation helper
 */
fun safeNavigate(action: () -> Unit) {
    try {
        action()
    } catch (e: Exception) {
        // Log error but don't crash
        println("Navigation error: ${e.message}")
    }
}

/**
 * Memory-efficient string formatting
 */
object FormatUtils {
    private val numberFormat = java.text.NumberFormat.getCurrencyInstance(
        java.util.Locale("en", "IN")
    )
    
    fun formatCurrency(amount: Double): String {
        return numberFormat.format(amount)
    }
    
    fun formatNumber(number: Int): String {
        return when {
            number >= 1000000 -> String.format("%.1fM", number / 1000000.0)
            number >= 1000 -> String.format("%.1fK", number / 1000.0)
            else -> number.toString()
        }
    }
    
    private val dateFormat = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
    
    fun formatDate(date: java.util.Date): String {
        return dateFormat.format(date)
    }
    
    fun formatDateTime(date: java.util.Date): String {
        val timeFormat = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
        return timeFormat.format(date)
    }
}

/**
 * Compose stability annotations
 */
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
annotation class Stable

@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
annotation class Immutable
