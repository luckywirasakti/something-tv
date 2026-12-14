package com.somethingtv.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import com.somethingtv.launcher.LauncherState
import com.somethingtv.launcher.PRAYER_NAMES
import com.somethingtv.launcher.R
import com.somethingtv.launcher.SystemStats
import com.somethingtv.launcher.TvActions
import com.somethingtv.launcher.TvApp
import com.somethingtv.launcher.isOnline
import com.somethingtv.launcher.Widget
import com.somethingtv.launcher.launchApp
import com.somethingtv.launcher.nextPrayer
import com.somethingtv.launcher.prayerTimes
import com.somethingtv.launcher.readSystemStats
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class HomeNav(
    val allApps: () -> Unit,
    val options: (String) -> Unit,
    val prayer: () -> Unit,
    val customize: () -> Unit,
    val search: () -> Unit,
    val liveTv: () -> Unit,
    val media: () -> Unit,
)

// Artboard 01 (Home - dark) / 25 (Home - light). All numbers are artboard units (1920 x 1080).
@Composable
fun HomeScreen(state: LauncherState, nav: HomeNav) {
    val c = LocalColors.current
    val context = LocalContext.current
    val now = rememberNow()
    val online by produceState(isOnline(context)) {
        while (true) {
            delay(10_000)
            value = isOnline(context)
        }
    }
    val stats by produceState(readSystemStats(context)) {
        while (true) {
            delay(10_000)
            value = readSystemStats(context)
        }
    }
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    val maxVolume = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
        }
        context.registerReceiver(receiver, IntentFilter("android.media.VOLUME_CHANGED_ACTION"))
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    val apps = state.homeApps
    val focusTarget = remember { FocusRequester() }
    // Re-run on every reorder too: moving an item in the LazyRow drops its focus.
    LaunchedEffect(state.appsLoaded, state.moving, apps.map { it.packageName }) {
        if (apps.isNotEmpty()) focusTarget.focusAfterLayout()
    }

    DesignCanvas {
        Box(Modifier.fillMaxSize().background(c.ink)) {
            TopBar(nav)
            if (state.widget(Widget.CLOCK)) {
                AnalogClock(now)
                DateCard(now)
            }
            if (state.widget(Widget.PRAYER)) PrayerCard(state, now, nav.prayer)
            if (state.widget(Widget.SYSTEM)) SystemCard(stats) { TvActions.storage(context) }
            if (state.widget(Widget.WIFI)) NetworkCard(online) { TvActions.network(context) }
            if (state.widget(Widget.VOLUME)) {
                HomeVolumeCard(volume, maxVolume) { v ->
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
                    volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                }
            }

            DText("YOUR APPS", 80, 615, 29, c.paper, font = Doto)
            DText(
                if (state.moving != null) "LEFT / RIGHT to move  /  OK to finish" else "Hold OK to arrange",
                1742, 616, 23, if (state.moving != null) c.signal else c.muted, anchor = Anchor.End,
            )
            AppRow(state, apps, focusTarget, nav)

            ActionPill(80, 570, "Live TV", R.drawable.ic_tv, 46, nav.liveTv)
            ActionPill(675, 570, "Media library", R.drawable.ic_folder, 46, nav.media)
            ActionPill(1270, 570, "Customize", R.drawable.ic_sliders, 60, nav.customize)

            Footer()
        }
    }
}


