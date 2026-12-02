package com.feedlauncher.app.ui.screens

import com.feedlauncher.app.R
import androidx.compose.ui.res.stringResource
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import com.feedlauncher.app.data.PreferencesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class WallpaperEdgeColors(
    val top: Color,
    val upperMid: Color,
    val lowerMid: Color,
    val bottom: Color
)

data class WallpaperAmbientPalette(
    val leftEdge: WallpaperEdgeColors,
    val rightEdge: WallpaperEdgeColors
)

data class InstalledLauncherApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: ImageBitmap?
)

private enum class ClockStyleOption(val id: String, val labelRes: Int) {
    STACKED("STACKED", R.string.clock_style_stacked),
    DIGITAL("DIGITAL", R.string.clock_style_digital),
    ANALOG("ANALOG", R.string.clock_style_analog);

    companion object {
        fun fromId(raw: String): ClockStyleOption =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: STACKED
    }
}

private data class BuiltInWallpaper(
    val id: String,
    val nameRes: Int,
    val gradientColors: List<Color>,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val accentColor: Color,
    val hasStars: Boolean = false,
    val isLightPalette: Boolean = false,
    val isDynamicTheme: Boolean = false
)

private val BuiltInWallpapers = listOf(
    BuiltInWallpaper(
        id = "aurora",
        nameRes = R.string.wallpaper_aurora,
        gradientColors = listOf(Color(0xFF040B16), Color(0xFF0B253A), Color(0xFF103F47), Color(0xFF1A1438)),
        glowPrimary = Color(0xFF2EE6A6),
        glowSecondary = Color(0xFF7B61FF),
        accentColor = Color(0xFF5CF2C0),
        hasStars = true
    ),
    BuiltInWallpaper(
        id = "amoled_cosmos",
        nameRes = R.string.wallpaper_amoled_cosmos,
        gradientColors = listOf(Color(0xFF000000), Color(0xFF05070E), Color(0xFF090D1C), Color(0xFF000000)),
        glowPrimary = Color(0xFF3B9EFF),
        glowSecondary = Color(0xFF6A4CFF),
        accentColor = Color(0xFF66B8FF),
        hasStars = true
    ),
    BuiltInWallpaper(
        id = "sunset",
        nameRes = R.string.wallpaper_sunset,
        gradientColors = listOf(Color(0xFF1B0F2E), Color(0xFF5C1E4E), Color(0xFFC24658), Color(0xFFF29A52)),
        glowPrimary = Color(0xFFFFB668),
        glowSecondary = Color(0xFFFF5E8A),
        accentColor = Color(0xFFFFCFA0),
        hasStars = false
    ),
    BuiltInWallpaper(
        id = "ocean",
        nameRes = R.string.wallpaper_ocean,
        gradientColors = listOf(Color(0xFF02111F), Color(0xFF062C4A), Color(0xFF0B526E), Color(0xFF092338)),
        glowPrimary = Color(0xFF2CD3E1),
        glowSecondary = Color(0xFF1E78FF),
        accentColor = Color(0xFF7CEEFF),
        hasStars = false
    ),
    BuiltInWallpaper(
        id = "forest_night",
        nameRes = R.string.wallpaper_forest_night,
        gradientColors = listOf(Color(0xFF06110D), Color(0xFF0D261D), Color(0xFF173D2F), Color(0xFF081410)),
        glowPrimary = Color(0xFF4ADE80),
        glowSecondary = Color(0xFF14B8A6),
        accentColor = Color(0xFF86EFAC),
        hasStars = true
    ),
    BuiltInWallpaper(
        id = "cyber_neon",
        nameRes = R.string.wallpaper_cyber_neon,
        gradientColors = listOf(Color(0xFF090512), Color(0xFF190A2E), Color(0xFF2A0D3D), Color(0xFF0A0A1B)),
        glowPrimary = Color(0xFFFF2E93),
        glowSecondary = Color(0xFF00E5FF),
        accentColor = Color(0xFFFF75B8),
        hasStars = true
    ),
    BuiltInWallpaper(
        id = "warm_sand",
        nameRes = R.string.wallpaper_warm_sand,
        gradientColors = listOf(Color(0xFFF6E7D8), Color(0xFFEBD0B5), Color(0xFFD9AE8E), Color(0xFFC28E70)),
        glowPrimary = Color(0xFFFFD8A8),
        glowSecondary = Color(0xFFD47B50),
        accentColor = Color(0xFFE89F6B),
        hasStars = false,
        isLightPalette = true
    ),
    BuiltInWallpaper(
        id = "material_you",
        nameRes = R.string.wallpaper_material_you,
        gradientColors = listOf(Color(0xFF1B2418), Color(0xFF283A22), Color(0xFF141B12)),
        glowPrimary = Color(0xFF9CD67D),
        glowSecondary = Color(0xFF55624C),
        accentColor = Color(0xFFB7F397),
        hasStars = false,
        isDynamicTheme = true
    )
)

