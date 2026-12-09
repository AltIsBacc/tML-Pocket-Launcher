<div align="center">

<h1><img src="docs/branding/tml-pocket-launcher/current/readme-banner.svg" width="100%" alt="tML Pocket Launcher" /></h1>

**Play modded Terraria on Android.**

<img src="docs/branding/tml-pocket-launcher/current/pocket-launcher-192.png" width="80" height="80" alt="Launcher icon" />

[English](README.md) · [简体中文](README.zh-CN.md)

![Android 9+ · ARM64](https://img.shields.io/badge/Android-9%2B%20ARM64-375b49?style=flat-square&logo=android&logoColor=white)
![.NET 10 / 11](https://img.shields.io/badge/.NET-10%20%2F%2011-604982?style=flat-square&logo=dotnet&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-385776?style=flat-square&logo=jetpackcompose&logoColor=white)

[![GitHub Release](https://img.shields.io/github/v/release/FireworkSky/tML-Pocket-Launcher?style=flat-square&color=ac5437)](https://github.com/FireworkSky/tML-Pocket-Launcher/releases/latest)
[![GitHub Stars](https://img.shields.io/github/stars/FireworkSky/tML-Pocket-Launcher?style=flat-square&color=9a673d)](https://github.com/FireworkSky/tML-Pocket-Launcher/stargazers)
[![License](https://img.shields.io/badge/license-GPL--3.0--only-545465?style=flat-square)](LICENSE)
[![Join the Discord community](https://img.shields.io/badge/dynamic/json?url=https%3A%2F%2Fdiscord.com%2Fapi%2Fv10%2Finvites%2FEzChN5tDW%3Fwith_counts%3Dtrue&query=%24.approximate_member_count&label=Discord&suffix=%20members&logo=discord&logoColor=white&color=5865F2&style=flat-square)](https://discord.gg/EzChN5tDW)
[![Sponsor on UniFans](https://img.shields.io/badge/%E2%99%A1-sponsor-007ec6?style=flat-square&labelColor=007ec6)](https://app.unifans.net/c/tmlpocket123456)

[Download](https://fireworksky.github.io/tML-Pocket-Launcher/en.html#install) · [Quick start](#quick-start) · [Documentation](docs/README.md) · [Development](docs/development.md) · [Community and contact](#community-and-contact)

</div>

## Status

This experimental community project primarily targets **Android 9 / API 28+ on `arm64-v8a`** (with experimental `armeabi-v7a` / Android 7.1.2 API 25 builds using .NET 11). On physical Android devices, it runs tModLoader `2026.09.3.1` and `2026.10.3.1` with Terraria `1.4.4.9`, `1.4.5.x` (PE), and `1.4.6.1` (GOG) assets — including single-player worlds, heavy modded gameplay, touch and keyboard/mouse input, and experimental multiplayer hosting. Device compatibility, custom Vulkan drivers, renderer plugins, and specific mods still vary by hardware and driver stack.

## Features

![Launcher home screen in English](website/assets/2.jpg)

### Game sources & asset management
- **Steam, GOG, and Terraria PE:** Download Terraria via SteamKit2 (with Steam Guard, ownership verification, and offline launch) or official GOG web authorization, import Steam ZIPs or GOG Linux `.sh` installers, or use an installed international (`com.and.games505.TerrariaPaid`) or Japanese (`jp.co.spikechunsoft.android.terrariajp`) **Terraria PE** package.
- **Fast, low-RAM Terraria PE converter:** Extracts and converts PE audio, fonts, and textures natively via C++/JNI with atlas-sheet grouping, direct FSB5 → MS-ADPCM streaming, LZX buffer reuse, and an on-device PE texture cache with async warmup to prevent OOM (`std::bad_alloc`) crashes.
- **Multi-version tModLoader & instances:** Queue, pause, and resume official tML release downloads (GitHub or Gitee in mainland China) or import release ZIPs. Keep multiple tML versions installed and isolate characters, worlds, mods, control layouts, and runtime settings per game instance, with manual, import/export, and optional pre-launch save backups.
- **Mods & Workshop:** Inspect mod metadata offline, check dependencies with one-tap missing-dependency downloads and update checks, browse/download Steam Workshop mods, worlds, and resource packs, and share multiplayer modpacks via one-tap share codes or offline QR codes.

### Rendering, runtime & performance
- **SDL3 + FNA3D renderer stack:** Supports native OpenGL ES 3 and Vulkan (SDL GPU), plus installable **Renderer APK Plugins** (`GL4ES`, `ANGLE`, `MobileGL`, `MobileGlues`, and ARM64 `DXVK Native (D3D11)`).
- **Custom Vulkan drivers:** Includes experimental **Mesa Turnip** for Adreno ARM64 devices and supports importing custom **AdrenoTools Vulkan driver ZIPs**.
- **GPU & presentation optimizations:** GLES TBDR transient depth and render-target discard (enabled by default), MojoShader bound-program fast-hit and uniform-only `ApplyEffect` attribute skip, GLES texture sampler caching, effect cache invalidation on technique/struct changes, Vulkan `TML_VULKAN_MAILBOX` fallback for uncapped FPS (including HyperOS), pre-rotation safe swapchain presentation, ASTC 6×6 texture memory saving (auto-enabled on low-tier, ≤ 6 GiB, or 32-bit devices with optional on-disk originals), custom render resolution (`1600×720` default when unset), and renderer diagnostics.
- **CoreCLR & system tuning:** Bundles **.NET 10** on ARM64 with optional per-instance **.NET 11** downloads (and .NET 11 on experimental ARM32 builds), 4-tier performance profiles, inline **Memory Allocation** slider with live RAM bar and low-RAM pre-launch guard, CoreCLR GC high-memory threshold and Gen0 floor tuning across all conserve modes, `TML_DISPLAY_REFRESH_HZ` export, ADPF performance hints, Swappy frame pacing controls, optional 120 FPS / uncapped rendering, and consolidated **Faster Mod Loading**.
- **Performance patch catalog & diagnostics:** Bundles engine fast-path patches (lighting, tile painting, collision, minimap, and `SpriteBatch.Begin` fast-path gates), **Game Effects & Speed** presets, opt-in **Boss Effects** patches for Calamity, Fargo's Souls, and Wrath of the Gods, and a **Smart Crash Auto-Advisor** with one-tap recovery fixes.

### Controls, input & launcher UI
- **Touch & keyboard/mouse controls:** Dual-joystick touch layout with live in-game and launcher layout editors, per-instance default or imported PE control textures, aim-only/interaction gestures, precision magnifier, universal mod UI touch scrollbars and hit-testing (Magic Storage, chest rename, container transfers, and Mod Hotkey Wheel), Android IME text input, and full **physical keyboard & mouse** support with auto-hiding touch controls and an input-device HUD.
- **Extras & multiplayer:** Draggable FPS/performance HUD, optional **Discord Rich Presence** (live biome, boss HP%, and multiplayer status), and experimental multiplayer hosting (`2026.09.3.1` and `2026.10.3.1`).
- **Liquid Glass Compose UI & website:** Native Jetpack Compose launcher defaulting to the **Liquid Glass** theme (clear/tinted variants, dark/light modes, custom image/video wallpapers, customizable animated WebP loading artwork, interactive tutorial, landscape/portrait layouts, searchable category-rail settings, and localization in English, Simplified Chinese, Russian, Spanish, and Portuguese), paired with a redesigned Liquid Glass GitHub Pages site (`website/`).

Terraria downloaded through the launcher's Steam integration can launch offline. Imported Steam ZIPs require an online ownership check at each launch. Imported GOG resources can launch offline.

## Quick start

1. **Get a copy of Terraria.** Buy the PC edition on [Steam](https://store.steampowered.com/app/105600/Terraria/) or [GOG](https://www.gog.com/en/game/terraria), or buy and install the Android edition on your phone through [Google Play](https://play.google.com/store/apps/details?id=com.and.games505.TerrariaPaid) (international or Japanese edition). If you already own one of these editions, use that copy.
2. Install the [launcher APK](https://github.com/FireworkSky/tML-Pocket-Launcher/releases/latest) on an arm64 device running Android 9 or later. Open **Games → Add game** to sign in or import Steam/GOG assets — or if Terraria PE is already installed, the launcher can detect it automatically and prepare its assets on launch.
3. Choose **Set Up Game** on Home and select a tModLoader version (`2026.09.3.1` or `2026.10.3.1`) to download and install. Import or download mods, optionally switch renderers/drivers or download .NET 11 under **Settings**, and tap **Launch game**.
4. Open **Controls** from Home to switch, create, import, or export layouts, choose default or PE control textures, and tap **Edit** to customize positions and key mappings (also editable in-game).

Development builds can download missing dependencies directly from the mod activation prompt and check for launcher updates under **Settings → About**. For features included in a published APK, see its [release notes](https://github.com/FireworkSky/tML-Pocket-Launcher/releases).

## Boundaries

Terraria PE conversion is built into arm64 APKs and detects installed international or Japanese Android editions by package name. Allow at least 2 GiB of free space while conversion and texture cache warmup run; subsequent launches verify and reuse the local cache.

After preparing Terraria PE, open **Controls → Control textures** to switch between default artwork and imported PE textures. Each instance remembers its choice across Steam, GOG, and PE sources.

On ARM64, **.NET 10** is bundled and used by default; selecting **.NET 11** requires a one-time in-app runtime download (shared across instances). Experimental ARMv7 (`armeabi-v7a`) builds target Android API 25 and bundle .NET 11 only.

External renderer APK plugins and imported AdrenoTools Vulkan drivers run native code inside the game process; SHA-256 checks verify file integrity but do not authenticate third-party publishers.

Game instances share Terraria assets and installed tML release files. Workshop reuses an existing Steam session or attempts anonymous access. Individual item permissions may block downloads, and on-device Workshop transfers still need verification.

GOG imports require a single-file installer. Interrupted official tModLoader downloads can be resumed from **Downloads** after restarting the launcher. The experimental hosting patch loads automatically and supports hosting on tModLoader `2026.09.3.1` and `2026.10.3.1`. The browser preview in `ui/launcher/` uses sample data.

## Build

The maintained scripts use Windows and PowerShell. Install .NET SDK 10, JDK 21 or a compatible Android Studio JBR, Android Platform 37, NDK `30.0.14904198 rc1`, CMake `3.22.1`, Git, and Python 3.10+ to compile touch drawing instructions. Configure local SDK/JDK paths.

```powershell
git clone --recurse-submodules https://github.com/FireworkSky/tML-Pocket-Launcher.git tML-Pocket-Launcher
Set-Location tML-Pocket-Launcher
.\scripts\build\prepare-game-references.ps1 -TmlRoot '<precompiled tModLoader installation>'
.\scripts\checks\verify.ps1 -Android -Assemble
```

Use precompiled tML `2026.09.3.1` / Terraria `1.4.4.9` references for the bundled mod and patches. References are staged only in ignored local build output. The debug APK is written to `android/app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`. For an experimental ARMv7 test APK, run `.\android\gradlew.bat -p android -Parm32 :app:assembleDebug` (see [development](docs/development.md#building-the-armv7-test-apk)).

Android Studio and command-line Debug and Release builds include the Terraria PE converter. Conversion uses the bundled texture dimensions and the locally installed PE assets. The launcher checks the selected tModLoader release for the shaders and textures required by the converted assets.

Android Studio runs the Compose launcher and game tools on a device. For the historical browser preview, run `npm ci` and `npm run dev` in `ui/launcher`, then visit `http://127.0.0.1:8769/preview.html`. Use `npm run check` and `npm run build` to validate types and build the browser demo. See [development](docs/development.md), [renderer plugins](docs/renderer-plugin.md), and [Android behavior and limitations](docs/android-launcher.md).

## Layout

| Directory         | Responsibility                                                                |
| ----------------- | ----------------------------------------------------------------------------- |
| `android/`        | Kotlin/Java Jetpack Compose app, native CoreCLR/SDL3/FNA3D host, PE converter |
| `managed/`        | C# host, compatibility, stores, and bundled MobileJoystick gameplay mod       |
| `plugins/`        | Opt-in mod optimization patches (Calamity, Fargo's Souls, Wrath of the Gods)  |
| `website/`        | Redesigned Liquid Glass GitHub Pages site and bilingual announcements         |
| `ui/launcher/`    | Historical React/TypeScript browser preview                                   |
| `scripts/build/`  | Launcher asset preparation and renderer manifest packaging                    |
| `scripts/checks/` | Structure, runtime, test, and APK checks                                      |
| `scripts/website/`| Static site generator used by `.github/workflows/pages.yml`                   |
| `external/`       | Native submodules (`SDL`, `FNA3D`, `FAudio`, `tML-Pocket-Patches`)            |
| `docs/`           | User, architecture, renderer plugin, development, and branding documentation  |

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md), [SECURITY.md](SECURITY.md) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Report issues with device/version information and sanitized logs. Do not upload credentials or game resources.

## License

The original launcher code is licensed under the GNU General Public License v3.0 (`GPL-3.0-only`). [Full license](LICENSE)

Third-party components are subject to their respective terms. The supplied MobileJoystick source has no separate license file. Terraria assets and third-party marks belong to their respective owners. [Third-party notices](THIRD_PARTY_NOTICES.md)

## Third-party components and licenses

The tables list the main components and artwork used by the launcher. See the [third-party notices](THIRD_PARTY_NOTICES.md) for Android forks, bundled notices and additional dependencies.

### Runtime and resource loading

| Library or asset | Copyright / attribution | License | Official link |
| --- | --- | --- | --- |
| SDL 3.2.31 | Sam Lantinga | Zlib | [RotatingArtDev/SDL](https://github.com/RotatingArtDev/SDL/tree/8cddfc209463f76072304c0425024fed47c69361) |
| FNA3D | Ethan Lee | Zlib | [FNA-XNA/FNA3D](https://github.com/FNA-XNA/FNA3D) |
| FAudio | Ethan Lee, Luigi Auriemma, MonoGame Team | Zlib | [FNA-XNA/FAudio](https://github.com/FNA-XNA/FAudio) |
| Theorafile | Ethan Lee (Theorafile), Ryan C. Gordon (TheoraPlay) | Zlib | [FNA-XNA/Theorafile](https://github.com/FNA-XNA/Theorafile) |
| libogg / libtheora / libvorbis | Xiph.Org Foundation | BSD-3-Clause | [Xiph.Org](https://xiph.org/) |
| SteamKit2 3.5.0 | Ryan Stecker & SteamRE Team | LGPL-2.1¹ | [SteamRE/SteamKit](https://github.com/SteamRE/SteamKit/tree/3.5.0) |
| Apache Commons Compress 1.28.0 | The Apache Software Foundation | Apache-2.0 | [Apache Commons](https://commons.apache.org/proper/commons-compress/) |

¹ SteamKit2’s [NuGet metadata](https://www.nuget.org/packages/SteamKit2/3.5.0) declares `LGPL-2.1-only`. Its [bundled license text](ui/launcher/public/steamkit-license.txt) permits version 2.1 or later.

### Launcher interface

| Library or asset | Copyright / attribution | License | Official link |
| --- | --- | --- | --- |
| React / React DOM | Meta Platforms, Inc. and affiliates | MIT | [facebook/react](https://github.com/facebook/react) |
| Motion | Motion B.V. | MIT | [Motion](https://motion.dev/) |
| Radix UI | WorkOS | MIT | [Radix UI](https://www.radix-ui.com/) |
| Animate UI 2.4.5 | Elliot Sutton | MIT + Commons Clause | [Animate UI](https://animate-ui.com/docs) |
| Inspira UI · LiquidGlass | rahulv.dev | MIT | [unovue/inspira-ui](https://github.com/unovue/inspira-ui) |
| core-js | Denis Pushkarev, CoreJS Company | MIT | [zloirock/core-js](https://github.com/zloirock/core-js) |

## Community and contact

- [Join the Discord community](https://discord.gg/EzChN5tDW)
- [Join the tML Pocket Launcher QQ group (Group 1)](https://qm.qq.com/q/260HNI4rsU)
- [Join the tML Pocket Launcher QQ Channel](https://pd.qq.com/s/dl5d1o946h)
- [Follow @tMLPocketLauncher on YouTube](https://www.youtube.com/@tMLPocketLauncher)
- [Report a problem on GitHub Issues](https://github.com/FireworkSky/tML-Pocket-Launcher/issues)
