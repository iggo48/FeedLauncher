package com.feedlauncher.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.R
import com.feedlauncher.app.ui.gamepad.GamepadSelection
import com.feedlauncher.app.ui.gamepad.PadItem
import kotlinx.coroutines.delay

internal const val GamepadSupported = true

/**
 * Makes this element selectable with the gamepad D-pad. The selected item gets a highlight ring;
 * A runs [a], X runs [x], Y runs [y] (their labels show up in the controls legend).
 */
internal fun Modifier.gamepadItem(
    key: Any? = null,
    a: GamepadAction? = null,
    x: GamepadAction? = null,
    y: GamepadAction? = null
): Modifier = composed {
    val active = LocalPageActive.current
    val item = remember { PadItem() }
    item.id = key ?: item
    item.a = a
    item.x = x
    item.y = y
    DisposableEffect(item, active) {
        if (active) GamepadSelection.register(item)
        onDispose { GamepadSelection.unregister(item) }
    }
    val isSelected = GamepadSelection.itemsMode && GamepadSelection.enabled &&
        GamepadSelection.selected?.id == item.id
    val ring = MaterialTheme.colorScheme.primary
    Modifier
        .onGloballyPositioned { item.bounds = it.boundsInRoot() }
        .drawWithContent {
            drawContent()
            if (isSelected) {
                val stroke = 3.dp.toPx()
                val radius = CornerRadius(16.dp.toPx())
                drawRoundRect(ring.copy(alpha = 0.10f), cornerRadius = radius)
                drawRoundRect(
                    color = ring,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = radius,
                    style = Stroke(stroke)
                )
            }
        }
}

private val PadGreen = Color(0xFF3FA34D)
private val PadRed = Color(0xFFD4483B)
private val PadBlue = Color(0xFF2F7DE1)
private val PadYellow = Color(0xFFE0A81C)

/** Round coloured face button (A/B/X/Y) or neutral rounded tag for the other controls. */
@Composable
private fun PadKey(label: String) {
    val face = when (label) {
        "A" -> PadGreen
        "B" -> PadRed
        "X" -> PadBlue
        "Y" -> PadYellow
        else -> null
    }
    if (face != null) {
        Box(
            modifier = Modifier.size(24.dp).background(face, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(label, color = Color.White, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold)
        }
    } else {
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = 24.dp)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(label, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun StripEntry(key: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PadKey(key)
        Spacer(Modifier.width(5.dp))
        Text(text, fontSize = 12.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

private class LegendRow(val key: Int, val desc: Int)

private val LegendRows = listOf(
    LegendRow(R.string.pad_key_dpad, R.string.pad_desc_dpad),
    LegendRow(R.string.pad_key_a, R.string.pad_desc_a),
    LegendRow(R.string.pad_key_xy, R.string.pad_desc_xy),
    LegendRow(R.string.pad_key_b, R.string.pad_desc_b),
    LegendRow(R.string.pad_key_bumpers, R.string.pad_desc_bumpers),
    LegendRow(R.string.pad_key_rstick, R.string.pad_desc_rstick),
    LegendRow(R.string.pad_key_lstick, R.string.pad_desc_lstick),
    LegendRow(R.string.pad_key_start, R.string.pad_desc_start),
    LegendRow(R.string.pad_key_select, R.string.pad_desc_select),
    LegendRow(R.string.pad_key_l3, R.string.pad_desc_l3),
    LegendRow(R.string.pad_key_r3, R.string.pad_desc_r3)
).filter { FullscreenSupported || it.key != R.string.pad_key_l3 }

@Composable
private fun LegendTable() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LegendRows.forEach { row ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.width(190.dp), contentAlignment = Alignment.CenterStart) {
                    val key = stringResource(row.key)
                    // A / B / X / Y get their coloured buttons, "X / Y" shows both
                    if (key == "X / Y") {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { PadKey("X"); PadKey("Y") }
                    } else {
                        PadKey(key)
                    }
                }
                Text(
                    text = stringResource(row.desc),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** Settings card describing the gamepad controls. */
@Composable
internal fun GamepadLegendCard() {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.pad_legend_title),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = stringResource(R.string.pad_legend_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            LegendTable()
        }
    }
}

/**
 * Gamepad overlay: a compact strip with the controls that matter right now (fades out a few seconds after the last
 * pad input) and the full legend (R3).
 */
@Composable
fun GamepadOverlay(modifier: Modifier = Modifier) {
    val stamp = GamepadSelection.inputStamp
    var showStrip by remember { mutableStateOf(false) }
    LaunchedEffect(stamp) {
        if (stamp == 0L) return@LaunchedEffect
        showStrip = true
        delay(7000)
        showStrip = false
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (GamepadSelection.legendPinned) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { GamepadSelection.legendPinned = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 12.dp,
                    modifier = Modifier.widthIn(max = 640.dp)
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text(
                            stringResource(R.string.pad_legend_title),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(14.dp))
                        LegendTable()
                    }
                }
            }
        } else {
            val selected = GamepadSelection.selected
            val itemsMode = GamepadSelection.itemsMode && GamepadSelection.enabled
            AnimatedVisibility(
                visible = showStrip && !GamepadSelection.hintsHidden,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 92.dp, start = 16.dp, end = 16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shadowElevation = 8.dp,
                    modifier = Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                        RoundedCornerShape(24.dp)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (GamepadSelection.hasItems) {
                            StripEntry("D-pad", stringResource(R.string.pad_strip_select))
                        }
                        if (itemsMode && selected != null) {
                            selected.a?.let { StripEntry("A", stringResource(it.label)) }
                            selected.x?.let { StripEntry("X", stringResource(it.label)) }
                            selected.y?.let { StripEntry("Y", stringResource(it.label)) }
                        } else {
                            StripEntry("A", stringResource(R.string.pad_open))
                        }
                        StripEntry("B", stringResource(R.string.pad_strip_back))
                        StripEntry("LB/RB", stringResource(R.string.pad_strip_tabs))
                        StripEntry("RS", stringResource(R.string.pad_strip_scroll))
                        StripEntry("LS", stringResource(R.string.pad_strip_buttons))
                        StripEntry("R3", stringResource(R.string.pad_strip_more))
                    }
                }
            }
        }
    }
}
