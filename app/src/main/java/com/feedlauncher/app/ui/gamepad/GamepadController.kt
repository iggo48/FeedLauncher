package com.feedlauncher.app.ui.gamepad

import kotlin.concurrent.thread
import kotlin.math.abs

/** Logical gamepad buttons (Xbox naming); platform input code translates its own codes to these. */
object PadButton {
    const val A = 0
    const val B = 1
    const val X = 2
    const val Y = 3
    const val LB = 4
    const val RB = 5
    const val SELECT = 6
    const val START = 7
    const val L3 = 9
    const val R3 = 10
}

/** What the gamepad can do inside the app; the platform's main UI registers these. */
object GamepadActions {
    @Volatile var switchTab: (Int) -> Unit = {}
    @Volatile var goHome: () -> Unit = {}
    @Volatile var openSettings: () -> Unit = {}
    @Volatile var toggleFullscreen: () -> Unit = {}
    @Volatile var back: () -> Unit = {}
}

/**
 * Platform independent gamepad behaviour, shared by the desktop (Linux joystick API) and Android (key / motion
 * events). The platform reads its device, reports digital directions and the scroll axis into the fields below and
 * calls [onButton]; this object drives the selection cursor ([GamepadSelection]), scrolling and the app actions.
 *
 * Mapping (Xbox layout):
 *  - D-pad: select the main items (articles, episodes, boards, recipes, games); on screens without such items
 *    (Home, Settings, dialogs) it moves the focus between buttons
 *  - A: open the selected item   X / Y: extra actions of the selected item (shown in the legend)   B: back
 *  - left stick: move the focus between buttons and controls, A presses the focused one
 *  - right stick: scroll
 *  - LB / RB: previous / next tab    Start: settings    Select: Home
 *  - L3 (left stick click): fullscreen (desktop)    R3 (right stick click): hide / show the button hints
 */
object GamepadController {
    // Digital direction state (-1, 0, 1): d-pad selects items, left stick moves button focus. Set by the platform.
    @Volatile var dpadX = 0
    @Volatile var dpadY = 0
    @Volatile var stickX = 0
    @Volatile var stickY = 0
    @Volatile var scrollAxis = 0f

    /** Runs a block on the UI thread. */
    @Volatile var postToUi: (() -> Unit) -> Unit = { it() }

    /** Moves keyboard-like focus between buttons (desktop: Tab / Shift+Tab, Android: D-pad key events). */
    @Volatile var focusStep: (PadDirection) -> Unit = {}

    /** Presses the focused control (Enter / D-pad centre). */
    @Volatile var pressConfirm: () -> Unit = {}

    @Volatile var debug = false

    /** Desktop: false while the window is not the active one (minimized / another app in front), so a game keeps its pad. */
    @Volatile var inputAllowed: () -> Boolean = { true }

    private const val SCROLL_PX_PER_TICK = 36f
    @Volatile private var started = false

    fun clearHeldState() {
        dpadX = 0; dpadY = 0; stickX = 0; stickY = 0; scrollAxis = 0f
    }

    /** Starts the auto-repeat / analog scrolling loop (once). */
    fun start() {
        if (started) return
        started = true
        thread(name = "gamepad-repeat", isDaemon = true) { repeatLoop() }
    }

    private fun direction(x: Int, y: Int): PadDirection? = when {
        y < 0 -> PadDirection.Up
        y > 0 -> PadDirection.Down
        x < 0 -> PadDirection.Left
        x > 0 -> PadDirection.Right
        else -> null
    }

    /** Auto-repeat for held directions and continuous scrolling with the right stick. */
    private fun repeatLoop() {
        var lastDpad: PadDirection? = null
        var lastStick: PadDirection? = null
        var nextDpadAt = 0L
        var nextStickAt = 0L
        while (true) {
            Thread.sleep(30)
            val now = System.currentTimeMillis()

            val dpad = direction(dpadX, dpadY)
            if (dpad == null) {
                lastDpad = null
            } else if (dpad != lastDpad || now >= nextDpadAt) {
                nextDpadAt = now + if (dpad != lastDpad) 380 else 120
                lastDpad = dpad
                postToUi { onDpad(dpad) }
            }

            val stick = direction(stickX, stickY)
            if (stick == null) {
                lastStick = null
            } else if (stick != lastStick || now >= nextStickAt) {
                nextStickAt = now + if (stick != lastStick) 380 else 130
                lastStick = stick
                postToUi { onStick(stick) }
            }

            val scroll = scrollAxis
            if (scroll != 0f) postToUi { if (!inputAllowed()) return@postToUi; GamepadSelection.touch(); KeyScroll.scrollNow(scroll * SCROLL_PX_PER_TICK) }
        }
    }

    /** D-pad: moves the item selection; on screens without selectable items it moves the button focus instead. */
    fun onDpad(dir: PadDirection) {
        if (!inputAllowed()) return
        GamepadSelection.touch()
        if (GamepadSelection.legendPinned) return
        if (debug) System.err.println("[pad] dpad $dir")
        if (!GamepadSelection.move(dir)) focusStep(dir)
    }

    /** Left stick: moves the focus between buttons and controls (the item ring is hidden meanwhile). */
    fun onStick(dir: PadDirection) {
        if (!inputAllowed()) return
        GamepadSelection.touch()
        if (GamepadSelection.legendPinned) return
        if (debug) System.err.println("[pad] stick $dir")
        GamepadSelection.itemsMode = false
        focusStep(dir)
    }

    /** A button press (a [PadButton] id). Call on the UI thread. */
    fun onButton(button: Int) {
        if (!inputAllowed()) return
        if (debug) System.err.println("[pad] button $button")
        GamepadSelection.touch()
        if (GamepadSelection.legendPinned) {
            // legend open: B / R3 / Start close it, everything else is ignored
            if (button == PadButton.B || button == PadButton.R3 || button == PadButton.START) {
                GamepadSelection.legendPinned = false
            }
            return
        }
        when (button) {
            PadButton.A -> if (!GamepadSelection.activate()) pressConfirm()
            PadButton.B -> GamepadActions.back()
            PadButton.X -> GamepadSelection.runX()
            PadButton.Y -> GamepadSelection.runY()
            PadButton.LB -> { GamepadSelection.clear(); GamepadActions.switchTab(-1) }
            PadButton.RB -> { GamepadSelection.clear(); GamepadActions.switchTab(1) }
            PadButton.SELECT -> { GamepadSelection.clear(); GamepadActions.goHome() }
            PadButton.START -> GamepadActions.openSettings()
            PadButton.L3 -> GamepadActions.toggleFullscreen()
            PadButton.R3 -> GamepadSelection.hintsHidden = !GamepadSelection.hintsHidden
        }
    }

    /** Right stick value -> scroll axis with a dead zone. */
    fun setScrollAxis(value: Float, deadZone: Float = 0.25f) {
        scrollAxis = if (abs(value) < deadZone) 0f else value
    }
}
