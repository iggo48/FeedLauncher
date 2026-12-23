package com.feedlauncher.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.R
import com.feedlauncher.desktop.disc.DiscLog
import com.feedlauncher.desktop.platform.Os
import kotlinx.coroutines.delay
import java.io.File
import kotlin.concurrent.thread

/** The two ways of using the displays (Windows' Win+P): picture duplicated on the monitor, or sent to the TV only. */
enum class DisplayMode(val id: String, val switchArg: String) {
    DESKTOP("desktop", "/clone"),
    TV("tv", "/external")
}

/** The chosen display mode, the "ask at startup" option and the switching itself (Windows' DisplaySwitch.exe). */
object DisplayModes {
    /** FEEDLAUNCHER_FAKE_DISPLAY=1 pretends to switch (only logs it), so the screen can be tried on any system. */
    private val fake = System.getenv("FEEDLAUNCHER_FAKE_DISPLAY") == "1"
    val supported: Boolean = Os.isWindows || fake

    var current by mutableStateOf(DisplayMode.entries.firstOrNull { it.id == WindowPrefs.displayMode })
        private set
    var askAtStart by mutableStateOf(WindowPrefs.askDisplayMode)
        private set

    /** The picker covers the whole window; it opens at startup unless that is switched off. */
    var pickerOpen by mutableStateOf(supported && WindowPrefs.askDisplayMode)

    fun changeAskAtStart(on: Boolean) {
        askAtStart = on
        WindowPrefs.askDisplayMode = on
    }

    /** Where the window goes back to when the picker is closed without choosing (the picker itself is always fullscreen). */
    private val windowAfterClose = WindowPrefs.initialFullscreen()

    fun dismissPicker() {
        pickerOpen = false
        DesktopWindowState.fullscreen = windowAfterClose
    }

    /** Switches the displays and the window: Desktop = a window, TV = fullscreen. */
    fun apply(mode: DisplayMode) {
        current = mode
        WindowPrefs.displayMode = mode.id
        pickerOpen = false
        DesktopWindowState.fullscreen = mode == DisplayMode.TV
        thread(name = "display-switch", isDaemon = true) {
            runSwitch(mode)
            // the picture moves to another output: redraw once the system has settled
            try { Thread.sleep(2500) } catch (_: InterruptedException) {}
            DesktopWindowState.restore()
        }
    }

    private fun runSwitch(mode: DisplayMode) {
        if (fake) { DiscLog.log("display: DisplaySwitch ${mode.switchArg} (pretended)"); return }
        val exe = File(System.getenv("SystemRoot") ?: "C:\\Windows", "System32\\DisplaySwitch.exe")
        try {
            ProcessBuilder(exe.path, mode.switchArg).start()
            DiscLog.log("display: DisplaySwitch ${mode.switchArg}")
        } catch (e: Exception) {
            DiscLog.log("display: cannot run $exe: $e")
        }
    }
}

internal val DisplayModeSupported: Boolean get() = DisplayModes.supported

private val TvAccent = Color(0xFFA371F7)
private val DesktopAccent = Color(0xFF2F81F7)