private fun lerpColorRgb(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = 1f
    )
}

private fun alphaOverRgb(dst: Color, src: Color, alpha: Float): Color {
    val a = alpha.coerceIn(0f, 1f)
    return Color(
        red = dst.red * (1f - a) + src.red * a,
        green = dst.green * (1f - a) + src.green * a,
        blue = dst.blue * (1f - a) + src.blue * a,
        alpha = 1f
    )
}

private fun sampleVerticalGradientColor(colors: List<Color>, yNorm: Float): Color {
    if (colors.isEmpty()) return Color.Black
    if (colors.size == 1) return colors.first()
    val maxIdx = colors.lastIndex
    val pos = yNorm.coerceIn(0f, 1f) * maxIdx
    val idx = pos.toInt().coerceAtMost(maxIdx - 1)
    val frac = pos - idx
    return lerpColorRgb(colors[idx], colors[idx + 1], frac)
}

private fun sampleProceduralWallpaperPoint(
    gradientColors: List<Color>,
    glow1: Color,
    glow2: Color,
    xNorm: Float,
    yNorm: Float,
    aspect: Float = 2.15f
): Color {
    var col = sampleVerticalGradientColor(gradientColors, yNorm)

    val d1 = hypot(xNorm - 0.22f, (yNorm - 0.26f) * aspect)
    if (d1 < 0.85f) {
        val a1 = 0.42f * (1f - d1 / 0.85f)
        col = alphaOverRgb(col, glow1, a1)
    }

    val d2 = hypot(xNorm - 0.82f, (yNorm - 0.72f) * aspect)
    if (d2 < 0.90f) {
        val a2 = 0.36f * (1f - d2 / 0.90f)
        col = alphaOverRgb(col, glow2, a2)
    }

    val d3 = hypot(xNorm - 0.50f, (yNorm - 0.48f) * aspect)
    if (d3 < 0.65f) {
        val a3 = 0.18f * (1f - d3 / 0.65f)
        col = alphaOverRgb(col, glow1, a3)
    }

    return col
}

fun resolveBuiltInAmbientPalette(
    wallpaperId: String,
    scheme: ColorScheme
): WallpaperAmbientPalette {
    val wp = BuiltInWallpapers.firstOrNull { it.id == wallpaperId } ?: BuiltInWallpapers.first()
    val grad = if (wp.isDynamicTheme) {
        listOf(scheme.background, scheme.primaryContainer, scheme.secondaryContainer, scheme.surface)
    } else {
        wp.gradientColors
    }
    val glow1 = if (wp.isDynamicTheme) scheme.primary else wp.glowPrimary
    val glow2 = if (wp.isDynamicTheme) scheme.tertiary else wp.glowSecondary

    val leftEdge = WallpaperEdgeColors(
        top = sampleProceduralWallpaperPoint(grad, glow1, glow2, 0.02f, 0.08f),
        upperMid = sampleProceduralWallpaperPoint(grad, glow1, glow2, 0.02f, 0.36f),
        lowerMid = sampleProceduralWallpaperPoint(grad, glow1, glow2, 0.02f, 0.68f),
        bottom = sampleProceduralWallpaperPoint(grad, glow1, glow2, 0.02f, 0.94f)
    )
    val rightEdge = WallpaperEdgeColors(
        top = sampleProceduralWallpaperPoint(grad, glow1, glow2, 0.98f, 0.08f),
        upperMid = sampleProceduralWallpaperPoint(grad, glow1, glow2, 0.98f, 0.36f),
        lowerMid = sampleProceduralWallpaperPoint(grad, glow1, glow2, 0.98f, 0.68f),
        bottom = sampleProceduralWallpaperPoint(grad, glow1, glow2, 0.98f, 0.94f)
    )
    return WallpaperAmbientPalette(leftEdge = leftEdge, rightEdge = rightEdge)
}