@Composable
private fun TopBar(nav: HomeNav) {
    val c = LocalColors.current
    val d = LocalDesign.current
    val context = LocalContext.current
    DText(android.os.Build.MODEL.uppercase(), 80, 83, 30, c.paper, font = Doto)

    // Tab labels sit at their artboard x; the pill grows 30u around the label.
    val tabs = listOf<Triple<Int, String, () -> Unit>>(
        Triple(515, "Home", {}),
        Triple(668, "Apps", nav.allApps),
        Triple(807, "Live TV", nav.liveTv),
        Triple(962, "Media library", nav.media),
    )
    for ((i, tab) in tabs.withIndex()) {
        val (textX, label, onClick) = tab
        val selected = i == 0
        Focusable(
            Modifier
                .offset { IntOffset(d.px(textX - 30).roundToInt(), d.px(42).roundToInt()) }
                .height(d.dp(56)),
            onClick = onClick,
        ) { focused ->
            Box(
                Modifier
                    .height(d.dp(56))
                    .focusRing(focused)
                    .clip(CircleShape)
                    .background(if (selected || focused) c.paper else Color.Transparent)
                    .padding(horizontal = d.dp(30)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = TextStyle(
                        fontFamily = Grotesk,
                        fontWeight = FontWeight.Medium,
                        fontSize = d.sp(26),
                        color = if (selected || focused) c.ink else c.muted,
                    ),
                )
            }
        }
    }

    val icons = listOf<Triple<Int, Int, () -> Unit>>(
        Triple(1534, R.drawable.ic_search, nav.search),
        Triple(1615, R.drawable.ic_input, { TvActions.inputs(context) }),
        Triple(1697, R.drawable.ic_settings, { TvActions.settings(context) }),
    )
    for ((cx, icon, onClick) in icons) {
        Focusable(Modifier.at(cx - 32, 39, 64, 64), onClick = onClick) { focused ->
            Box(Modifier.fillMaxSize().focusRing(focused, dot = false).clip(CircleShape).background(if (focused) c.paper else Color.Transparent))
            DIcon(icon, 32, 32, 46, if (focused) c.ink else c.paper)
        }
    }
    Box(Modifier.at(1780, 45, 52, 52).clip(CircleShape).background(c.signal))
    DText(android.os.Build.MODEL.firstOrNull()?.uppercase() ?: "T", 1806, 80, 27, c.paper, weight = FontWeight.Medium, anchor = Anchor.Center)
}

@Composable
fun AnalogClock(now: LocalDateTime, x: Int = 80, y: Int = 184, size: Int = 360) {
    val c = LocalColors.current
    val d = LocalDesign.current
    val k = size / 360f // artboard 19 draws the same face at 490u
    Canvas(Modifier.at(x, y, size, size)) {
        val center = Offset(this.size.width / 2, this.size.height / 2)
        drawCircle(c.surface, this.size.width / 2, center)
        for (i in 0 until 12) {
            val a = i * PI / 6 - PI / 2
            val p = center + Offset(cos(a).toFloat(), sin(a).toFloat()) * d.px(156 * k)
            when {
                i == 0 -> drawCircle(c.signal, d.px(5 * k), p)
                i % 3 == 0 -> drawCircle(c.muted, d.px(3 * k), p)
                else -> drawCircle(c.muted, d.px(2 * k), p)
            }
        }
        fun hand(angle: Double, length: Float, width: Float, color: Color) {
            val a = angle - PI / 2
            drawLine(color, center, center + Offset(cos(a).toFloat(), sin(a).toFloat()) * length, width, StrokeCap.Round)
        }
        val minutes = now.minute + now.second / 60.0
        val hours = (now.hour % 12) + minutes / 60.0
        hand(minutes * PI / 30, d.px(132 * k), d.px(6 * k), c.muted)
        hand(hours * PI / 6, d.px(105 * k), d.px(24 * k), c.paper)
        drawCircle(c.signal, d.px(11 * k), center)
    }
}

@Composable
private fun DateCard(now: LocalDateTime) {
    val c = LocalColors.current
    val d = LocalDesign.current
    Box(Modifier.at(464, 184, 280, 360).clip(RoundedCornerShape(d.dp(40))).background(c.surface))
    DText(now.format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)).uppercase(), 492, 238, 26, c.muted, font = Doto)
    DText(now.dayOfMonth.toString().padStart(2, '0'), 487, 392, 150, c.paper, font = Doto)
    DText(now.format(DateTimeFormatter.ofPattern("MMM / yyyy", Locale.ENGLISH)).uppercase(), 494, 483, 29, c.signal, font = Doto)
}

