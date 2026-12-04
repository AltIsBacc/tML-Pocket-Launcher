package app.com.tmlpocket.feature.launcher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import android.util.AtomicFile
import android.util.Base64
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Read the former launcher's localStorage once on upgrades. The empty document never
 * enters the view hierarchy.
 */
internal object StoreLegacyData {
    private const val ORIGIN = "https://appassets.androidplatform.net"
    private val keys =
        mapOf(
            "tml-pocket-downloads-v1" to 512_000,
            "tml-launcher-ui-v1" to 2_200_000,
            "tml-release-source" to 16,
            "tml-controls-preview-background" to 5,
            "tml-controls-preview-interface" to 5,
        )

    suspend fun restore(context: Context, ui: LauncherUi, queue: StoreDownloads) {
        val prefs = context.getSharedPreferences("native-downloads", Context.MODE_PRIVATE)
        if (prefs.getBoolean("legacyImported", false)) return
        val profile = File(context.applicationInfo.dataDir, "app_webview")
        if (!profile.isDirectory) {
            prefs.edit().putBoolean("legacyImported", true).apply()
            return
        }
        try {
            withProfile(context) { web ->
                val values = withTimeoutOrNull(8_000) { readSettings(web) }
                if (values != null) restoreSettings(context, ui, queue, values)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            /* Devices without a working WebView can still use the native launcher. */
        } catch (_: LinkageError) {
            /* A disabled or missing provider must not prevent downloads. */
        }
    }

    private suspend fun restoreSettings(
        context: Context,
        ui: LauncherUi,
        queue: StoreDownloads,
        values: Map<String, String>,
    ) {
        val oldSettings =
            runCatching { JSONObject(values["tml-launcher-ui-v1"].orEmpty()) }.getOrNull()
        if (oldSettings?.optInt("version") == 1) {
            if (oldSettings.optString("background") == "custom")
                withContext(Dispatchers.IO) {
                    restoreWallpaper(context, oldSettings.optString("customImage"))
                }
            // Older launchers also mirrored these keys into LauncherSettings. Preserve any
            // newer Android values.
            val patch = JSONObject()
            for (key in
                listOf(
                    "theme",
                    "themeStyle",
                    "language",
                    "orientation",
                    "motion",
                    "background",
                    "backgroundTint",
                    "liquidTint",
                    "liquidBlur",
                    "liquidHighlight",
                    "liquidTransparency",
                    "liquidRefraction",
                    "liquidDispersion",
                    "quickTools",
                )) {
                if (!ui.preferences.has(key) && !oldSettings.isNull(key))
                    patch.put(key, oldSettings.get(key))
            }
            if (patch.optString("background") == "soft") patch.put("background", "diy")
            if (patch.length() > 0) {
                try {
                    ui.request("settings.save", params("preferences" to patch))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    /* Old clients could store values that current Android settings reject. */
                }
            }
        }
        val catalog = context.getSharedPreferences("launcher-catalog", Context.MODE_PRIVATE)
        val source = values["tml-release-source"]
        if (!catalog.contains("source") && source in setOf("auto", "github", "gitee"))
            catalog.edit().putString("source", source).apply()
        val preview = context.getSharedPreferences("controls-preview", Context.MODE_PRIVATE)
        for (key in listOf("background", "interface")) {
            val visible = values["tml-controls-preview-$key"]?.toBooleanStrictOrNull()
            if (visible != null && !preview.contains(key))
                preview.edit().putBoolean(key, visible).apply()
        }
        val legacyTasks =
            runCatching { JSONArray(values["tml-pocket-downloads-v1"].orEmpty()) }.getOrNull()
        queue.importLegacy(legacyTasks.objects().asReversed())
        // An already-rendered Compose wallpaper can now read the private file.
        if (oldSettings?.optString("background") == "custom") ui.wallpaperVersion++
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun withProfile(context: Context, read: suspend (WebView) -> Unit) {
        val web = WebView(context)
        try {
            web.settings.apply {
                blockNetworkLoads = true
                allowFileAccess = false
                allowContentAccess = false
                domStorageEnabled = true
                javaScriptEnabled = true
            }
            val loaded =
                withTimeoutOrNull(8_000) {
                    suspendCancellableCoroutine<Unit> { ready ->
                        web.webViewClient =
                            object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ) = true

                                override fun onPageFinished(view: WebView, url: String) {
                                    if (ready.isActive) ready.resume(Unit)
                                }
                            }
                        web.loadDataWithBaseURL(
                            "$ORIGIN/upgrade",
                            "<!doctype html><title></title>",
                            "text/html",
                            "UTF-8",
                            null,
                        )
                    }
                }
            if (loaded == null) return
            check(evaluate(web, "location.origin") == ORIGIN)
            read(web)
        } finally {
            web.stopLoading()
            web.destroy()
        }
    }

    private suspend fun readSettings(web: WebView): Map<String, String> {
        val result = mutableMapOf<String, String>()
        for ((key, limit) in keys) {
            val expression = "(localStorage.getItem('$key') || '')"
            val length =
                evaluate(web, "$expression.length") as? Number ?: error("localStorage unavailable")
            if (length.toLong() !in 1L..limit.toLong()) continue
            val buffer = StringBuilder(length.toInt())
            while (buffer.length < length.toInt()) {
                val end = minOf(length.toInt(), buffer.length + 64 * 1024)
                val chunk =
                    evaluate(web, "$expression.slice(${buffer.length},$end)") as? String
                        ?: error("localStorage unavailable")
                check(chunk.length == end - buffer.length)
                buffer.append(chunk)
            }
            result[key] = buffer.toString()
        }
        return result
    }

    private suspend fun evaluate(web: WebView, expression: String): Any? {
        val json =
            suspendCancellableCoroutine<String?> { reply ->
                web.evaluateJavascript(expression) { raw -> if (reply.isActive) reply.resume(raw) }
            } ?: return null
        return JSONTokener(json).nextValue()
    }

    private fun restoreWallpaper(context: Context, uri: String) {
        val target = File(context.noBackupFilesDir, "legacy-wallpaper-image")
        if (
            target.isFile ||
                uri.length > 2 * 1024 * 1024 ||
                uri.substringBefore(',') !in
                    setOf(
                        "data:image/jpeg;base64",
                        "data:image/png;base64",
                        "data:image/webp;base64",
                    )
        )
            return
        val bytes =
            runCatching { Base64.decode(uri.substringAfter(','), Base64.DEFAULT) }.getOrNull()
                ?: return
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return
        val atomic = AtomicFile(target)
        val output = atomic.startWrite()
        try {
            output.write(bytes)
            atomic.finishWrite(output)
        } catch (e: Exception) {
            atomic.failWrite(output)
            throw e
        }
    }
}