/** Full-window picker shown at startup (when switched on): two big tiles; mouse, keyboard (Tab / Enter / Esc) and pad (←/→, A, B). */
@Composable
fun DisplayModePickerOverlay() {
    if (!DisplayModes.pickerOpen) return
    BackHandler { DisplayModes.dismissPicker() }
    val scheme = MaterialTheme.colorScheme
    val focus = remember { mapOf(DisplayMode.DESKTOP to FocusRequester(), DisplayMode.TV to FocusRequester()) }
    LaunchedEffect(Unit) {
        delay(200)
        try { focus.getValue(DisplayModes.current ?: DisplayMode.DESKTOP).requestFocus() } catch (_: Exception) {}
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            // nothing behind the picker can be clicked
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.display_mode_pick_title), fontSize = 28.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { DisplayModes.dismissPicker() }) {
                    Text(stringResource(R.string.display_mode_close), fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                for (mode in DisplayMode.entries) {
                    DisplayModeTile(mode, Modifier.weight(1f).fillMaxHeight().focusRequester(focus.getValue(mode)))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.display_mode_pad_hint), fontSize = 13.sp, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DisplayModeTile(mode: DisplayMode, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val accent = if (mode == DisplayMode.TV) TvAccent else DesktopAccent
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (focused) scheme.surfaceVariant else scheme.surface)
            .border(if (focused) 4.dp else 1.dp, if (focused) accent else scheme.outlineVariant, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable { DisplayModes.apply(mode) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))
        Canvas(modifier = Modifier.width(220.dp).height(150.dp)) { drawModeIcon(mode, accent) }
        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(if (mode == DisplayMode.TV) R.string.display_mode_tv else R.string.display_mode_desktop),
            fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(if (mode == DisplayMode.TV) R.string.display_mode_tv_desc else R.string.display_mode_desktop_desc),
            fontSize = 15.sp, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
        if (DisplayModes.current == mode) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.display_mode_current), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = accent)
        }
        Spacer(Modifier.weight(1f))
        Box(modifier = Modifier.fillMaxWidth().height(6.dp).background(accent))
    }
}

/** A monitor on a stand (Desktop) or a TV with two legs (TV), as outlines in the accent colour. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawModeIcon(mode: DisplayMode, accent: Color) {
    val w = size.width
    val h = size.height
    val line = 6f
    if (mode == DisplayMode.DESKTOP) {
        val mw = w * 0.68f
        val mh = h * 0.66f
        val mx = (w - mw) / 2f
        drawRoundRect(accent, Offset(mx, 0f), Size(mw, mh), CornerRadius(8f), style = Stroke(line))
        drawRect(accent, Offset(w / 2f - mw * 0.06f, mh), Size(mw * 0.12f, h * 0.16f))
        drawRect(accent, Offset(w / 2f - mw * 0.24f, mh + h * 0.16f), Size(mw * 0.48f, line))
    } else {
        val tw = w * 0.92f
        val th = h * 0.74f
        val tx = (w - tw) / 2f
        drawRoundRect(accent, Offset(tx, 0f), Size(tw, th), CornerRadius(8f), style = Stroke(line))
        drawLine(accent, Offset(tx, th - line * 1.2f), Offset(tx + tw, th - line * 1.2f), line * 1.5f)
        drawLine(accent, Offset(tx + tw * 0.15f, th), Offset(tx + tw * 0.1f, th + h * 0.16f), line)
        drawLine(accent, Offset(tx + tw * 0.85f, th), Offset(tx + tw * 0.9f, th + h * 0.16f), line)
    }
}

/** Settings card: switch the display mode now, and choose whether the picker is shown at startup. */
@Composable
internal fun DisplayModeSettingsCard(border: BorderStroke?) {
    val scheme = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = border
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Monitor, contentDescription = null, tint = scheme.primary)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(stringResource(R.string.display_mode_title), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(R.string.display_mode_settings_hint), fontSize = 12.sp, color = scheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (mode in DisplayMode.entries) {
                    FilterChip(
                        selected = DisplayModes.current == mode,
                        onClick = { DisplayModes.apply(mode) },
                        label = { Text(stringResource(if (mode == DisplayMode.TV) R.string.display_mode_tv else R.string.display_mode_desktop)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { DisplayModes.changeAskAtStart(!DisplayModes.askAtStart) }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(start = 36.dp)) {
                Text(stringResource(R.string.display_mode_ask_title), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.display_mode_ask_subtitle), fontSize = 12.sp, color = scheme.onSurfaceVariant)
            }
            Switch(checked = DisplayModes.askAtStart, onCheckedChange = { DisplayModes.changeAskAtStart(it) })
        }
    }
}
