package app.com.tmlpocket.core.runtime

import android.content.Context
import android.os.Build
import android.system.Os
import android.util.Log
import app.com.tmlpocket.feature.installation.TouchDrawings
import app.com.tmlpocket.R
import app.com.tmlpocket.core.platform.AndroidBridge
import app.com.tmlpocket.core.platform.NativeCoreClr
import app.com.tmlpocket.feature.launcher.LauncherSettings
import app.com.tmlpocket.feature.patches.PatchRepository
import app.com.tmlpocket.feature.renderers.AndroidRendererPluginPackageSource
import app.com.tmlpocket.feature.renderers.RendererLaunchEnvironment
import app.com.tmlpocket.feature.renderers.RendererPluginAssetStager
import app.com.tmlpocket.feature.renderers.RendererPluginRepository
import app.com.tmlpocket.feature.renderers.RendererSelection
import java.io.File

object GameRuntime {
    const val THREAD_STACK_BYTES = 8L * 1024 * 1024
    private const val TAG = "tMLPocketCoreClr"
    private val cryptoLoadLock = Any()
    private var cryptoLibraryLoaded = false

    fun launch(context: Context, arguments: Array<String>) {
        val strings = LauncherSettings(context).localizedContext()
        AndroidBridge.setStartupStatus(
            strings.getString(R.string.launch_ready),
            strings.getString(R.string.launch_prepare),
            -1,
        )
        val prepared = AssetBootstrap.prepare(context, arguments)
        loadAndroidCryptoProvider(prepared.runtimeRoot)
        setEnvironment("DOTNET_ROOT", prepared.runtimeRoot)
        setEnvironment("DOTNET_ROOT_ARM64", prepared.runtimeRoot)
        setEnvironment("HOME", prepared.userDataDirectory)
        setEnvironment("XDG_DATA_HOME", prepared.userDataDirectory)
        setEnvironment("XDG_CONFIG_HOME", prepared.userDataDirectory)
        setEnvironment("XDG_CACHE_HOME", context.cacheDir.absolutePath)
        setEnvironment("TMPDIR", context.cacheDir.absolutePath)
        // Android game launches do not require the debugger/profiler IPC endpoint.
        setEnvironment("DOTNET_EnableDiagnostics", "0")
        setEnvironment("DOTNET_HOST_TRACE", "1")
        setEnvironment("COREHOST_TRACE", "1")
        setEnvironment("TML_ANDROID", "1")
        val patchRepository = PatchRepository(File(context.filesDir, "patches"))
        setEnvironment("TML_MOBILE_PATCHES", patchRepository.enabledBuiltinIds().joinToString(","))
        setEnvironment("TML_ANDROID_GAME_ROOT", prepared.workingDirectory)
        setEnvironment("TML_TMODLOADER_ASSEMBLY", prepared.tmlAssembly)
        setEnvironment("TML_ANDROID_CONTENT", prepared.contentDirectory)
        setEnvironment("TML_ANDROID_TERRARIA_ROOT", prepared.terrariaDirectory)
        setEnvironment("TML_MOBILE_CONTROL_ART", prepared.controlArtDirectory)
        setEnvironment("TML_LAYOUT_CONTROL_ART", prepared.layoutArtDirectory)
        setEnvironment("TML_DRAWN_CONTROL_ART", TouchDrawings.load(context).prepareGame(context, prepared.controlArtDirectory).absolutePath)
        setEnvironment("TML_ANDROID_CACHE", context.cacheDir.absolutePath)
        val preferences = LauncherSettings(context).read()
        // CoreCLR parses this setting as a hexadecimal byte count before creating managed threads.
        setEnvironment("DOTNET_Thread_DefaultStackSize", THREAD_STACK_BYTES.toString(16))
        configureXiaomiStartup(context, forStore = false)
        val renderResolution = preferences.optInt("renderResolutionPercent", 100)
        setEnvironment("TML_RENDER_RESOLUTION_PERCENT", renderResolution.toString())
        setEnvironment("TML_FIXED_2400_1080", if (preferences.optBoolean("fixed1080p")) "1" else "0")
        setEnvironment("FNA_PLATFORM_BACKEND", "SDL2")
        setEnvironment("FNA3D_OPENGL_FORCE_ES3", "1")
        setEnvironment("FNA3D_FORCE_DRIVER", "OpenGL")
        setEnvironment("FNA3D_MOJOSHADER_PROFILE", "glsles3")
        applyRendererSelection(context)
        setEnvironment("SDL_TOUCH_MOUSE_EVENTS", "0")
        setEnvironment("SDL_MOUSE_TOUCH_EVENTS", "0")
        setEnvironment("SDL_AUDIODRIVER", "aaudio")

        check(NativeCoreClr.nativeChdir(prepared.workingDirectory) == 0) {
            "runtime: failed to change working directory to ${prepared.workingDirectory}"
        }

        Log.i(TAG, "Launching ${prepared.assemblyPath} with CoreCLR root ${prepared.runtimeRoot}")
        AndroidBridge.setStartupStatus(
            strings.getString(R.string.launch_entering),
            strings.getString(R.string.launch_waiting_frame),
            -1,
        )
        val result =
            NativeCoreClr.nativeLaunch(
                prepared.assemblyPath,
                prepared.arguments,
                prepared.runtimeRoot,
            )
        if (result != 0) {
            val detail = NativeCoreClr.nativeLastError().ifBlank { "no native diagnostic" }
            val hint = recordStartupFailure(context, result, forStore = false)
            error("CoreCLR launch failed with exit code $result: $detail$hint")
        }
    }