suspend fun extractCustomWallpaperAmbientPalette(
    filePath: String?,
    fallback: WallpaperAmbientPalette
): WallpaperAmbientPalette = withContext(Dispatchers.IO) {
    if (filePath.isNullOrBlank()) return@withContext fallback
    val f = File(filePath)
    if (!f.exists() || f.length() <= 0L) return@withContext fallback
    try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, boundsOpts)
        val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (maxDim / sampleSize > 240) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bmp = BitmapFactory.decodeFile(filePath, opts) ?: return@withContext fallback
        val w = bmp.width.coerceAtLeast(1)
        val h = bmp.height.coerceAtLeast(1)

        // Match ContentScale.Crop for typical portrait screen (~9:19.5 -> width/height ~ 0.46)
        val targetAspect = 0.46f
        val bmpAspect = w.toFloat() / h.toFloat()
        val visStartX: Int
        val visEndX: Int
        val visStartY: Int
        val visEndY: Int
        if (bmpAspect > targetAspect) {
            val visW = (h * targetAspect).toInt().coerceIn(1, w)
            visStartX = ((w - visW) / 2).coerceIn(0, w - 1)
            visEndX = (visStartX + visW).coerceIn(visStartX + 1, w)
            visStartY = 0
            visEndY = h
        } else {
            val visH = (w / targetAspect).toInt().coerceIn(1, h)
            visStartX = 0
            visEndX = w
            visStartY = ((h - visH) / 2).coerceIn(0, h - 1)
            visEndY = (visStartY + visH).coerceIn(visStartY + 1, h)
        }

        val visW = (visEndX - visStartX).coerceAtLeast(1)
        val visH = (visEndY - visStartY).coerceAtLeast(1)
        val stripW = (visW * 0.12f).toInt().coerceAtLeast(2)

        fun avgRegion(x0: Int, x1: Int, y0: Int, y1: Int, defaultColor: Color): Color {
            val sx = x0.coerceIn(0, w - 1)
            val ex = x1.coerceIn(sx + 1, w)
            val sy = y0.coerceIn(0, h - 1)
            val ey = y1.coerceIn(sy + 1, h)
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            val stepX = ((ex - sx) / 8).coerceAtLeast(1)
            val stepY = ((ey - sy) / 12).coerceAtLeast(1)
            var y = sy
            while (y < ey) {
                var x = sx
                while (x < ex) {
                    val px = bmp.getPixel(x, y)
                    rSum += (px shr 16) and 0xFF
                    gSum += (px shr 8) and 0xFF
                    bSum += px and 0xFF
                    count++
                    x += stepX
                }
                y += stepY
            }
            return if (count == 0L) defaultColor else Color(
                red = (rSum / count).toInt().coerceIn(0, 255),
                green = (gSum / count).toInt().coerceIn(0, 255),
                blue = (bSum / count).toInt().coerceIn(0, 255)
            )
        }

        val bandH = visH / 4
        val leftEdge = WallpaperEdgeColors(
            top = avgRegion(visStartX, visStartX + stripW, visStartY, visStartY + bandH, fallback.leftEdge.top),
            upperMid = avgRegion(visStartX, visStartX + stripW, visStartY + bandH, visStartY + bandH * 2, fallback.leftEdge.upperMid),
            lowerMid = avgRegion(visStartX, visStartX + stripW, visStartY + bandH * 2, visStartY + bandH * 3, fallback.leftEdge.lowerMid),
            bottom = avgRegion(visStartX, visStartX + stripW, visStartY + bandH * 3, visEndY, fallback.leftEdge.bottom)
        )
        val rightEdge = WallpaperEdgeColors(
            top = avgRegion(visEndX - stripW, visEndX, visStartY, visStartY + bandH, fallback.rightEdge.top),
            upperMid = avgRegion(visEndX - stripW, visEndX, visStartY + bandH, visStartY + bandH * 2, fallback.rightEdge.upperMid),
            lowerMid = avgRegion(visEndX - stripW, visEndX, visStartY + bandH * 2, visStartY + bandH * 3, fallback.rightEdge.lowerMid),
            bottom = avgRegion(visEndX - stripW, visEndX, visStartY + bandH * 3, visEndY, fallback.rightEdge.bottom)
        )
        bmp.recycle()
        WallpaperAmbientPalette(leftEdge = leftEdge, rightEdge = rightEdge)
    } catch (_: Exception) {
        fallback
    }
}

