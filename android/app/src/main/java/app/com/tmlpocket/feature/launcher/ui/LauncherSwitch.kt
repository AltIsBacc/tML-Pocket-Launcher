package app.com.tmlpocket.feature.launcher.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
internal fun LauncherSwitch(checked: Boolean, onCheckedChange: ((Boolean)->Unit)?, enabled: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < .45f
    val liquid = LocalLauncherSkin.current == "liquid"
    val track = if (liquid) {
        if (checked) scheme.primary
        else Color(0xff787880).copy(alpha = if (dark) .36f else .28f)
    } else if (checked && LocalLauncherSkin.current == "tml" && !dark) scheme.primary
    else if (checked) Color(0xff779cda) else scheme.outline
    val thumb by animateDpAsState(if (checked && liquid) 23.dp else if (checked) 27.dp else 3.dp,
        if (LocalLauncherMotion.current) tween(180, easing = FastOutSlowInEasing) else snap(),label = "switch thumb")
    val touch = if (onCheckedChange == null) Modifier else Modifier.toggleable(checked,enabled = enabled,role = Role.Switch,onValueChange = onCheckedChange)
    Box(Modifier.size(if (liquid) 56.dp else 48.dp, 48.dp).then(touch),contentAlignment = Alignment.CenterStart) {
        Spacer(Modifier.size(if (liquid) 56.dp else 48.dp, if (liquid) 28.dp else 26.dp).background(track.copy(alpha = track.alpha * if (enabled) 1f else .5f),CircleShape))
        Spacer(Modifier.offset(x = thumb).size(if (liquid) 30.dp else 18.dp, if (liquid) 22.dp else 18.dp).background(if (liquid) Color.White else Color(0xffedf4ff),CircleShape))
    }
}
