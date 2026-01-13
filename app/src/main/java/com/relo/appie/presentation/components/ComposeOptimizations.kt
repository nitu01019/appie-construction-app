package com.relo.appie.presentation.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * COMPOSE OPTIMIZATION UTILITIES - Prevent Unnecessary Recomposition
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * WHY THIS MATTERS:
 * - Compose recomposes entire tree when state changes
 * - Unnecessary recomposition = dropped frames = janky UI
 * - These utilities help isolate state changes
 * 
 * KEY PATTERNS:
 * 1. derivedStateOf: Compute values only when dependencies change
 * 2. remember with keys: Cache expensive computations
 * 3. Stable lambdas: Prevent recomposition from callback changes
 * 4. LazyList optimizations: Efficient scrolling
 * 
 * Backend devs: Use these in list screens and complex UIs
 * ═══════════════════════════════════════════════════════════════════════════════
 */

// ═══════════════════════════════════════════════════════════════════════════════
// DERIVED STATE HELPERS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Remember a derived state that only recomputes when the source changes
 * Use for expensive computations based on state
 * 
 * Usage:
 * ```kotlin
 * val filteredList = rememberDerived(items, filter) {
 *     items.filter { it.matches(filter) }
 * }
 * ```
 */
@Composable
fun <T, R> rememberDerived(
    key1: T,
    calculation: () -> R
): R {
    val derivedState = remember(key1) { derivedStateOf { calculation() } }
    return derivedState.value
}

@Composable
fun <T1, T2, R> rememberDerived(
    key1: T1,
    key2: T2,
    calculation: () -> R
): R {
    val derivedState = remember(key1, key2) { derivedStateOf { calculation() } }
    return derivedState.value
}

@Composable
fun <T1, T2, T3, R> rememberDerived(
    key1: T1,
    key2: T2,
    key3: T3,
    calculation: () -> R
): R {
    val derivedState = remember(key1, key2, key3) { derivedStateOf { calculation() } }
    return derivedState.value
}

// ═══════════════════════════════════════════════════════════════════════════════
// STABLE LAMBDA HELPERS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Remember a stable callback that doesn't cause recomposition
 * 
 * Usage:
 * ```kotlin
 * val onItemClick = rememberStableCallback { item: Worker ->
 *     viewModel.selectWorker(item)
 * }
 * ```
 */
@Composable
fun <T> rememberStableCallback(
    callback: (T) -> Unit
): (T) -> Unit {
    val currentCallback by rememberUpdatedState(callback)
    return remember { { value: T -> currentCallback(value) } }
}

@Composable
fun rememberStableCallback(
    callback: () -> Unit
): () -> Unit {
    val currentCallback by rememberUpdatedState(callback)
    return remember { { currentCallback() } }
}

@Composable
fun <T1, T2> rememberStableCallback2(
    callback: (T1, T2) -> Unit
): (T1, T2) -> Unit {
    val currentCallback by rememberUpdatedState(callback)
    return remember { { v1: T1, v2: T2 -> currentCallback(v1, v2) } }
}

// ═══════════════════════════════════════════════════════════════════════════════
// LAZY LIST OPTIMIZATIONS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Observe scroll position for pagination
 * Only triggers when reaching threshold
 */
@Composable
fun LazyListState.OnReachBottom(
    threshold: Int = 3,
    onLoadMore: () -> Unit
) {
    val shouldLoadMore = remember {
        derivedStateOf {
            val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()
                ?: return@derivedStateOf false
            
            lastVisibleItem.index >= layoutInfo.totalItemsCount - threshold
        }
    }
    
    LaunchedEffect(shouldLoadMore) {
        snapshotFlow { shouldLoadMore.value }
            .distinctUntilChanged()
            .collect { shouldLoad ->
                if (shouldLoad) {
                    onLoadMore()
                }
            }
    }
}

/**
 * Remember scroll position (survives recomposition)
 */
@Composable
fun rememberLazyListStateWithPosition(
    initialFirstVisibleItemIndex: Int = 0,
    initialFirstVisibleItemScrollOffset: Int = 0
): LazyListState {
    return rememberSaveable(saver = LazyListState.Saver) {
        LazyListState(initialFirstVisibleItemIndex, initialFirstVisibleItemScrollOffset)
    }
}

/**
 * Check if list is scrolled
 */
@Composable
fun LazyListState.isScrolled(): Boolean {
    return remember { derivedStateOf { firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > 0 } }.value
}

/**
 * Check if scrolling up or down
 */