private val StarSeedCoords = listOf(
    Triple(0.08f, 0.12f, 1.8f), Triple(0.18f, 0.24f, 1.2f), Triple(0.27f, 0.08f, 2.2f),
    Triple(0.35f, 0.19f, 1.1f), Triple(0.46f, 0.11f, 1.6f), Triple(0.58f, 0.07f, 2.0f),
    Triple(0.69f, 0.16f, 1.3f), Triple(0.81f, 0.10f, 2.4f), Triple(0.91f, 0.21f, 1.5f),
    Triple(0.13f, 0.42f, 1.4f), Triple(0.24f, 0.36f, 1.0f), Triple(0.76f, 0.34f, 1.7f),
    Triple(0.88f, 0.44f, 1.2f), Triple(0.06f, 0.64f, 1.5f), Triple(0.19f, 0.72f, 1.9f),
    Triple(0.84f, 0.68f, 1.3f), Triple(0.93f, 0.79f, 2.1f), Triple(0.42f, 0.85f, 1.2f),
    Triple(0.64f, 0.88f, 1.6f), Triple(0.52f, 0.28f, 1.1f), Triple(0.31f, 0.56f, 1.3f),
    Triple(0.72f, 0.52f, 1.4f), Triple(0.15f, 0.86f, 1.5f), Triple(0.89f, 0.58f, 1.0f)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ClockTabScreen(
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    controlsVisible: Boolean = false,
    homePressNonce: Int = 0,
    onToggleControls: () -> Unit = {},
    onRevealTopBar: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
    settingsSyncNonce: Int = 0,
    onClockSettingsChanged: () -> Unit = {},
    onAppDrawerVisibilityChanged: (Boolean) -> Unit = {},
    onAmbientPaletteChanged: (WallpaperAmbientPalette) -> Unit = {},
    nowPlayingTitle: String? = null,
    isNowPlaying: Boolean = false,
    onNowPlayingClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val prefs = remember(context) { PreferencesStore(context) }
    val colorScheme = MaterialTheme.colorScheme

    var selectedWallpaperId by remember { mutableStateOf(prefs.getClockWallpaperId()) }
    var customWallpaperPath by remember { mutableStateOf(prefs.getClockCustomWallpaperPath()) }
    var customImageVersion by remember { mutableIntStateOf(0) }
    var clockStyle by remember { mutableStateOf(ClockStyleOption.fromId(prefs.getClockStyle())) }
    var showSeconds by remember { mutableStateOf(prefs.isClockShowSeconds()) }
    var scrimAlpha by remember { mutableFloatStateOf(prefs.getClockScrimAlpha()) }
    var showCustomizeSheet by remember { mutableStateOf(false) }

    // Reload clock & wallpaper preferences whenever WebDAV pulls remote changes
    LaunchedEffect(settingsSyncNonce) {
        if (settingsSyncNonce > 0) {
            selectedWallpaperId = prefs.getClockWallpaperId()
            customWallpaperPath = prefs.getClockCustomWallpaperPath()
            clockStyle = ClockStyleOption.fromId(prefs.getClockStyle())
            showSeconds = prefs.isClockShowSeconds()
            scrimAlpha = prefs.getClockScrimAlpha()
            customImageVersion++
        }
    }

    // App drawer state
    var isAppDrawerOpen by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf<List<InstalledLauncherApp>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(false) }
    var appsReloadTrigger by remember { mutableIntStateOf(0) }

    // Close overlays when user presses Launcher Home button
    LaunchedEffect(homePressNonce) {
        if (homePressNonce > 0) {
            isAppDrawerOpen = false
            showCustomizeSheet = false
        }
    }

    LaunchedEffect(isAppDrawerOpen) {
        onAppDrawerVisibilityChanged(isAppDrawerOpen)
        if (isAppDrawerOpen) {
            appsReloadTrigger++
        }
    }

    // Listen for app install/uninstall so the app drawer stays fresh
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                appsReloadTrigger++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        try {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        } catch (_: Exception) {}
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(appsReloadTrigger) {
        if (installedApps.isEmpty()) isLoadingApps = true
        val loaded = loadInstalledLauncherApps(context)
        installedApps = loaded
        isLoadingApps = false
    }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L)
        }
    }

    var pendingPickedUri by remember { mutableStateOf<Uri?>(null) }
    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingPickedUri = uri
        }
    }

    LaunchedEffect(pendingPickedUri) {
        val uri = pendingPickedUri ?: return@LaunchedEffect
        val savedPath = withContext(Dispatchers.IO) {
            try {
                val dest = File(context.filesDir, "clock_custom_wallpaper.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
            } catch (_: Exception) {
                null
            }
        }
        if (savedPath != null) {
            customWallpaperPath = savedPath
            selectedWallpaperId = "custom"
            customImageVersion++
            prefs.saveClockCustomWallpaperPath(savedPath)
            prefs.saveClockWallpaperId("custom")
            onClockSettingsChanged()
        }
        pendingPickedUri = null
    }

    val activeBuiltIn = remember(selectedWallpaperId) {
        BuiltInWallpapers.firstOrNull { it.id == selectedWallpaperId } ?: BuiltInWallpapers.first()
    }
    val hasValidCustomFile = remember(customWallpaperPath, customImageVersion) {
        !customWallpaperPath.isNullOrBlank() && File(customWallpaperPath!!).exists()
    }
    val usingCustomWallpaper = selectedWallpaperId == "custom" && hasValidCustomFile

    // Push active ambient wallpaper colors up to MainFeedScreen (for bordering tabs & tab bar glow)
    LaunchedEffect(selectedWallpaperId, customWallpaperPath, customImageVersion, colorScheme) {
        val fallback = resolveBuiltInAmbientPalette(selectedWallpaperId, colorScheme)
        if (usingCustomWallpaper) {
            val extracted = extractCustomWallpaperAmbientPalette(customWallpaperPath, fallback)
            onAmbientPaletteChanged(extracted)
        } else {
            onAmbientPaletteChanged(fallback)
        }
    }

    val isLightClockText = remember(usingCustomWallpaper, activeBuiltIn) {
        usingCustomWallpaper || !activeBuiltIn.isLightPalette
    }
    val primaryClockColor = if (isLightClockText) Color.White else Color(0xFF2B1810)
    val secondaryClockColor = if (isLightClockText) Color.White.copy(alpha = 0.80f) else Color(0xFF5A3725)
    val accentClockColor = when {
        usingCustomWallpaper -> MaterialTheme.colorScheme.primary
        activeBuiltIn.isDynamicTheme -> MaterialTheme.colorScheme.primary
        else -> activeBuiltIn.accentColor
    }

    val activeLocale = Locale.getDefault()
    val dayOfWeekFormatter = remember(activeLocale) { DateTimeFormatter.ofPattern("EEEE", activeLocale) }
    val fullDateFormatter = remember(activeLocale) { DateTimeFormatter.ofPattern("d MMMM yyyy", activeLocale) }

    val dayOfWeekText = remember(now.dayOfYear, now.year, activeLocale) {
        now.format(dayOfWeekFormatter).replaceFirstChar { it.titlecase(activeLocale) }
    }
    val fullDateText = remember(now.dayOfYear, now.year) {
        now.format(fullDateFormatter)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(isAppDrawerOpen) {
                if (!isAppDrawerOpen) {
                    var totalDragY = 0f
                    var triggered = false
                    detectVerticalDragGestures(
                        onDragStart = {
                            totalDragY = 0f
                            triggered = false
                        },
                        onVerticalDrag = { _, dragAmount ->
                            totalDragY += dragAmount
                            if (!triggered && totalDragY < -75f) {
                                triggered = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                isAppDrawerOpen = true
                            } else if (!triggered && totalDragY > 75f) {
                                triggered = true
                                onRevealTopBar()
                            }
                        }
                    )
                }
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (!isAppDrawerOpen) {
                        onToggleControls()
                    }
                },
                onLongClick = {
                    if (!isAppDrawerOpen) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showCustomizeSheet = true
                    }
                }
            )
    ) {
        // 1. Wallpaper Layer
        if (usingCustomWallpaper && customWallpaperPath != null) {
            AsyncImage(
                model = "${File(customWallpaperPath!!).toURI()}?v=$customImageVersion",
                contentDescription = stringResource(R.string.wallpaper_selected_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
            )
        } else {
            ProceduralWallpaperCanvas(
                wallpaper = activeBuiltIn,
                scrimAlpha = scrimAlpha,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Top-Right Menu ("trzy paski") revealed only on wallpaper tap
        AnimatedVisibility(
            visible = controlsVisible && !isAppDrawerOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = topContentPadding + 12.dp, end = 14.dp)
        ) {
            Surface(
                onClick = {
                    onToggleControls()
                    onOpenMenu()
                },
                color = Color.Black.copy(alpha = 0.42f),
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = stringResource(R.string.menu_title),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 3. Center Clock Display (tap opens system Clock app, long-press opens customization)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    top = topContentPadding / 2,
                    bottom = bottomContentPadding / 2
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { openSystemClockApp(context) },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showCustomizeSheet = true
                    }
                )
            ) {
                when (clockStyle) {
                    ClockStyleOption.STACKED -> {
                        StackedHeroClock(
                            now = now,
                            showSeconds = showSeconds,
                            primaryColor = primaryClockColor,
                            accentColor = accentClockColor
                        )
                    }
                    ClockStyleOption.DIGITAL -> {
                        DigitalGlassClock(
                            now = now,
                            showSeconds = showSeconds,
                            primaryColor = primaryClockColor,
                            accentColor = accentClockColor,
                            isLightText = isLightClockText
                        )
                    }
                    ClockStyleOption.ANALOG -> {
                        AnalogMinimalClock(
                            now = now,
                            showSeconds = showSeconds,
                            primaryColor = primaryClockColor,
                            accentColor = accentClockColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Polish Date Pill
            Surface(
                color = if (isLightClockText) {
                    Color.Black.copy(alpha = 0.24f)
                } else {
                    Color.White.copy(alpha = 0.42f)
                },
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isLightClockText) Color.White.copy(alpha = 0.22f) else Color(0xFF7A3E1D).copy(alpha = 0.22f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = dayOfWeekText,
                        color = primaryClockColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp
                    )
                    Text(
                        text = fullDateText,
                        color = secondaryClockColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Now-playing pill: shows what is playing; tap jumps to the Podcasts tab
            if (!nowPlayingTitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    onClick = onNowPlayingClick,
                    color = if (isLightClockText) {
                        Color.Black.copy(alpha = 0.24f)
                    } else {
                        Color.White.copy(alpha = 0.42f)
                    },
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isLightClockText) Color.White.copy(alpha = 0.22f) else Color(0xFF7A3E1D).copy(alpha = 0.22f)
                    ),
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isNowPlaying) Icons.Filled.GraphicEq else Icons.Filled.Pause,
                            contentDescription = null,
                            tint = primaryClockColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = nowPlayingTitle,
                            color = primaryClockColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }
        }

        // 4. Subtle minimalist swipe-up handle at the very bottom
        if (!isAppDrawerOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomContentPadding + 14.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(primaryClockColor.copy(alpha = 0.30f))
            )
        }

        // 5. Swipe-up App Drawer Overlay with Search
        AnimatedVisibility(
            visible = isAppDrawerOpen,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            AppDrawerOverlay(
                apps = installedApps,
                isLoading = isLoadingApps,
                onLaunchApp = { app ->
                    isAppDrawerOpen = false
                    launchInstalledApp(context, app)
                },
                onOpenAppInfo = { app ->
                    openAppDetailsSettings(context, app.packageName)
                },
                onDismiss = { isAppDrawerOpen = false }
            )
        }
    }

    if (showCustomizeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCustomizeSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.clock_customize_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Wallpaper thumbnails strip
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.clock_wallpaper_section),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { galleryPicker.launch("image/*") },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.clock_pick_gallery), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        if (hasValidCustomFile && customWallpaperPath != null) {
                            item {
                                val selected = selectedWallpaperId == "custom"
                                WallpaperPreviewTile(
                                    label = stringResource(R.string.wallpaper_custom),
                                    selected = selected,
                                    onClick = {
                                        selectedWallpaperId = "custom"
                                        prefs.saveClockWallpaperId("custom")
                                        onClockSettingsChanged()
                                    }
                                ) {
                                    AsyncImage(
                                        model = "${File(customWallpaperPath!!).toURI()}?v=$customImageVersion",
                                        contentDescription = stringResource(R.string.wallpaper_custom_cd),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }

                        items(BuiltInWallpapers, key = { it.id }) { wp ->
                            val selected = selectedWallpaperId == wp.id
                            WallpaperPreviewTile(
                                label = stringResource(wp.nameRes),
                                selected = selected,
                                onClick = {
                                    selectedWallpaperId = wp.id
                                    prefs.saveClockWallpaperId(wp.id)
                                    onClockSettingsChanged()
                                }
                            ) {
                                ProceduralWallpaperCanvas(
                                    wallpaper = wp,
                                    scrimAlpha = 0f,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Clock style chips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.clock_style_section),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClockStyleOption.entries.forEach { option ->
                            val selected = clockStyle == option
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    clockStyle = option
                                    prefs.saveClockStyle(option.id)
                                    onClockSettingsChanged()
                                },
                                label = {
                                    Text(
                                        text = stringResource(option.labelRes),
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Show seconds toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val next = !showSeconds
                            showSeconds = next
                            prefs.saveClockShowSeconds(next)
                            onClockSettingsChanged()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.clock_show_seconds_title),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = stringResource(R.string.clock_show_seconds_subtitle),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showSeconds,
                        onCheckedChange = {
                            showSeconds = it
                            prefs.saveClockShowSeconds(it)
                            onClockSettingsChanged()
                        }
                    )
                }

                // Scrim / Dimmer slider
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.clock_dimmer_label),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${(scrimAlpha * 100).toInt()}%",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Slider(
                        value = scrimAlpha,
                        onValueChange = {
                            scrimAlpha = it
                            prefs.saveClockScrimAlpha(it)
                        },
                        onValueChangeFinished = { onClockSettingsChanged() },
                        valueRange = 0f..0.70f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = stringResource(R.string.clock_gestures_hint),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppDrawerOverlay(
    apps: List<InstalledLauncherApp>,
    isLoading: Boolean,
    onLaunchApp: (InstalledLauncherApp) -> Unit,
    onOpenAppInfo: (InstalledLauncherApp) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            delay(80L)
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }

    BackHandler {
        if (query.isNotBlank() || isSearchExpanded) {
            query = ""
            isSearchExpanded = false
        } else {
            onDismiss()
        }
    }

    val filteredApps = remember(apps, query) {
        val q = query.trim()
        if (q.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.84f))
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top swipe-down handle + header with search magnifying glass
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var dragDown = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragDown = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                dragDown += dragAmount
                                if (dragDown > 85f) {
                                    onDismiss()
                                }
                            }
                        )
                    }
                    .padding(top = 10.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.35f))
                        .clickable(onClick = onDismiss)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSearchExpanded) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.drawer_search_placeholder),
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 14.sp
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f)
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (query.isNotBlank()) {
                                            query = ""
                                        } else {
                                            isSearchExpanded = false
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.common_clear),
                                        tint = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (filteredApps.size == 1) {
                                        onLaunchApp(filteredApps.first())
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
                                focusedContainerColor = Color.White.copy(alpha = 0.10f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                                cursorColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Apps,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.drawer_apps_count, apps.size),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = { isSearchExpanded = true },
                            color = Color.White.copy(alpha = 0.14f),
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = stringResource(R.string.drawer_search_cd),
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = onDismiss,
                            color = Color.White.copy(alpha = 0.14f),
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.drawer_close_cd),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isLoading && apps.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            } else if (filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (query.isNotBlank()) stringResource(R.string.drawer_not_found, query) else stringResource(R.string.drawer_empty),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 10.dp,
                        bottom = 28.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = filteredApps,
                        key = { "${it.packageName}/${it.activityName}" }
                    ) { app ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onOpenAppInfo(app)
                                    }
                                )
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (app.icon != null) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = app.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = app.label.firstOrNull()?.uppercaseChar()?.toString() ?: "A",
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = app.label,
                                color = Color.White,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

