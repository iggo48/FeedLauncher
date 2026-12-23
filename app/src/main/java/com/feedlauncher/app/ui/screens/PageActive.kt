package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.feedlauncher.app.ui.gamepad.KeyScroll
import kotlinx.coroutines.launch

/**
 * Whether the current pager page is the visible one: decides which list the arrow keys / the gamepad scroll and which
 * gamepad items are selectable.
 */
internal val LocalPageActive = compositionLocalOf { true }

/**
 * Makes this scrollable the target of keyboard scrolling (desktop) and of the gamepad's right stick while its page is
 * on screen.
 */
@Composable
internal fun RegisterKeyScroll(scrollable: ScrollableState, viewportPx: () -> Float) {
    val active = LocalPageActive.current
    val scope = rememberCoroutineScope()
    val viewport by rememberUpdatedState(viewportPx)
    DisposableEffect(scrollable, active) {
        if (!active) return@DisposableEffect onDispose { }
        val entry = KeyScroll.Entry(
            scrollBy = { dy -> scope.launch { scrollable.animateScrollBy(dy) } },
            viewportHeight = { viewport() },
            scrollNow = { dy -> scope.launch { scrollable.scrollBy(dy) } }
        )
        KeyScroll.register(entry)
        onDispose { KeyScroll.unregister(entry) }
    }
}
