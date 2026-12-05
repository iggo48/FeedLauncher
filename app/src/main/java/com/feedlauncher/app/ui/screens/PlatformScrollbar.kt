package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// Visible scrollbars are a desktop feature (touch screens do not need them). On Android these only make the list the
// scroll target of the gamepad's right stick while its page is on screen.

@Composable
internal fun PlatformVerticalScrollbar(state: LazyListState, modifier: Modifier = Modifier) {
    RegisterKeyScroll(state) { state.layoutInfo.viewportSize.height.toFloat() }
}

@Composable
internal fun PlatformVerticalScrollbar(state: ScrollState, modifier: Modifier = Modifier) {
    RegisterKeyScroll(state) { state.viewportSize.toFloat() }
}

@Composable
internal fun PlatformVerticalScrollbar(state: LazyStaggeredGridState, modifier: Modifier = Modifier) {
    RegisterKeyScroll(state) { state.layoutInfo.viewportSize.height.toFloat() }
}

@Composable
internal fun PlatformVerticalScrollbar(state: LazyGridState, modifier: Modifier = Modifier) {
    RegisterKeyScroll(state) { state.layoutInfo.viewportSize.height.toFloat() }
}