private suspend fun loadInstalledLauncherApps(context: Context): List<InstalledLauncherApp> =
    withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = try {
            pm.queryIntentActivities(mainIntent, 0)
        } catch (_: Exception) {
            emptyList()
        }
        val myPkg = context.packageName
        val collator = Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
        }

        val unique = linkedMapOf<String, InstalledLauncherApp>()
        for (ri in resolved) {
            val actInfo = ri.activityInfo ?: continue
            val pkg = actInfo.packageName ?: continue
            val actName = actInfo.name ?: continue
            if (pkg == myPkg) continue
            val key = "$pkg/$actName"
            if (unique.containsKey(key)) continue
            val label = try {
                ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
            } catch (_: Exception) {
                pkg
            }
            val iconBitmap = try {
                val drawable = ri.loadIcon(pm)
                drawable?.toBitmap(width = 120, height = 120)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
            unique[key] = InstalledLauncherApp(
                packageName = pkg,
                activityName = actName,
                label = label,
                icon = iconBitmap
            )
        }

        unique.values.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

private fun launchInstalledApp(context: Context, app: InstalledLauncherApp) {
    try {
        val explicit = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        context.startActivity(explicit)
        return
    } catch (_: Exception) {}

    try {
        val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
        if (fallback != null) {
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
        }
    } catch (_: Exception) {}
}

private fun openAppDetailsSettings(context: Context, packageName: String) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}

