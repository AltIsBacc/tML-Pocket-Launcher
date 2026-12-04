package app.com.tmlpocket.feature.game

import android.content.Context
import android.view.MotionEvent
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A notice or performance label must never steal gameplay touches or keyboard focus. */
internal abstract class GameDisplayView(context: Context) : AbstractComposeView(context) {
    init {
        isFocusable = false
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
    }

    final override fun dispatchTouchEvent(event: MotionEvent) = false

    final override fun dispatchGenericMotionEvent(event: MotionEvent) = false
}

internal class GameNoticeView(context: Context) : GameDisplayView(context) {
    var message by mutableStateOf("")

    @Composable
    override fun Content() {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xed21232a),
            contentColor = Color.White,
        ) {
            Text(
                message,
                Modifier.padding(horizontal = 14.dp, vertical = 8.dp).semantics {
                    liveRegion = LiveRegionMode.Polite
                },
                fontSize = 14.sp,
            )
        }
    }
}
