package com.feedlauncher.desktop.platform

import androidx.compose.ui.input.key.Key
import java.util.concurrent.CopyOnWriteArrayList

/** Keyboard scrolling: Up/Down/PageUp/PageDown scroll the most recently shown scrollable. */
object KeyScroll {
    class Entry(val scrollBy: (Float) -> Unit, val viewportHeight: () -> Float)

    private val entries = CopyOnWriteArrayList<Entry>()

    fun register(e: Entry) { entries.add(e) }
    fun unregister(e: Entry) { entries.remove(e) }

    private const val LINE_PX = 90f

    /** Returns true if the key was handled. */
    fun onKey(key: Key): Boolean {
        val target = entries.lastOrNull() ?: return false
        val page = (target.viewportHeight() * 0.9f).coerceAtLeast(LINE_PX)
        val dy = when (key) {
            Key.DirectionDown -> LINE_PX
            Key.DirectionUp -> -LINE_PX
            Key.PageDown -> page
            Key.PageUp -> -page
            else -> return false
        }
        target.scrollBy(dy)
        return true
    }
}
