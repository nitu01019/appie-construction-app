@file:OptIn(kotlinx.coroutines.FlowPreview::class)
@file:Suppress("UNUSED_VARIABLE", "RedundantExplicitType", "RedundantNullableReturnType")
package com.relo.appie.util

import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * DEBOUNCE UTILITIES - Prevent Excessive API Calls
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * WHY DEBOUNCING:
 * - Prevents rapid-fire API calls during typing/scrolling
 * - Reduces server load and Firestore costs
 * - Better UX with smoother interactions
 * 
 * COMPONENTS:
 * - debounce(): Flow operator for StateFlow/SharedFlow
 * - Debouncer: Class-based debouncer for ViewModels
 * - rememberDebounced: Compose state with debouncing
 * - throttle(): Rate limiting for scroll events
 * 
 * TYPICAL DELAYS:
 * - Search/Filter: 300-500ms
 * - Auto-save: 1000ms
 * - Scroll pagination: 200ms
 * 
 * Backend devs: Use these to prevent API spam from UI interactions
 * ═══════════════════════════════════════════════════════════════════════════════
 */

// ═══════════════════════════════════════════════════════════════════════════════
// FLOW OPERATORS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Debounce operator for Flow
 * Only emits after the specified delay with no new values
 * 
 * @param delayMs Debounce delay in milliseconds
 */
@Suppress("UNUSED")
fun <T> Flow<T>.debounceCustom(delayMs: Long): Flow<T> = channelFlow {
    var job: Job? = null
    
    collect { value ->
        job?.cancel()
        job = launch {
            delay(delayMs)
            send(value)
        }
    }
}

/**
 * Throttle operator for Flow
 * Emits at most once per specified interval
 * 
 * @param intervalMs Minimum interval between emissions
 */
fun <T> Flow<T>.throttle(intervalMs: Long): Flow<T> = flow {
    var lastEmissionTime = 0L
    
    collect { value ->
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastEmissionTime >= intervalMs) {
            lastEmissionTime = currentTime
            emit(value)
        }
    }
}

/**
 * Debounce with leading edge
 * Emits immediately, then debounces subsequent values
 */
