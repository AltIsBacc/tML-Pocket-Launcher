package app.com.tmlpocket.feature.game

import org.json.JSONObject
import java.io.File

internal object RenderDiagnosticReport {
    private const val UNKNOWN = "not observed"

    fun describe(folder: File): String {
        val session = JSONObject(File(folder, "session.json").readText())
        val deviceLog = File(folder, "render-device.log")
        val evidence = if (deviceLog.isFile) deviceLog.readLines() else emptyList()
        fun values(marker: String) = evidence.filter { marker in it }
            .map { it.substringAfter(marker).trim() }.distinct()
        fun value(marker: String) = values(marker).lastOrNull() ?: UNKNOWN
        val backend = evidence.lastOrNull { "FNA3D Driver:" in it || "SDL_GPU selected driver:" in it }
            ?.let { if ("FNA3D Driver:" in it) it.substringAfter("FNA3D Driver:").trim()
                else "SDL_GPU " + it.substringAfter("SDL_GPU selected driver:").trim() } ?: UNKNOWN
        val cacheEvents = evidence.mapNotNull {
            when {
                "Loaded Vulkan pipeline cache" in it -> "hit (disk cache accepted)"
                "Vulkan pipeline cache miss" in it -> "miss (empty cache requested)"
                "Driver rejected Vulkan pipeline cache" in it -> "driver rejected disk cache"
                "Discarding incompatible or corrupt Vulkan pipeline cache" in it -> "incompatible or corrupt"
                else -> null
            }
        }.distinct()
        val frames = linkedSetOf<String>()
        fun addFrame(line: String) {
            if ("[MobilePerfStats] state=" in line) frames.add(line.substringAfter("[MobilePerfStats] "))
        }
        evidence.forEach(::addFrame)
        for (name in listOf("game-process.log.1", "game-process.log")) {
            try {
                File(folder, name).forEachLine(action = ::addFrame)
            } catch (_: java.io.FileNotFoundException) { /* Absent before startup or during rotation. */ }
        }
        val exit = when {
            File(folder, "user-exit").isFile -> "user exit"
            File(folder, "exception.log").isFile || File(folder, "report.log").isFile -> "failure (see attached logs)"
            File(folder, "normal-exit").isFile -> "normal exit"
            else -> "no exit recorded"
        }
        return buildString {
            appendLine("Rendering diagnostics · ${folder.name}")
            appendLine("Game: ${session.optString("version")} · instance: ${session.optString("instance", UNKNOWN)}")
            appendLine("Exit: $exit")
            appendLine("First frame: ${if (File(folder, "first-frame").isFile) "presented" else UNKNOWN}")
            appendLine("Requested renderer: ${session.optString("renderer")}")
            appendLine("Requested Vulkan driver: ${session.optJSONObject("settings")?.optString("vulkanDriver") ?: UNKNOWN}")
            appendLine("Observed backend: $backend")
            for (marker in listOf("OpenGL Renderer:", "OpenGL Driver:", "Vulkan Device:", "Vulkan Driver:",
                    "Vulkan driverVersion:", "D3D11 Adapter:", "Driver   :")) {
                if (value(marker) != UNKNOWN) appendLine("${marker.trimEnd(':').trim()}: ${value(marker)}")
            }
            appendLine("SDL Vulkan disk pipeline cache: ${cacheEvents.joinToString(" -> ").ifEmpty { UNKNOWN }}")
            appendLine("Enabled mods at launch: ${session.optJSONArray("enabledMods") ?: UNKNOWN}")
            appendLine("Mods observed adding content: ${values("Adding Content:").joinToString().ifEmpty { UNKNOWN }}")
            appendLine()
            appendLine("Presented frame samples (mean, p95 and maximum in ms)")
            appendLine(frames.toList().takeLast(120).joinToString("\n").ifEmpty { UNKNOWN })
        }
    }
}