@Composable
private fun WallpaperPreviewTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    previewContent: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(74.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(width = 72.dp, height = 96.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            previewContent()
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.wallpaper_selected_check),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ProceduralWallpaperCanvas(
    wallpaper: BuiltInWallpaper,
    scrimAlpha: Float,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val resolvedGradient = if (wallpaper.isDynamicTheme) {
        listOf(
            scheme.background,
            scheme.primaryContainer,
            scheme.secondaryContainer,
            scheme.surface
        )
    } else {
        wallpaper.gradientColors
    }
    val glow1 = if (wallpaper.isDynamicTheme) scheme.primary else wallpaper.glowPrimary
    val glow2 = if (wallpaper.isDynamicTheme) scheme.tertiary else wallpaper.glowSecondary

    Canvas(modifier = modifier.clipToBounds()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(colors = resolvedGradient)
        )

        // Upper atmospheric glow orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow1.copy(alpha = 0.42f), Color.Transparent),
                center = Offset(w * 0.22f, h * 0.26f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.22f, h * 0.26f)
        )

        // Lower complementary glow orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow2.copy(alpha = 0.36f), Color.Transparent),
                center = Offset(w * 0.82f, h * 0.72f),
                radius = w * 0.90f
            ),
            radius = w * 0.90f,
            center = Offset(w * 0.82f, h * 0.72f)
        )

        // Subtle horizon highlight
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow1.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.48f),
                radius = w * 0.65f
            ),
            radius = w * 0.65f,
            center = Offset(w * 0.5f, h * 0.48f)
        )

        if (wallpaper.hasStars) {
            for ((sx, sy, sr) in StarSeedCoords) {
                drawCircle(
                    color = Color.White.copy(alpha = if (sr > 1.7f) 0.78f else 0.42f),
                    radius = sr.dp.toPx() * 0.65f,
                    center = Offset(w * sx, h * sy)
                )
            }
        }

        if (scrimAlpha > 0f) {
            drawRect(color = Color.Black.copy(alpha = scrimAlpha))
        }
    }
}

