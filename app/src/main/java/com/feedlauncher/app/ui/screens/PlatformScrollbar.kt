package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Visible scrollbar for long lists. Touch screens do not need one, so this is a no-op on Android. */
@Composable
internal fun PlatformVerticalScrollbar(state: LazyListState, modifier: Modifier = Modifier) {
}
