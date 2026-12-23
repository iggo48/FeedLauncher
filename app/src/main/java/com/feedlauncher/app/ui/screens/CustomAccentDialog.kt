package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.R
import com.feedlauncher.app.ui.theme.customAccentId
import com.feedlauncher.app.ui.theme.parseCustomAccent

private fun hsvOf(c: Color): FloatArray {
    val r = c.red; val g = c.green; val b = c.blue
    val max = maxOf(r, g, b); val min = minOf(r, g, b); val d = max - min
    val h = when {
        d == 0f -> 0f
        max == r -> 60f * (((g - b) / d) % 6f)
        max == g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return floatArrayOf(h, if (max == 0f) 0f else d / max, max)
}

/** Pick any accent colour: hue / saturation / brightness sliders or a #RRGGBB code. */
@Composable
internal fun CustomAccentDialog(initial: Color, onApply: (Color) -> Unit, onDismiss: () -> Unit) {
    val start = remember { hsvOf(initial) }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    val color = Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
    var hex by remember { mutableStateOf(customAccentId(initial)) }
    // the code field follows the sliders; typing a valid code moves the sliders
    var typing by remember { mutableStateOf(false) }
    val shownHex = if (typing) hex else customAccentId(color)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_accent_custom)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(48.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .background(color)
                        .border(1.dp, MaterialTheme.colorScheme.outline, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                )
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ColorWheel(hue, sat, value) { h, sv -> hue = h; sat = sv; typing = false }
                }
                SliderRow("V", value) { value = it; typing = false }
                OutlinedTextField(
                    value = shownHex,
                    onValueChange = { t ->
                        typing = true
                        hex = t.uppercase().take(7).let { if (it.startsWith("#")) it else "#$it".take(7) }
                        parseCustomAccent(hex)?.let { c -> hsvOf(c).let { hue = it[0]; sat = it[1]; value = it[2] } }
                    },
                    singleLine = true,
                    label = { Text("#RRGGBB", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onApply(color) }) { Text(stringResource(R.string.settings_accent_apply)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
private fun SliderRow(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(18.dp))
        Slider(value = value.coerceIn(0f, 1f), onValueChange = onChange, modifier = Modifier.weight(1f))
    }
}

/** A rainbow wheel: the angle is the hue, the distance from the centre the saturation; the brightness darkens it. */
@Composable
private fun ColorWheel(hue: Float, sat: Float, value: Float, onChange: (hue: Float, sat: Float) -> Unit) {
    val onChangeNow = androidx.compose.runtime.rememberUpdatedState(onChange)
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .size(200.dp)
            .androidx_pointer(onChangeNow)
    ) {
        val r = size.minDimension / 2f
        val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.sweepGradient(
                (0..6).map { Color.hsv((it * 60f) % 360f, 1f, 1f) }, center = c
            ),
            radius = r, center = c
        )
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), center = c, radius = r),
            radius = r, center = c
        )
        drawCircle(color = Color.Black.copy(alpha = 1f - value.coerceIn(0f, 1f)), radius = r, center = c)
        // the marker
        val ang = Math.toRadians(hue.toDouble())
        val m = androidx.compose.ui.geometry.Offset(
            c.x + (Math.cos(ang) * sat * r).toFloat(), c.y + (Math.sin(ang) * sat * r).toFloat()
        )
        drawCircle(color = Color.White, radius = 11.dp.toPx(), center = m, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
        drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = 13.dp.toPx(), center = m, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
    }
}

private fun Modifier.androidx_pointer(onChange: androidx.compose.runtime.State<(Float, Float) -> Unit>): Modifier =
    this.then(Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull() ?: continue
                if (!change.pressed) continue
                val r = size.width / 2f
                val dx = change.position.x - r
                val dy = change.position.y - size.height / 2f
                val dist = kotlin.math.hypot(dx, dy)
                var deg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
                if (deg < 0f) deg += 360f
                onChange.value(deg, (dist / r).coerceIn(0f, 1f))
                change.consume()
            }
        }
    })
