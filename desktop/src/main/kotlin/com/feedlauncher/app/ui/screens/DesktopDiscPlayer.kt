package com.feedlauncher.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// The player is a slim black box with a smoked glass lid, seen from the front right and above (like a top loading CD player).
// Everything is drawn in "box coordinates" (x to the right, y from the back to the front, z up) and projected with one simple
// oblique view, so the disc picture is mapped onto the platter with a plain affine transform.
private const val W_CD = 300f       // width of the box (the CD player)
private const val D_CD = 250f       // depth
private const val H_CD = 38f        // height of the body
private const val CASE_S = 112f     // the game case beside the PlayStation: its size
private const val CASE_Y0 = 60f     // and where it stands along the side
private const val DISC_R = 82f      // radius of a CD in these units
private const val LIFT = 190f       // how high the disc hovers above the box while it is put in / taken out
private const val LID_MAX = 66f     // degrees the lid opens
private const val DISC_Z = -3f      // the disc rests slightly below the top surface

private class View(yawDeg: Float, pitchDeg: Float) {
    private val cy = cos(Math.toRadians(yawDeg.toDouble())).toFloat()
    private val sy = sin(Math.toRadians(yawDeg.toDouble())).toFloat()
    private val sp = sin(Math.toRadians(pitchDeg.toDouble())).toFloat()
    private val cp = cos(Math.toRadians(pitchDeg.toDouble())).toFloat()
    fun x(px: Float, py: Float, @Suppress("UNUSED_PARAMETER") pz: Float) = px * cy - py * sy
    fun y(px: Float, py: Float, pz: Float) = (px * sy + py * cy) * sp - pz * cp
}

private class Vec(val x: Float, val y: Float, val z: Float)

/** What is printed on a PlayStation 1 disc: the name of the game, its serial and region, and an accent colour taken from its box art. */
internal class DiscPrint(val title: String, val serial: String, val region: String, val accent: Color)

