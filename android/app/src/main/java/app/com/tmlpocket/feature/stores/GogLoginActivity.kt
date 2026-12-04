package app.com.tmlpocket.feature.stores

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import app.com.tmlpocket.feature.launcher.LauncherSettings
import app.com.tmlpocket.feature.launcher.ui.LauncherTheme

/** Official GOG pages have no launcher bridge and cannot access local launcher assets. */
class GogLoginActivity : ComponentActivity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val address =
            intent.getStringExtra("url")
                ?: run {
                    finish()
                    return
                }
        val initial = Uri.parse(address)
        if (
            initial.scheme != "https" || initial.host != "auth.gog.com" || initial.path != "/auth"
        ) {
            finish()
            return
        }
        web =
            WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient =
                    object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean {
                            val uri = request.url
                            if (!request.isForMainFrame) return false
                            if (
                                uri.scheme == "https" &&
                                    uri.host == "embed.gog.com" &&
                                    uri.path == "/on_login_success"
                            ) {
                                val expected = initial.getQueryParameter("state")
                                val received = uri.getQueryParameter("state")
                                val code = uri.getQueryParameter("code")
                                if (
                                    code != null &&
                                        code.length in 1..8192 &&
                                        (received == null || received == expected)
                                ) {
                                    setResult(RESULT_OK, Intent().putExtra("code", code))
                                }
                                finish()
                                return true
                            }
                            return uri.scheme != "https" ||
                                !(uri.host == "gog.com" || uri.host?.endsWith(".gog.com") == true)
                        }
                    }
            }
        title = "GOG · auth.gog.com"
        val launcherSettings = LauncherSettings(this)
        val preferences = launcherSettings.read()
        val cancel = launcherSettings.localizedContext().getString(android.R.string.cancel)
        setContent {
            LauncherTheme(preferences) {
                Surface {
                    Column(Modifier.fillMaxSize()) {
                        AndroidView(factory = { web }, modifier = Modifier.fillMaxWidth().weight(1f))
                        TextButton(onClick = { finish() }, modifier = Modifier.align(Alignment.End)) { Text(cancel) }
                    }
                }
            }
        }
        resizeCard()
        if (savedInstanceState == null) web.loadUrl(address)
        else web.restoreState(savedInstanceState)
    }

    private fun resizeCard() {
        val metrics = resources.displayMetrics
        val width = (intent.getIntExtra("viewportWidth", metrics.widthPixels) * intent.getDoubleExtra("widthFraction", 0.78)).toInt().coerceIn(1, metrics.widthPixels)
        val height = (intent.getIntExtra("viewportHeight", metrics.heightPixels) * intent.getDoubleExtra("heightFraction", 0.88)).toInt().coerceIn(1, metrics.heightPixels)
        window.setGravity(android.view.Gravity.CENTER)
        window.setLayout(width, height)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }

    override fun onConfigurationChanged(config: android.content.res.Configuration) {
        super.onConfigurationChanged(config)
        resizeCard()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::web.isInitialized) web.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (::web.isInitialized) {
            web.stopLoading()
            web.destroy()
        }
        super.onDestroy()
    }
}
