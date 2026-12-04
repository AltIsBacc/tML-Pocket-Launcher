package app.com.tmlpocket.feature.launcher.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.net.HttpURLConnection
import java.net.URL
import java.text.DateFormat
import java.time.Instant
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val launcherSite = "https://fireworksky.github.io/tML-Pocket-Launcher/"
private const val newsRefresh = 60_000L

private fun parseNews(body: String): List<JSONObject> {
    val raw = JSONArray(body)
    val date = Regex("""\d{4}-\d{2}-\d{2}""")
    return List(raw.length()) { index ->
        raw.getJSONObject(index).also { item ->
            require(date.matches(item.getString("date")))
            require(listOf("title", "category", "body").all { item.get(it) is String })
            val links = item.getJSONArray("links")
            for (i in 0 until links.length()) {
                val link = links.getJSONObject(i)
                require(link.get("label") is String && link.getString("url").startsWith("https://", true))
            }
        }
    }
}

private fun readNews(locale: String): String {
    val minute = System.currentTimeMillis() / newsRefresh
    val connection = URL(launcherSite + "news-" + locale + ".json?v=" + minute).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 12000
        connection.readTimeout = 12000
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        check(connection.responseCode in 200..299)
        return connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
            val buffer = CharArray(8192)
            buildString {
                while (true) {
                    val count = reader.read(buffer)
                    if (count == -1) break
                    require(length + count <= 2 * 1024 * 1024)
                    append(buffer, 0, count)
                }
            }
        }
    } finally { connection.disconnect() }
}

@Composable
internal fun NewsSection(ui: LauncherUi) {
    val locale = if (ui.language == "zh") "zh-CN" else "en"
    val cache = LocalContext.current.getSharedPreferences("launcher-news", Context.MODE_PRIVATE)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var entries by remember(locale) { mutableStateOf<List<JSONObject>?>(null) }
    var failed by remember(locale) { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    LaunchedEffect(locale, revision) {
        withContext(Dispatchers.IO) { cache.getString(locale, null)?.let { runCatching { parseNews(it) }.getOrNull() } }?.let { entries = it }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                try {
                    entries = withContext(Dispatchers.IO) {
                        val body = readNews(locale)
                        parseNews(body).also { cache.edit().putString(locale, body).apply() }
                    }
                    failed = false
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { failed = true }
                delay(newsRefresh)
            }
        }
    }
    val chinese = locale == "zh-CN"
    LibraryCard(if (chinese) "轻磨砂控件更新" else "Frosted controls", "2026-12-03") {
        Text(if (chinese) "普通控件使用轻磨砂底色，默认透明度为 10%。" else "Standard controls use a lightly blurred surface with 10% transparency.")
        Text(if (chinese) "控件模糊跟随背景模糊滑杆，取其数值的 35%，上限为 8px。" else "Control blur follows 35% of the background blur setting, up to 8 px.")
        Text(if (chinese) "侧栏保留玻璃选中效果，开关采用纯色轨道和滑块。" else "The sidebar retains its glass selection. Switches use solid tracks and thumbs.")
    }
    LibraryButton(ui.t("刷新公告")) { revision++ }
    if (failed) Text(ui.t(if (entries == null) "无法获取公告，请检查网络后重试。" else "同步失败，正在显示上次保存的公告。"))
    else if (entries == null) Text(ui.t("正在获取公告…"))
    if (entries?.isEmpty() == true) Text(ui.t("暂无更新公告。"))
    entries.orEmpty().forEach { item ->
        LibraryCard(item.getString("title"), item.getString("date") + " · " + item.getString("category")) {
            if (item.getString("body").isNotEmpty()) Text(item.getString("body"))
            item.getJSONArray("links").objects().forEach { link ->
                TextButton(onClick = { ui.open(link.getString("url")) }) { Text(link.getString("label")) }
            }
        }
    }
}

private fun versionParts(version: String): List<Long> {
    require(Regex("""[vV]?\d+(?:\.\d+)*""").matches(version)) { "无法识别发布版本号" }
    return version.trimStart('v', 'V').split('.').map { it.toLong() }
}

@Composable
internal fun LauncherUpdateDialog(ui: LauncherUi) {
    val current = ui.state.libraryString("appVersion")
    val cache = LocalContext.current.getSharedPreferences("launcher-updates", Context.MODE_PRIVATE)
    var release by remember { mutableStateOf<JSONObject?>(null) }
    var resultTitle by remember { mutableStateOf("") }
    var resultDetail by remember { mutableStateOf("") }
    LaunchedEffect(current, ui.updateCheck) {
        if (current.isEmpty()) return@LaunchedEffect
        val manual = ui.updateCheck != 0
        try {
            val info = ui.request("launcher.update") as JSONObject
            val published = versionParts(info.getString("tag"))
            val installed = versionParts(current)
            val comparison = (0 until maxOf(published.size, installed.size)).asSequence().map {
                published.getOrElse(it) { 0L }.compareTo(installed.getOrElse(it) { 0L })
            }.firstOrNull { it != 0 } ?: 0
            val key = published.joinToString(".")
            if (comparison > 0 && (manual || !cache.getBoolean(key, false))) {
                release = info
                cache.edit().putBoolean(key, true).apply()
            } else if (manual && comparison <= 0) {
                resultTitle = "已是最新版本"
                resultDetail = "tML Pocket Launcher · " + current
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            if (manual) { resultTitle = "检查更新失败"; resultDetail = e.localizedMessage.orEmpty() }
        }
    }
    if (resultTitle.isNotEmpty()) LauncherAlertDialog(onDismissRequest = { resultTitle = "" },
        title = { Text(ui.t(resultTitle)) }, text = { Text(ui.t(resultDetail)) },
        confirmButton = { TextButton(onClick = { resultTitle = "" }) { Text(ui.t("关闭")) } })
    release?.let { info ->
        val tag = info.getString("tag")
        val timestamp = info.libraryString("publishedAt")
        val formatted = runCatching { DateFormat.getDateTimeInstance().format(Date.from(Instant.parse(timestamp))) }.getOrDefault(timestamp)
        LauncherAlertDialog(onDismissRequest = { release = null }, title = { Text(ui.t("启动器更新 · {version}").replace("{version}", tag)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(ui.t("当前版本 {version} · 发布于 {time}").replace("{version}", current).replace("{time}", formatted))
                Text(info.optString("title", tag), style = MaterialTheme.typography.titleMedium)
                Text(info.libraryString("notes").trim().ifEmpty { ui.t("此版本未提供更新说明。") })
            } }, dismissButton = { TextButton(onClick = { release = null }) { Text(ui.t("忽略此版本")) } },
            confirmButton = { Button(onClick = { ui.open(launcherSite + "en.html") }) { Text(ui.t("前往下载")) } })
    }
}
