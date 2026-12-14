package com.somethingtv.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class TvApp(
    val packageName: String,
    val label: String,
    /** Monochrome launcher mark from artboard 23, when the app has one. */
    val mark: Int?,
    /** The app's own icon: shown greyscale when there is no mark, or as is with original icons. */
    val icon: ImageBitmap,
    val kind: AppKind,
    val system: Boolean,
)

enum class AppKind(val label: String) { VIDEO("Streaming"), MUSIC("Music"), UTILITY("Utility") }

private const val ICON_PX = 80

@Volatile
private var cachedPackages: List<String>? = null
@Volatile
private var cachedApps: List<TvApp>? = null

// Artboard 23 order is also the default Home order.
private val MARKS: List<Pair<Int, List<String>>> = listOf(
    R.drawable.app_netflix to listOf("com.netflix.ninja", "com.netflix.mediaclient"),
    R.drawable.app_youtube to listOf("com.google.android.youtube.tv", "com.google.android.youtube"),
    R.drawable.app_disney to listOf("com.disney.disneyplus"),
    R.drawable.app_prime to listOf("com.amazon.amazonvideo.livingroom", "com.amazon.avod.thirdpartyclient"),
    R.drawable.app_vidio to listOf("com.vidio.android.tv", "com.vidio.android"),
    R.drawable.app_vision to listOf("com.zte.iptvclient.android.idmnc", "com.mncnow.visionplus"),
    R.drawable.app_spotify to listOf("com.spotify.tv.android", "com.spotify.music"),
    R.drawable.app_vlc to listOf("org.videolan.vlc"),
    R.drawable.app_plex to listOf("com.plexapp.android"),
    R.drawable.app_kodi to listOf("org.xbmc.kodi"),
    R.drawable.app_max to listOf("com.wbd.stream", "com.hbo.hbonow"),
    R.drawable.app_appletv to listOf("com.apple.atve.androidtv.appletv"),
    R.drawable.app_crunchyroll to listOf("com.crunchyroll.crunchyroid"),
    R.drawable.app_wetv to listOf("com.tencent.qqlivei18n"),
    R.drawable.app_viu to listOf("com.vuclip.viu"),
    R.drawable.app_ytmusic to listOf("com.google.android.youtube.tvmusic"),
    R.drawable.app_googleplay to listOf("com.android.vending"),
    R.drawable.app_files to listOf("com.google.android.apps.nbu.files", "com.estrongs.android.pop", "com.alphainventor.filemanager"),
)
private val MARK_BY_PACKAGE: Map<String, Int> = MARKS.flatMap { (res, pkgs) -> pkgs.map { it to res } }.toMap()
private val VIDEO_MARKS = setOf(
    R.drawable.app_netflix, R.drawable.app_youtube, R.drawable.app_disney, R.drawable.app_prime, R.drawable.app_vidio,
    R.drawable.app_vision, R.drawable.app_vlc, R.drawable.app_plex, R.drawable.app_kodi, R.drawable.app_max,
    R.drawable.app_appletv, R.drawable.app_crunchyroll, R.drawable.app_wetv, R.drawable.app_viu,
)
private val MUSIC_MARKS = setOf(R.drawable.app_spotify, R.drawable.app_ytmusic)
private val MARK_RANK: Map<Int, Int> = MARKS.withIndex().associate { (i, m) -> m.first to i }

/**
 * TV apps (leanback launcher entries): apps with a monochrome mark first, in
 * artboard order, then the rest by name. Phone-style LAUNCHER entries are
 * skipped: on TCL they are mostly system tools like OTA or Initial Setup.
 */
fun loadApps(context: Context): List<TvApp> {
    val start = SystemClock.elapsedRealtime()
    val pm = context.packageManager
    val seen = mutableSetOf(context.packageName)
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
    val resolved = pm.queryIntentActivities(query, 0)
        .filter { seen.add(it.activityInfo.packageName) }
    val pkgList = resolved.map { it.activityInfo.packageName }.sorted()
    val cached = cachedApps
    if (cached != null && cachedPackages == pkgList) return cached
    val prevByPkg = cached?.associateBy { it.packageName }.orEmpty()
    val apps = resolved
        .map {
            val pkg = it.activityInfo.packageName
            prevByPkg[pkg] ?: run {
                val mark = MARK_BY_PACKAGE[pkg]
                val info = it.activityInfo.applicationInfo
                val kind = when {
                    mark in VIDEO_MARKS || info.category == ApplicationInfo.CATEGORY_VIDEO -> AppKind.VIDEO
                    mark in MUSIC_MARKS || info.category == ApplicationInfo.CATEGORY_AUDIO -> AppKind.MUSIC
                    else -> AppKind.UTILITY
                }
                val icon = it.loadIcon(pm).toBitmap(ICON_PX, ICON_PX).asImageBitmap()
                val system = info.flags and ApplicationInfo.FLAG_SYSTEM != 0
                TvApp(pkg, it.loadLabel(pm).toString(), mark, icon, kind, system)
            }
        }
        .sortedWith(compareBy<TvApp>({ MARK_RANK[it.mark] ?: Int.MAX_VALUE }, { it.label.lowercase() }))
    cachedPackages = pkgList
    cachedApps = apps
    Log.i("SomethingTV", "loaded ${apps.size} apps in ${SystemClock.elapsedRealtime() - start} ms")
    return apps
}


fun launchApp(context: Context, packageName: String): Boolean {
    val pm = context.packageManager
    val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
        ?: pm.getLaunchIntentForPackage(packageName)
        ?: return false
    return startSafely(context, intent)
}

/** Starts [intent], returning false instead of crashing when nothing handles it. */
fun startSafely(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: Exception) {
    Log.w("SomethingTV", "cannot start $intent", e)
    false
}
