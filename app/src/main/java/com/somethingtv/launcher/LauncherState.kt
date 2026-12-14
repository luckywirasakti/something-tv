package com.somethingtv.launcher

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

const val HOME_APPS = 8

enum class Widget(val key: String, val label: String) {
    CLOCK("w_clock", "Clock & date"),
    PRAYER("w_prayer", "Prayer times"),
    VOLUME("w_volume", "Volume control"),
    WIFI("w_wifi", "Wi-Fi status"),
    SYSTEM("w_system", "RAM & Storage"),
}

/** Everything the screens read and change; settings persist in SharedPreferences. */
class LauncherState(context: Context) {
    private val prefs = context.getSharedPreferences("somethingtv", Context.MODE_PRIVATE)

    var apps by mutableStateOf(emptyList<TvApp>())
        private set
    var appsLoaded by mutableStateOf(false)
        private set

    /** Home row order; null until the user changes it, then the default order is frozen. */
    private var pinned by mutableStateOf(prefs.getString("pinned", null)?.split(',')?.filter { it.isNotEmpty() })

    var city by mutableStateOf(CITIES.firstOrNull { it.name == prefs.getString("city", null) })
        private set
    var method by mutableStateOf(runCatching { Method.valueOf(prefs.getString("method", "")!!) }.getOrDefault(Method.KEMENAG))
        private set
    var use24h by mutableStateOf(prefs.getBoolean("h24", true))
        private set
    var light by mutableStateOf(prefs.getBoolean("light", false))
        private set
    var originalIcons by mutableStateOf(prefs.getBoolean("original_icons", false))
        private set
    private var widgets by mutableStateOf(Widget.entries.associateWith { prefs.getBoolean(it.key, true) })

    /** Package being moved along the Home row, or null. */
    var moving by mutableStateOf<String?>(null)

    fun updateApps(list: List<TvApp>) {
        apps = list
        appsLoaded = true
    }

    fun app(pkg: String): TvApp? = apps.firstOrNull { it.packageName == pkg }

    val homeApps: List<TvApp>
        get() {
            val byPkg = apps.associateBy { it.packageName }
            return (pinned ?: apps.take(HOME_APPS).map { it.packageName }).mapNotNull { byPkg[it] }
        }

    fun isPinned(pkg: String) = homeApps.any { it.packageName == pkg }

    fun setPinned(pkg: String, pin: Boolean) {
        val list = homeApps.map { it.packageName }.toMutableList()
        list.remove(pkg)
        if (pin) list += pkg
        savePinned(list)
    }

    /** Moves [pkg] one place left (-1) or right (+1) in the Home row. */
    fun move(pkg: String, delta: Int) {
        val list = homeApps.map { it.packageName }.toMutableList()
        val i = list.indexOf(pkg)
        val j = i + delta
        if (i < 0 || j !in list.indices) return
        list[i] = list[j].also { list[j] = list[i] }
        savePinned(list)
    }

    private fun savePinned(list: List<String>) {
        pinned = list
        prefs.edit { putString("pinned", list.joinToString(",")) }
    }

    fun widget(w: Widget) = widgets[w] ?: true

    fun toggle(w: Widget) {
        val on = !widget(w)
        widgets = widgets + (w to on)
        prefs.edit { putBoolean(w.key, on) }
    }

    fun chooseCity(c: City) {
        city = c
        prefs.edit { putString("city", c.name) }
    }

    fun chooseMethod(m: Method) {
        method = m
        prefs.edit { putString("method", m.name) }
    }

    fun toggle24h() {
        use24h = !use24h
        prefs.edit { putBoolean("h24", use24h) }
    }

    fun toggleTheme() {
        light = !light
        prefs.edit { putBoolean("light", light) }
    }

    fun toggleIcons() {
        originalIcons = !originalIcons
        prefs.edit { putBoolean("original_icons", originalIcons) }
    }
}
