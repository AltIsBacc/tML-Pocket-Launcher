package app.com.tmlpocket.feature.game

/** Values shared with the managed editor poll in android_bridge.cpp. */
internal enum class GameLayoutEditor(val code: Int) {
    CONTROLS(1), INVENTORY(2), HUD(3), TITLE(4);
}
