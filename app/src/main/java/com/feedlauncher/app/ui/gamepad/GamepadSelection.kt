package com.feedlauncher.app.ui.gamepad

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.feedlauncher.app.ui.screens.GamepadAction
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs

/** A main item (article, episode, board, tile...) the D-pad can select; created by Modifier.gamepadItem. */
class PadItem {
    var id: Any = this
    @Volatile var bounds: Rect = Rect.Zero
    var a: GamepadAction? = null
    var x: GamepadAction? = null
    var y: GamepadAction? = null
}

enum class PadDirection { Up, Down, Left, Right }

/**
 * Selection cursor for the gamepad. Visible main items register themselves (only on the page that is currently
 * shown); the D-pad moves a highlighted selection between them spatially, A / X / Y run the actions the selected
 * item offers. When nothing is registered (Home, Settings, reader, dialogs...) the pad falls back to keyboard
 * style focus navigation, see GamepadInput. All mutation happens on the UI thread.
 */
object GamepadSelection {
    private val items = CopyOnWriteArrayList<PadItem>()

    /** The selected item; null if nothing is selected (or it scrolled away / its page was left). */
    var selected by mutableStateOf<PadItem?>(null)
        private set

    /** True while the D-pad drives selection (ring visible); false while the left stick drives button focus. */
    var itemsMode by mutableStateOf(false)

    /** False while an overlay (settings, reader, dialogs) covers the main screen. */
    var enabled by mutableStateOf(true)

    /** Time of the latest pad input; the controls strip is shown for a few seconds after it. */
    var inputStamp by mutableStateOf(0L)
        private set

    /** Full controls legend pinned on screen (no longer opened by the pad). */
    var legendPinned by mutableStateOf(false)

    /** The controls strip is hidden (toggled with R3). */
    var hintsHidden by mutableStateOf(false)

    @Volatile var viewport: IntSize = IntSize.Zero

    fun touch() {
        inputStamp = System.nanoTime()
    }

    fun register(item: PadItem) {
        if (!items.contains(item)) items.add(item)
    }

    fun unregister(item: PadItem) {
        items.remove(item)
        if (selected === item) selected = null
    }

    val hasItems: Boolean get() = enabled && items.isNotEmpty()

    fun clear() {
        selected = null
    }

    private val margin: Float get() = viewport.height * 0.12f

    private fun visibleItems(): List<PadItem> {
        val vt = margin
        val vb = viewport.height - margin
        return items.filter { it.bounds.width > 1f && it.bounds.height > 1f && it.bounds.center.y in vt..vb }
    }

    private fun selectFirstVisible(): Boolean {
        val first = visibleItems().minWithOrNull(compareBy({ (it.bounds.top / 40f).toInt() }, { it.bounds.left }))
            ?: items.filter { it.bounds.width > 1f }.minByOrNull { abs(it.bounds.top - margin) }
            ?: return false
        selected = first
        ensureVisible(first)
        return true
    }

    /** D-pad press. Returns false when there is nothing to select (caller falls back to focus navigation). */
    fun move(dir: PadDirection): Boolean {
        if (!hasItems) return false
        itemsMode = true
        val cur = selected
        if (cur == null || !items.contains(cur)) return selectFirstVisible()

        val c = cur.bounds.center
        var best: PadItem? = null
        var bestScore = Float.MAX_VALUE
        for (cand in items) {
            if (cand === cur || cand.bounds.width <= 1f) continue
            val cc = cand.bounds.center
            val dx = cc.x - c.x
            val dy = cc.y - c.y
            val score = when (dir) {
                PadDirection.Down -> if (dy > 8f) dy + 3f * abs(dx) else continue
                PadDirection.Up -> if (dy < -8f) -dy + 3f * abs(dx) else continue
                PadDirection.Right -> if (dx > 8f) dx + 3f * abs(dy) else continue
                PadDirection.Left -> if (dx < -8f) -dx + 3f * abs(dy) else continue
            }
            if (score < bestScore) {
                bestScore = score
                best = cand
            }
        }
        if (GamepadController.debug) {
            System.err.println("[pad] move $dir from ${cur.id} @${cur.bounds} -> ${best?.id} @${best?.bounds}; items=" +
                items.joinToString { "${it.id}@${it.bounds.left.toInt()},${it.bounds.top.toInt()}" } + " viewport=$viewport")
        }
        if (best != null) {
            selected = best
            ensureVisible(best)
        } else if ((dir == PadDirection.Left || dir == PadDirection.Right) && sideScroll != null) {
            // A horizontal lazy row (console chips) may have more items off-screen: let it scroll them in.
            sideScroll?.invoke(dir == PadDirection.Right)
        } else if (dir == PadDirection.Down || dir == PadDirection.Up) {
            // Nothing composed further that way yet (lazy list): scroll to bring more items in.
            val step = viewport.height * 0.35f
            KeyScroll.scrollNow(if (dir == PadDirection.Down) step else -step)
        }
        return true
    }

    /** Set by a screen with a horizontal lazy row of pad items; called with true=right when nothing further is composed. */
    var sideScroll: ((Boolean) -> Unit)? = null

    private fun ensureVisible(item: PadItem) {
        val vt = margin
        val vb = viewport.height - margin
        val r = item.bounds
        val delta = when {
            r.top < vt -> r.top - vt
            r.bottom > vb -> minOf(r.bottom - vb, r.top - vt)
            else -> 0f
        }
        if (delta != 0f) KeyScroll.scrollNow(delta)
    }

    /** A pressed: activates the selected item. Returns false if there is none (caller presses Enter instead). */
    fun activate(): Boolean = run(selected?.a)

    fun runX(): Boolean = run(selected?.x)

    fun runY(): Boolean = run(selected?.y)

    private fun run(action: GamepadAction?): Boolean {
        if (!enabled || !itemsMode) return false
        val act = action ?: return selected != null
        act.run()
        return true
    }
}
