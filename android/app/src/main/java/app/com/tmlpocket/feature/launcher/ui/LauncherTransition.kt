package app.com.tmlpocket.feature.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

@Composable
internal fun GameLoadingScreen(ui: LauncherUi) {
    BackHandler {
        if (!ui.handoff) ui.action("cancel", params("operation" to "launch.check"))
    }
    val description = ui.t(ui.launchDetail)
    Box(Modifier.fillMaxSize().background(Color.Black).semantics { contentDescription = description },
        contentAlignment = Alignment.Center) {
        if (LocalLauncherMotion.current) {
            CircularProgressIndicator(modifier = Modifier.size(40.dp), color = Color.White)
        } else {
            CircularProgressIndicator(progress = { (ui.launchStage.coerceIn(0, 3) + 1) / 4f },
                modifier = Modifier.size(40.dp), color = Color.White)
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
            text = { SelectionContainer { Text((ui.launchHistory.map(ui::t) + logText).joinToString("\n")) } },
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
