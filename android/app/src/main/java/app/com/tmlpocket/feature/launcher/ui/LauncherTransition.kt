package app.com.tmlpocket.feature.launcher.ui

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.com.tmlpocket.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.roundToInt

@Composable
internal fun DancingAnimeGirl(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x44FF9AD5),
                            Color(0x227C9CFF),
                            Color.Transparent,
                        )
                    )
                )
        )
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            val drawable = ImageDecoder.decodeDrawable(
                                ImageDecoder.createSource(ctx.resources, R.raw.loading_anime_dance)
                            )
                            setImageDrawable(drawable)
                            (drawable as? AnimatedImageDrawable)?.apply {
                                repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                                start()
                            }
                        } else {
                            ctx.resources.openRawResource(R.raw.loading_anime_dance).use { stream ->
                                setImageBitmap(BitmapFactory.decodeStream(stream))
                            }
                        }
                    }
                }
            },
            onRelease = { imageView ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    (imageView.drawable as? AnimatedImageDrawable)?.stop()
                }
                imageView.setImageDrawable(null)
            },
        )
    }
}

@Composable
internal fun GameLoadingScreen(ui: LauncherUi) {
    BackHandler {
        if (!ui.handoff) ui.action("cancel", params("operation" to "launch.check"))
    }
    val description = ui.t(ui.launchDetail)

    // Combine real startup milestones with a gentle creep between updates.
    var creepPercent by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(ui.launching) {
        creepPercent = ui.launchProgressPercent.toFloat().coerceAtLeast(5f)
        while (ui.launching) {
            delay(180L)
            val floor = maxOf(
                ui.launchProgressPercent,
                when (ui.launchStage.coerceIn(0, 3)) {
                    0 -> 15
                    1 -> 28
                    2 -> 35
                    else -> 45
                }
            ).toFloat()
            val ceiling = (floor + 8f).coerceAtMost(97f)
            if (creepPercent < floor) {
                creepPercent = floor
            } else if (creepPercent < ceiling) {
                creepPercent = (creepPercent + ((ceiling - creepPercent) * 0.08f).coerceAtLeast(0.3f))
                    .coerceAtMost(ceiling)
            }
        }
    }

    val targetFraction = (maxOf(ui.launchProgressPercent.toFloat(), creepPercent) / 100f).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "launchProgress",
    )
    val displayPercent = (animatedFraction * 100f).roundToInt().coerceIn(0, 100)

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0D18), Color(0xFF141A2E), Color(0xFF0B0E17))
                )
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            DancingAnimeGirl(Modifier.size(width = 186.dp, height = 164.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                text = "TML Pocket Loading...",
                color = Color(0xFFF6F7FB),
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
            )
            Spacer(Modifier.height(14.dp))
            Column(Modifier.width(320.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF232A42))
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedFraction.coerceAtLeast(0.02f))
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFFFF8EC7),
                                        Color(0xFFA78BFA),
                                        Color(0xFF60D5FF),
                                    )
                                )
                            )
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = description.ifBlank { "Preparing game..." },
                        color = Color(0xFFA6B2D1),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    Text(
                        text = "$displayPercent%",
                        color = Color(0xFFFFCBE5),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun LaunchErrorDialog(ui: LauncherUi) {
    var logs by remember { mutableStateOf(false) }
    var logText by remember { mutableStateOf("") }
    LaunchedEffect(logs) {
        if (logs) {
            logText = try {
                (ui.request("logs") as JSONObject).optString("text")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                failure.localizedMessage.orEmpty()
            }
        }
    }
    if (logs) {
        LauncherAlertDialog(onDismissRequest = { logs = false },
            title = { Text(ui.t("启动日志")) },
            text = { LogConsole((ui.launchHistory.map(ui::t) + logText).joinToString("\n")) },
            confirmButton = { TextButton(onClick = { logs = false }) { Text(ui.t("关闭")) } })
        return
    }
    val action = when {
        ui.missingPe -> "前往 Google Play"
        ui.launchError.contains("Steam") -> "前往 Steam"
        else -> "重新尝试"
    }
    LauncherAlertDialog(onDismissRequest = ui::finishLaunch,
        title = { Text(ui.t("暂时无法启动")) },
        text = {
            Column {
                Text(ui.t(ui.launchError), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { logs = true }) { Text(ui.t("查看日志")) }
            }
        },
        dismissButton = { TextButton(onClick = ui::finishLaunch) { Text(ui.t("返回启动器")) } },
        confirmButton = {
            LauncherButton(onClick = {
                when {
                    ui.missingPe -> ui.action("terraria.mobile.openStore")
                    ui.launchError.contains("Steam") -> {
                        ui.finishLaunch()
                        ui.navigate("steam")
                    }
                    else -> {
                        ui.finishLaunch()
                        ui.action("launch", ui.lastLaunch)
                    }
                }
            }) { Text(ui.t(action)) }
        })
}
