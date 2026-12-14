package com.somethingtv.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import com.somethingtv.launcher.R
import com.somethingtv.launcher.TvApp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Focuses once layout has run; requesting focus during the first frame silently fails. */
suspend fun FocusRequester.focusAfterLayout() {
    repeat(2) { withFrameNanos { } }
    runCatching { requestFocus() }
}

/** Current time, refreshed every 15 seconds (no seconds hand, saves recompositions). */
@Composable
fun rememberNow(): LocalDateTime {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(15_000)
        }
    }
    return now
}

fun LocalTime.label(use24h: Boolean): String =
    format(DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm"))

/**
 * "Hold OK": remotes report a held button as repeated key-downs, so the first
 * repeat triggers [onLongClick] and the matching key-up is swallowed (no click).
 */
@Composable
fun Modifier.holdOk(onLongClick: (() -> Unit)?): Modifier {
    if (onLongClick == null) return this
    var held by remember { mutableStateOf(false) }
    return onPreviewKeyEvent { e ->
        if (e.key != Key.DirectionCenter && e.key != Key.Enter && e.key != Key.NumPadEnter) return@onPreviewKeyEvent false
        when {
            e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount > 0 -> {
                if (!held) {
                    held = true
                    onLongClick()
                }
                true
            }
            e.type == KeyEventType.KeyUp && held -> {
                held = false
                true
            }
            else -> false
        }
    }
}

/** A remote-focusable control without ripple; [content] gets the focus state. */
@Composable
fun Focusable(
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .holdOk(onLongClick)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
    ) { content(focused) }
}

/** Header, title block and footer shared by artboards 02-21. */
@Composable
fun ScreenFrame(title: String, subtitle: String, content: @Composable () -> Unit) {
    val c = LocalColors.current
    val now = rememberNow()
    DesignCanvas {
        Box(Modifier.fillMaxSize().background(c.ink)) {
            DText(android.os.Build.MODEL.uppercase(), 80, 80, 28, c.paper, font = Doto)
            DText(now.format(DateTimeFormatter.ofPattern("HH:mm")), 1772, 78, 26, c.paper, font = Doto, anchor = Anchor.End)
            DIcon(R.drawable.ic_wifi, 1812, 66, 40, c.paper)
            DText(title, 80, 194, 70, c.paper, font = Doto)
            DText(subtitle, 82, 243, 26, c.muted)
            content()
            Footer()
        }
    }
}

@Composable
fun Footer() {
    val c = LocalColors.current
    Box(Modifier.at(80, 981, 1760, 2).background(c.divider))
    DText("D-PAD Navigate", 80, 1025, 21, c.muted)
    DText("OK Select", 268, 1025, 21, c.muted)
    DText("BACK Return", 398, 1025, 21, c.muted)
}

/**
 * A settings row from artboards 03/14/15: icon, title, and a value on the right
 * or a toggle. Focused rows turn paper with ink text.
 */
@Composable
fun SettingRow(
    x: Int,
    y: Int,
    w: Int,
    icon: Int,
    title: String,
    value: String? = null,
    toggle: Boolean? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = LocalColors.current
    val d = LocalDesign.current
    Focusable(modifier.at(x, y, w, 88), onClick = onClick) { focused ->
        val fg = if (focused) c.ink else c.paper
        Box(Modifier.fillMaxSize().focusRing(focused, cornerU = 28).clip(RoundedCornerShape(d.dp(28))).background(if (focused) c.paper else c.surface))
        DIcon(icon, 43, 44, 46, fg)
        DText(title, 86, 51, 28, fg, weight = FontWeight.Medium)
        if (value != null) DText(value, w - 38, 51, 23, if (focused) c.onPaperMuted else c.muted, anchor = Anchor.End)
        if (toggle != null) Toggle(w - 108, 27, toggle, focused)
    }
}

@Composable
private fun Toggle(x: Int, y: Int, on: Boolean, focused: Boolean) {
    val c = LocalColors.current
    val track = when {
        on -> c.signal
        focused -> Color(0xFFD8D6D1)
        else -> c.pill
    }
    Box(Modifier.at(x, y, 66, 34).clip(CircleShape).background(track))
    Box(Modifier.at(if (on) x + 36 else x + 4, y + 4, 26, 26).clip(CircleShape).background(if (on) c.paper else c.muted))
}

private val greyscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * An app's glyph centered at (cx, cy): its artboard-23 mark tinted [tint], or
 * its own icon (greyscale unless [original]) when there is no mark.
 */
@Composable
fun AppGlyph(app: TvApp, cx: Number, cy: Number, box: Number, tint: Color, original: Boolean) {
    val b = box.toFloat()
    val mark = app.mark
    if (mark != null && !original) {
        DIcon(mark, cx, cy, b, tint)
    } else {
        val s = b * 0.55f
        Image(
            app.icon,
            contentDescription = null,
            colorFilter = if (original) null else greyscale,
            modifier = Modifier.at(cx.toFloat() - s / 2, cy.toFloat() - s / 2, s, s),
        )
    }
}
