package com.feedlauncher.desktop.platform

import com.feedlauncher.desktop.disc.DiscLog

/** What the power menu can do to the computer (Windows and Linux). */
enum class PowerAction { SLEEP, LOCK, SIGN_OUT, RESTART, SHUT_DOWN }

object PowerActions {
    /** FEEDLAUNCHER_FAKE_POWER=1 only writes the command to the log (for tests: never powers the machine off). */
    private val fake: Boolean get() = System.getenv("FEEDLAUNCHER_FAKE_POWER") == "1"

    private fun commands(action: PowerAction): List<List<String>> =
        if (Os.isWindows) when (action) {
            PowerAction.SLEEP -> listOf(listOf("powershell", "-NoProfile", "-Command",
                "Add-Type -AssemblyName System.Windows.Forms; [System.Windows.Forms.Application]::SetSuspendState('Suspend', \$false, \$false)"))
            PowerAction.LOCK -> listOf(listOf("rundll32.exe", "user32.dll,LockWorkStation"))
            PowerAction.SIGN_OUT -> listOf(listOf("shutdown", "/l"))
            PowerAction.RESTART -> listOf(listOf("shutdown", "/r", "/t", "0"))
            PowerAction.SHUT_DOWN -> listOf(listOf("shutdown", "/s", "/t", "0"))
        } else when (action) {
            PowerAction.SLEEP -> listOf(listOf("systemctl", "suspend"))
            PowerAction.LOCK -> listOf(listOf("loginctl", "lock-session"), listOf("xdg-screensaver", "lock"))
            PowerAction.SIGN_OUT -> listOf(
                listOf("loginctl", "terminate-session", System.getenv("XDG_SESSION_ID").orEmpty().ifBlank { "self" }),
                listOf("gnome-session-quit", "--logout", "--no-prompt")
            )
            PowerAction.RESTART -> listOf(listOf("systemctl", "reboot"))
            PowerAction.SHUT_DOWN -> listOf(listOf("systemctl", "poweroff"))
        }

    /** Runs the action in the background; the first command that starts and succeeds wins. */
    fun run(action: PowerAction) {
        Thread {
            for (cmd in commands(action)) {
                DiscLog.log("power: $action -> ${cmd.joinToString(" ")}${if (fake) " (fake, not run)" else ""}")
                if (fake) return@Thread
                try {
                    val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
                    val out = p.inputStream.bufferedReader().readText().trim()
                    if (p.waitFor() == 0) return@Thread
                    DiscLog.log("power: ${cmd.first()} failed: $out")
                } catch (e: Exception) {
                    DiscLog.log("power: ${cmd.first()} could not start: ${e.message}")
                }
            }
        }.apply { isDaemon = true; name = "power-$action" }.start()
    }
}
