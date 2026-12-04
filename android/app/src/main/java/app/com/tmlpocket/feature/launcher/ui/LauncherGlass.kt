package app.com.tmlpocket.feature.launcher.ui

import android.os.Build
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.json.JSONObject

internal enum class GlassRole(val opacity: Float, val blurFactor: Float) {
    Popup(.60f, 1f),
    Selected(.19f, .55f),
    Control(.13f, .55f),
    Panel(.14f, 1.35f),
    Dock(.095f, 1.35f),
}

internal data class GlassBounds(
    val box: Rect,
    val clip: Rect,
    val radius: Float,
    val role: GlassRole,
)

internal class GlassScene {
    var ambientBackdrop by mutableStateOf<ImageBitmap?>(null)
    val surfaces = mutableStateMapOf<Any, GlassBounds>()
    var viewport by mutableStateOf(Rect.Zero)
    var pointer by mutableStateOf<Offset?>(null)
    var fallback by mutableStateOf<ImageBitmap?>(null)

    fun frame(p: JSONObject): GlassFrame {
        val visible =
            surfaces.values
                .filter { it.clip.overlaps(viewport) }
                .sortedBy { it.role.ordinal }
                .take(32)
        return GlassFrame(
            viewport,
            visible,
            if (p.optBoolean("motion", true)) pointer else null,
            p.optInt("liquidBlur", 18),
            if (p.optBoolean("liquidLensing", true)) 90 else 0,
            if (p.optBoolean("liquidLensing", true)) 65 else 0,
            p.optInt("liquidHighlight", 65),
        )
    }
}

internal data class GlassFrame(
    val viewport: Rect,
    val regions: List<GlassBounds>,
    val pointer: Offset?,
    val blur: Int,
    val refraction: Int,
    val dispersion: Int,
    val highlight: Int,
)

internal val LocalGlassScene = staticCompositionLocalOf<GlassScene?> { null }

private data class Materials(
    val motion: Boolean,
    val dark: Boolean,
    val tint: Color,
    val highlight: Float,
    val transparency: Float,
    val clear: Boolean,
    val ambientLens: Boolean,
    val wallpaperLens: Boolean,
)

private val LocalMaterials = staticCompositionLocalOf<Materials?> { null }

@Composable
internal fun LauncherGlassHost(preferences: JSONObject, content: @Composable () -> Unit) {
    val enabled = preferences.optString("themeStyle") == "liquid"
    val dark = MaterialTheme.colorScheme.background.luminance() < .4f
    val contrast =
        if (Build.VERSION.SDK_INT >= 34)
            androidx.compose.ui.platform.LocalContext.current
                .getSystemService(android.app.UiModeManager::class.java)
                ?.contrast ?: 0f
        else 0f
    val tint =
        runCatching {
                Color(android.graphics.Color.parseColor(preferences.getString("liquidTint")))
            }
            .getOrDefault(Color.Unspecified)
    val material =
        if (!enabled) null
        else
            Materials(
                preferences.optBoolean("motion", true),
                dark,
                tint,
                preferences.optInt("liquidHighlight", 65).coerceIn(0, 100) / 100f,
                if (contrast >= .5f) 0f
                else preferences.optInt("liquidTransparency", 48).coerceIn(0, 100) / 100f,
                preferences.optString("liquidVariant") == "clear",
                preferences.optBoolean("liquidLensing", true) && preferences.optString("background") !in listOf("custom", "diy", "video"),
                preferences.optString("background") in listOf("custom", "diy", "video"),
            )
    val scene =
        remember(enabled, contrast) { if (enabled && contrast < .5f) GlassScene() else null }
    CompositionLocalProvider(
        LocalMaterials provides material,
        LocalGlassScene provides scene,
        content = content,
    )
}

private fun windowOffset(view: View): Offset {
    val screen = IntArray(2)
    val window = IntArray(2)
    view.getLocationOnScreen(screen)
    view.getLocationInWindow(window)
    return Offset((screen[0] - window[0]).toFloat(), (screen[1] - window[1]).toFloat())
}

internal fun LayoutCoordinates.glassBox(view: View): Rect {
    val offset = windowOffset(view)
    val start = localToWindow(Offset.Zero) + offset
    val end = localToWindow(Offset(size.width.toFloat(), size.height.toFloat())) + offset
    return Rect(start, end)
}

