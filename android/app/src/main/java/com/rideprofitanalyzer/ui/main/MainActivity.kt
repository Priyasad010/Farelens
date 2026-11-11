package com.rideprofitanalyzer.ui.main

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.rideprofitanalyzer.ui.besttimes.BestTimesScreen
import com.rideprofitanalyzer.ui.diagnostics.ReaderTestScreen
import com.rideprofitanalyzer.ui.history.HistoryScreen
import com.rideprofitanalyzer.ui.pro.UpgradeScreen
import com.rideprofitanalyzer.ui.settings.SettingsScreen
import com.rideprofitanalyzer.ui.theme.RideProfitTheme

/**
 * Single activity hosting the Compose UI.
 *
 * Navigation is a saved enum plus BackHandler: with two screens, the
 * Navigation library would add a dependency without adding value.
 */
/**
 * AppCompatActivity (a ComponentActivity, so Compose works the same) is needed
 * for AppCompat's per-app language switch to recreate this screen in the
 * chosen language.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RideProfitTheme {
                AppRoot()
            }
        }
    }
}

private enum class Screen { HOME, SETTINGS, READER_TEST, UPGRADE, HISTORY, BEST_TIMES }

@Composable
private fun AppRoot() {
    // rememberSaveable keeps the current screen across rotation and process death.
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }

    BackHandler(enabled = screen != Screen.HOME) {
        screen = when (screen) {
            Screen.READER_TEST -> Screen.SETTINGS
            Screen.BEST_TIMES -> Screen.HISTORY
            else -> Screen.HOME
        }
    }

    when (screen) {
        Screen.HOME -> HomeScreen(
            onOpenSettings = { screen = Screen.SETTINGS },
            onOpenUpgrade = { screen = Screen.UPGRADE },
            onOpenHistory = { screen = Screen.HISTORY },
        )
        Screen.HISTORY -> HistoryScreen(
            onBack = { screen = Screen.HOME },
            onOpenUpgrade = { screen = Screen.UPGRADE },
            onOpenBestTimes = { screen = Screen.BEST_TIMES },
        )
        Screen.BEST_TIMES -> BestTimesScreen(
            onBack = { screen = Screen.HISTORY },
            onOpenUpgrade = { screen = Screen.UPGRADE },
        )
        Screen.SETTINGS -> SettingsScreen(
            onBack = { screen = Screen.HOME },
            onOpenReaderTest = { screen = Screen.READER_TEST },
            onOpenUpgrade = { screen = Screen.UPGRADE },
        )
        Screen.READER_TEST -> ReaderTestScreen(onBack = { screen = Screen.SETTINGS })
        Screen.UPGRADE -> UpgradeScreen(
            onBack = { screen = Screen.HOME },
            onOpenSettings = { screen = Screen.SETTINGS },
        )
    }
}
