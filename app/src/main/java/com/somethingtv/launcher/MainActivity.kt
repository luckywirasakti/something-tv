package com.somethingtv.launcher

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.somethingtv.launcher.ui.AllAppsScreen
import com.somethingtv.launcher.ui.AppOptionsScreen
import com.somethingtv.launcher.ui.CityPickerScreen
import com.somethingtv.launcher.ui.CustomizeScreen
import com.somethingtv.launcher.ui.HomeNav
import com.somethingtv.launcher.ui.HomeScreen
import com.somethingtv.launcher.ui.MethodPickerScreen
import com.somethingtv.launcher.ui.PrayerScreen
import com.somethingtv.launcher.ui.SomethingTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data object AllApps : Screen
    data class AppOptions(val pkg: String, val back: Screen) : Screen
    data class Prayer(val back: Screen) : Screen
    data class CityPicker(val back: Screen) : Screen
    data class MethodPicker(val back: Screen) : Screen
    data object Customize : Screen
}

private fun Screen.parent(): Screen? = when (this) {
    Screen.Home -> null
    Screen.AllApps, Screen.Customize -> Screen.Home
    is Screen.AppOptions -> back
    is Screen.Prayer -> back
    is Screen.CityPicker -> back
    is Screen.MethodPicker -> back
}

class MainActivity : ComponentActivity() {
    private lateinit var state: LauncherState
    private var screen by mutableStateOf<Screen>(Screen.Home)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = LauncherState(this)
        // BACK climbs to Home; on Home it only ends "move" mode.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (state.moving != null) state.moving = null
                screen = screen.parent() ?: Screen.Home
            }
        })
        setContent {
            SomethingTheme(light = state.light) {
                when (val s = screen) {
                    Screen.Home -> HomeScreen(
                        state,
                        HomeNav(
                            allApps = { screen = Screen.AllApps },
                            options = { screen = Screen.AppOptions(it, Screen.Home) },
                            prayer = { screen = Screen.Prayer(Screen.Home) },
                            customize = { screen = Screen.Customize },
                            search = { TvActions.search(this@MainActivity) },
                            liveTv = { TvActions.liveTv(this@MainActivity) },
                            media = { TvActions.media(this@MainActivity) },
                        ),
                    )
                    Screen.AllApps -> AllAppsScreen(state) { screen = Screen.AppOptions(it, Screen.AllApps) }
                    is Screen.AppOptions -> AppOptionsScreen(
                        state, s.pkg,
                        onMove = {
                            state.moving = s.pkg
                            screen = Screen.Home
                        },
                        onDone = { screen = s.back },
                    )
                    is Screen.Prayer -> PrayerScreen(
                        state,
                        onCity = { screen = Screen.CityPicker(s) },
                        onMethod = { screen = Screen.MethodPicker(s) },
                    )
                    is Screen.CityPicker -> CityPickerScreen(state) { screen = s.back }
                    is Screen.MethodPicker -> MethodPickerScreen(state) { screen = s.back }
                    Screen.Customize -> CustomizeScreen(
                        state,
                        onPrayer = { screen = Screen.Prayer(Screen.Customize) },
                        onArrange = {
                            state.moving = state.homeApps.firstOrNull()?.packageName
                            screen = Screen.Home
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Reuses cached bitmaps unless installed apps actually changed.
        lifecycleScope.launch {
            val apps = withContext(Dispatchers.IO) { loadApps(this@MainActivity) }
            state.updateApps(apps)
        }
    }

    // Pressing MENU (hamburger button on remote) opens TV Settings.
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            TvActions.settings(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    // Pressing HOME while the launcher is open returns to the Home screen.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            state.moving = null
            screen = Screen.Home
        }
    }
}
