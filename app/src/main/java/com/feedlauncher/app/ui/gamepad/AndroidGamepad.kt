package com.feedlauncher.app.ui.gamepad

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs

/**
 * Android side of the gamepad support: translates the pad's key events (buttons, D-pad) and motion events (sticks,
 * hat) into the shared [GamepadController] input. Call [onKeyEvent] / [onMotionEvent] from the activity's
 * dispatchKeyEvent / dispatchGenericMotionEvent; they return true when the event belongs to a pad and was consumed.
 */
object AndroidGamepad {
    private const val DEADZONE = 0.25f
    private const val DIGITAL = 0.55f

    private val main = Handler(Looper.getMainLooper())
    private var activity: Activity? = null

    /** Key events we inject ourselves (focus moves) must not be treated as pad input again. */
    private var injecting = false

    fun install(activity: Activity) {
        this.activity = activity
        GamepadController.postToUi = { block -> main.post(block) }
        GamepadController.focusStep = { dir ->
            val code = when (dir) {
                PadDirection.Up -> KeyEvent.KEYCODE_DPAD_UP
                PadDirection.Down -> KeyEvent.KEYCODE_DPAD_DOWN
                PadDirection.Left -> KeyEvent.KEYCODE_DPAD_LEFT
                PadDirection.Right -> KeyEvent.KEYCODE_DPAD_RIGHT
            }
            inject(code)
        }
        GamepadController.pressConfirm = { inject(KeyEvent.KEYCODE_DPAD_CENTER) }
        GamepadController.start()
    }

    fun uninstall(activity: Activity) {
        if (this.activity === activity) this.activity = null
        GamepadController.clearHeldState()
    }

    /** Programmatic key press (down + up) delivered to the focused view, bypassing the pad filter. */
    private fun inject(code: Int) {
        val a = activity ?: return
        val now = android.os.SystemClock.uptimeMillis()
        injecting = true
        try {
            a.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
            a.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
        } finally {
            injecting = false
        }
    }

    private fun isPadSource(source: Int): Boolean =
        source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK

    private fun isPadButton(code: Int): Boolean = code in KeyEvent.KEYCODE_BUTTON_A..KeyEvent.KEYCODE_BUTTON_MODE

    /** True for keys that belong to a pad: its face / shoulder buttons, or D-pad keys coming from a pad source. */
    private fun belongsToPad(event: KeyEvent): Boolean {
        if (injecting) return false
        return isPadButton(event.keyCode) ||
            (event.keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER && isPadSource(event.source))
    }

    private fun logical(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_BUTTON_A -> PadButton.A
        KeyEvent.KEYCODE_BUTTON_B -> PadButton.B
        KeyEvent.KEYCODE_BUTTON_X -> PadButton.X
        KeyEvent.KEYCODE_BUTTON_Y -> PadButton.Y
        KeyEvent.KEYCODE_BUTTON_L1 -> PadButton.LB
        KeyEvent.KEYCODE_BUTTON_R1 -> PadButton.RB
        KeyEvent.KEYCODE_BUTTON_SELECT -> PadButton.SELECT
        KeyEvent.KEYCODE_BUTTON_START -> PadButton.START
        KeyEvent.KEYCODE_BUTTON_THUMBL -> PadButton.L3
        KeyEvent.KEYCODE_BUTTON_THUMBR -> PadButton.R3
        KeyEvent.KEYCODE_DPAD_CENTER -> PadButton.A
        else -> -1
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        if (!belongsToPad(event)) return false
        val down = event.action == KeyEvent.ACTION_DOWN
        val c = GamepadController
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> c.dpadY = if (down) -1 else if (c.dpadY < 0) 0 else c.dpadY
            KeyEvent.KEYCODE_DPAD_DOWN -> c.dpadY = if (down) 1 else if (c.dpadY > 0) 0 else c.dpadY
            KeyEvent.KEYCODE_DPAD_LEFT -> c.dpadX = if (down) -1 else if (c.dpadX < 0) 0 else c.dpadX
            KeyEvent.KEYCODE_DPAD_RIGHT -> c.dpadX = if (down) 1 else if (c.dpadX > 0) 0 else c.dpadX
            else -> {
                val button = logical(event.keyCode)
                if (down && event.repeatCount == 0 && button >= 0) main.post { c.onButton(button) }
            }
        }
        return true
    }

    private fun axis(event: MotionEvent, axis: Int): Float {
        val v = event.getAxisValue(axis)
        return if (abs(v) < DEADZONE) 0f else v
    }

    private fun digital(v: Float): Int = when {
        v > DIGITAL -> 1
        v < -DIGITAL -> -1
        else -> 0
    }

    fun onMotionEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_MOVE || !isPadSource(event.source)) return false
        val c = GamepadController
        // Hat switch (D-pad reported as an axis) drives the item selection like the D-pad keys
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        if (hatX != 0f || hatY != 0f || hatSeen) {
            hatSeen = hatX != 0f || hatY != 0f
            c.dpadX = digital(hatX)
            c.dpadY = digital(hatY)
        }
        // Left stick moves the focus between controls
        c.stickX = digital(axis(event, MotionEvent.AXIS_X))
        c.stickY = digital(axis(event, MotionEvent.AXIS_Y))
        // Right stick scrolls. Pads whose triggers are proper trigger axes (Xbox, PlayStation through Android's key
        // layouts) report the stick as Z / RZ, pads with triggers on Z / RZ report it as RX / RY.
        val ranges = event.device?.motionRanges.orEmpty().map { it.axis }
        val triggersSeparate = MotionEvent.AXIS_LTRIGGER in ranges || MotionEvent.AXIS_BRAKE in ranges
        val rightYAxis = when {
            triggersSeparate && MotionEvent.AXIS_RZ in ranges -> MotionEvent.AXIS_RZ
            MotionEvent.AXIS_RY in ranges -> MotionEvent.AXIS_RY
            else -> MotionEvent.AXIS_RZ
        }
        val ry = event.getAxisValue(rightYAxis)
        c.setScrollAxis(ry, DEADZONE)
        return true
    }

    private var hatSeen = false
}