/** The player with its lid, a disc that is lowered into it / lifted out of it, and the disc spinning inside. */
@Composable
internal fun DiscPlayerScene(
    face: String?,
    discInside: Boolean,
    trayOpen: Boolean,
    ghost: Boolean,
    speed: Float,
    readout: () -> String,
    /** Draw a PlayStation 1 (with the printed disc [print] and the box art [caseArt] on a case beside it) instead of the CD player. */
    console: Boolean = false,
    print: DiscPrint? = null,
    caseArt: String? = null,
    modifier: Modifier = Modifier
) {
    // --- animation state: lid (0 closed .. 1 open), lift of the disc (0 seated .. 1 high above), opacity of the disc ---
    val lid = remember { Animatable(if (trayOpen) 1f else 0f) }
    val lift = remember { Animatable(if (discInside) 0f else 1f) }
    val shown = remember { Animatable(if (discInside) 1f else 0f) }
    LaunchedEffect(discInside, trayOpen) {
        val lidTarget = if (trayOpen) 1f else 0f
        if (discInside) {
            if (lift.value > 0.001f || shown.value < 0.999f) {
                lid.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
                if (shown.value < 0.5f) lift.snapTo(1f)
                coroutineScope {
                    launch { shown.animateTo(1f, tween(260)) }
                    launch { lift.animateTo(0f, tween(800, easing = LinearOutSlowInEasing)) }
                }
                lid.animateTo(lidTarget, tween(500, easing = FastOutSlowInEasing))
            } else lid.animateTo(lidTarget, tween(450, easing = FastOutSlowInEasing))
        } else {
            if (shown.value > 0.001f) {
                lid.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
                coroutineScope {
                    launch { lift.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
                    launch { shown.animateTo(0f, tween(500, delayMillis = 350)) }
                }
            }
            lid.animateTo(lidTarget, tween(500, easing = FastOutSlowInEasing))
        }
    }

    // --- spin: the speed eases between "reading" (fast) and "playing" (slow) ---
    val easedSpeed by animateFloatAsState(speed, animationSpec = tween(1600, easing = FastOutSlowInEasing), label = "discSpeed")
    val speedNow by rememberUpdatedState(easedSpeed)
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { t ->
                if (last != 0L) angle.floatValue = (angle.floatValue + speedNow * (1f - lift.value) * (t - last) / 1_000_000_000f) % 360f
                last = t
            }
        }
    }
    val dim by animateFloatAsState(if (ghost) 0.4f else 1f, animationSpec = tween(500), label = "playerAlpha")

    val painter = face?.let {
        rememberAsyncImagePainter(
            model = ImageRequest.Builder(LocalPlatformContext.current).data(discImageModel(it)).size(1024).build(),
            filterQuality = FilterQuality.High
        )
    }
    val casePainter = caseArt?.let {
        rememberAsyncImagePainter(
            model = ImageRequest.Builder(LocalPlatformContext.current).data(discImageModel(it)).size(512).build(),
            filterQuality = FilterQuality.High
        )
    }
    // the model is swapped (CD player <-> PlayStation): fade the new one in
    val fade = remember { Animatable(1f) }
    LaunchedEffect(console) { if (fade.value < 1f || console) { fade.snapTo(0f); fade.animateTo(1f, tween(450)) } }
    val W = if (console) 356f else W_CD
    val D = if (console) 253f else D_CD
    val H = if (console) 82f else H_CD
    val zc = if (console) -20f else 0f           // the level of the platter's surround
    val lidR = 89f                               // the PlayStation's round lid
    val lidD = if (console) 2 * lidR else D_CD   // how deep the lid is (hinge to far edge)
    val hingeY = if (console) 23f else 0f
    val lidBaseZ = if (console) -8f else 0f
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current.density
    val view = remember { View(32f, 40f) }

    Canvas(modifier = modifier.fillMaxSize().alpha(dim * fade.value)) {
        val lidA = lid.value * LID_MAX
        val lidRad = Math.toRadians(lidA.toDouble())
        val lidY = lidD * cos(lidRad).toFloat()
        val lidZ = lidD * sin(lidRad).toFloat()
        val discZ = DISC_Z + zc + lift.value * LIFT

        // fit the whole scene (body, the open lid, the hovering disc) into the canvas; follows the animation, so the camera
        // moves in a little while everything is closed
        val top = max(lidBaseZ + lidZ, if (shown.value > 0f) discZ + 10f else 0f).coerceAtLeast(14f)
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        for (cx in floatArrayOf(0f, W)) for (cy in floatArrayOf(0f, D)) for (cz in floatArrayOf(-H - 14f, top)) {
            minX = min(minX, view.x(cx, cy, cz)); maxX = max(maxX, view.x(cx, cy, cz))
            minY = min(minY, view.y(cx, cy, cz)); maxY = max(maxY, view.y(cx, cy, cz))
        }
        if (console) for (cy in floatArrayOf(CASE_Y0, CASE_Y0 + CASE_S)) for (cz in floatArrayOf(-H, -H + CASE_S)) {
            minX = min(minX, view.x(W + 16f, cy, cz)); maxX = max(maxX, view.x(W + 16f, cy, cz))
            minY = min(minY, view.y(W + 16f, cy, cz)); maxY = max(maxY, view.y(W + 16f, cy, cz))
        }
        val k = min(size.width * 0.94f / (maxX - minX), size.height * 0.94f / (maxY - minY))
        val ox = (size.width - (maxX - minX) * k) / 2f - minX * k
        val oy = (size.height - (maxY - minY) * k) / 2f - minY * k

        fun sx(x: Float, y: Float, z: Float) = ox + k * view.x(x, y, z)
        fun sy(x: Float, y: Float, z: Float) = oy + k * view.y(x, y, z)
        fun pt(x: Float, y: Float, z: Float) = Offset(sx(x, y, z), sy(x, y, z))

        /** Draws [block] on the plane through [o] spanned by [u] and [v]; (0,0) of the block is [o]. */
        fun plane(o: Vec, u: Vec, v: Vec, block: DrawScope.() -> Unit) {
            val m = Matrix(
                floatArrayOf(
                    k * view.x(u.x, u.y, u.z), k * view.y(u.x, u.y, u.z), 0f, 0f,
                    k * view.x(v.x, v.y, v.z), k * view.y(v.x, v.y, v.z), 0f, 0f,
                    0f, 0f, 1f, 0f,
                    sx(o.x, o.y, o.z), sy(o.x, o.y, o.z), 0f, 1f
                )
            )
            withTransform({ transform(m) }) { block() }
        }

        val ux = Vec(1f, 0f, 0f)
        val uy = Vec(0f, 1f, 0f)
        val uz = Vec(0f, 0f, -1f)
        val pcx = W * 0.5f
        val pcy = if (console) 112f else D * 0.5f

        // soft shadow under the box
        for (i in 0 until 9) {
            val grow = 3f + i * 3f
            plane(Vec(-grow, -grow, -H - 10f), ux, uy) {
                drawRoundRect(
                    Color.Black.copy(alpha = 0.035f), topLeft = Offset.Zero, size = Size(W + 2 * grow, D + 2 * grow),
                    cornerRadius = CornerRadius(26f + grow)
                )
            }
        }


        // ---- the PlayStation 1: grey body with two raised side blocks (buttons on top), a lower middle part with the memory card
        // slots, and the round lid hinged at the back ----
        val wingW = 70f
        fun face(brushColors: List<Color>, h: Float, w: Float): Brush = Brush.verticalGradient(brushColors, 0f, h)
        fun drawPsxBody() {
            val cw = W - 2 * wingW
            val topColors = listOf(Color(0xFFB6B6B4), Color(0xFFA2A2A0))
            val frontColors = listOf(Color(0xFFA6A6A4), Color(0xFF858583))
            val sideColors = listOf(Color(0xFF9A9A98), Color(0xFF777776))
            val slopeLen = kotlin.math.sqrt(40f * 40f + 20f * 20f)
            // middle part: top, the sloping panel with the memory card slots, the front with the controller ports
            plane(Vec(wingW, 0f, zc), ux, uy) {
                drawRect(Brush.linearGradient(topColors, Offset.Zero, Offset(cw, D)), Offset.Zero, Size(cw, D - 40f))
                // the round recess the lid sits in
                drawCircle(Color.Black.copy(alpha = 0.14f), lidR + 5f, Offset(pcx - wingW, pcy))
            }
            plane(Vec(wingW, D - 40f, zc), ux, Vec(0f, 40f / slopeLen, -20f / slopeLen)) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFA9A9A7), Color(0xFF979795)), 0f, slopeLen), Offset.Zero, Size(cw, slopeLen))
                drawLine(Color.White.copy(alpha = 0.4f), Offset(0f, 0.5f), Offset(cw, 0.5f), 1.4f)
                for (i in 0..1) {
                    val sx0 = cw * (0.30f + i * 0.40f) - 28f
                    drawRoundRect(Color(0xFF6C6C6B), Offset(sx0 - 2f, 6f), Size(60f, 31f), CornerRadius(4f))
                    drawRoundRect(Color(0xFF8A8A89), Offset(sx0, 8f), Size(56f, 27f), CornerRadius(3f))
                    for (j in 0..2) drawRoundRect(Color(0xFF5E5E5D), Offset(sx0 + 5f + j * 17f, 13f), Size(13f, 7f), CornerRadius(1.5f))
                    drawRect(Color(0xFF727271), Offset(sx0 + 4f, 24f), Size(48f, 5f))
                }
            }
            plane(Vec(wingW, D, zc - 20f), ux, uz) {
                val fh = H + zc - 20f
                drawRect(Brush.verticalGradient(frontColors, 0f, fh), Offset.Zero, Size(cw, fh))
                for (i in 0..1) {
                    val px = cw * (0.30f + i * 0.40f) - 20f
                    drawRoundRect(Color(0xFF3C3C3E), Offset(px, fh * 0.28f), Size(40f, 22f), CornerRadius(4f))
                    drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(px, fh * 0.28f), Size(40f, 22f), CornerRadius(4f), style = Stroke(0.9f))
                    drawRect(Color(0xFF1C1C1E), Offset(px + 6f, fh * 0.28f + 7f), Size(28f, 8f))
                }
            }
            // left block: the inner wall, the front and the top (RESET, POWER)
            plane(Vec(wingW, 0f, 0f), uy, uz) {
                drawRect(Brush.verticalGradient(sideColors, 0f, -zc), Offset.Zero, Size(D, -zc))
            }
            plane(Vec(0f, D, 0f), ux, uz) {
                drawRect(Brush.verticalGradient(frontColors, 0f, H), Offset.Zero, Size(wingW, H))
                drawLine(Color.White.copy(alpha = 0.45f), Offset(0f, 0.8f), Offset(wingW, 0.8f), 1.4f)
            }
            plane(Vec(0f, 0f, 0f), ux, uy) {
                drawRoundRect(Brush.linearGradient(topColors, Offset.Zero, Offset(wingW, D)), Offset.Zero, Size(wingW, D), CornerRadius(10f))
                drawRoundRect(Color.White.copy(alpha = 0.4f), Offset.Zero, Size(wingW, D), CornerRadius(10f), style = Stroke(1.2f))
                // RESET: a small round button at the back
                val rc = Offset(wingW * 0.5f + 2f, 62f)
                drawCircle(Color.Black.copy(alpha = 0.18f), 11f, rc + Offset(1.5f, 1.5f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFB2B2B0), Color(0xFF9A9A98)), rc, 10f), 10f, rc)
                drawCircle(Color(0xFF6E6E6D), 10f, rc, style = Stroke(1f))
                val reset = measurer.measure("RESET", TextStyle(fontSize = (5.5f / density).sp, color = Color(0xFF55555A)))
                drawText(reset, topLeft = Offset(rc.x - reset.size.width / 2f, rc.y - reset.size.height / 2f))
                // POWER: the big round button
                val pc = Offset(wingW * 0.5f, 150f)
                drawCircle(Color.Black.copy(alpha = 0.2f), 24f, pc + Offset(2f, 2f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFB8B8B6), Color(0xFFA0A09E)), pc, 23f), 23f, pc)
                drawCircle(Color(0xFF6E6E6D), 23f, pc, style = Stroke(1.2f))
                drawCircle(Color.White.copy(alpha = 0.35f), 20f, pc, style = Stroke(0.8f))
                val power = measurer.measure("POWER", TextStyle(fontSize = (7f / density).sp, fontWeight = FontWeight.Medium, color = Color(0xFF29B39B)))
                drawText(power, topLeft = Offset(pc.x - power.size.width / 2f, pc.y - power.size.height / 2f))
                drawCircle(Color(0xFF38D26B), 2.8f, Offset(wingW * 0.5f - 12f, 190f))
            }
            // right block: the front, the right side with the vents, and the top (OPEN)
            plane(Vec(W - wingW, D, 0f), ux, uz) {
                drawRect(Brush.verticalGradient(frontColors, 0f, H), Offset.Zero, Size(wingW, H))
                drawLine(Color.White.copy(alpha = 0.45f), Offset(0f, 0.8f), Offset(wingW, 0.8f), 1.4f)
            }
            plane(Vec(W, 0f, 0f), uy, uz) {
                drawRect(Brush.verticalGradient(sideColors, 0f, H), Offset.Zero, Size(D, H))
                for (i in 0 until 11) {
                    val vy = 18f + i * 8.5f
                    drawRect(Color(0xFF55555A).copy(alpha = 0.75f), Offset(vy, 10f), Size(3.4f, 30f))
                    drawRect(Color.White.copy(alpha = 0.18f), Offset(vy + 3.4f, 10f), Size(0.9f, 30f))
                }
            }
            plane(Vec(W - wingW, 0f, 0f), ux, uy) {
                drawRoundRect(Brush.linearGradient(topColors, Offset.Zero, Offset(wingW, D)), Offset.Zero, Size(wingW, D), CornerRadius(10f))
                drawRoundRect(Color.White.copy(alpha = 0.4f), Offset.Zero, Size(wingW, D), CornerRadius(10f), style = Stroke(1.2f))
                val oc = Offset(wingW * 0.5f, 160f)
                drawCircle(Color.Black.copy(alpha = 0.2f), 27f, oc + Offset(2f, 2f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFB8B8B6), Color(0xFFA0A09E)), oc, 26f), 26f, oc)
                drawCircle(Color(0xFF6E6E6D), 26f, oc, style = Stroke(1.2f))
                drawCircle(Color.White.copy(alpha = 0.35f), 23f, oc, style = Stroke(0.8f))
                val open = measurer.measure("OPEN", TextStyle(fontSize = (7.5f / density).sp, fontWeight = FontWeight.Medium, color = Color(0xFF3E7FCB)))
                drawText(open, topLeft = Offset(oc.x - open.size.width / 2f, oc.y - open.size.height / 2f))
            }
            // the platter's well and the spindle
            plane(Vec(pcx, pcy, zc), ux, uy) {
                drawCircle(Brush.radialGradient(listOf(Color(0xFF111113), Color(0xFF2A2A2E)), Offset.Zero, lidR - 4f), lidR - 4f, Offset.Zero)
                drawCircle(Color.White.copy(alpha = 0.12f), lidR - 4f, Offset.Zero, style = Stroke(1.2f))
                drawCircle(Color(0xFF55555B), 22f, Offset.Zero)
                drawCircle(Color(0xFF16161A), 16f, Offset.Zero)
            }
            // the game case that leans on the right side, with the box art
            if (casePainter != null) {
                plane(Vec(W + 16f, CASE_Y0 + CASE_S, -H + CASE_S), Vec(0f, -1f, 0f), uz) {
                    drawRoundRect(Color(0xFF0E0E10), Offset(-3f, -3f), Size(CASE_S + 6f, CASE_S + 6f), CornerRadius(3f))
                    with(casePainter) { draw(Size(CASE_S, CASE_S)) }
                    drawRect(
                        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.26f), Color.Transparent, Color.White.copy(alpha = 0.08f)), Offset.Zero, Offset(CASE_S, CASE_S)),
                        size = Size(CASE_S, CASE_S)
                    )
                }
            }
        }

        // the round lid: opaque grey with SONY and the PlayStation logo; its edge is a short wall. Hinged on the back edge of the circle.
        fun drawPsxLid() {
            val ly = cos(lidRad).toFloat()
            val lz = sin(lidRad).toFloat()
            val ox0 = pcx - lidR
            if (lid.value < 0.02f) {
                // the wall: a stack of discs under the top one
                for (i in 12 downTo 1) {
                    plane(Vec(ox0, hingeY, lidBaseZ - i), ux, uy) {
                        drawCircle(Color(0xFF8E8E8C).copy(alpha = 1f), lidR, Offset(lidR, lidR))
                    }
                }
            }
            plane(Vec(ox0, hingeY, lidBaseZ), ux, Vec(0f, ly, lz)) {
                val c = Offset(lidR, lidR)
                val up = lid.value < 0.55f
                drawCircle(
                    Brush.linearGradient(if (up) listOf(Color(0xFFBDBDBB), Color(0xFFA6A6A4)) else listOf(Color(0xFF8C8C8A), Color(0xFF727271)), Offset.Zero, Offset(2 * lidR, 2 * lidR)),
                    lidR, c
                )
                drawCircle(Color.White.copy(alpha = 0.45f), lidR - 0.7f, c, style = Stroke(1.4f))
                if (up) {
                    drawCircle(Color.Black.copy(alpha = 0.06f), lidR * 0.78f, c, style = Stroke(1f))
                    val sony = measurer.measure("SONY", TextStyle(fontSize = (14f / density).sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, color = Color(0xFF2B2B30)))
                    drawText(sony, topLeft = Offset(c.x - sony.size.width / 2f, c.y - lidR * 0.55f))
                    val p = measurer.measure("P", TextStyle(fontSize = (30f / density).sp, fontWeight = FontWeight.Bold, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = Color(0xFFD92B2B)))
                    val ss = measurer.measure("S", TextStyle(fontSize = (30f / density).sp, fontWeight = FontWeight.Bold, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = Color(0xFF1D5FB8)))
                    drawText(p, topLeft = Offset(c.x - p.size.width + 4f, c.y + lidR * 0.02f))
                    drawText(ss, topLeft = Offset(c.x - 4f, c.y + lidR * 0.10f))
                    val word = measurer.measure("PlayStation", TextStyle(fontSize = (13f / density).sp, fontWeight = FontWeight.Bold, color = Color(0xFF222228)))
                    drawText(word, topLeft = Offset(c.x - word.size.width / 2f, c.y + lidR * 0.55f))
                }
            }
        }

        if (console) drawPsxBody()
        else {
        // right side
        plane(Vec(W, 0f, 0f), uy, uz) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF26262A), Color(0xFF0E0E10)), 0f, H), size = Size(D, H))
        }
        // front, with the display, buttons and the volume knob
        plane(Vec(0f, D, 0f), ux, uz) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF303034), Color(0xFF111113)), 0f, H), size = Size(W, H))
            drawLine(Color.White.copy(alpha = 0.18f), Offset(0f, 0.8f), Offset(W, 0.8f), 1.6f)
            // OLED display
            val dx = W * 0.20f
            val dw = W * 0.38f
            drawRoundRect(Color(0xFF050505), Offset(dx, 6f), Size(dw, 26f), CornerRadius(2.5f))
            drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(dx, 6f), Size(dw, 26f), CornerRadius(2.5f), style = Stroke(0.8f))
            val layout = measurer.measure(
                readout(),
                TextStyle(
                    fontSize = (11f / density).sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFA43A)
                )
            )
            // centred in the display, and never wider than it
            drawText(layout, topLeft = Offset(dx + ((dw - layout.size.width) / 2f).coerceAtLeast(3f), 19f - layout.size.height / 2f))
            // jacks and buttons
            for (cx in floatArrayOf(0.07f, 0.14f)) {
                drawCircle(Color(0xFF050506), 4.2f, Offset(W * cx, H * 0.5f))
                drawCircle(Color.White.copy(alpha = 0.22f), 4.2f, Offset(W * cx, H * 0.5f), style = Stroke(1f))
            }
            for (i in 0 until 4) {
                val bx = W * (0.62f + i * 0.055f)
                drawCircle(Color(0xFF2E2E33), 3.6f, Offset(bx, H * (if (i % 2 == 0) 0.36f else 0.64f)))
                drawCircle(Color.White.copy(alpha = 0.2f), 3.6f, Offset(bx, H * (if (i % 2 == 0) 0.36f else 0.64f)), style = Stroke(0.8f))
            }
            val kc = Offset(W * 0.90f, H * 0.5f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF8A8A92), Color(0xFF2A2A2E), Color(0xFF121214)), kc, 12f), 12f, kc)
            drawCircle(Color.White.copy(alpha = 0.35f), 12f, kc, style = Stroke(1f))
            drawLine(Color.White.copy(alpha = 0.75f), kc + Offset(0f, -9f), kc + Offset(0f, -3f), 1.6f, StrokeCap.Round)
        }
        // top surface
        plane(Vec(0f, 0f, 0f), ux, uy) {
            drawRoundRect(
                Brush.linearGradient(listOf(Color(0xFF343438), Color(0xFF1C1C1F)), Offset.Zero, Offset(W, D)),
                Offset.Zero, Size(W, D), CornerRadius(14f)
            )
            drawRoundRect(Color.White.copy(alpha = 0.1f), Offset.Zero, Size(W, D), CornerRadius(14f), style = Stroke(1.4f))

            // the well of the platter
            val c = Offset(pcx, pcy)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF0D0D0F), Color(0xFF232326)), c, 112f), 112f, c)
            drawCircle(Color.White.copy(alpha = 0.12f), 112f, c, style = Stroke(1.4f))
            // the curved arm that carries the laser, and its sled
            drawArc(
                Color(0xFF3D3D42), 105f, 150f, false, Offset(pcx - 96f, pcy - 96f), Size(192f, 192f),
                style = Stroke(17f, cap = StrokeCap.Round)
            )
            drawArc(
                Color.White.copy(alpha = 0.16f), 105f, 150f, false, Offset(pcx - 96f, pcy - 96f), Size(192f, 192f),
                style = Stroke(2f, cap = StrokeCap.Round)
            )
            val sled = Path().apply {
                moveTo(pcx - 18f, pcy + 6f); lineTo(pcx + 70f, pcy + 22f); lineTo(pcx + 76f, pcy + 56f); lineTo(pcx - 8f, pcy + 30f); close()
            }
            drawPath(sled, Color(0xFF2B2B2F))
            drawPath(sled, Color.White.copy(alpha = 0.12f), style = Stroke(1f))
            // spindle
            drawCircle(Color(0xFF55555B), 22f, c)
            drawCircle(Color(0xFF16161A), 16f, c)
            drawCircle(Color.White.copy(alpha = 0.25f), 22f, c, style = Stroke(1.2f))
        }
        }

        // the lid: a smoked glass plate hinged on the back edge
        fun drawLid() {
            val p = Path().apply {
                val a = pt(0f, 0f, 0f); val b = pt(W, 0f, 0f); val c = pt(W, lidY, lidZ); val d = pt(0f, lidY, lidZ)
                moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
            }
            val near = pt(0f, lidY, lidZ)
            val far = pt(W, 0f, 0f)
            drawPath(p, Color(0xFF14181C).copy(alpha = 0.5f - 0.22f * lid.value))
            drawPath(
                p, Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.0f), Color.White.copy(alpha = 0.2f), Color.White.copy(alpha = 0.0f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.0f)),
                    near, far
                )
            )
            drawPath(p, Color.White.copy(alpha = 0.34f), style = Stroke(1.6f))
        }

        val lidBehind = lid.value > 0.18f
        fun lid() { if (console) drawPsxLid() else drawLid() }
        if (lidBehind) lid()

        // the disc, with a shadow on the platter while it hovers above it
        if (shown.value > 0.001f) {
            val a = shown.value
            if (lift.value > 0.02f) {
                plane(Vec(pcx, pcy, zc), ux, uy) {
                    drawCircle(Color.Black.copy(alpha = 0.35f * a * (1f - lift.value)), DISC_R * (1f + lift.value * 0.15f), Offset.Zero)
                }
            }
            plane(Vec(pcx, pcy, discZ), ux, uy) {
                val r = DISC_R
                val disc = Path().apply { addOval(Rect(-r, -r, r, r)) }
                clipPath(disc) {
                    rotate(angle.floatValue, Offset.Zero) {
                        // plain iridescent disc, under the picture while it loads (and when there is none)
                        drawCircle(
                            Brush.sweepGradient(
                                listOf(
                                    Color(0xFFE7E9EE), Color(0xFFBFE6F2), Color(0xFFF3C8E4), Color(0xFFE7E9EE),
                                    Color(0xFFF6EBB5), Color(0xFFC6F0D3), Color(0xFFE7E9EE), Color(0xFFBFE6F2), Color(0xFFE7E9EE)
                                ), Offset.Zero
                            ), r, Offset.Zero, alpha = a
                        )
                        var rr = r * 0.34f
                        while (rr < r * 0.98f) {
                            drawCircle(Color.Black.copy(alpha = 0.05f * a), rr, Offset.Zero, style = Stroke(0.6f))
                            rr += r * 0.045f
                        }
                        if (console && print != null) drawPsxDiscPrint(print, r, a, measurer, density)
                        else if (painter != null) {
                            withTransform({ translate(-r, -r) }) { with(painter) { draw(Size(2 * r, 2 * r), alpha = a) } }
                        }
                    }
                    // fixed shine, so the rotation can be seen on a plain picture
                    drawCircle(
                        Brush.sweepGradient(
                            listOf(
                                Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0f),
                                Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.2f), Color.White.copy(alpha = 0f)
                            ), Offset.Zero
                        ), r, Offset.Zero, alpha = a
                    )
                }
                drawCircle(Color.Black.copy(alpha = 0.25f * a), r - 0.5f, Offset.Zero, style = Stroke(1f))
                drawCircle(Color.White.copy(alpha = 0.5f * a), r * 0.24f, Offset.Zero)
                drawCircle(Color.Black.copy(alpha = 0.16f * a), r * 0.24f, Offset.Zero, style = Stroke(0.8f))
                drawCircle(Color(0xFF1A1A1E).copy(alpha = a), r * 0.085f, Offset.Zero)
            }
            // spindle cap through the hole of the disc
            if (lift.value < 0.03f) {
                plane(Vec(pcx, pcy, zc), ux, uy) {
                    drawCircle(Color(0xFF9A9AA2), 5.5f, Offset.Zero)
                    drawCircle(Color(0xFF3A3A40), 3.2f, Offset.Zero)
                }
            }
        }

        if (!lidBehind) lid()
    }
}