internal fun Modifier.launcherGlass(role: GlassRole, radius: Dp = 19.dp): Modifier = composed {
    val m = LocalMaterials.current ?: return@composed this
    val scene = LocalGlassScene.current
    val id = remember { Any() }
    val view = LocalView.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val radiusPx = with(density) { radius.toPx() }
    DisposableEffect(scene, id, m.wallpaperLens) { onDispose { scene?.surfaces?.remove(id) } }
    val material = if (m.dark) Color(0xff181c28) else Color(0xfff6f7fc)
    val tint = if (m.tint != Color.Unspecified) lerp(material, m.tint, .30f) else material
    val opacity =
        when {
            scene == null -> 1f
            m.clear && role != GlassRole.Panel -> .08f + .18f * (1f - m.transparency)
            role == GlassRole.Popup -> .58f + .30f * (1f - m.transparency)
            role == GlassRole.Control -> if (m.dark) .085f else .54f
            else -> (if (m.dark) .42f else .44f) + .34f * (1f - m.transparency)
        }
    val rim = Color.White.copy(alpha = if (m.dark) .24f else .88f)
    val glint = Color.White.copy(alpha = if (m.dark) .06f else .12f)
    val shape = RoundedCornerShape(radius)
    var surfaceBox by remember { mutableStateOf(Rect.Zero) }
    val trackBounds = if (scene == null || (!m.ambientLens && !m.wallpaperLens)) Modifier else Modifier.onGloballyPositioned { c ->
        if (c.isAttached) {
            val box = c.glassBox(view)
            surfaceBox = box
            if (m.wallpaperLens) {
                val clip = c.boundsInWindow().translate(windowOffset(view))
                scene.surfaces[id] = GlassBounds(box, clip, radiusPx, role)
            }
        }
    }
    val trackLight = if (m.wallpaperLens && scene != null && m.motion) Modifier.pointerInput(scene) {
        awaitPointerEventScope {
            while (true) {
                val p = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull()?.position
                if (p != null) scene.pointer = surfaceBox.topLeft + p
            }
        }
    } else Modifier
    this.then(if (role == GlassRole.Dock || role == GlassRole.Popup) Modifier.shadow(5.dp, shape, clip = false) else Modifier)
        .then(trackBounds).then(trackLight)
        .clip(shape)
        .drawWithCache {
            val sheen =
                Brush.linearGradient(
                    0f to glint,
                    .32f to Color.Transparent,
                    .80f to Color.Transparent,
                    1f to Color(0x09ffffff),
                    start = Offset.Zero,
                    end = Offset(size.width * .55f, size.height),
                )
            onDrawBehind {
                val image = scene?.fallback
                val target = surfaceBox
                val stage = scene?.viewport
                val backdrop = scene?.ambientBackdrop
                if (m.ambientLens && backdrop != null && stage != null && stage.width > 0f && stage.height > 0f) {
                    val magnification = if (m.clear) 1.09f else 1.045f
                    val shift = stage.topLeft - target.topLeft
                    withTransform({
                        scale(magnification, magnification, center)
                        translate(shift.x, shift.y)
                    }) {
                        drawImage(backdrop, dstSize = IntSize(stage.width.roundToInt(), stage.height.roundToInt()),
                            filterQuality = FilterQuality.Low)
                    }
                }
                if (
                    image != null &&
                        stage != null &&
                        stage.width > 0 &&
                        stage.height > 0
                ) {
                    val scale = max(stage.width / image.width, stage.height / image.height)
                    val width = image.width * scale
                    val height = image.height * scale
                    drawImage(
                        image,
                        dstOffset =
                            IntOffset(
                                (stage.center.x - width / 2 - target.left).roundToInt(),
                                (stage.center.y - height / 2 - target.top).roundToInt(),
                            ),
                        dstSize =
                            IntSize(
                                width.roundToInt().coerceAtLeast(1),
                                height.roundToInt().coerceAtLeast(1),
                            ),
                        filterQuality = FilterQuality.Low,
                    )
                }
                drawRect(tint.copy(alpha = opacity))
                if (role == GlassRole.Selected) drawRect(Color(0x2b4082de))
                if (scene != null) drawRect(sheen)
            }
        }
        .border(1.dp, rim, shape)
}

internal fun Modifier.launcherGlassPress(radius: Dp = 12.dp): Modifier = composed {
    val m = LocalMaterials.current
    if (m == null || !m.motion) return@composed this
    var tap by remember { mutableStateOf(Offset.Zero) }
    val progress = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary
    this.pointerInput(Unit) {
            awaitEachGesture {
                val down =
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var valid = true
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val p = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (
                        (p.position - down.position).getDistance() > viewConfiguration.touchSlop ||
                            event.changes.size > 1
                    )
                        valid = false
                    if (!p.pressed) {
                        if (
                            valid &&
                                p.position.x in 0f..size.width.toFloat() &&
                                p.position.y in 0f..size.height.toFloat()
                        ) {
                            tap = p.position
                            scope.launch {
                                progress.snapTo(0f)
                                progress.animateTo(
                                    1f,
                                    tween(320, easing = CubicBezierEasing(.18f, .7f, .25f, 1f)),
                                )
                            }
                        }
                        break
                    }
                } while (true)
            }
        }
        .clip(RoundedCornerShape(radius))
        .drawWithCache {
            onDrawWithContent {
                drawContent()
                val t = progress.value
                if (t < 1f && size.minDimension > 0) {
                    val r =
                        maxOf(
                            tap.getDistance(),
                            (Offset(size.width, 0f) - tap).getDistance(),
                            (Offset(0f, size.height) - tap).getDistance(),
                            (Offset(size.width, size.height) - tap).getDistance(),
                        )
                    val wave =
                        Brush.radialGradient(
                            .36f to Color.Transparent,
                            .58f to Color.White.copy(alpha = m.highlight),
                            .68f to accent,
                            .73f to Color.Transparent,
                            center = tap,
                            radius = (r * (.05f + 1.37f * t)).coerceAtLeast(1f),
                        )
                    drawRect(wave, alpha = .8f * (1f - t))
                    drawRoundRect(
                        accent.copy(alpha = (1.25f * (1f - t)).coerceAtMost(1f)),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.toPx()),
                        style = Stroke(2.dp.toPx()),
                    )
                }
            }
        }
}
