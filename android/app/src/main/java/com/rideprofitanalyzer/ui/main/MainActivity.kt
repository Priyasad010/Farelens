package com.rideprofitanalyzer.ui.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.rideprofitanalyzer.ui.settings.SettingsScreen
import com.rideprofitanalyzer.ui.theme.RideProfitTheme

/**
 * Single activity hosting the Compose UI.
 *
 * Navigation is a saved enum plus BackHandler: with two screens, the
 * Navigation library would add a dependency without adding value.
 */
class MainActivity : ComponentActivity() {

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

private enum class Screen { HOME, SETTINGS }

@Composable
private fun AppRoot() {
    // rememberSaveable keeps the current screen across rotation and process death.
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }

    BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }

    when (screen) {
        Screen.HOME -> HomeScreen(onOpenSettings = { screen = Screen.SETTINGS })
        Screen.SETTINGS -> SettingsScreen(onBack = { screen = Screen.HOME })
    }
}
