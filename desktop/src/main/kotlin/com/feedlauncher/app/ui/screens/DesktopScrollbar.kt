package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.v2.ScrollbarAdapter
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.key.Key
import com.feedlauncher.desktop.platform.KeyScroll
import kotlinx.coroutines.launch
import kotlin.math.ceil

internal val LocalPageActive = compositionLocalOf { true }

/** Draws the scrollbar and makes this scrollable the target of Up/Down/PageUp/PageDown while it is on top. */
@Composable
private fun ScrollbarWithKeyboard(
    scrollable: ScrollableState,
    adapter: ScrollbarAdapter,
    viewportPx: () -> Float,
    modifier: Modifier
) {
    val color = MaterialTheme.colorScheme.onSurface
    VerticalScrollbar(
        adapter = adapter,
        modifier = modifier,
        style = LocalScrollbarStyle.current.copy(
            minimalHeight = 40.dp,
            thickness = 10.dp,
            shape = RoundedCornerShape(5.dp),
            hoverDurationMillis = 400,
            unhoverColor = color.copy(alpha = 0.35f),
            hoverColor = color.copy(alpha = 0.7f)
        )
    )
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

@Composable
internal fun PlatformVerticalScrollbar(state: LazyListState, modifier: Modifier = Modifier) {
    ScrollbarWithKeyboard(
        scrollable = state,
        adapter = rememberScrollbarAdapter(state),
        viewportPx = { state.layoutInfo.viewportSize.height.toFloat() },
        modifier = modifier
    )
}

@Composable
internal fun PlatformVerticalScrollbar(state: ScrollState, modifier: Modifier = Modifier) {
    ScrollbarWithKeyboard(
        scrollable = state,
        adapter = rememberScrollbarAdapter(state),
        viewportPx = { state.viewportSize.toFloat() },
        modifier = modifier
    )
}

@Composable
internal fun PlatformVerticalScrollbar(state: LazyGridState, modifier: Modifier = Modifier) {
    ScrollbarWithKeyboard(
        scrollable = state,
        adapter = rememberScrollbarAdapter(state),
        viewportPx = { state.layoutInfo.viewportSize.height.toFloat() },
        modifier = modifier
    )
}

@Composable
internal fun PlatformVerticalScrollbar(state: LazyStaggeredGridState, modifier: Modifier = Modifier) {
    val adapter = remember(state) { StaggeredGridScrollbarAdapter(state) }
    ScrollbarWithKeyboard(
        scrollable = state,
        adapter = adapter,
        viewportPx = { state.layoutInfo.viewportSize.height.toFloat() },
        modifier = modifier
    )
}

/** Scrollbar adapter for staggered grids (Compose ships none): estimates the content height from visible items. */
private class StaggeredGridScrollbarAdapter(private val state: LazyStaggeredGridState) : ScrollbarAdapter {
    private fun lanes(): Int {
        val xs = state.layoutInfo.visibleItemsInfo.map { it.offset.x }.distinct().size
        return xs.coerceAtLeast(1)
    }

    private fun avgItemHeight(): Double {
        val items = state.layoutInfo.visibleItemsInfo
        if (items.isEmpty()) return 1.0
        return items.map { it.size.height }.average().coerceAtLeast(1.0)
    }

    override val scrollOffset: Double
        get() = (state.firstVisibleItemIndex / lanes()) * avgItemHeight() + state.firstVisibleItemScrollOffset

    override val viewportSize: Double
        get() = state.layoutInfo.viewportSize.height.toDouble()

    override val contentSize: Double
        get() {
            val rows = ceil(state.layoutInfo.totalItemsCount / lanes().toDouble())
            return (rows * avgItemHeight()).coerceAtLeast(viewportSize)
        }

    override suspend fun scrollTo(scrollOffset: Double) {
        val avg = avgItemHeight()
        val row = (scrollOffset / avg).toInt().coerceAtLeast(0)
        state.scrollToItem((row * lanes()).coerceAtMost((state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)), (scrollOffset % avg).toInt())
    }
}
