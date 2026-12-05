package app.com.tmlpocket.feature.launcher.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import app.com.tmlpocket.R

@Composable
internal fun LibraryModToolbar(ui: LauncherUi, query: String, change: (String) -> Unit, filter: String, setFilter: (String) -> Unit,
    sort: String, setSort: (String) -> Unit, checking: Boolean, canCheck: Boolean, check: () -> Unit, canManage: Boolean, manage: () -> Unit) {
    val liquid = LocalLauncherSkin.current == "liquid"
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .then(if (liquid) Modifier else Modifier.background(MaterialTheme.colorScheme.surface))
            .padding(vertical = 4.dp)
    ) {
        val compact = maxWidth < 672.dp
        val search: @Composable RowScope.() -> Unit = {
            LibraryLocalResourceTabs(ui, false)
            val ink = MaterialTheme.colorScheme.onSurfaceVariant
            val label = ui.t("搜索名称或作者")
            val searchSurface =
                if (liquid) Modifier.launcherGlass(GlassRole.Control, 22.dp, capsule = true)
                else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            Row(
                (if (compact) Modifier.weight(1f) else Modifier.weight(1f).widthIn(min = 120.dp, max = 240.dp))
                    .height(44.dp)
                    .then(searchSurface)
                    .padding(horizontal = if (liquid) 14.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Canvas(Modifier.size(16.dp)) {
                    drawCircle(ink,5.dp.toPx(), Offset(6.dp.toPx(),6.dp.toPx()),style = Stroke(1.dp.toPx()))
                    drawLine(ink,Offset(10.dp.toPx(),10.dp.toPx()),Offset(15.dp.toPx(),15.dp.toPx()),1.dp.toPx())
                }
                BasicTextField(query,change,Modifier.weight(1f).semantics { contentDescription = label },singleLine=true,
                    textStyle=MaterialTheme.typography.bodyLarge.copy(color=MaterialTheme.colorScheme.onSurface), cursorBrush=SolidColor(ink),
                    decorationBox = { inner -> Box { if (query.isEmpty()) Text(label,color=ink,maxLines=1); inner() } })
            }
        }
        val filters: @Composable RowScope.() -> Unit = {
            LibraryFilter(ui,filter,listOf("all" to "全部","on" to "已启用","off" to "已停用"),setFilter,if(compact) Modifier.weight(1f) else Modifier.width(72.dp))
            LibraryFilter(ui,sort,listOf("name" to "按名称排序","size" to "按大小排序","enabled" to "已启用优先","updated" to "最近变更优先"),setSort,
                if(compact) Modifier.weight(1.35f) else Modifier.width(146.dp))
            LibrarySurfaceButton(ui.t(if(checking) "正在检查" else "检查更新"),enabled=canCheck && !checking,onClick=check,modifier=Modifier.widthIn(min=86.dp).height(44.dp))
            val manageSurface =
                if (liquid) Modifier.launcherGlass(GlassRole.Control, 22.dp, capsule = true).then(if (canManage) Modifier.launcherGlassPress(22.dp, capsule = true) else Modifier)
                else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            IconButton(onClick=manage,enabled=canManage,modifier=Modifier.size(44.dp).then(manageSurface)) {
                Icon(painterResource(R.drawable.launcher_sliders), ui.t("批量管理"),Modifier.size(18.dp))
            }
        }
        if (compact) Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp),content=search)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp),content=filters)
        } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            search(); filters()
        }
    }
}

@Composable
private fun LibraryFilter(ui: LauncherUi, value: String, options: List<Pair<String,String>>, change: (String)->Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        LibrarySurfaceButton(ui.t(options.first { it.first == value }.second), onClick = { open = true }, modifier = Modifier.fillMaxWidth().height(44.dp),compact = true, dropdown = true)
        LauncherSelectMenu(open,{open=false}) {
            options.forEach { (key,label) -> DropdownMenuItem(text = { Text(ui.t(label)) },onClick = { open=false;change(key) }) }
        }
    }
}

@Composable
internal fun LibraryEmptyMods(ui: LauncherUi, hasMods: Boolean, reset: () -> Unit) {
    val needsAccess = !hasMods && !ui.state.optBoolean("storageGranted",true)
    val title = ui.t(if (hasMods) "没有匹配的模组" else "还没有模组")
    val detail = ui.t(when { hasMods -> "试试其他关键词或清除筛选。"; needsAccess -> "如已将模组放入共享游戏目录，请授予文件访问权限以读取它们。"; else -> "使用右上角「导入」添加本地模组。" })
    val action: @Composable () -> Unit = {
        if (hasMods || needsAccess) LibrarySurfaceButton(ui.t(if(hasMods) "清除筛选" else "授予文件访问权限"),onClick = { if(hasMods) reset() else ui.action("files.permission") },modifier=Modifier.height(47.dp))
    }
    val liquid = LocalLauncherSkin.current == "liquid"
    val emptyShape = if (liquid) GlassSquircleShape(26.dp) else RoundedCornerShape(18.dp)
    val emptyModifier =
        if (liquid) Modifier.fillMaxWidth().launcherGlass(GlassRole.Panel, 26.dp)
        else Modifier.fillMaxWidth().clip(emptyShape).background(MaterialTheme.colorScheme.secondaryContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, emptyShape)
    BoxWithConstraints(emptyModifier) {
        val compact = maxWidth < 480.dp
        val iconShape = if (liquid) GlassSquircleShape(18.dp) else RoundedCornerShape(18.dp)
        Row(Modifier.fillMaxWidth().heightIn(min = if(compact) 220.dp else 134.dp).padding(if(compact) 14.dp else 18.dp),
            verticalAlignment = if(compact) Alignment.CenterVertically else Alignment.Top,horizontalArrangement=Arrangement.spacedBy(if(compact) 18.dp else 12.dp)) {
            Box(Modifier.size(60.dp).then(if (liquid) Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .5f), iconShape) else Modifier.border(1.dp,MaterialTheme.colorScheme.outlineVariant,iconShape)),contentAlignment=Alignment.Center) {
                Icon(painterResource(R.drawable.launcher_mod),null,Modifier.size(25.dp),tint=MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(if(compact) 20.dp else 4.dp)) {
                if(!compact) action()
                Text(title, fontWeight=FontWeight.Bold, fontSize=18.sp)
                Text(detail, color=MaterialTheme.colorScheme.onSurfaceVariant, style=MaterialTheme.typography.bodySmall)
                if(compact) action()
            }
        }
    }
}