@Composable
private fun PrayerCard(state: LauncherState, now: LocalDateTime, onClick: () -> Unit) {
    val c = LocalColors.current
    val d = LocalDesign.current
    val city = state.city
    Focusable(Modifier.at(768, 184, 632, 360), onClick = onClick) { focused ->
        Box(Modifier.fillMaxSize().focusRing(focused, cornerU = 40).clip(RoundedCornerShape(d.dp(40))).background(c.surface))
    }
    DText("PRAYER TIMES", 802, 237, 24, c.muted, weight = FontWeight.Medium)
    Box(Modifier.at(1168, 210, 194, 42).clip(CircleShape).background(c.signal))
    if (city == null) {
        DText("SET CITY", 1265, 237, 20, c.paper, weight = FontWeight.Medium, anchor = Anchor.Center)
        DText("--:--", 800, 349, 97, c.paper, font = Doto)
        DText("Choose your city", 804, 405, 24, c.muted)
        for ((i, name) in PRAYER_NAMES.withIndex()) {
            DText(name, 804 + 96 * i, 465, 18, c.muted)
            DText("--:--", 804 + 96 * i, 500, 21, c.paper, font = Doto)
        }
        return
    }
    // The city's own clock, which differs from the TV's when the city is in another zone.
    val cityNow = now.atZone(java.time.ZoneId.systemDefault()).withZoneSameInstant(ZoneOffset.ofHours(city.utcOffset)).toLocalDateTime()
    val next = nextPrayer(city, state.method, cityNow)
    val today = prayerTimes(city, state.method, cityNow.toLocalDate())
    DText("NEXT ${next.name.uppercase()}", 1265, 237, 20, c.paper, weight = FontWeight.Medium, anchor = Anchor.Center)
    DText(next.time.label(state.use24h), 800, 349, 97, c.paper, font = Doto)
    DText(if (next.tomorrow) "Tomorrow" else city.name, 804, 405, 24, c.muted)
    for ((i, name) in PRAYER_NAMES.withIndex()) {
        DText(name, 804 + 96 * i, 465, 18, c.muted)
        DText(today[i].label(state.use24h), 804 + 96 * i, 500, 21, c.paper, font = Doto)
    }
}

@Composable
private fun SystemCard(stats: SystemStats, onClick: () -> Unit) {
    val c = LocalColors.current
    val d = LocalDesign.current
    Focusable(Modifier.at(1424, 184, 416, 166), onClick = onClick) { focused ->
        Box(Modifier.fillMaxSize().focusRing(focused, cornerU = 40, dot = false).clip(RoundedCornerShape(d.dp(40))).background(c.paper))
    }
    DText("RAM & STORAGE", 1456, 226, 20, c.onPaperMuted, weight = FontWeight.Medium)
    DText("RAM ${stats.freeRamMb}/${stats.totalRamMb} MB", 1456, 276, 28, c.ink, font = Doto)
    DText("FREE ${String.format(Locale.US, "%.1f", stats.freeStorageGb)} GB", 1456, 316, 23, c.onPaperMuted, font = Doto)
    Box(Modifier.at(1790, 216, 12, 12).clip(CircleShape).background(c.signal))
}

@Composable
private fun NetworkCard(online: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    val d = LocalDesign.current
    Focusable(Modifier.at(1424, 374, 196, 170), onClick = onClick) { focused ->
        Box(Modifier.fillMaxSize().focusRing(focused, cornerU = 40).clip(RoundedCornerShape(d.dp(40))).background(c.surface))
    }
    DIcon(R.drawable.ic_wifi, 1520, 421, 66, if (online) c.paper else c.muted)
    DText(if (online) "Connected" else "Offline", 1522, 490, 22, c.paper, anchor = Anchor.Center)
}

@Composable
private fun HomeVolumeCard(volume: Int, max: Int, onSet: (Int) -> Unit) {
    val c = LocalColors.current
    val d = LocalDesign.current
    var adjusting by remember { mutableStateOf(false) }
    var swallowUp by remember { mutableStateOf(false) }
    val step = (max / 50).coerceAtLeast(1)
    Focusable(
        Modifier
            .at(1644, 374, 196, 170)
            .onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyUp && swallowUp) {
                    swallowUp = false
                    return@onPreviewKeyEvent true
                }
                if (!adjusting || it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (it.key) {
                    Key.DirectionLeft -> onSet((volume - step).coerceAtLeast(0))
                    Key.DirectionRight -> onSet((volume + step).coerceAtMost(max))
                    Key.DirectionCenter, Key.Enter, Key.Back -> {
                        adjusting = false
                        swallowUp = true
                    }
                    else -> return@onPreviewKeyEvent false
                }
                true
            },
        onClick = { adjusting = true },
    ) { focused ->
        if (!focused && adjusting) LaunchedEffect(Unit) { adjusting = false }
        Box(Modifier.fillMaxSize().focusRing(focused, cornerU = 40, dot = !adjusting).clip(RoundedCornerShape(d.dp(40))).background(c.signal))
    }
    DIcon(R.drawable.ic_volume, 1742, 421, 66, c.paper)
    if (adjusting) {
        DText("<  $volume  >", 1742, 492, 26, c.paper, font = Doto, anchor = Anchor.Center)
    } else {
        DText("Volume", 1742, 490, 22, c.paper, anchor = Anchor.Center)
    }
}

