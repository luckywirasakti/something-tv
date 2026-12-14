package com.somethingtv.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import com.somethingtv.launcher.LauncherState
import com.somethingtv.launcher.R
import com.somethingtv.launcher.TvActions
import com.somethingtv.launcher.launchApp

// Artboard 03 (App options).
@Composable
fun AppOptionsScreen(state: LauncherState, pkg: String, onMove: () -> Unit, onDone: () -> Unit) {
    val c = LocalColors.current
    val context = LocalContext.current
    val app = state.app(pkg) ?: run { LaunchedEffect(Unit) { onDone() }; return }
    val pinned = state.isPinned(pkg)
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.focusAfterLayout() }
    // Swallow leftover OK repeat/key-up from the HomeScreen long-press that opened this screen.
    var sawFreshOkDown by remember { mutableStateOf(false) }

    ScreenFrame("APP OPTIONS", "One place to launch, pin or manage an app.") {
        Box(
            Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { e ->
                    if (e.key != Key.DirectionCenter && e.key != Key.Enter && e.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                    when (e.type) {
                        KeyEventType.KeyDown -> {
                            if (e.nativeKeyEvent.repeatCount > 0) true
                            else {
                                sawFreshOkDown = true
                                false
                            }
                        }
                        KeyEventType.KeyUp -> {
                            if (!sawFreshOkDown) true
                            else {
                                sawFreshOkDown = false
                                false
                            }
                        }
                        else -> false
                    }
                },
        ) {
            Box(Modifier.at(259, 343, 324, 324).clip(CircleShape).background(c.paper))
            AppGlyph(app, 421, 505, 324, c.ink, state.originalIcons)
            DText(app.label, 421, 757, 54, c.paper, font = Doto, anchor = Anchor.Center)
            DText("${app.kind.label} / ${if (app.system) "System" else "Installed"}", 421, 811, 26, c.muted, anchor = Anchor.Center)

            SettingRow(890, 296, 850, R.drawable.ic_play, "Open ${app.label}", modifier = Modifier.focusRequester(first)) {
                launchApp(context, pkg)
            }
            SettingRow(890, 404, 850, R.drawable.ic_pin, "Pinned to Home", value = if (pinned) "On" else "Off") {
                state.setPinned(pkg, !pinned)
            }
            if (pinned) {
                SettingRow(890, 512, 850, R.drawable.ic_move, "Move in app row", onClick = onMove)
            }
            SettingRow(890, if (pinned) 620 else 512, 850, R.drawable.ic_info, "App information", value = "Storage and permissions") {
                TvActions.appInfo(context, pkg)
            }
            if (pinned) {
                SettingRow(890, 728, 850, R.drawable.ic_apps, "Hide from Home", value = "Keep app installed") {
                    state.setPinned(pkg, false)
                    onDone()
                }
            }
            DText("Opening an app takes you to its own interface.", 892, 878, 25, c.muted)
        }
    }
}
