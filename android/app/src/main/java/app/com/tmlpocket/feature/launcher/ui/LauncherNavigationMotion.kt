package app.com.tmlpocket.feature.launcher.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal val LocalLauncherSkin = compositionLocalOf { "tml" }
internal val LocalLauncherMotion = compositionLocalOf { true }
internal val glassHoldEasing = CubicBezierEasing(.22f,1f,.36f,1f)
private val pageCurve = CubicBezierEasing(.2f,.75f,.25f,1f)
private val railCurve = CubicBezierEasing(.22f,.72f,.25f,1f)
private val tabCurve = CubicBezierEasing(.23f,1f,.32f,1f)

@Composable
internal fun PageFrame(pageKey: String, tabKey: String, modifier: Modifier, content: @Composable (String) -> Unit) {
    val motion = LocalLauncherMotion.current
    val liquid = LocalLauncherSkin.current == "liquid"
    var displayed by remember { mutableStateOf(pageKey) }
    LaunchedEffect(pageKey, motion) {
        if (displayed != pageKey && motion) withFrameNanos { }
        displayed = pageKey
    }
    val target = if (motion) displayed else pageKey
    val duration = if (liquid) 160 else 165
    val distance = with(LocalDensity.current) { (if (liquid) 3.dp else 4.dp).roundToPx() }
    AnimatedContent(target, modifier, transitionSpec = {
        if (!motion) EnterTransition.None togetherWith ExitTransition.None
        else {
            val enter = fadeIn(tween(duration, easing = pageCurve), initialAlpha = if (liquid) .76f else .78f) +
                slideInVertically(tween(duration, easing = pageCurve)) { distance }
            (enter togetherWith fadeOut(tween(duration, easing = pageCurve))).using(null)
        }
    }, label = "launcher page") { route ->
        var lastTab by remember { mutableStateOf(tabKey) }
        val active = route == pageKey
        val tab = remember(tabKey, active) { Animatable(if (active && motion && lastTab != tabKey) 0f else 1f) }
        if (active) SideEffect { lastTab = tabKey }
        LaunchedEffect(tab, motion) {
            if (motion && tab.value != 1f) tab.animateTo(1f, tween(160, easing = tabCurve)) else tab.snapTo(1f)
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = tab.value }.blockPopupInput(!active)) { content(route) }
    }
}

internal fun Modifier.measureHighlight(id: String, bounds: MutableMap<String,Rect>): Modifier = onGloballyPositioned {
    val pos = it.positionInParent()
    bounds[id] = Rect(pos.x,pos.y,pos.x + it.size.width,pos.y + it.size.height)
}

@Composable
internal fun MovingHighlight(target: Rect?, tab: Boolean, segmented: Boolean = false, held: Boolean = false) {
    if (target == null) return
    val motion = LocalLauncherMotion.current
    val skin = LocalLauncherSkin.current
    val liquid = skin == "liquid"
    val spec: FiniteAnimationSpec<Rect> = when {
        !motion -> snap()
        tab -> tween(180,easing = tabCurve)
        liquid -> spring(dampingRatio = 36f / (2f * sqrt(460f * .82f)), stiffness = 460f / .82f)
        else -> tween(240,easing = railCurve)
    }
    val rect by animateValueAsState(target,Rect.VectorConverter,spec,label = "navigation highlight")
    val press by animateFloatAsState(if (held && liquid && motion && !tab) 1f else 0f,
        tween(if (motion) 200 else 0, easing = glassHoldEasing),label = "lens press")
    val shape = RoundedCornerShape(if (skin == "tml") 6.dp else 28.dp)
    val base = Modifier.layout { measurable, _ ->
        val frame = rect
        val child = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(
            frame.width.roundToInt().coerceAtLeast(0), frame.height.roundToInt().coerceAtLeast(0)))
        layout(child.width, child.height) { child.place(frame.left.roundToInt(), frame.top.roundToInt()) }
    }
    if (segmented) Box(base.background(if (liquid) MaterialTheme.colorScheme.onSurface.copy(alpha = .085f) else MaterialTheme.colorScheme.primary,RoundedCornerShape(24.dp)))
    else if (tab) Box(base,contentAlignment = androidx.compose.ui.Alignment.BottomCenter) {
        Spacer(Modifier.fillMaxWidth().height(2.dp).padding(horizontal = 2.dp).background(MaterialTheme.colorScheme.primary))
    } else Box(base.graphicsLayer { scaleX = 1f + .06f * press; scaleY = 1f + .07f * press }
        .then(if (liquid) Modifier.launcherGlass(GlassRole.Selected,28.dp)
            else Modifier.background(MaterialTheme.colorScheme.primaryContainer,shape))
        .then(if (skin == "tml") Modifier.border(1.dp,MaterialTheme.colorScheme.primary,shape) else Modifier))
}