@Composable
private fun StackedHeroClock(
    now: LocalDateTime,
    showSeconds: Boolean,
    primaryColor: Color,
    accentColor: Color
) {
    val hours = String.format("%02d", now.hour)
    val minutes = String.format("%02d", now.minute)
    val seconds = String.format("%02d", now.second)
    val shadow = Shadow(
        color = Color.Black.copy(alpha = 0.35f),
        offset = Offset(0f, 6f),
        blurRadius = 18f
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = hours,
            style = TextStyle(
                color = primaryColor,
                fontSize = 104.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 96.sp,
                letterSpacing = (-3).sp,
                fontFeatureSettings = "tnum",
                shadow = shadow
            )
        )
        Text(
            text = minutes,
            style = TextStyle(
                color = accentColor,
                fontSize = 104.sp,
                fontWeight = FontWeight.Light,
                lineHeight = 96.sp,
                letterSpacing = (-3).sp,
                fontFeatureSettings = "tnum",
                shadow = shadow
            )
        )
        if (showSeconds) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = accentColor.copy(alpha = 0.18f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = ":$seconds",
                    color = primaryColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun DigitalGlassClock(
    now: LocalDateTime,
    showSeconds: Boolean,
    primaryColor: Color,
    accentColor: Color,
    isLightText: Boolean
) {
    val hhmm = String.format("%02d:%02d", now.hour, now.minute)
    val sec = String.format("%02d", now.second)
    val shadow = Shadow(
        color = Color.Black.copy(alpha = 0.3f),
        offset = Offset(0f, 4f),
        blurRadius = 14f
    )

    Surface(
        color = if (isLightText) Color.Black.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.38f),
        shape = RoundedCornerShape(30.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isLightText) Color.White.copy(alpha = 0.22f) else Color(0xFF7A3E1D).copy(alpha = 0.22f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 18.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = hhmm,
                style = TextStyle(
                    color = primaryColor,
                    fontSize = 72.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    fontFeatureSettings = "tnum",
                    shadow = shadow
                )
            )
            if (showSeconds) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = sec,
                    style = TextStyle(
                        color = accentColor,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        shadow = shadow
                    ),
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun AnalogMinimalClock(
    now: LocalDateTime,
    showSeconds: Boolean,
    primaryColor: Color,
    accentColor: Color
) {
    val hourFloat = (now.hour % 12) + now.minute / 60f + now.second / 3600f
    val minuteFloat = now.minute + now.second / 60f
    val secondFloat = now.second.toFloat()

    Box(
        modifier = Modifier
            .size(230.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.22f))
            .border(1.5.dp, primaryColor.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            for (i in 0 until 12) {
                val angleRad = (i * 30.0 - 90.0) * PI / 180.0
                val isMajor = i % 3 == 0
                val inner = radius * if (isMajor) 0.80f else 0.88f
                val outer = radius * 0.96f
                drawLine(
                    color = if (isMajor) primaryColor else primaryColor.copy(alpha = 0.45f),
                    start = Offset(
                        center.x + (cos(angleRad) * inner).toFloat(),
                        center.y + (sin(angleRad) * inner).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(angleRad) * outer).toFloat(),
                        center.y + (sin(angleRad) * outer).toFloat()
                    ),
                    strokeWidth = if (isMajor) 3.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawCircle(
                color = primaryColor.copy(alpha = 0.14f),
                radius = radius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            val hourAngle = (hourFloat * 30.0 - 90.0) * PI / 180.0
            drawLine(
                color = primaryColor,
                start = center,
                end = Offset(
                    center.x + (cos(hourAngle) * radius * 0.50f).toFloat(),
                    center.y + (sin(hourAngle) * radius * 0.50f).toFloat()
                ),
                strokeWidth = 5.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            val minAngle = (minuteFloat * 6.0 - 90.0) * PI / 180.0
            drawLine(
                color = primaryColor.copy(alpha = 0.92f),
                start = center,
                end = Offset(
                    center.x + (cos(minAngle) * radius * 0.72f).toFloat(),
                    center.y + (sin(minAngle) * radius * 0.72f).toFloat()
                ),
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            if (showSeconds) {
                val secAngle = (secondFloat * 6.0 - 90.0) * PI / 180.0
                val tailAngle = secAngle + PI
                drawLine(
                    color = accentColor,
                    start = Offset(
                        center.x + (cos(tailAngle) * radius * 0.16f).toFloat(),
                        center.y + (sin(tailAngle) * radius * 0.16f).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(secAngle) * radius * 0.80f).toFloat(),
                        center.y + (sin(secAngle) * radius * 0.80f).toFloat()
                    ),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawCircle(
                color = accentColor,
                radius = 5.5.dp.toPx(),
                center = center
            )
            drawCircle(
                color = primaryColor,
                radius = 2.5.dp.toPx(),
                center = center
            )
        }
    }
}

private fun openSystemClockApp(context: Context) {
    val standardActions = listOf(
        AlarmClock.ACTION_SHOW_ALARMS,
        AlarmClock.ACTION_SHOW_TIMERS
    )
    for (action in standardActions) {
        try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return
        } catch (_: Exception) {}
    }

    val clockPackages = listOf(
        "com.google.android.deskclock",
        "com.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock",
        "com.coloros.alarmclock",
        "com.huawei.deskclock",
        "com.asus.deskclock",
        "com.motorola.timeweatherwidget"
    )
    val pm = context.packageManager
    for (pkg in clockPackages) {
        try {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return
            }
        } catch (_: Exception) {}
    }
}
