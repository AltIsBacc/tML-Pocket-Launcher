package app.com.tmlpocket.feature.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.com.tmlpocket.R

private val mainRail = listOf("home" to "首页","games" to "游戏","mods" to "模组","controls" to "控制","settings" to "设置")
internal val resourceRail = listOf("versions" to "游戏","workshop" to "模组","workshop-resources" to "资源","packs" to "模组包")
private val modTabs = listOf("mods" to "管理","workshop" to "模组","workshop-resources" to "资源","packs" to "模组包")
internal fun routeIcon(route: String) = when (route) {
    "home" -> R.drawable.launcher_home
    "games","versions","instances" -> R.drawable.launcher_game
    "mods" -> R.drawable.launcher_mod
    "workshop" -> R.drawable.launcher_mod
    "workshop-resources" -> R.drawable.launcher_wallpaper
    "browse" -> R.drawable.launcher_download
    "controls" -> R.drawable.launcher_sliders
    "settings","about" -> R.drawable.launcher_settings
    "downloads","tasks" -> R.drawable.launcher_download
    "activity" -> R.drawable.launcher_reset
    "logs","news" -> R.drawable.launcher_file
    "accounts","steam","gog" -> R.drawable.launcher_user
    "patches" -> R.drawable.launcher_patch
    else -> R.drawable.launcher_folder
}

