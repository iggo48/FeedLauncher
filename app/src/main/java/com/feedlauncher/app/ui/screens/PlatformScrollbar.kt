package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/**
 * Whether the current pager page is the visible one. Desktop uses it to decide which list the arrow keys scroll.
 * (Unused on Android.)
 */
internal val LocalPageActive = compositionLocalOf { true }

// Visible scrollbars / keyboard scrolling are desktop features: touch screens do not need them, so these are no-ops on Android.

@Composable
internal fun PlatformVerticalScrollbar(state: LazyListState, modifier: Modifier = Modifier) {
}

@Composable
internal fun PlatformVerticalScrollbar(state: ScrollState, modifier: Modifier = Modifier) {
}

@Composable
internal fun PlatformVerticalScrollbar(state: LazyStaggeredGridState, modifier: Modifier = Modifier) {
}

@Composable
internal fun PlatformVerticalScrollbar(state: LazyGridState, modifier: Modifier = Modifier) {
}