    internal fun loadAndroidCryptoProvider(runtimeRoot: String) {
        synchronized(cryptoLoadLock) {
            if (cryptoLibraryLoaded) return

            val library = File(runtimeRoot, AssetBootstrap.ANDROID_CRYPTO_LIBRARY)
            check(library.isFile) { "Android crypto provider is missing: ${library.absolutePath}" }
            // Runtime archives extracted by older releases may still have writable libraries.
            Os.chmod(library.absolutePath, AssetBootstrap.cryptoLibraryMode)
            System.load(library.absolutePath)
            cryptoLibraryLoaded = true
            Log.i(TAG, "Loaded Android crypto provider")
        }
    }

    private fun setEnvironment(name: String, value: String) {
        check(NativeCoreClr.nativeSetEnv(name, value) == 0) { "runtime: failed to set $name" }
    }

    private val xiaomiBrands = setOf("xiaomi", "redmi", "poco")
    private fun isXiaomi() = Build.MANUFACTURER.trim().lowercase() in xiaomiBrands ||
        Build.BRAND.trim().lowercase() in xiaomiBrands

    private fun compatPrefs(context: Context, forStore: Boolean) =
        context.getSharedPreferences(if (forStore) "coreclr-store-compat" else "coreclr-game-compat", Context.MODE_PRIVATE)

    internal fun recordStartupFailure(context: Context, code: Int, forStore: Boolean): String {
        if (code != -2147450743 || !isXiaomi()) return "" // hostfxr CoreClrInitFailure
        val prefs = compatPrefs(context, forStore)
        if (prefs.getString("fingerprint", null) == Build.FINGERPRINT)
            return "。已使用小米兼容模式，CoreCLR 初始化仍失败。请导出本次日志。"
        if (!prefs.edit().putString("fingerprint", Build.FINGERPRINT).commit()) return ""
        return if (forStore) "。请完全退出并重新打开启动器，再进入商店以使用小米兼容模式。"
            else "。再次启动游戏时将使用小米兼容模式。"
    }

    internal fun configureXiaomiStartup(context: Context, forStore: Boolean) {
        if (!isXiaomi() || compatPrefs(context, forStore).getString("fingerprint", null) != Build.FINGERPRINT) return
        setEnvironment("DOTNET_EnableDiagnostics", "0")
        setEnvironment("DOTNET_gcConcurrent", "0")
        setEnvironment("DOTNET_TieredCompilation", "0")
        setEnvironment("DOTNET_Thread_DefaultStackSize", "100000") // 1 MiB for CoreCLR-created threads
        Log.i(TAG, "Xiaomi CoreCLR startup profile enabled (store=$forStore, model=${Build.MODEL}, SDK=${Build.VERSION.SDK_INT}, managed thread stack=1 MiB)")
    }

    private fun applyRendererSelection(context: Context) {
        val identity = LauncherSettings(context).read().optString("rendererPlugin", "native")
        if (identity == "native") return
        if (identity == RendererSelection.VULKAN) {
            if (context.packageManager.hasSystemFeature("android.hardware.vulkan.level", 1)) {
                setEnvironment("FNA3D_FORCE_DRIVER", "Vulkan")
                setEnvironment("SDL_GPU_DRIVER", "vulkan")
                Log.i(TAG, "Using SDL_GPU with the Vulkan backend")
            } else {
                Log.w(TAG, "Vulkan is unavailable on this device; using native OpenGL ES 3")
                val strings = LauncherSettings(context).localizedContext()
                AndroidBridge.setStartupStatus(
                    strings.getString(R.string.launch_system_renderer),
                    strings.getString(R.string.launch_vulkan_unavailable),
                    -1,
                )
            }
            return
        }
        try {
            val repository = RendererPluginRepository(
                AndroidRendererPluginPackageSource(context),
                RendererPluginAssetStager(File(context.filesDir, "renderers")),
                android.os.Build.VERSION.SDK_INT,
                android.os.Build.SUPPORTED_ABIS.toList(),
            )
            val staged = repository.stage(identity)
            RendererLaunchEnvironment.forRenderer(staged).forEach { (name, value) ->
                setEnvironment(name, value)
            }
            Log.i(TAG, "Using renderer plugin $identity from ${staged.libraryDirectory.absolutePath}")
        } catch (failure: Throwable) {
            Log.e(TAG, "Renderer plugin $identity unavailable; using native OpenGL ES 3", failure)
            AndroidBridge.setStartupStatus(
                "使用系统渲染器",
                "所选渲染器不可用，已回退到 OpenGL ES 3：${failure.message ?: "未知错误"}",
                -1,
            )
        }
    }
}
