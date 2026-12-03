package com.feedlauncher.desktop.platform

import androidx.compose.ui.focus.FocusDirection
import java.awt.Robot
import java.awt.event.KeyEvent
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import javax.swing.SwingUtilities
import kotlin.concurrent.thread
import kotlin.math.abs

/** What the gamepad can do inside the app; the UI registers these (see FeedLauncherDesktopApp). */
object GamepadActions {
    @Volatile var switchTab: (Int) -> Unit = {}
    @Volatile var goHome: () -> Unit = {}
    @Volatile var openSettings: () -> Unit = {}
    @Volatile var toggleFullscreen: () -> Unit = {}
    @Volatile var back: () -> Unit = {}
}

/**
 * Gamepad support through the Linux joystick API (/dev/input/js*), no extra libraries.
 *
 * Mapping (Xbox layout):
 *  - D-pad / left stick: move focus to the next / previous button or item (Tab / Shift+Tab)
 *  - right stick (up / down): scroll the visible list
 *  - A: activate the focused item     B: back
 *  - LB / RB: previous / next tab     Y: toggle fullscreen
 *  - Start: settings                  Select / Back: Home tab
 *
 * Set FEEDLAUNCHER_JOYSTICK_DEVICE to use a specific device file.
 */
object GamepadInput {
    private const val TYPE_BUTTON = 0x01
    private const val TYPE_AXIS = 0x02
    private const val TYPE_INIT = 0x80

    private const val BTN_A = 0
    private const val BTN_B = 1
    private const val BTN_Y = 3
    private const val BTN_LB = 4
    private const val BTN_RB = 5
    private const val BTN_SELECT = 6
    private const val BTN_START = 7

    private const val AXIS_LX = 0
    private const val AXIS_LY = 1
    private const val AXIS_RY = 4
    private const val AXIS_DPAD_X = 6
    private const val AXIS_DPAD_Y = 7

    private const val DIGITAL_THRESHOLD = 16000
    private const val STICK_DEADZONE = 0.18f

    @Volatile private var started = false

    // Digital direction state (-1, 0, 1), from d-pad and left stick
    @Volatile private var dpadX = 0
    @Volatile private var dpadY = 0
    @Volatile private var stickX = 0
    @Volatile private var stickY = 0
    @Volatile private var scrollAxis = 0f

    fun start() {
        if (started) return
        started = true
        thread(name = "gamepad-reader", isDaemon = true) { readLoop() }
        thread(name = "gamepad-repeat", isDaemon = true) { repeatLoop() }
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
                dpadX = 0; dpadY = 0; stickX = 0; stickY = 0; scrollAxis = 0f
                Thread.sleep(2000)
            }
        }
    }

    private fun handle(type: Int, number: Int, value: Int, isInit: Boolean) {
        when (type) {
            TYPE_BUTTON -> if (value == 1 && !isInit) onButton(number)
            TYPE_AXIS -> {
                val digital = when {
                    value > DIGITAL_THRESHOLD -> 1
                    value < -DIGITAL_THRESHOLD -> -1
                    else -> 0
                }
                when (number) {
                    AXIS_DPAD_X -> dpadX = digital
                    AXIS_DPAD_Y -> dpadY = digital
                    AXIS_LX -> stickX = digital
                    AXIS_LY -> stickY = digital
                    AXIS_RY -> {
                        val f = value / 32767f
                        scrollAxis = if (abs(f) < STICK_DEADZONE) 0f else f
                    }
                }
            }
        }
    }

    private fun onButton(number: Int) {
        if (debug) System.err.println("[pad] button $number")
        when (number) {
            BTN_A -> pressKey(KeyEvent.VK_ENTER)
            BTN_B -> ui { GamepadActions.back() }
            BTN_Y -> ui { GamepadActions.toggleFullscreen() }
            BTN_LB -> ui { GamepadActions.switchTab(-1) }
            BTN_RB -> ui { GamepadActions.switchTab(1) }
            BTN_SELECT -> ui { GamepadActions.goHome() }
            BTN_START -> ui { GamepadActions.openSettings() }
        }
    }

    /** Auto-repeat for held directions and continuous scrolling with the right stick. */
    private fun repeatLoop() {
        var lastDir: FocusDirection? = null
        var nextRepeatAt = 0L
        while (true) {
            Thread.sleep(30)
            val dx = if (dpadX != 0) dpadX else stickX
            val dy = if (dpadY != 0) dpadY else stickY
            val dir = when {
                dy < 0 -> FocusDirection.Up
                dy > 0 -> FocusDirection.Down
                dx < 0 -> FocusDirection.Left
                dx > 0 -> FocusDirection.Right
                else -> null
            }
            val now = System.currentTimeMillis()
            if (dir == null) {
                lastDir = null
            } else if (dir != lastDir) {
                lastDir = dir
                nextRepeatAt = now + 380
                fire(dir)
            } else if (now >= nextRepeatAt) {
                nextRepeatAt = now + 110
                fire(dir)
            }
            val scroll = scrollAxis
            if (scroll != 0f) ui { KeyScroll.scrollNow(scroll * 36f) }
        }
    }

    /**
     * Focus moves in reading order like Tab: down / right = next element, up / left = previous (Shift+Tab). The pad
     * presses the real keys, so it behaves exactly like keyboard navigation (Compose's programmatic focus search
     * and its 2D directional search proved unreliable on this layout).
     */
    private fun fire(dir: FocusDirection) {
        val forward = dir == FocusDirection.Down || dir == FocusDirection.Right
        if (debug) System.err.println("[pad] focus ${if (forward) "Tab" else "Shift+Tab"}")
        pressKey(KeyEvent.VK_TAB, shift = !forward)
    }

    private val debug = System.getenv("FEEDLAUNCHER_PAD_DEBUG") != null

    private fun ui(block: () -> Unit) = SwingUtilities.invokeLater(block)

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
