package com.feedlauncher.desktop.platform

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import kotlin.math.abs

/**
 * Which physical control each joystick-API axis / button number is. The Linux joystick numbers differ between
 * pads (an Xbox pad has the right stick on axis 3/4, a DualShock on 2/5 and its triggers on 3/4, buttons are
 * shifted as well), so the kernel is asked for the evdev codes of every axis and button (JSIOCGAXMAP /
 * JSIOCGBTNMAP) and controls are recognised by code, not by number.
 */
class PadLayout(
    private val axisCodes: IntArray,
    private val buttonCodes: IntArray,
    val name: String
) {
    /** Resting value of every axis as reported by the kernel's initial events (triggers rest at -32767). */
    private val axisInit = IntArray(MAX_AXES)

    fun noteInitialAxis(number: Int, value: Int) {
        if (number in 0 until MAX_AXES) axisInit[number] = value
    }

    private fun axisCode(n: Int): Int = axisCodes.getOrElse(n) { -1 }

    private fun isTriggerLike(n: Int) = abs(axisInit[n]) > 20000

    private val rightStickY: Int
        get() {
            val n = axisCodes.size
            // Xbox / Switch pads: right stick is ABS_RY (4); DualShock: ABS_RZ (5), while 4 is the R2 trigger.
            for (code in intArrayOf(ABS_RY, ABS_RZ)) {
                for (i in 0 until n) if (axisCodes[i] == code && !isTriggerLike(i)) return i
            }
            return -1
        }

    fun axisRole(n: Int): AxisRole = when {
        axisCode(n) == ABS_X -> AxisRole.LeftX
        axisCode(n) == ABS_Y -> AxisRole.LeftY
        axisCode(n) == ABS_HAT0X -> AxisRole.DpadX
        axisCode(n) == ABS_HAT0Y -> AxisRole.DpadY
        n == rightStickY -> AxisRole.RightY
        else -> AxisRole.None
    }

    /** Logical button of a joystick button number: one of GamepadInput's button ids, a D-pad id or -1. */
    fun buttonRole(n: Int): Int {
        val code = buttonCodes.getOrElse(n) { -1 }
        return when (code) {
            0x130 -> BTN_A
            0x131 -> BTN_B
            0x133 -> BTN_X
            0x134 -> BTN_Y
            0x136 -> BTN_LB
            0x137 -> BTN_RB
            0x13a -> BTN_SELECT
            0x13b -> BTN_START
            0x13d -> BTN_L3
            0x13e -> BTN_R3
            0x220 -> DPAD_UP
            0x221 -> DPAD_DOWN
            0x222 -> DPAD_LEFT
            0x223 -> DPAD_RIGHT
            // not a standard gamepad code (plain joysticks): fall back to the Xbox button order
            else -> if (code !in 0x130..0x13e && n in 0..10) XBOX_ORDER[n] else -1
        }
    }

    enum class AxisRole { LeftX, LeftY, RightY, DpadX, DpadY, None }

    companion object {
        const val MAX_AXES = 64
        const val ABS_X = 0
        const val ABS_Y = 1
        const val ABS_RY = 4
        const val ABS_RZ = 5
        const val ABS_HAT0X = 0x10
        const val ABS_HAT0Y = 0x11

        const val BTN_A = com.feedlauncher.app.ui.gamepad.PadButton.A
        const val BTN_B = com.feedlauncher.app.ui.gamepad.PadButton.B
        const val BTN_X = com.feedlauncher.app.ui.gamepad.PadButton.X
        const val BTN_Y = com.feedlauncher.app.ui.gamepad.PadButton.Y
        const val BTN_LB = com.feedlauncher.app.ui.gamepad.PadButton.LB
        const val BTN_RB = com.feedlauncher.app.ui.gamepad.PadButton.RB
        const val BTN_SELECT = com.feedlauncher.app.ui.gamepad.PadButton.SELECT
        const val BTN_START = com.feedlauncher.app.ui.gamepad.PadButton.START
        const val BTN_L3 = com.feedlauncher.app.ui.gamepad.PadButton.L3
        const val BTN_R3 = com.feedlauncher.app.ui.gamepad.PadButton.R3
        const val DPAD_UP = 101
        const val DPAD_DOWN = 102
        const val DPAD_LEFT = 103
        const val DPAD_RIGHT = 104

        private val XBOX_ORDER = intArrayOf(
            BTN_A, BTN_B, BTN_X, BTN_Y, BTN_LB, BTN_RB, BTN_SELECT, BTN_START, -1, BTN_L3, BTN_R3
        )

        private val XBOX_AXES = intArrayOf(0, 1, 2, 3, 4, 5, 0x10, 0x11)
        private val XBOX_BUTTONS = intArrayOf(
            0x130, 0x131, 0x133, 0x134, 0x136, 0x137, 0x13a, 0x13b, 0x13c, 0x13d, 0x13e
        )

        // DualShock 4 / DualSense (hid-sony / hid-playstation): right stick = Z / RZ, triggers = RX / RY
        private val PS_AXES = intArrayOf(0, 1, 2, 3, 4, 5, 0x10, 0x11)
        private val PS_BUTTONS = intArrayOf(
            0x130, 0x131, 0x133, 0x134, 0x136, 0x137, 0x138, 0x139, 0x13a, 0x13b, 0x13c, 0x13d, 0x13e
        )

        fun xbox() = PadLayout(XBOX_AXES, XBOX_BUTTONS, "xbox (default)")
        fun playstation() = PadLayout(PS_AXES, PS_BUTTONS, "playstation")

        private interface LibC : Library {
            fun open(path: String, flags: Int): Int
            fun close(fd: Int): Int
            fun ioctl(fd: Int, request: Long, arg: Pointer): Int
        }

        private const val O_RDONLY_NONBLOCK = 0x800
        private const val JSIOCGAXES = 0x80016a11L
        private const val JSIOCGBUTTONS = 0x80016a12L
        private const val JSIOCGNAME128 = 0x80806a13L
        private const val JSIOCGAXMAP = 0x80406a32L
        private const val JSIOCGBTNMAP = 0x84006a34L

        /** Asks the kernel for the real layout of [path]; the Xbox layout when that is not possible. */
        fun probe(path: String): PadLayout {
            when (System.getenv("FEEDLAUNCHER_PAD_LAYOUT")?.lowercase()) {
                "xbox" -> return xbox()
                "ps", "playstation", "ps4", "ps5" -> return playstation()
            }
            return try {
                val libc = Native.load("c", LibC::class.java)
                val fd = libc.open(path, O_RDONLY_NONBLOCK)
                if (fd < 0) return xbox()
                try {
                    val axes = Memory(1)
                    val buttons = Memory(1)
                    if (libc.ioctl(fd, JSIOCGAXES, axes) < 0 || libc.ioctl(fd, JSIOCGBUTTONS, buttons) < 0) {
                        return xbox()
                    }
                    val axisCount = axes.getByte(0).toInt() and 0xFF
                    val buttonCount = buttons.getByte(0).toInt() and 0xFF
                    val axMap = Memory(64)
                    val btnMap = Memory(0x400)
                    if (libc.ioctl(fd, JSIOCGAXMAP, axMap) < 0 || libc.ioctl(fd, JSIOCGBTNMAP, btnMap) < 0) {
                        return xbox()
                    }
                    val nameBuf = Memory(128)
                    val name = if (libc.ioctl(fd, JSIOCGNAME128, nameBuf) >= 0) nameBuf.getString(0) else path
                    val axisCodes = IntArray(axisCount.coerceAtMost(64)) { axMap.getByte(it.toLong()).toInt() and 0xFF }
                    val buttonCodes = IntArray(buttonCount) {
                        btnMap.getShort(it * 2L).toInt() and 0xFFFF
                    }
                    PadLayout(axisCodes, buttonCodes, name)
                } finally {
                    libc.close(fd)
                }
            } catch (_: Throwable) {
                xbox()
            }
        }
    }
}
