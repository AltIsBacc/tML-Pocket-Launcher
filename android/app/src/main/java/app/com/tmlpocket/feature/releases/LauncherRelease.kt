package app.com.tmlpocket.feature.releases

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

internal object LauncherRelease {
    private const val REPOSITORY = "FireworkSky/tML-Pocket-Launcher"

    fun latest(): JSONObject {
        val url = URL("https://api.github.com/repos/$REPOSITORY/releases/latest")
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 12000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "tML-Pocket-Launcher")
        try {
            val status = connection.responseCode
            check(status == 200) { "GitHub HTTP $status" }
            val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            check(!release.optBoolean("draft") && !release.optBoolean("prerelease"))
            val tag = release.getString("tag_name")
            return JSONObject()
                .put("tag", tag)
                .put("title", release.optString("name", tag))
                .put("notes", release.optString("body"))
                .put("publishedAt", release.getString("published_at"))
        } finally {
            connection.disconnect()
        }
    }
}