@Composable
fun LazyListState.scrollDirection(): ScrollDirection {
    var previousIndex by remember { mutableStateOf(firstVisibleItemIndex) }
    var previousOffset by remember { mutableStateOf(firstVisibleItemScrollOffset) }
    
    return remember {
        derivedStateOf {
            val currentIndex = firstVisibleItemIndex
            val currentOffset = firstVisibleItemScrollOffset
            
            val direction = when {
                currentIndex > previousIndex -> ScrollDirection.DOWN
                currentIndex < previousIndex -> ScrollDirection.UP
                currentOffset > previousOffset -> ScrollDirection.DOWN
                currentOffset < previousOffset -> ScrollDirection.UP
                else -> ScrollDirection.NONE
            }
            
            previousIndex = currentIndex
            previousOffset = currentOffset
            
            direction
        }
    }.value
}

enum class ScrollDirection {
    UP, DOWN, NONE
}

// ═══════════════════════════════════════════════════════════════════════════════
// TIMER OPTIMIZATION (Prevents full recomposition)
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Isolated timer that doesn't cause parent recomposition
 * 
 * Usage:
 * ```kotlin
 * IsolatedTimer(
 *     startTime = checkInTime,
 *     isRunning = isCheckedIn
 * ) { elapsedSeconds ->
 *     Text("${elapsedSeconds}s")
 * }
 * ```
 */
@Composable
fun IsolatedTimer(
    startTime: Long,
    isRunning: Boolean,
    intervalMs: Long = 1000L,
    content: @Composable (elapsedSeconds: Long) -> Unit
) {
    var elapsed by remember { mutableStateOf(0L) }
    
    LaunchedEffect(isRunning, startTime) {
        if (isRunning && startTime > 0) {
            while (true) {
                elapsed = (System.currentTimeMillis() - startTime) / 1000
                kotlinx.coroutines.delay(intervalMs)
            }
        }
    }
    
    // Content is isolated - only this recomposes on timer tick
    content(elapsed)
}

/**
 * Format seconds to HH:MM:SS
 */
fun formatElapsedTime(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    
    return if (hours > 0) {
        String.format("%02d:%02d:%02d", hours, minutes, secs)
    } else {
        String.format("%02d:%02d", minutes, secs)
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// LOADING STATE HELPERS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Show content or skeleton based on loading state
 * Prevents layout shift when content loads
 */
@Composable
fun <T> ContentOrSkeleton(
    data: T?,
    isLoading: Boolean,
    skeleton: @Composable () -> Unit,
    content: @Composable (T) -> Unit
) {
    if (isLoading && data == null) {
        skeleton()
    } else if (data != null) {
        content(data)
    } else {
        skeleton()
    }
}

/**
 * Crossfade between loading and content
 */
@Composable
fun <T> CrossfadeContent(
    data: T?,
    isLoading: Boolean,
    loading: @Composable () -> Unit,
    empty: @Composable () -> Unit = {},
    content: @Composable (T) -> Unit
) {
    androidx.compose.animation.Crossfade(
        targetState = when {
            isLoading -> LoadingState.LOADING
            data == null -> LoadingState.EMPTY
            else -> LoadingState.CONTENT
        },
        label = "contentCrossfade"
    ) { state ->
        when (state) {
            LoadingState.LOADING -> loading()
            LoadingState.EMPTY -> empty()
            LoadingState.CONTENT -> data?.let { content(it) }
        }
    }
}

private enum class LoadingState {
    LOADING, EMPTY, CONTENT
}

// ═══════════════════════════════════════════════════════════════════════════════
// RECOMPOSITION DEBUGGING (Dev only)
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Debug helper to track recomposition count
 * Only use in DEBUG builds
 */
@Composable
fun RecompositionCounter(tag: String) {
    if (com.relo.appie.BuildConfig.DEBUG) {
        val count = remember { mutableStateOf(0) }
        count.value++
        
        SideEffect {
            android.util.Log.d("Recomposition", "$tag: ${count.value}")
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// STABLE DATA WRAPPERS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Wrapper for list data to provide stable identity
 * Prevents recomposition when list reference changes but content is same
 */
@Stable
class StableList<T>(val items: List<T>) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StableList<*>) return false
        return items == other.items
    }
    
    override fun hashCode(): Int = items.hashCode()
}

/**
 * Create stable list wrapper
 */
@Composable
fun <T> rememberStableList(items: List<T>): StableList<T> {
    return remember(items) { StableList(items) }
}
