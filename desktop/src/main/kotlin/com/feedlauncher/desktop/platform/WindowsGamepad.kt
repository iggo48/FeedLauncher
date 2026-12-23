package com.feedlauncher.desktop.platform

import com.feedlauncher.app.ui.gamepad.GamepadController
import com.feedlauncher.app.ui.gamepad.PadButton
import com.sun.jna.Native
import com.sun.jna.Structure
import com.sun.jna.win32.StdCallLibrary
import javax.swing.SwingUtilities

/**
 * Windows gamepad input through XInput (Xbox 360 / One / Series pads and anything that presents itself as one, e.g.
 * through Steam Input or DS4Windows). The first connected pad is polled ~100 times a second and fed to the shared
 * [GamepadController], like the Linux joystick reader does.
 */
internal object WindowsGamepad {
    @Structure.FieldOrder("wButtons", "bLeftTrigger", "bRightTrigger", "sThumbLX", "sThumbLY", "sThumbRX", "sThumbRY")
    open class XInputGamepad : Structure() {
        @JvmField var wButtons: Short = 0
        @JvmField var bLeftTrigger: Byte = 0
        @JvmField var bRightTrigger: Byte = 0
        @JvmField var sThumbLX: Short = 0
        @JvmField var sThumbLY: Short = 0
        @JvmField var sThumbRX: Short = 0
        @JvmField var sThumbRY: Short = 0
    }

    @Structure.FieldOrder("dwPacketNumber", "gamepad")
    open class XInputState : Structure() {
        @JvmField var dwPacketNumber: Int = 0
        @JvmField var gamepad: XInputGamepad = XInputGamepad()
    }

    interface XInput : StdCallLibrary {
        fun XInputGetState(userIndex: Int, state: XInputState): Int
    }

    private const val DPAD_UP = 0x0001
    private const val DPAD_DOWN = 0x0002
    private const val DPAD_LEFT = 0x0004
    private const val DPAD_RIGHT = 0x0008
    private const val START = 0x0010
    private const val BACK = 0x0020
    private const val L3 = 0x0040
    private const val R3 = 0x0080
    private const val LB = 0x0100
    private const val RB = 0x0200
    private const val BTN_A = 0x1000
    private const val BTN_B = 0x2000
    private const val BTN_X = 0x4000
    private const val BTN_Y = 0x8000

    /** Press (not hold) buttons in the order they map to the logical pad buttons. */
    private val buttonMap = listOf(
        BTN_A to PadButton.A, BTN_B to PadButton.B, BTN_X to PadButton.X, BTN_Y to PadButton.Y,
        LB to PadButton.LB, RB to PadButton.RB, BACK to PadButton.SELECT, START to PadButton.START,
        L3 to PadButton.L3, R3 to PadButton.R3
    )

    private const val STICK_DIGITAL = 16000
    private const val STICK_DEADZONE = 0.25f

    private fun load(): XInput? {
        for (dll in listOf("XInput1_4", "XInput1_3", "XInput9_1_0")) {
            try {
                return Native.load(dll, XInput::class.java)
            } catch (_: Throwable) {
            }
        }
        return null
    }

    /** Polls forever (call from a daemon thread). */
    fun run(debug: Boolean) {
        val xinput = load()
        if (xinput == null) {
            if (debug) System.err.println("[pad] XInput is not available")
            return
        }
        val c = GamepadController
        val state = XInputState()
        var previous = 0
        var wasConnected = false
        while (true) {
            Thread.sleep(10)
            val connected = try {
                (0..3).firstOrNull { xinput.XInputGetState(it, state) == 0 }
            } catch (_: Throwable) {
                null
            }
            if (connected == null) {
                if (wasConnected) {
                    c.clearHeldState()
                    previous = 0
                    wasConnected = false
                }
                Thread.sleep(500)
                continue
            }
            if (!wasConnected && debug) System.err.println("[pad] XInput pad $connected connected")
            wasConnected = true
            val g = state.gamepad
            val buttons = g.wButtons.toInt() and 0xFFFF

            val stickX = g.sThumbLX.toInt()
            val stickY = -g.sThumbLY.toInt() // XInput: up is positive, the screen's Y points down
            c.dpadX = if (buttons and DPAD_LEFT != 0) -1 else if (buttons and DPAD_RIGHT != 0) 1 else 0
            c.dpadY = if (buttons and DPAD_UP != 0) -1 else if (buttons and DPAD_DOWN != 0) 1 else 0
            c.stickX = if (stickX > STICK_DIGITAL) 1 else if (stickX < -STICK_DIGITAL) -1 else 0
            c.stickY = if (stickY > STICK_DIGITAL) 1 else if (stickY < -STICK_DIGITAL) -1 else 0
            // right stick: up scrolls up (negative scroll axis = up, like the Linux reader)
            c.setScrollAxis(-g.sThumbRY.toInt() / 32767f, STICK_DEADZONE)

            val pressed = buttons and previous.inv()
            for ((mask, button) in buttonMap) {
                if (pressed and mask != 0) SwingUtilities.invokeLater { c.onButton(button) }
            }
            previous = buttons
        }
    }
}