@Composable
private fun AppRow(state: LauncherState, apps: List<TvApp>, focusTarget: FocusRequester, nav: HomeNav) {
    val d = LocalDesign.current
    val c = LocalColors.current
    val context = LocalContext.current
    val target = state.moving ?: apps.firstOrNull()?.packageName
    LazyRow(
        Modifier.at(0, 652, 1920, 190),
        contentPadding = PaddingValues(start = d.dp(72), end = d.dp(72)),
    ) {
        items(apps, key = { it.packageName }) { app ->
            val moving = state.moving == app.packageName
            // The key-up of the OK that ends a move must not also open the app.
            var swallowUp by remember { mutableStateOf(false) }
            AppItem(
                label = app.label,
                modifier = Modifier
                    .then(if (app.packageName == target) Modifier.focusRequester(focusTarget) else Modifier)
                    .onPreviewKeyEvent {
                        if (it.type == KeyEventType.KeyUp && swallowUp) {
                            swallowUp = false
                            return@onPreviewKeyEvent true
                        }
                        if (!moving || it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (it.key) {
                            Key.DirectionLeft -> state.move(app.packageName, -1)
                            Key.DirectionRight -> state.move(app.packageName, +1)
                            Key.DirectionCenter, Key.Enter, Key.Back -> {
                                state.moving = null
                                swallowUp = true
                            }
                            else -> return@onPreviewKeyEvent false
                        }
                        true
                    },
                onClick = { launchApp(context, app.packageName) },
                onLongClick = { nav.options(app.packageName) },
            ) { focused, cx, cy ->
                AppGlyph(app, cx, cy, if (focused) 94 else 100, c.paper, state.originalIcons)
            }
        }
    }
}

/**
 * Focused app: a 288 x 122 red pill with the mark and name, ringed (slot 304 wide).
 * Other apps: a 122 disc with the name below (slot 188 wide).
 */
@Composable
private fun AppItem(
    label: String,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    paperDisc: Boolean = false,
    glyph: @Composable (focused: Boolean, cx: Int, cy: Int) -> Unit,
) {
    val c = LocalColors.current
    val d = LocalDesign.current
    var focused by remember { mutableStateOf(false) }
    val disc = if (paperDisc) 114 else 122
    // One focus target whose shape changes; swapping nodes would drop remote focus.
    Box(Modifier.widthIn(min = if (focused) d.dp(304) else d.dp(188)).height(d.dp(190))) {
        Box(
            modifier
                .onFocusChanged { focused = it.isFocused }
                .holdOk(onLongClick)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
                .padding(
                    start = d.dp(if (focused) 8 else (188 - disc) / 2),
                    top = d.dp(if (focused) 8 else 8 + (122 - disc) / 2),
                    end = d.dp(if (focused) 8 else 0),
                )
                .widthIn(min = d.dp(if (focused) 288 else disc))
                .height(d.dp(if (focused) 122 else disc))
                .focusRing(focused)
                .clip(CircleShape)
                .background(if (focused) c.signal else if (paperDisc) c.paper else c.surface),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (focused) {
                Text(
                    label,
                    style = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Medium, fontSize = d.sp(30), color = c.paper),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = d.dp(124), end = d.dp(40)).widthIn(max = d.dp(400)),
                )
                Box(Modifier.size(d.dp(122))) { glyph(true, 61, 61) }
            } else {
                Box(Modifier.size(d.dp(disc))) { glyph(false, disc / 2, disc / 2) }
            }
        }
        if (!focused) DText(label, 94, 170, 22, c.paper, anchor = Anchor.Center)
    }
}

@Composable
private fun ActionPill(x: Int, w: Int, label: String, icon: Int, iconBox: Int, onClick: () -> Unit) {
    val c = LocalColors.current
    Focusable(Modifier.at(x, 867, w, 72), onClick = onClick) { focused ->
        val fg = if (focused) c.ink else c.paper
        Box(Modifier.fillMaxSize().focusRing(focused).clip(CircleShape).background(if (focused) c.paper else c.pill))
        DIcon(icon, 39, 36, iconBox, fg)
        DText(label, w / 2 + 15, 45, 26, fg, weight = FontWeight.Medium, anchor = Anchor.Center)
    }
}