@Composable
internal fun LauncherTabs(tabs: List<Pair<String,String>>, selected: String, onSelect: (String)->Unit, segmented: Boolean = false) {
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    val shape = RoundedCornerShape(25.dp)
    val colors = MaterialTheme.colorScheme
    val liquid = LocalLauncherSkin.current == "liquid"
    val backdrop = if (liquid && tabs.isNotEmpty()) Modifier.launcherGlass(GlassRole.Dock, 28.dp).padding(4.dp) else if (segmented) Modifier.background(colors.primaryContainer,shape).border(1.dp,colors.outline,shape).padding(2.dp) else Modifier
    Box(Modifier.horizontalScroll(rememberScrollState()).then(backdrop)) {
        MovingHighlight(bounds[selected], true, segmented || liquid)
        Row(horizontalArrangement = Arrangement.spacedBy(if (segmented || liquid) 0.dp else 20.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEach { (id,label) ->
                Box(Modifier.height(if (segmented) 36.dp else 38.dp).measureHighlight(id,bounds).clickable { onSelect(id) }.padding(horizontal = if (segmented && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp <= 480) 8.dp else if (segmented || liquid) 15.dp else 0.dp),
                    contentAlignment = Alignment.Center) {
                    Text(label, color = if (liquid && id == selected) colors.primary else if (segmented && id == selected) colors.onPrimary else if (id == selected) colors.primary else colors.onSurfaceVariant,
                        fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun LauncherWindow(ui: LauncherUi) {
    var exit by rememberSaveable { mutableStateOf(false) }
    var help by rememberSaveable { mutableStateOf(false) }
    var news by rememberSaveable { mutableStateOf(false) }
    var homeTab by rememberSaveable { mutableStateOf("dashboard") }
    val visiblePage = if (ui.page == "gog") ui.pages.getOrNull(ui.pages.lastIndex - 1) ?: "games" else ui.page
    BackHandler { if (ui.pages.size > 1) ui.back() else exit = true }
    if (exit) LauncherAlertDialog(onDismissRequest = { exit = false },title = { Text(ui.t("退出启动器")) },
        text = { if (ui.state.optBoolean("busy")) Text(ui.t("关闭启动器会取消当前操作，请在下载与任务中先完成或取消。")) },
        confirmButton = { if (!ui.state.optBoolean("busy")) TextButton(onClick = { ui.action("finish") }) { Text(ui.t("退出")) } },
        dismissButton = { TextButton(onClick = { exit = false }) { Text(ui.t("取消")) } })
    if (news) LauncherAlertDialog(onDismissRequest = { news = false },title = { Text(ui.t("更新公告")) },
        text = { Column { NewsSection(ui) } },
        confirmButton = { TextButton(onClick = { news = false }) { Text(ui.t("关闭")) } })
    if (help) LauncherAlertDialog(onDismissRequest = { help = false },title = { Text(ui.t("使用说明")) },
        text = { Text(ui.t(when (visiblePage) {
            "home","games" -> "添加 Steam、GOG 或 Android 版资源"
            "mods","workshop" -> "导入游戏和模组前，请确认 Terraria、tModLoader 与模组的版本兼容。"
            else -> "更新游戏、更换模组或清理应用数据前，请先备份角色和世界存档。"
        })) },confirmButton = { TextButton(onClick = { help = false }) { Text(ui.t("关闭")) } })
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val portrait = maxWidth <= 480.dp
        LauncherBackground(ui)
        Row(Modifier.fillMaxSize().imePadding()) {
            if (!portrait) LauncherRail(ui, visiblePage, false)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                val labels = when (visiblePage) {
                    "home" -> listOf("dashboard" to "工作台", "overview" to "配置概览","news" to "更新公告")
                    "games" -> listOf("terraria" to "Terraria","tml" to "tModLoader")
                    "mods","textures" -> modTabs
                    else -> emptyList()
                }.map { (id,label) -> id to ui.t(label) }
                val selected = when (visiblePage) { "games" -> ui.gameTab; "home" -> homeTab; "settings" -> ui.settingSection; "textures" -> "mods"; else -> visiblePage }
                val select: (String)->Unit = { id ->
                    when { id == "news" -> news = true
                        visiblePage == "games" -> ui.gameTab = id
                        visiblePage == "home" -> homeTab = id
                        visiblePage == "settings" -> ui.settingSection = id
                        else -> ui.navigate(id) }
                }
                val colors = MaterialTheme.colorScheme
                val liquid = LocalLauncherSkin.current == "liquid"
                val resource = resourceRail.find { it.first == visiblePage }
                val tml = LocalLauncherSkin.current == "tml"
                val chromeColor = if (tml && colors.background.luminance() > .45f) Color(0xeeeff5fd) else colors.surface.copy(alpha = .93f)
                val chrome = if (liquid) Modifier.padding(top = if (portrait) 10.dp else 8.dp)
                    else (if (tml) Modifier.tmlRim(MaterialTheme.shapes.small) else Modifier).background(chromeColor, MaterialTheme.shapes.small)
                Column(Modifier.fillMaxWidth().padding(horizontal = if (liquid) 12.dp else if (portrait) 14.dp else 20.dp).then(chrome)) {
                Row(Modifier.fillMaxWidth().height(if (portrait && visiblePage !in setOf("settings", "controls")) 50.dp else 46.dp).padding(horizontal = if (liquid) 0.dp else 6.dp),verticalAlignment = Alignment.CenterVertically) {
                    if (visiblePage !in mainRail.map { it.first }) IconButton(onClick = ui::back, modifier = Modifier.size(36.dp)) {
                        Text("←",fontSize = 20.sp)
                    }
                    if (resource != null) IconButton(onClick = { ui.navigate("home") }, modifier = Modifier.size(40.dp)) {
                        Icon(painterResource(R.drawable.launcher_browser_home), ui.t("返回首页"), Modifier.size(18.dp))
                    }
                    val capsule = if (liquid) Modifier.launcherGlass(GlassRole.Dock, 28.dp) else Modifier
                    Box(capsule.then(if (liquid) Modifier.height(if (portrait) 42.dp else 40.dp).padding(horizontal = 14.dp) else Modifier), contentAlignment = Alignment.Center) {
                    Text(ui.t(if (resource != null) "下载 - " + resource.second else if (visiblePage == "mods" || visiblePage == "textures") "模组" else destinations[visiblePage].orEmpty()),Modifier.widthIn(max = 170.dp),style = if (liquid) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,maxLines = 1,overflow = TextOverflow.Ellipsis)
                    }
                    if (visiblePage == "home" && LocalLauncherSkin.current == "tml") Image(painterResource(R.drawable.launcher_wordmark),null,Modifier.padding(horizontal = 8.dp).width(if (portrait) 112.dp else 82.dp).height(if (portrait) 20.dp else 16.dp))
                    Box((if (liquid && portrait) Modifier.width(10.dp) else Modifier.weight(1f)).padding(start = if (portrait) 0.dp else 20.dp),contentAlignment = if (liquid || visiblePage in setOf("settings","mods","textures")) Alignment.Center else Alignment.CenterStart) { if (!portrait && visiblePage != "games") LauncherTabs(labels,selected,select,visiblePage in setOf("mods","textures")) }
                    Row(capsule, verticalAlignment = Alignment.CenterVertically) {
                    if (visiblePage == "mods" || visiblePage == "textures") LibraryImportMenu(ui)
                    if (visiblePage == "settings" && ui.settingSection == "补丁") LibraryImportButton(ui, "patch", "导入补丁") { ui.requiredPatches=false }
                    if (visiblePage != "controls" && resource == null) IconButton(onClick = { help = true },modifier = Modifier.size(40.dp)) {
                        Icon(painterResource(R.drawable.launcher_info),ui.t("使用说明"),Modifier.size(19.dp))
                    }
                    if (portrait && visiblePage in setOf("home","mods","settings")) IconButton(onClick = { ui.gameTab = "terraria"; ui.navigate("games") },modifier = Modifier.size(44.dp)) {
                        Icon(painterResource(R.drawable.launcher_game),ui.t("管理 Terraria 资源"),Modifier.size(18.dp))
                    }
                    if (resource != null) {
                        if (!portrait) IconButton(onClick = { ui.gameTab = "terraria"; ui.navigate("games") }, modifier = Modifier.size(40.dp)) {
                            Icon(painterResource(R.drawable.launcher_user), ui.t("管理 Steam 和 GOG 账户"), Modifier.size(18.dp))
                        }
                        TextButton(onClick = { ui.navigate("downloads") }) {
                            Icon(painterResource(R.drawable.launcher_download), if (portrait) ui.t("下载") else null, Modifier.size(16.dp))
                            if (!portrait) Text(ui.t("下载"))
                        }
                        IconButton(onClick = { ui.navigate("settings") }, modifier = Modifier.size(40.dp)) {
                            Icon(painterResource(R.drawable.launcher_settings), ui.t("打开设置"), Modifier.size(18.dp))
                        }
                    } else if (visiblePage != "controls") IconButton(onClick = { ui.navigate("downloads") },modifier = Modifier.size(40.dp)) {
                        Icon(painterResource(R.drawable.launcher_download),ui.t("下载与任务"),Modifier.size(19.dp))
                    }
                    }
                }
                if (portrait && labels.isNotEmpty() && visiblePage != "games") {
                    Box(Modifier.fillMaxWidth().padding(start = if (visiblePage in setOf("home","settings")) 20.dp else 0.dp),
                        contentAlignment = if (visiblePage == "home" && !liquid) Alignment.CenterStart else Alignment.Center) {
                        LauncherTabs(labels,selected,select,visiblePage in setOf("mods","textures"))
                    }
                }
                if (!liquid) HorizontalDivider(thickness = 1.dp,color = colors.outline.copy(alpha = .7f))
                }
                if (visiblePage == "games") {
                    Row(Modifier.fillMaxWidth().padding(start = if (portrait) 14.dp else 20.dp,top = if (portrait) 8.dp else 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        labels.forEach { (id,label) ->
                            LibrarySurfaceButton(label,selected == id,onClick = { select(id) },
                                modifier = Modifier.width(if (id == "terraria") 73.dp else 100.dp).height(38.dp))
                        }
                    }
                }
                val controlPage = visiblePage == "controls"
                val controlInset = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * .016f).dp.coerceIn(6.dp, 18.dp)
                PageFrame(visiblePage, selected, Modifier.weight(1f).fillMaxWidth().padding(horizontal = if (controlPage) controlInset else if (liquid) 14.dp else if (portrait) 14.dp else 20.dp)
                    .padding(top = if (controlPage) (if (portrait) 3.dp else 1.dp) else if (portrait || visiblePage == "settings") 8.dp else if (visiblePage == "games") 6.dp else 2.dp,bottom = if (portrait) 10.dp else 6.dp)) { route ->
                    key(route) {
                        when (route) {
                            "home" -> HomeDashboard(ui,homeTab,portrait)
                            "games","instances","versions","installed-versions","mods","textures","packs","backups","files","patches" -> LibraryPage(route,ui)
                            "steam","workshop","workshop-resources","downloads" -> StorePage(route,ui)
                            "settings" -> SettingsWorkspace(ui) { SettingsPage("settings",ui) }
                            "controls" -> ControlsPage(ui)
                            else -> SettingsPage(route,ui)
                        }
                    }
                }
                if (visiblePage == "home") LaunchDock(ui,portrait)
                if (portrait) LauncherRail(ui,visiblePage,true)
            }
        }
        if (ui.page == "gog") StorePage("gog",ui)
        val ms = if (LocalLauncherMotion.current) 180 else 0
        var toastText by remember { mutableStateOf("") }
        LaunchedEffect(ui.toast) { if (ui.toast.isNotEmpty()) toastText = ui.toast }
        androidx.compose.animation.AnimatedVisibility(ui.toast.isNotEmpty(),Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp),
            enter = fadeIn(tween(ms)) + slideInVertically(tween(ms)) { it / 5 },
            exit = fadeOut(tween(ms)) + slideOutVertically(tween(ms)) { it / 5 }) {
            Text(toastText,Modifier.background(Color(0xff243c2d),RoundedCornerShape(11.dp)).padding(horizontal = 20.dp,vertical = 13.dp),
                color = Color(0xfff1f5ea),style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LauncherRail(ui: LauncherUi, page: String, horizontal: Boolean) {
    val resources = resourceRail.any { it.first == page }
    val destinations = if (resources) resourceRail else mainRail
    val active = when (page) { "steam","instances" -> "games"; "textures" -> "mods"; "about","storage","logs","backups","patches","files" -> "settings"; else -> page }
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    val input = remember { MutableInteractionSource() }
    val liquid = LocalLauncherSkin.current == "liquid"
    var held by remember(liquid, destinations) { mutableStateOf(false) }
    val shellScale by androidx.compose.animation.core.animateFloatAsState(
        if (held && LocalLauncherMotion.current) 1.022f else 1f,
        tween(if (LocalLauncherMotion.current) 220 else 0, easing = glassHoldEasing), label = "navigation shell press")
    val drag = if (!liquid) Modifier else Modifier.pointerInput(destinations) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var last = bounds.entries.find { it.value.contains(down.position) }?.key ?: return@awaitEachGesture
            held = true
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val finger = event.changes.firstOrNull { it.id == down.id } ?: break
                    val route = bounds.entries.find { it.value.contains(finger.position) }?.key
                    if (finger.pressed && route != null && route != last) {
                        finger.consume(); last = route; ui.navigate(route)
                    }
                } while (finger.pressed)
            } finally { held = false }
        }
    }
    val entry: @Composable (Pair<String,String>,Modifier) -> Unit = { (route,label),modifier ->
        Column(modifier.measureHighlight(route,bounds).clickable(interactionSource = input, indication = null) { ui.navigate(route) },
            verticalArrangement = Arrangement.Center,horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(routeIcon(route)),null,Modifier.size(18.dp),tint = if (liquid && active == route) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(ui.t(label),Modifier.padding(top = 5.dp),color = if (liquid && active == route) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,fontSize = 11.sp,lineHeight = 16.sp,maxLines = 1)
        }
    }
    val surface = if (LocalLauncherSkin.current == "tml" && MaterialTheme.colorScheme.background.luminance() > .45f) Color(0xeeeff5fd) else MaterialTheme.colorScheme.surface.copy(alpha = .9f)
    val railSurface = if (LocalLauncherSkin.current == "liquid") Modifier.graphicsLayer { scaleX = shellScale; scaleY = shellScale }.launcherGlass(GlassRole.Dock, if (horizontal) 32.dp else 28.dp) else Modifier.background(surface)
    if (horizontal) {
        Box(if (liquid) Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp).height(62.dp).then(railSurface).padding(horizontal = 5.dp, vertical = 4.dp).then(drag) else Modifier.fillMaxWidth().height(68.dp).then(railSurface).padding(start = 8.dp,end = 8.dp,top = 2.dp,bottom = 10.dp)) {
            MovingHighlight(bounds[active],false,held = held)
            Row(Modifier.fillMaxSize(),horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                destinations.forEach { entry(it,Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    } else {
        Column(if (liquid) Modifier.width(78.dp).fillMaxHeight().padding(start = 8.dp, top = 8.dp, bottom = 8.dp).then(railSurface).padding(horizontal = 5.dp, vertical = 6.dp) else Modifier.width(76.dp).fillMaxHeight().then(railSurface).padding(horizontal = 8.dp,vertical = 6.dp)) {
            Box(Modifier.fillMaxSize().then(drag)) {
            MovingHighlight(bounds[active],false,held = held)
            Column(Modifier.fillMaxSize(),verticalArrangement = Arrangement.SpaceAround) {
                destinations.forEach { entry(it,Modifier.fillMaxWidth().height(48.dp)) }
            }
            }
        }
    }
}