@Suppress("VARIABLE_WITH_REDUNDANT_INITIALIZER")
fun <T> Flow<T>.debounceLeading(delayMs: Long): Flow<T> = flow {
    var lastEmissionTime = 0L
    var pendingValue: T? = null
    var job: Job? = null
    
    collect { value ->
        val currentTime = System.currentTimeMillis()
        
        if (currentTime - lastEmissionTime >= delayMs) {
            // Emit immediately (leading edge)
            lastEmissionTime = currentTime
            emit(value)
        } else {
            // Debounce subsequent values
            pendingValue = value
            job?.cancel()
            job = CoroutineScope(Dispatchers.Default).launch {
                delay(delayMs - (currentTime - lastEmissionTime))
                pendingValue?.let {
                    lastEmissionTime = System.currentTimeMillis()
                    emit(it)
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// CLASS-BASED DEBOUNCER (For ViewModels)
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Debouncer class for use in ViewModels
 * 
 * Usage:
 * ```kotlin
 * private val searchDebouncer = Debouncer(300L)
 * 
 * fun onSearchTextChanged(query: String) {
 *     searchDebouncer.debounce(viewModelScope) {
 *         performSearch(query)
 *     }
 * }
 * ```
 */
class Debouncer(private val delayMs: Long) {
    private var job: Job? = null
    
    /**
     * Debounce the action
     * Cancels previous pending action and schedules new one
     */
    fun debounce(scope: CoroutineScope, action: suspend () -> Unit) {
        job?.cancel()
        job = scope.launch {
            delay(delayMs)
            action()
        }
    }
    
    /**
     * Cancel any pending action
     */
    fun cancel() {
        job?.cancel()
        job = null
    }
    
    /**
     * Check if action is pending
     */
    fun isPending(): Boolean = job?.isActive == true
}

/**
 * Throttler class for rate limiting
 */
class Throttler(private val intervalMs: Long) {
    private var lastExecutionTime = 0L
    
    /**
     * Execute action if interval has passed
     * Returns true if action was executed
     */
    fun tryExecute(action: () -> Unit): Boolean {
        val currentTime = System.currentTimeMillis()
        return if (currentTime - lastExecutionTime >= intervalMs) {
            lastExecutionTime = currentTime
            action()
            true
        } else {
            false
        }
    }
    
    /**
     * Suspend version
     */
    suspend fun tryExecuteSuspend(action: suspend () -> Unit): Boolean {
        val currentTime = System.currentTimeMillis()
        return if (currentTime - lastExecutionTime >= intervalMs) {
            lastExecutionTime = currentTime
            action()
            true
        } else {
            false
        }
    }
    
    /**
     * Reset throttle timer
     */
    fun reset() {
        lastExecutionTime = 0L
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// COMPOSE INTEGRATION
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Remember a debounced state value
 * 
 * Usage:
 * ```kotlin
 * var searchText by remember { mutableStateOf("") }
 * val debouncedSearch = rememberDebounced(searchText, 300L)
 * 
 * LaunchedEffect(debouncedSearch) {
 *     performSearch(debouncedSearch)
 * }
 * ```
 */
@Composable
fun <T> rememberDebounced(
    value: T,
    delayMs: Long = 300L
): T {
    var debouncedValue by remember { mutableStateOf(value) }
    
    LaunchedEffect(value) {
        delay(delayMs)
        debouncedValue = value
    }
    
    return debouncedValue
}

/**
 * Remember a throttled callback
 * 
 * Usage:
 * ```kotlin
 * val throttledScroll = rememberThrottled(200L) { offset ->
 *     loadMoreItems(offset)
 * }
 * ```
 */
@Composable
fun <T> rememberThrottled(
    intervalMs: Long = 200L,
    action: (T) -> Unit
): (T) -> Unit {
    val throttler = remember { Throttler(intervalMs) }
    
    return remember(action) {
        { value: T ->
            throttler.tryExecute { action(value) }
        }
    }
}

/**
 * Debounced text field value
 * Returns pair of (immediate value, debounced value)
 */
@Composable
fun rememberDebouncedTextState(
    initialValue: String = "",
    delayMs: Long = 300L
): Pair<MutableState<String>, String> {
    val immediateState = remember { mutableStateOf(initialValue) }
    val debouncedValue = rememberDebounced(immediateState.value, delayMs)
    
    return immediateState to debouncedValue
}

// ═══════════════════════════════════════════════════════════════════════════════
// COMMON DEBOUNCE CONFIGURATIONS
// ═══════════════════════════════════════════════════════════════════════════════

object DebounceConfig {
    const val SEARCH_DELAY = 300L
    const val FILTER_DELAY = 200L
    const val AUTO_SAVE_DELAY = 1000L
    const val SCROLL_THROTTLE = 200L
    const val BUTTON_THROTTLE = 500L
    const val INPUT_VALIDATION_DELAY = 400L
}

// ═══════════════════════════════════════════════════════════════════════════════
// EXTENSION FUNCTIONS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * StateFlow with debouncing
 */
fun <T> StateFlow<T>.debounced(
    scope: CoroutineScope,
    delayMs: Long
): StateFlow<T> {
    return this
        .debounce(delayMs)
        .stateIn(scope, SharingStarted.Lazily, value)
}

/**
 * MutableStateFlow with debounced updates
 */
class DebouncedMutableStateFlow<T>(
    initialValue: T,
    private val delayMs: Long,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(initialValue)
    val state: StateFlow<T> = _state.asStateFlow()
    
    private var updateJob: Job? = null
    
    fun update(value: T) {
        updateJob?.cancel()
        updateJob = scope.launch {
            delay(delayMs)
            _state.value = value
        }
    }
    
    fun updateImmediate(value: T) {
        updateJob?.cancel()
        _state.value = value
    }
    
    val value: T get() = _state.value
}
