package com.reassure.app.ui.state

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** Explicit screen state so loading and failure are never mistaken for empty data. */
data class UiState<T>(
    val data: T,
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val isEmpty: Boolean
        get() = !isLoading && error == null && data is Collection<*> && data.isEmpty()
}

fun <T> Flow<T>.asUiState(initial: T): Flow<UiState<T>> =
    map { UiState(it) }
        .onStart { emit(UiState(initial, isLoading = true)) }
        .catch { emit(UiState(initial, error = it.message ?: "Something went wrong")) }
