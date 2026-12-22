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
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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
private const val W_PS2 = 330f      // the PlayStation 2 Slim: wide, deep and very flat
private const val D_PS2 = 218f
private const val H_PS2 = 40f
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
internal class DiscPrint(val title: String, val serial: String, val region: String, val accent: Color, val ps2: Boolean = false)

/** The player with its lid, a disc that is lowered into it / lifted out of it, and the disc spinning inside. */
@Composable
internal fun DiscPlayerScene(
    face: String?,
    discInside: Boolean,
    trayOpen: Boolean,
    ghost: Boolean,
    speed: Float,
    /** No device yet: only the bare disc hovers (before a disc is in, and while it is being read). It then settles into the device. */
    standalone: Boolean = false,
    /** Nothing in the drive yet: the bare disc is only a faint outline with a pulsing glow (like the Wii's Disc Channel), with [waitingLabel] under it. */
    waiting: Boolean = false,
    waitingLabel: String? = null,
    readout: () -> String,
    /** Draw a PlayStation 1 instead of the CD player; [print] is drawn on the disc when there is no picture of it ([face]). */
    console: Boolean = false,
    /** Draw a PlayStation 2 Slim (the disc under its lid, which is the right part of the top). */
    ps2: Boolean = false,
    print: DiscPrint? = null,
    modifier: Modifier = Modifier
) {
    // --- animation state: lid (0 closed .. 1 open), lift of the disc (0 seated .. 1 high above), opacity of the disc ---
    val lid = remember { Animatable(if (trayOpen && !standalone) 1f else 0f) }
    val lift = remember { Animatable(if (discInside || standalone) (if (standalone) 1f else 0f) else 1f) }
    val shown = remember { Animatable(if (discInside || standalone) 1f else 0f) }
    val device = remember { Animatable(if (standalone) 0f else 1f) }     // how much of the player is there (0 = only the bare disc)
    LaunchedEffect(standalone, discInside, trayOpen) {
        val lidTarget = if (trayOpen) 1f else 0f
        if (standalone) {
            // the bare disc: it is lifted out of the player if it was in, then the player fades away
            if (device.value > 0.001f) {
                lid.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
                shown.snapTo(1f)
                lift.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
                device.animateTo(0f, tween(550))
                lid.snapTo(0f)
            } else {
                if (shown.value < 0.5f) lift.snapTo(1f)
                coroutineScope {
                    launch { shown.animateTo(1f, tween(450)) }
                    launch { lift.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
                }
            }
        } else if (discInside) {
            if (lift.value > 0.001f || shown.value < 0.999f || device.value < 0.999f) {
                // the player appears under the hovering disc, its lid opens, the disc is lowered in and the lid closes
                if (shown.value < 0.5f) lift.snapTo(1f)
                coroutineScope {
                    launch { device.animateTo(1f, tween(650)) }
                    launch { shown.animateTo(1f, tween(260)) }
                    launch { lid.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
                }
                lift.animateTo(0f, tween(900, easing = LinearOutSlowInEasing))
                lid.animateTo(lidTarget, tween(500, easing = FastOutSlowInEasing))
            } else lid.animateTo(lidTarget, tween(450, easing = FastOutSlowInEasing))
        } else {
            device.animateTo(1f, tween(400))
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
    // the model of the player stays as it was while it fades away, and changes (CD player <-> PlayStation) only when a new one appears
    var isConsole by remember { androidx.compose.runtime.mutableStateOf(console) }
    var isPs2 by remember { androidx.compose.runtime.mutableStateOf(ps2) }
    LaunchedEffect(standalone, console, ps2) { if (!standalone) { isConsole = console; isPs2 = ps2 } }

    // --- spin: the speed eases between "reading" (fast) and "playing" (slow) ---
    val easedSpeed by animateFloatAsState(speed, animationSpec = tween(1600, easing = FastOutSlowInEasing), label = "discSpeed")
    val speedNow by rememberUpdatedState(easedSpeed)
    val waitAmt by animateFloatAsState(if (waiting && standalone) 1f else 0f, animationSpec = tween(700, easing = FastOutSlowInEasing), label = "waitAmt")
    val labelColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    val loneSpin by animateFloatAsState(if (standalone) 1f else 0f, animationSpec = tween(500), label = "loneSpin")
    val clock = remember { mutableFloatStateOf(0f) }
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { t ->
                if (last != 0L) {
                    angle.floatValue = (angle.floatValue + speedNow * max(1f - lift.value, loneSpin) * (t - last) / 1_000_000_000f) % 360f
                    clock.floatValue += (t - last) / 1_000_000_000f
                }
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
    val W = if (isConsole) 356f else if (isPs2) W_PS2 else W_CD
    val D = if (isConsole) 253f else if (isPs2) D_PS2 else D_CD
    val H = if (isConsole) 54f else if (isPs2) H_PS2 else H_CD
    val psLogo = remember {
        try { DiscPlayerLogo::class.java.getResourceAsStream("/ps-logo.png")?.use { androidx.compose.ui.res.loadImageBitmap(it) } } catch (_: Exception) { null }
    }
    val zc = if (isConsole) -14f else if (isPs2) -4f else 0f           // the level of the platter's surround (the PlayStation's middle part is lower than its sides)
    val lidR = if (isConsole) 102f else 87f                               // the PlayStation's round lid
    val lidD = if (isConsole) 2 * lidR else if (isPs2) D else D_CD   // how deep the lid is (hinge to far edge)
    val ovR = if (isPs2) 10f else 0f                // how far the PlayStation 2's top slab sticks out to the right
    val lidX0 = if (isPs2) W * 0.42f else 0f       // the PlayStation 2's lid is the right part of the top, behind the stripe
    val pcxM = if (isPs2) lidX0 + (W + ovR - lidX0) / 2f else W * 0.5f      // the centre of the disc in the box
    val pcyM = if (isConsole) 129f else if (isPs2) lidD * 0.5f + 2f else D * 0.5f
    val hingeY = if (isConsole) 129f - lidR else 0f
    val lidBaseZ = if (isConsole) -6f else 0f      // the PlayStation's lid: its top, a little above the floor it sits on
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current.density

    Canvas(modifier = modifier.fillMaxSize().alpha(dim)) {
        // without a player the disc is seen straight on (like the Wii's Disc Channel); the camera tilts as the player appears
        val view = View(32f * device.value, 90f - 50f * device.value)
        val lidA = lid.value * LID_MAX
        val lidRad = Math.toRadians(lidA.toDouble())
        val lidY = lidD * cos(lidRad).toFloat()
        val lidZ = lidD * sin(lidRad).toFloat()
        val discZ = DISC_Z + zc + lift.value * LIFT
        val discR = if (isConsole) 84f else DISC_R

        // fit the whole scene (body, the open lid, the hovering disc) into the canvas; follows the animation, so the camera
        // moves in a little while everything is closed
        val top = max(lidBaseZ + lidZ, if (shown.value > 0f) discZ + 10f else 0f).coerceAtLeast(14f)
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        for (cx in floatArrayOf(0f, W + ovR)) for (cy in floatArrayOf(0f, D)) for (cz in floatArrayOf(-H - 14f, top)) {
            minX = min(minX, view.x(cx, cy, cz)); maxX = max(maxX, view.x(cx, cy, cz))
            minY = min(minY, view.y(cx, cy, cz)); maxY = max(maxY, view.y(cx, cy, cz))
        }
        // with no player (device = 0) the camera frames the stage: the disc (or the two sample discs), the floor and the reflection
        val dc = device.value
        if (dc < 0.999f) {
            val pcx0 = pcxM
            val pcy0 = pcyM
            val hw = discR * 1.4f
            var dMinX = Float.MAX_VALUE; var dMaxX = -Float.MAX_VALUE; var dMinY = Float.MAX_VALUE; var dMaxY = -Float.MAX_VALUE
            for (px in floatArrayOf(pcx0 - hw, pcx0 + hw)) for (py in floatArrayOf(pcy0 - discR * 1.15f, pcy0 + discR * 2.3f)) {
                dMinX = min(dMinX, view.x(px, py, discZ)); dMaxX = max(dMaxX, view.x(px, py, discZ))
                dMinY = min(dMinY, view.y(px, py, discZ)); dMaxY = max(dMaxY, view.y(px, py, discZ))
            }
            for (n in 0 until 24) {
                val t = n * (2f * Math.PI.toFloat() / 24f)
                val px = pcx0 + discR * cos(t); val py = pcy0 + discR * sin(t)
                dMinX = min(dMinX, view.x(px, py, discZ)); dMaxX = max(dMaxX, view.x(px, py, discZ))
                dMinY = min(dMinY, view.y(px, py, discZ)); dMaxY = max(dMaxY, view.y(px, py, discZ))
            }
            minX = dMinX + (minX - dMinX) * dc; maxX = dMaxX + (maxX - dMaxX) * dc
            minY = dMinY + (minY - dMinY) * dc; maxY = dMaxY + (maxY - dMaxY) * dc
        }
        val k = min(size.width * 0.94f / (maxX - minX), size.height * 0.94f / (maxY - minY))
        val ox = (size.width - (maxX - minX) * k) / 2f - minX * k
        val oy = (size.height - (maxY - minY) * k) / 2f - minY * k

        fun sx(x: Float, y: Float, z: Float) = ox + k * view.x(x, y, z)
        fun sy(x: Float, y: Float, z: Float) = oy + k * view.y(x, y, z)
        fun pt(x: Float, y: Float, z: Float) = Offset(sx(x, y, z), sy(x, y, z))

        /** Draws [block] on the plane through [o] spanned by [u] and [v]; (0,0) of the block is [o]. */
        fun plane(o: Vec, u: Vec, v: Vec, dy: Float = 0f, block: DrawScope.() -> Unit) {
            val m = Matrix(
                floatArrayOf(
                    k * view.x(u.x, u.y, u.z), k * view.y(u.x, u.y, u.z), 0f, 0f,
                    k * view.x(v.x, v.y, v.z), k * view.y(v.x, v.y, v.z), 0f, 0f,
                    0f, 0f, 1f, 0f,
                    sx(o.x, o.y, o.z), sy(o.x, o.y, o.z) + dy, 0f, 1f
                )
            )
            withTransform({ transform(m) }) { block() }
        }

        val ux = Vec(1f, 0f, 0f)
        val uy = Vec(0f, 1f, 0f)
        val uz = Vec(0f, 0f, -1f)
        val pcx = pcxM
        val pcy = pcyM

        // the player (everything but the disc) fades in and out as a layer
        fun deviceLayer(block: DrawScope.() -> Unit) {
            val a = device.value
            if (a <= 0.001f) return
            if (a >= 0.999f) { block(); return }
            drawIntoCanvas { c ->
                val paint = androidx.compose.ui.graphics.Paint().apply { alpha = a }
                c.saveLayer(Rect(Offset.Zero, size), paint)
                block()
                c.restore()
            }
        }
        // soft shadow under the box
        fun drawBoxShadow() {
            for (i in 0 until 9) {
                val grow = 3f + i * 3f
                plane(Vec(-grow, -grow, -H - 10f), ux, uy) {
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.035f), topLeft = Offset.Zero, size = Size(W + 2 * grow, D + 2 * grow),
                        cornerRadius = CornerRadius(26f + grow)
                    )
                }
            }
        }


        // ---- the PlayStation 1 (SCPH-1001): two tall side blocks (POWER / RESET and OPEN near their fronts), a lower middle with the round lid,
        // and in front of the lid a sloping panel with the two memory card slots that face up; the controller ports are below it ----
        val wingW = 92f
        val stepZ = -14f            // the level of the middle floor (the lid sits on it); the front is one flat vertical panel
        fun drawPsxBody() {
            val topColors = listOf(Color(0xFFB7B7B5), Color(0xFFA5A5A3))
            val floorColors = listOf(Color(0xFFAEAEAC), Color(0xFF9E9E9C))
            val frontColors = listOf(Color(0xFFA2A29F), Color(0xFF858583))
            val sideColors = listOf(Color(0xFF93938F), Color(0xFF777774))
            val cw = W - 2 * wingW
            // the right side
            plane(Vec(W, 0f, 0f), uy, uz) {
                drawRect(Brush.verticalGradient(sideColors, 0f, H), Offset.Zero, Size(D, H))
                drawLine(Color.White.copy(alpha = 0.3f), Offset(0f, 0.8f), Offset(D, 0.8f), 1.2f)
            }
            // the middle floor (the lid sits on it) with the well for the disc
            plane(Vec(wingW, 0f, stepZ), ux, uy) {
                drawRect(Brush.linearGradient(floorColors, Offset.Zero, Offset(cw, D)), Offset.Zero, Size(cw, D))
                drawRect(Color.Black.copy(alpha = 0.1f), Offset.Zero, Size(cw, 3f))
            }
            // the inner wall of the left block (faces right), down to the floor and along the sloping panel
            plane(Vec(wingW, 0f, 0f), uy, uz) {
                val cut = lidR + 6f
                val half = if (cut > pcx - wingW) kotlin.math.sqrt(cut * cut - (pcx - wingW) * (pcx - wingW)) else 0f
                val brush = Brush.verticalGradient(sideColors, 0f, -stepZ)
                if (half <= 0f) drawRect(brush, Offset.Zero, Size(D, -stepZ))
                else {
                    drawRect(brush, Offset.Zero, Size(pcy - half, -stepZ))
                    drawRect(brush, Offset(pcy + half, 0f), Size(D - pcy - half, -stepZ))
                }
                drawLine(Color.White.copy(alpha = 0.3f), Offset(0f, 0.8f), Offset(D, 0.8f), 1.2f)
            }
            // the round recess of the lid: it reaches under the two side blocks, which are cut away around it
            plane(Vec(0f, 0f, stepZ), ux, uy) {
                val c = Offset(pcx, pcy)
                drawCircle(Brush.linearGradient(floorColors, Offset(0f, 0f), Offset(W, D)), lidR + 6f, c)
                drawCircle(Color.Black.copy(alpha = 0.2f), lidR + 4f, c)
                drawCircle(Brush.radialGradient(listOf(Color(0xFF111113), Color(0xFF2A2A2E)), c, lidR - 4f), lidR - 4f, c)
                drawCircle(Color.White.copy(alpha = 0.12f), lidR - 4f, c, style = Stroke(1.2f))
                drawCircle(Color(0xFF55555B), 20f, c)
                drawCircle(Color(0xFF16161A), 14f, c)
            }
            // the wall of the round cut-out in the side blocks: rings from the top edge down to the floor (the near half is covered by the block tops)
            for (k in 0..14) plane(Vec(0f, 0f, -k.toFloat()), ux, uy) {
                drawCircle(Color(0xFF7E7E7C).copy(alpha = 1f), lidR + 6f, Offset(pcx, pcy), style = Stroke(2.2f))
            }
            // the front: one flat panel; the middle part carries the memory card slots (top row) and the controller ports (below)
            plane(Vec(0f, D, 0f), ux, uz) {
                drawRect(Brush.verticalGradient(frontColors, 0f, H), Offset.Zero, Size(wingW, H))
                drawRect(Brush.verticalGradient(frontColors, 0f, H), Offset(W - wingW, 0f), Size(wingW, H))
                drawRect(Brush.verticalGradient(listOf(Color(0xFFA6A6A4), Color(0xFF878785)), -stepZ, H), Offset(wingW, -stepZ), Size(cw, H + stepZ))
                drawLine(Color.White.copy(alpha = 0.4f), Offset(0f, 0.8f), Offset(wingW, 0.8f), 1.4f)
                drawLine(Color.White.copy(alpha = 0.4f), Offset(W - wingW, 0.8f), Offset(W, 0.8f), 1.4f)
                drawLine(Color.White.copy(alpha = 0.4f), Offset(wingW, -stepZ + 0.6f), Offset(W - wingW, -stepZ + 0.6f), 1.2f)
            }
            // the two side blocks: tops with the buttons near the front (the lid is behind them)
            plane(Vec(0f, 0f, 0f), ux, uy) {
              clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(pcx, pcy), lidR + 6f)) }, androidx.compose.ui.graphics.ClipOp.Difference) {
                drawRoundRect(Brush.linearGradient(topColors, Offset.Zero, Offset(wingW, D)), Offset.Zero, Size(wingW, D), CornerRadius(12f))
                drawRoundRect(Color.White.copy(alpha = 0.5f), Offset.Zero, Size(wingW, D), CornerRadius(12f), style = Stroke(1.4f))
                // RESET (small) and POWER (big), both near the front
                val rc = Offset(wingW * 0.5f - 14f, 150f)
                drawCircle(Color.Black.copy(alpha = 0.2f), 11f, rc + Offset(1.5f, 1.5f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFB4B4B2), Color(0xFF9B9B99)), rc, 10f), 10f, rc)
                drawCircle(Color(0xFF6E6E6D), 10f, rc, style = Stroke(1f))
                val reset = measurer.measure("RESET", TextStyle(fontSize = (5.2f / density).sp, color = Color(0xFF55555A)))
                drawText(reset, topLeft = Offset(rc.x - reset.size.width / 2f, rc.y - reset.size.height / 2f))
                val pc = Offset(wingW * 0.5f, 203f)
                drawCircle(Color.Black.copy(alpha = 0.22f), 25f, pc + Offset(2f, 2f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFBBBBB9), Color(0xFFA2A2A0)), pc, 24f), 24f, pc)
                drawCircle(Color(0xFF6E6E6D), 24f, pc, style = Stroke(1.2f))
                drawCircle(Color.White.copy(alpha = 0.35f), 21f, pc, style = Stroke(0.8f))
                val power = measurer.measure("POWER", TextStyle(fontSize = (7f / density).sp, fontWeight = FontWeight.Medium, color = Color(0xFF29B39B)))
                drawText(power, topLeft = Offset(pc.x - power.size.width / 2f, pc.y - power.size.height / 2f))
                drawRoundRect(Color(0xFF33333A), Offset(pc.x - 2f, 233f), Size(4f, 14f), CornerRadius(1.5f))
              }
            }
            plane(Vec(W - wingW, 0f, 0f), ux, uy) {
              clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(pcx - (W - wingW), pcy), lidR + 6f)) }, androidx.compose.ui.graphics.ClipOp.Difference) {
                drawRoundRect(Brush.linearGradient(topColors, Offset.Zero, Offset(wingW, D)), Offset.Zero, Size(wingW, D), CornerRadius(12f))
                drawRoundRect(Color.White.copy(alpha = 0.5f), Offset.Zero, Size(wingW, D), CornerRadius(12f), style = Stroke(1.4f))
                val oc = Offset(wingW * 0.5f, 203f)
                drawCircle(Color.Black.copy(alpha = 0.22f), 27f, oc + Offset(2f, 2f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFBBBBB9), Color(0xFFA2A2A0)), oc, 26f), 26f, oc)
                drawCircle(Color(0xFF6E6E6D), 26f, oc, style = Stroke(1.2f))
                drawCircle(Color.White.copy(alpha = 0.35f), 23f, oc, style = Stroke(0.8f))
                val open = measurer.measure("OPEN", TextStyle(fontSize = (7.5f / density).sp, fontWeight = FontWeight.Medium, color = Color(0xFF3E7FCB)))
                drawText(open, topLeft = Offset(oc.x - open.size.width / 2f, oc.y - open.size.height / 2f))
              }
            }
        }

        // the round lid: plain opaque grey (no logos); its edge is a short wall. Hinged on the back edge of the circle.
        fun drawPsxLid() {
            val ly = cos(lidRad).toFloat()
            val lz = sin(lidRad).toFloat()
            val ox0 = pcx - lidR
            if (lid.value < 0.02f) {
                // the wall: a stack of discs under the top one
                for (i in 7 downTo 1) {
                    plane(Vec(ox0, hingeY, lidBaseZ - i), ux, uy) {
                        drawCircle(Color(0xFF8E8E8C), lidR, Offset(lidR, lidR))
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
                    // the original colour logo in the middle of the lid
                    psLogo?.let { img ->
                        val lw = lidR * 0.46f
                        val lh = lw * img.height / img.width
                        drawImage(img, dstOffset = androidx.compose.ui.unit.IntOffset((c.x - lw / 2f).toInt(), (c.y - lh / 2f).toInt()), dstSize = androidx.compose.ui.unit.IntSize(lw.toInt(), lh.toInt()), filterQuality = FilterQuality.High)
                    }
                }
            }
        }

        // ---- the PlayStation 2 Slim: a flat black box. Its top is a left panel, a narrow stripe with the PS2 mark and the lid (the right
        // part), which opens at the back; the front carries the memory card flaps, controller ports, eject button, USB ports and vents ----
        fun drawPs2Body() {
            val ov = 7f                  // the top slab reaches this far past the front panel
            val lipH = H * 0.14f         // and is this thick
            // the right side: the body, and over it the thicker top slab that sticks out at the front
            plane(Vec(W, 0f, 0f), uy, uz) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF28282C), Color(0xFF0B0B0D)), 0f, H), Offset.Zero, Size(D - ov, H))
                drawLine(Color.White.copy(alpha = 0.09f), Offset(0f, H * 0.62f), Offset(D - ov, H * 0.62f), 1f)
            }
            plane(Vec(W + ovR, 0f, 0f), uy, uz) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF303035), Color(0xFF131316)), 0f, lipH), Offset.Zero, Size(D, lipH))
                drawLine(Color.White.copy(alpha = 0.26f), Offset(0f, 0.8f), Offset(D, 0.8f), 1.4f)
            }
            // the front panel, set back under the top slab: only the eject button, the vents and the IR window
            plane(Vec(0f, D - ov, 0f), ux, uz) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF232327), Color(0xFF0F0F11)), 0f, H), Offset.Zero, Size(W, H))
                // the shadow of the overhang (a light one, so the front stays readable)
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.3f), Color.Transparent), 0f, H * 0.22f), Offset(0f, lipH), Size(W, H * 0.22f))
                val by = H * 0.38f
                val bh = H * 0.26f
                // the eject button at the left end of the lid: a raised key with the blue triangle
                val ex = lidX0 + 6f
                val ew = W * 0.125f
                drawRoundRect(Color.Black.copy(alpha = 0.5f), Offset(ex + 0.8f, by + 0.9f), Size(ew, bh), CornerRadius(2f))
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF3A3A40), Color(0xFF25252A)), by, by + bh), Offset(ex, by), Size(ew, bh), CornerRadius(2f))
                drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(ex, by), Size(ew, bh), CornerRadius(2f), style = Stroke(0.8f))
                val tri = Path().apply {
                    val cx = ex + ew / 2f; val cy = by + bh * 0.40f
                    moveTo(cx, cy - 2.6f); lineTo(cx + 3.6f, cy + 1.6f); lineTo(cx - 3.6f, cy + 1.6f); close()
                    moveTo(cx - 3.6f, cy + 2.8f); lineTo(cx + 3.6f, cy + 2.8f); lineTo(cx + 3.6f, cy + 3.8f); lineTo(cx - 3.6f, cy + 3.8f); close()
                }
                drawPath(tri, Color(0xFF58A6FF))
                // the original colour logo in the middle of the lid
                psLogo?.let { img ->
                    val lh = H * 0.40f
                    val lw = lh * img.width / img.height
                    drawImage(img, dstOffset = androidx.compose.ui.unit.IntOffset((pcx - lw / 2f).toInt(), (H * 0.33f).toInt()), dstSize = androidx.compose.ui.unit.IntSize(lw.toInt(), lh.toInt()), filterQuality = FilterQuality.High)
                }
                // RESET and power at the right end
                val rw = W * 0.15f
                val rx = W + ovR - 6f - rw
                drawRoundRect(Color.Black.copy(alpha = 0.5f), Offset(rx + 0.8f, by + 0.9f), Size(rw, bh), CornerRadius(2f))
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF3A3A40), Color(0xFF25252A)), by, by + bh), Offset(rx, by), Size(rw, bh), CornerRadius(2f))
                drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(rx, by), Size(rw, bh), CornerRadius(2f), style = Stroke(0.8f))
                val reset = measurer.measure("RESET", TextStyle(fontSize = (4.2f / density).sp, color = Color(0xFF9A9AA2)))
                drawText(reset, topLeft = Offset(rx + 3f, by + bh / 2f - reset.size.height / 2f))
                val pw = measurer.measure("I/\u23FB", TextStyle(fontSize = (4.6f / density).sp, color = Color(0xFF3BC4B4)))
                drawText(pw, topLeft = Offset(rx + rw - pw.size.width - 3f, by + bh / 2f - pw.size.height / 2f))
                // the vents
                for (i in 0..3) drawRoundRect(Color.Black.copy(alpha = 0.85f), Offset(W * 0.70f, H * 0.50f + i * H * 0.11f), Size(W * 0.17f, 2.4f), CornerRadius(1f))
                // the IR receiver
                drawRoundRect(Color(0xFF0B0B0E), Offset(W * 0.925f, H * 0.5f), Size(W * 0.038f, H * 0.34f), CornerRadius(1.5f))
                drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(W * 0.925f, H * 0.5f), Size(W * 0.038f, H * 0.34f), CornerRadius(1.5f), style = Stroke(0.7f))
            }
            // the front edge of the top slab: a thin plain edge, no separate strip
            plane(Vec(0f, D, 0f), ux, uz) {
                drawRect(Brush.horizontalGradient(listOf(Color(0xFF2A2A2F), Color(0xFF1C1C20)), 0f, W + ovR), Offset.Zero, Size(W + ovR, lipH))
                drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, 0.8f), Offset(W + ovR, 0.8f), 1.4f)
            }
            // the top: the left panel, the stripe with the PS2 mark and, on the right, the lid's recess with the platter
            plane(Vec(0f, 0f, 0f), ux, uy) {
                drawRoundRect(
                    Brush.linearGradient(listOf(Color(0xFF38383E), Color(0xFF1E1E22)), Offset.Zero, Offset(W, D)),
                    Offset.Zero, Size(W + ovR, D), CornerRadius(6f)
                )
                drawRoundRect(Color.White.copy(alpha = 0.12f), Offset.Zero, Size(W + ovR, D), CornerRadius(6f), style = Stroke(1.2f))
                // the stripe across the console, with the PS2 mark
                val sx0 = lidX0 - 14f
                drawRect(Color(0xFF0C0C0E), Offset(sx0, 0f), Size(14f, D))
                drawRect(Color.White.copy(alpha = 0.1f), Offset(sx0, 0f), Size(0.9f, D))
                drawRect(Color.White.copy(alpha = 0.07f), Offset(lidX0 - 0.9f, 0f), Size(0.9f, D))
                // the tray under the lid (after the real one): a rounded recess for the disc, the laser sled running from the spindle to the back,
                // two round dents at the front corners and the "never touch the lens" label
                val c = Offset(pcx, pcy)
                val x1 = W + ovR
                drawRoundRect(Color(0xFF0B0B0D), Offset(lidX0 + 5f, 4f), Size(x1 - lidX0 - 10f, lidD - 8f), CornerRadius(5f))
                drawRoundRect(Color.White.copy(alpha = 0.08f), Offset(lidX0 + 5f, 4f), Size(x1 - lidX0 - 10f, lidD - 8f), CornerRadius(5f), style = Stroke(1f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFF111114), Color(0xFF1E1E22)), c, 94f), 94f, c)
                drawCircle(Color.White.copy(alpha = 0.1f), 94f, c, style = Stroke(1.1f))
                // the two dents in the front corners
                for (dx in floatArrayOf(lidX0 + 34f, x1 - 34f)) {
                    val dc = Offset(dx, lidD - 34f)
                    drawCircle(Color(0xFF0E0E10), 24f, dc)
                    drawCircle(Color.White.copy(alpha = 0.1f), 24f, dc, style = Stroke(1f))
                }
                // the sled
                drawRoundRect(Color(0xFF29272A), Offset(pcx - 11f, 9f), Size(22f, pcy - 9f), CornerRadius(2f))
                drawRoundRect(Color.White.copy(alpha = 0.1f), Offset(pcx - 11f, 9f), Size(22f, pcy - 9f), CornerRadius(2f), style = Stroke(0.8f))
                drawRect(Color(0xFF8D5524), Offset(pcx - 6f, pcy - 50f), Size(12f, 30f))
                drawRect(Color(0xFF45464C), Offset(pcx - 8f, 18f), Size(16f, 24f))
                drawCircle(Color(0xFF0A0A0C), 3.2f, Offset(pcx, 30f))
                // the label
                drawRoundRect(Color(0xFF2B2B30), Offset(pcx - 38f, lidD - 28f), Size(76f, 14f), CornerRadius(1.5f))
                val lens = measurer.measure("NEVER TOUCH THE LENS.", TextStyle(fontSize = (3.4f / density).sp, color = Color(0xFF7E7E86)))
                drawText(lens, topLeft = Offset(pcx - lens.size.width / 2f, lidD - 21f - lens.size.height / 2f))
                // the spindle
                drawCircle(Color(0xFF1A1A1D), 26f, c)
                drawCircle(Color(0xFF55555B), 22f, c)
                drawCircle(Color(0xFF16161A), 15f, c)
                drawCircle(Color.White.copy(alpha = 0.25f), 22f, c, style = Stroke(1.1f))
            }
        }

        deviceLayer {
        drawBoxShadow()
        if (isConsole) drawPsxBody()
        else if (isPs2) drawPs2Body()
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
        }   // deviceLayer

        // the lid: a smoked glass plate hinged on the back edge
        fun drawLid() {
            val p = Path().apply {
                val a = pt(lidX0, 0f, 0f); val b = pt(W + ovR, 0f, 0f); val c = pt(W + ovR, lidY, lidZ); val d = pt(lidX0, lidY, lidZ)
                moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
            }
            val near = pt(lidX0, lidY, lidZ)
            val far = pt(W + ovR, 0f, 0f)
            if (isPs2) {
                // the PlayStation 2's lid is plain, opaque black plastic (its underside is a little darker)
                val under = lid.value > 0.5f
                drawPath(p, Brush.linearGradient(if (under) listOf(Color(0xFF1B1B1F), Color(0xFF0B0B0D)) else listOf(Color(0xFF2C2C31), Color(0xFF232327)), near, far))
                drawPath(p, Color.White.copy(alpha = 0.3f), style = Stroke(1.4f))
                return
            }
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
        fun lid() { deviceLayer { if (isConsole) drawPsxLid() else drawLid() } }
        if (lidBehind) lid()

        // ---- the disc(s) ----
        /** A disc (picture, rings, shine and hole) around the origin of the current coordinates, radius [r]. */
        fun DrawScope.drawDiscBody(r: Float, a: Float, rot: Float, picture: Boolean) {
            val disc = Path().apply { addOval(Rect(-r, -r, r, r)) }
            clipPath(disc) {
                rotate(rot, Offset.Zero) {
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
                    if (picture) {
                        if (painter != null) {
                            withTransform({ translate(-r, -r) }) { with(painter) { draw(Size(2 * r, 2 * r), alpha = a) } }
                        } else if ((isConsole || isPs2) && print != null) drawPsxDiscPrint(print, r, a, measurer, density)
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
        val fa = 1f - device.value                  // how much of the straight-on stage there is (floor, reflection, sample discs)
        val cC = pt(pcx, pcy, discZ)
        val rpx = discR * k
        val bobPx = kotlin.math.sin(clock.floatValue * 1.7f) * rpx * 0.022f * fa * lift.value
        val floorY = cC.y + rpx * 1.12f
        val stageA = shown.value * fa
        val realA = shown.value * (1f - waitAmt)    // the disc that is really in (or being read)
        val sampleA = stageA * waitAmt              // the sample disc of the "insert a disc" screen

        /** A disc of screen radius [rr] at [c], drawn straight on. */
        fun discAt(c: Offset, rr: Float, block: DrawScope.() -> Unit) {
            withTransform({ translate(c.x, c.y); scale(rr / discR, rr / discR, Offset.Zero) }) { block() }
        }
        val cdC = cC                                // the sample disc sits where the real one will be
        if (stageA > 0.01f) {
            // soft shadows on the floor under the discs
            fun floorShadow(cx: Float, rr: Float, al: Float) {
                for (i in 0 until 6) {
                    val g = 1f - i / 6f
                    drawOval(
                        Color.Black.copy(alpha = 0.05f * al * g), Offset(cx - rr * (0.55f + 0.3f * g), floorY - rr * 0.045f * g),
                        Size(rr * 2f * (0.55f + 0.3f * g), rr * 0.09f * g)
                    )
                }
            }
            floorShadow(cC.x, rpx * 1.1f, realA * fa)
            // the reflections: the same discs mirrored in the floor, fading out below it
            drawIntoCanvas { c ->
                c.saveLayer(Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint())
                withTransform({ scale(1f, -1f, Offset(0f, floorY)) }) {
                    if (realA > 0.01f) discAt(Offset(cC.x, cC.y + bobPx), rpx) { drawDiscBody(discR, realA * fa, angle.floatValue, true) }
                    if (sampleA > 0.01f) discAt(Offset(cdC.x, cdC.y + bobPx), rpx) { drawDiscBody(discR, sampleA, 0f, false) }
                }
                drawRect(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent), floorY, floorY + rpx * 1.15f),
                    topLeft = Offset(0f, floorY), size = Size(size.width, size.height - floorY), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
                )
                c.restore()
            }
            // the sample discs
            if (sampleA > 0.01f) {
                discAt(Offset(cdC.x, cdC.y + bobPx), rpx) { drawDiscBody(discR, sampleA, 0f, false) }
                if (waitingLabel != null) {
                    val layout = measurer.measure(waitingLabel, TextStyle(fontSize = (20f / density).sp, fontWeight = FontWeight.Medium, color = labelColor.copy(alpha = sampleA)))
                    drawText(layout, topLeft = Offset(cC.x - layout.size.width / 2f, floorY + rpx * 0.38f))
                }
            }
        }

        // the disc in the drive, with a shadow on the platter while it hovers above it
        if (shown.value > 0.001f && realA > 0.001f) {
            val a = realA
            if (lift.value > 0.02f && device.value > 0.05f) {
                plane(Vec(pcx, pcy, zc), ux, uy) {
                    drawCircle(Color.Black.copy(alpha = 0.35f * a * (1f - lift.value) * device.value), discR * (1f + lift.value * 0.15f), Offset.Zero)
                }
            }
            plane(Vec(pcx, pcy, discZ), ux, uy, dy = bobPx) { drawDiscBody(discR, a, angle.floatValue, true) }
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
    drawCircle(
        Brush.radialGradient(if (print.ps2) listOf(Color(0xFF1B2A5E), Color(0xFF060A1C)) else listOf(Color(0xFF232327), Color(0xFF08080A)), Offset.Zero, r),
        r, Offset.Zero, alpha = a
    )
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
    line(if (print.ps2) "PlayStation 2" else "PlayStation", 9f, -r * 0.62f, Color(0xFFE9E9EE), bold = true, italic = true)
    line(print.title, 9.5f, -r * 0.14f, Color.White, bold = true, maxLines = 3)
    line(listOf(print.serial, print.region).filter { it.isNotBlank() }.joinToString("  "), 6.5f, r * 0.66f, Color(0xFFB9B9C2), bold = false)
}

private object DiscPlayerLogo