/** The printed side of a PlayStation 1 disc, drawn on the disc plane (the centre is (0,0)): black, the PlayStation mark, the title, serial and region. */
private fun DrawScope.drawPsxDiscPrint(print: DiscPrint, r: Float, a: Float, measurer: androidx.compose.ui.text.TextMeasurer, density: Float) {
    drawCircle(Brush.radialGradient(listOf(Color(0xFF232327), Color(0xFF08080A)), Offset.Zero, r), r, Offset.Zero, alpha = a)
    drawCircle(print.accent.copy(alpha = 0.9f * a), r * 0.9f, Offset.Zero, style = Stroke(r * 0.05f))
    drawCircle(Color.White.copy(alpha = 0.16f * a), r * 0.8f, Offset.Zero, style = Stroke(0.8f))
    fun line(text: String, size: Float, y: Float, color: Color, bold: Boolean, italic: Boolean = false, maxLines: Int = 1) {
        val lay = measurer.measure(
            text,
            TextStyle(
                fontSize = (size / density).sp, color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            ),
            maxLines = maxLines,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            constraints = androidx.compose.ui.unit.Constraints(maxWidth = (r * 1.2f).toInt())
        )
        drawText(lay, topLeft = Offset(-lay.size.width / 2f, y - lay.size.height / 2f), alpha = a)
    }
    line("PlayStation", 9f, -r * 0.62f, Color(0xFFE9E9EE), bold = true, italic = true)
    line(print.title, 9.5f, -r * 0.14f, Color.White, bold = true, maxLines = 3)
    line(listOf(print.serial, print.region).filter { it.isNotBlank() }.joinToString("  "), 6.5f, r * 0.66f, Color(0xFFB9B9C2), bold = false)
}
