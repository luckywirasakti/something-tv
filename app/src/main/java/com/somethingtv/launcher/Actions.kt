package com.somethingtv.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.Settings

/**
 * Hand-offs to the TV's own apps and settings screens.
 */
object TvActions {
    fun liveTv(c: Context) =
        launchApp(c, "com.mediatek.wwtv.tvcenter") ||
            launchApp(c, "com.tcl.tv") ||
            launchApp(c, "com.mitv.livetv")

    fun media(c: Context) =
        launchApp(c, "com.mediatek.wwtv.mediaplayer") ||
            launchApp(c, "com.tcl.ui_mediaCenter") ||
            launchApp(c, "com.xiaomi.mitv.mediaexplorer")

    fun search(c: Context) =
        startSafely(
            c,
            Intent("android.search.action.GLOBAL_SEARCH")
                .putExtra("search_type", 2)
                .putExtra("android.intent.extra.ASSIST_INPUT_HINT_KEYBOARD", true),
        ) || startSafely(
            c,
            Intent(Intent.ACTION_ASSIST)
                .putExtra("search_type", 2)
                .putExtra("android.intent.extra.ASSIST_INPUT_HINT_KEYBOARD", true),
        )

    fun inputs(c: Context) = startSafely(c, Intent("com.android.tv.action.VIEW_INPUTS"))

    fun settings(c: Context) = startSafely(c, Intent(Settings.ACTION_SETTINGS))

    fun network(c: Context) = startSafely(c, Intent(Settings.ACTION_WIFI_SETTINGS)) || settings(c)

    fun storage(c: Context) =
        startSafely(c, Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) ||
            startSafely(c, Intent(Settings.ACTION_APPLICATION_SETTINGS)) ||
            settings(c)

    fun appInfo(c: Context, pkg: String) =
        startSafely(c, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
}

data class SystemStats(
    val freeRamMb: Int,
    val totalRamMb: Int,
    val freeStorageGb: Float,
)

fun readSystemStats(context: Context): SystemStats {
    val (freeRam, totalRam) = runCatching {
        val am = context.getSystemService(ActivityManager::class.java)
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        (info.availMem / (1024L * 1024L)).toInt() to (info.totalMem / (1024L * 1024L)).toInt()
    }.getOrDefault(0 to 0)
    val freeStorage = runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        stat.availableBytes / (1024f * 1024f * 1024f)
    }.getOrDefault(0f)
    return SystemStats(freeRam, totalRam, freeStorage)
}

fun isOnline(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    @Suppress("DEPRECATION")
    return cm.activeNetworkInfo?.isConnected == true
}
