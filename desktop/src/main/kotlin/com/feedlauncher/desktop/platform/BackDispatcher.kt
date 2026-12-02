package com.feedlauncher.desktop.platform

import java.util.concurrent.CopyOnWriteArrayList

object BackDispatcher {
    class Entry {
        @Volatile var enabled: Boolean = true
        @Volatile var action: () -> Unit = {}
    }

    private val entries = CopyOnWriteArrayList<Entry>()

    fun register(e: Entry) { entries.add(e) }
    fun unregister(e: Entry) { entries.remove(e) }

    /** Runs the most recently composed enabled handler. Returns true if one handled the event. */
    fun dispatch(): Boolean {
        val target = entries.lastOrNull { it.enabled } ?: return false
        target.action()
        return true
    }
}
