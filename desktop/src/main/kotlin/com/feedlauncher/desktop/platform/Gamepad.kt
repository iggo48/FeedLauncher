package com.feedlauncher.desktop.platform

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
 *  - D-pad: select the main items (articles, episodes, boards, recipes, games); where a screen has no such items
 *    (Home, Settings, dialogs) it moves between buttons like Tab
 *  - A: open the selected item   X / Y: extra actions of the selected item (shown in the legend)   B: back
 *  - left stick: move between buttons and controls (Tab / Shift+Tab), A presses the focused one
 *  - right stick: scroll
 *  - LB / RB: previous / next tab    Start: settings    Select: Home
 *  - L3 (left stick click): fullscreen    R3 (right stick click): full legend
 *
 * Set FEEDLAUNCHER_JOYSTICK_DEVICE to use a specific device file.
 */
object GamepadInput {
    private const val TYPE_BUTTON = 0x01
    private const val TYPE_AXIS = 0x02
    private const val TYPE_INIT = 0x80

    private const val BTN_A = PadLayout.BTN_A
    private const val BTN_B = PadLayout.BTN_B
    private const val BTN_X = PadLayout.BTN_X
    private const val BTN_Y = PadLayout.BTN_Y
    private const val BTN_LB = PadLayout.BTN_LB
    private const val BTN_RB = PadLayout.BTN_RB
    private const val BTN_SELECT = PadLayout.BTN_SELECT
    private const val BTN_START = PadLayout.BTN_START
    private const val BTN_L3 = PadLayout.BTN_L3
    private const val BTN_R3 = PadLayout.BTN_R3

    /** Controls of the pad that is currently read (detected from the kernel, see PadLayout). */
    @Volatile private var layout: PadLayout = PadLayout.xbox()

    private const val DIGITAL_THRESHOLD = 16000
    private const val STICK_DEADZONE = 0.25f

    @Volatile private var started = false

    // Digital direction state (-1, 0, 1): d-pad selects items, left stick moves button focus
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
                dpadX = 0; dpadY = 0; stickX = 0; stickY = 0; scrollAxis = 0f
                Thread.sleep(2000)
            }
        }
    }

    private fun handle(type: Int, number: Int, value: Int, isInit: Boolean) {
        val pad = layout
        when (type) {
            TYPE_BUTTON -> {
                val role = pad.buttonRole(number)
                when (role) {
                    PadLayout.DPAD_UP -> dpadY = if (value == 1) -1 else if (dpadY < 0) 0 else dpadY
                    PadLayout.DPAD_DOWN -> dpadY = if (value == 1) 1 else if (dpadY > 0) 0 else dpadY
                    PadLayout.DPAD_LEFT -> dpadX = if (value == 1) -1 else if (dpadX < 0) 0 else dpadX
                    PadLayout.DPAD_RIGHT -> dpadX = if (value == 1) 1 else if (dpadX > 0) 0 else dpadX
                    else -> if (value == 1 && !isInit && role >= 0) onButton(role)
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
                    PadLayout.AxisRole.DpadX -> dpadX = digital
                    PadLayout.AxisRole.DpadY -> dpadY = digital
                    PadLayout.AxisRole.LeftX -> stickX = digital
                    PadLayout.AxisRole.LeftY -> stickY = digital
                    PadLayout.AxisRole.RightY -> if (!isInit) {
                        val f = value / 32767f
                        scrollAxis = if (abs(f) < STICK_DEADZONE) 0f else f
                    }
                    PadLayout.AxisRole.None -> {}
                }
            }
        }
    }

    private fun onButton(number: Int) {
        if (debug) System.err.println("[pad] button $number")
        ui {
            GamepadSelection.touch()
            if (GamepadSelection.legendPinned) {
                // legend open: B / R3 / Start close it, everything else is ignored
                if (number == BTN_B || number == BTN_R3 || number == BTN_START) GamepadSelection.legendPinned = false
                return@ui
            }
            when (number) {
                BTN_A -> if (!GamepadSelection.activate()) pressKey(KeyEvent.VK_ENTER)
                BTN_B -> GamepadActions.back()
                BTN_X -> GamepadSelection.runX()
                BTN_Y -> GamepadSelection.runY()
                BTN_LB -> { GamepadSelection.clear(); GamepadActions.switchTab(-1) }
                BTN_RB -> { GamepadSelection.clear(); GamepadActions.switchTab(1) }
                BTN_SELECT -> { GamepadSelection.clear(); GamepadActions.goHome() }
                BTN_START -> GamepadActions.openSettings()
                BTN_L3 -> GamepadActions.toggleFullscreen()
                BTN_R3 -> GamepadSelection.legendPinned = true
            }
        }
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
                ui { onDpad(dpad) }
            }

            val stick = direction(stickX, stickY)
            if (stick == null) {
                lastStick = null
            } else if (stick != lastStick || now >= nextStickAt) {
                nextStickAt = now + if (stick != lastStick) 380 else 130
                lastStick = stick
                ui { onStick(stick) }
            }

            val scroll = scrollAxis
            if (scroll != 0f) ui { GamepadSelection.touch(); KeyScroll.scrollNow(scroll * 36f) }
        }
    }

    private fun direction(x: Int, y: Int): PadDirection? = when {
        y < 0 -> PadDirection.Up
        y > 0 -> PadDirection.Down
        x < 0 -> PadDirection.Left
        x > 0 -> PadDirection.Right
        else -> null
    }

    /** D-pad: moves the item selection; on screens without selectable items it moves the button focus instead. */
    private fun onDpad(dir: PadDirection) {
        GamepadSelection.touch()
        if (GamepadSelection.legendPinned) return
        if (debug) System.err.println("[pad] dpad $dir")
        if (!GamepadSelection.move(dir)) focusStep(dir)
    }

    /** Left stick: moves the keyboard focus between buttons and controls (the item ring is hidden meanwhile). */
    private fun onStick(dir: PadDirection) {
        GamepadSelection.touch()
        if (GamepadSelection.legendPinned) return
        if (debug) System.err.println("[pad] stick $dir")
        GamepadSelection.itemsMode = false
        focusStep(dir)
    }

    /**
     * Focus moves in reading order like Tab: down / right = next element, up / left = previous (Shift+Tab). The pad
     * presses the real keys, so it behaves exactly like keyboard navigation (Compose's programmatic focus search
     * and its 2D directional search proved unreliable on this layout).
     */
    private fun focusStep(dir: PadDirection) {
        val forward = dir == PadDirection.Down || dir == PadDirection.Right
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
