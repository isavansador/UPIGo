package com.upigo.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>

    data class Empty(
        val title: String,
        val message: String,
        val ctaLabel: String? = null,
        val onCta: (() -> Unit)? = null
    ) : UiState<Nothing>

    data class Error(
        val message: String,
        val onRetry: (() -> Unit)? = null
    ) : UiState<Nothing>

    data class Content<out T>(val data: T) : UiState<T>
}

@Composable
fun <T> StateScaffold(
    state: UiState<T>,
    modifier: Modifier = Modifier,
    loadingContent: @Composable () -> Unit = { DefaultShimmerSkeleton() },
    emptyIcon: ImageVector = Icons.Outlined.Inbox,
    onEmptyCtaOverride: (() -> Unit)? = null,
    onErrorRetryOverride: (() -> Unit)? = null,
    content: @Composable (T) -> Unit
) {
    when (state) {
        is UiState.Loading -> loadingContent()
        is UiState.Empty -> EmptyStateView(
            title = state.title,
            message = state.message,
            modifier = modifier,
            icon = emptyIcon,
            ctaLabel = state.ctaLabel,
            onCta = onEmptyCtaOverride ?: state.onCta
        )
        is UiState.Error -> ErrorStateView(
            message = state.message,
            modifier = modifier,
            onRetry = onErrorRetryOverride ?: state.onRetry
        )
        is UiState.Content -> content(state.data)
    }
}
