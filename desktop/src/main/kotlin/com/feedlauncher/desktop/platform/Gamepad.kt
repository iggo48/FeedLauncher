package com.feedlauncher.desktop.platform

import com.feedlauncher.app.ui.gamepad.GamepadController
import com.feedlauncher.app.ui.gamepad.PadDirection
import java.awt.Robot
import java.awt.event.KeyEvent
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import javax.swing.SwingUtilities
import kotlin.concurrent.thread

/**
 * Gamepad support through the Linux joystick API (/dev/input/js*), no extra libraries. Reads the device and hands
 * buttons / sticks to the shared GamepadController (see there for the mapping).
 *
 * Set FEEDLAUNCHER_JOYSTICK_DEVICE to use a specific device file, FEEDLAUNCHER_PAD_LAYOUT=xbox|ps to force a layout.
 */
object GamepadInput {
    private const val TYPE_BUTTON = 0x01
    private const val TYPE_AXIS = 0x02
    private const val TYPE_INIT = 0x80

    /** Controls of the pad that is currently read (detected from the kernel, see PadLayout). */
    @Volatile private var layout: PadLayout = PadLayout.xbox()

    private const val DIGITAL_THRESHOLD = 16000
    private const val STICK_DEADZONE = 0.25f

    @Volatile private var started = false

    fun start() {
        if (started) return
        started = true
        GamepadController.debug = debug
        // only while one of our windows is the active one (not when minimized or a game is in front)
        GamepadController.inputAllowed = { java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow != null }
        GamepadController.postToUi = { block -> SwingUtilities.invokeLater(block) }
        // Compose's programmatic focus search proved unreliable here, so the pad presses the real keys
        GamepadController.focusStep = { dir ->
            val forward = dir == PadDirection.Down || dir == PadDirection.Right
            pressKey(KeyEvent.VK_TAB, shift = !forward)
        }
        GamepadController.pressConfirm = { pressKey(KeyEvent.VK_ENTER) }
        GamepadController.start()
        if (Os.isWindows) {
            thread(name = "gamepad-xinput", isDaemon = true) { WindowsGamepad.run(debug) }
        } else {
            thread(name = "gamepad-reader", isDaemon = true) { readLoop() }
        }
    }

    private fun devicePaths(): List<File> {
        System.getenv("FEEDLAUNCHER_JOYSTICK_DEVICE")?.takeIf { it.isNotBlank() }?.let { return listOf(File(it)) }
        return (0..7).map { File("/dev/input/js$it") }.filter { it.exists() }
    }

    private fun readLoop() {
        while (true) {
            val device = devicePaths().firstOrNull()
            if (device == null) {
                Thread.sleep(2000)
                continue
            }
            try {
                layout = PadLayout.probe(device.path)
                if (debug) System.err.println("[pad] device ${device.path}: ${layout.name}")
                DataInputStream(FileInputStream(device).buffered(64)).use { input ->
                    val buf = ByteArray(8)
                    while (true) {
                        input.readFully(buf)
                        // struct js_event { u32 time; s16 value; u8 type; u8 number; } (little endian)
                        val value = ((buf[5].toInt() shl 8) or (buf[4].toInt() and 0xFF)).toShort().toInt()
                        val rawType = buf[6].toInt() and 0xFF
                        val number = buf[7].toInt() and 0xFF
                        handle(rawType and TYPE_INIT.inv(), number, value, isInit = rawType and TYPE_INIT != 0)
                    }
                }
            } catch (_: Exception) {
                // device unplugged / not readable: forget held state and look for it again
                GamepadController.clearHeldState()
                Thread.sleep(2000)
            }
        }
    }

    private fun handle(type: Int, number: Int, value: Int, isInit: Boolean) {
        val pad = layout
        val c = GamepadController
        when (type) {
            TYPE_BUTTON -> {
                val role = pad.buttonRole(number)
                when (role) {
                    PadLayout.DPAD_UP -> c.dpadY = if (value == 1) -1 else if (c.dpadY < 0) 0 else c.dpadY
                    PadLayout.DPAD_DOWN -> c.dpadY = if (value == 1) 1 else if (c.dpadY > 0) 0 else c.dpadY
                    PadLayout.DPAD_LEFT -> c.dpadX = if (value == 1) -1 else if (c.dpadX < 0) 0 else c.dpadX
                    PadLayout.DPAD_RIGHT -> c.dpadX = if (value == 1) 1 else if (c.dpadX > 0) 0 else c.dpadX
                    else -> if (value == 1 && !isInit && role >= 0) {
                        SwingUtilities.invokeLater { c.onButton(role) }
                    }
                }
            }
            TYPE_AXIS -> {
                if (isInit) pad.noteInitialAxis(number, value)
                val digital = when {
                    value > DIGITAL_THRESHOLD -> 1
                    value < -DIGITAL_THRESHOLD -> -1
                    else -> 0
                }
                when (pad.axisRole(number)) {
                    PadLayout.AxisRole.DpadX -> c.dpadX = digital
                    PadLayout.AxisRole.DpadY -> c.dpadY = digital
                    PadLayout.AxisRole.LeftX -> c.stickX = digital
                    PadLayout.AxisRole.LeftY -> c.stickY = digital
                    PadLayout.AxisRole.RightY -> if (!isInit) c.setScrollAxis(value / 32767f, STICK_DEADZONE)
                    PadLayout.AxisRole.None -> {}
                }
            }
        }
    }

    private val debug = System.getenv("FEEDLAUNCHER_PAD_DEBUG") != null

    private val robot: Robot? by lazy { try { Robot() } catch (_: Throwable) { null } }

    private fun pressKey(code: Int, shift: Boolean = false) {
        try {
            val r = robot ?: return
            if (shift) r.keyPress(KeyEvent.VK_SHIFT)
            r.keyPress(code)
            r.keyRelease(code)
            if (shift) r.keyRelease(KeyEvent.VK_SHIFT)
        } catch (_: Throwable) {
            // no display / not permitted: nothing to do
        }
    }
}
