package com.somethingtv.launcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.somethingtv.launcher.LauncherState
import com.somethingtv.launcher.R
import com.somethingtv.launcher.TvActions
import com.somethingtv.launcher.Widget

private val WIDGET_ICONS = mapOf(
    Widget.CLOCK to R.drawable.ic_clock,
    Widget.PRAYER to R.drawable.ic_bell,
    Widget.VOLUME to R.drawable.ic_volume,
    Widget.WIFI to R.drawable.ic_wifi,
    Widget.SYSTEM to R.drawable.ic_info,
)

// Artboard 14 (Home & widgets).
@Composable
fun CustomizeScreen(state: LauncherState, onPrayer: () -> Unit, onArrange: () -> Unit) {
    val c = LocalColors.current
    val context = LocalContext.current
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.focusAfterLayout() }

    ScreenFrame("HOME & WIDGETS", "Keep the things you use. Hide the rest.") {
        DText("WIDGETS", 80, 313, 24, c.muted, weight = FontWeight.Medium)
        DText("APPEARANCE", 1000, 313, 24, c.muted, weight = FontWeight.Medium)

        for ((i, w) in Widget.entries.withIndex()) {
            SettingRow(
                80, 344 + 109 * i, 840, WIDGET_ICONS.getValue(w), w.label,
                toggle = state.widget(w),
                modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
            ) { state.toggle(w) }
        }

        SettingRow(1000, 344, 840, R.drawable.ic_moon, "Theme", value = if (state.light) "Light" else "Dark") { state.toggleTheme() }
        SettingRow(1000, 453, 840, R.drawable.ic_apps, "App icons", value = if (state.originalIcons) "Original" else "Monochrome") { state.toggleIcons() }
        SettingRow(1000, 562, 840, R.drawable.ic_move, "Favorite apps", value = "Arrange", onClick = onArrange)
        SettingRow(1000, 671, 840, R.drawable.ic_bell, "Prayer times", value = state.city?.name ?: "Set city", onClick = onPrayer)
    }
}
