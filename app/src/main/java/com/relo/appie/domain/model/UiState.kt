package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable

/**
 * Generic UI State wrapper for all screens
 * Follows RULE #1.5: State Management
 * @Immutable - Compose stability optimization for state wrappers
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@Immutable
sealed class UiState<out T> {
    object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
    object Empty : UiState<Nothing>()
}

/**
 * Extension function to handle UI states in Composables
 */
inline fun <T> UiState<T>.onSuccess(action: (T) -> Unit): UiState<T> {
    if (this is UiState.Success) {
        action(data)
    }
    return this
}

inline fun <T> UiState<T>.onError(action: (String) -> Unit): UiState<T> {
    if (this is UiState.Error) {
        action(message)
    }
    return this
}

inline fun <T> UiState<T>.onLoading(action: () -> Unit): UiState<T> {
    if (this is UiState.Loading) {
        action()
    }
    return this
}
