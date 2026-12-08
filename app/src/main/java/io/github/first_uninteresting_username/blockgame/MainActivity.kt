package io.github.first_uninteresting_username.blockgame

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.first_uninteresting_username.blockgame.ui.AboutScreen
import io.github.first_uninteresting_username.blockgame.ui.AppTheme
import io.github.first_uninteresting_username.blockgame.ui.GameScreen
import io.github.first_uninteresting_username.blockgame.ui.SettingsScreen
import io.github.first_uninteresting_username.blockgame.ui.StatsScreen

private enum class Screen { Game, Stats, Settings, About }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                val vm: GameViewModel = viewModel()
                val settings = Settings.get(this)
                var screen by rememberSaveable { mutableStateOf(Screen.Game) }
                when (screen) {
                    Screen.Game -> GameScreen(
                        vm,
                        settings,
                        onShowStats = { screen = Screen.Stats },
                        onShowSettings = { screen = Screen.Settings },
                    )
                    Screen.Stats -> {
                        BackHandler { screen = Screen.Game }
                        val stats by vm.stats.collectAsStateWithLifecycle()
                        StatsScreen(stats, onBack = { screen = Screen.Game })
                    }
                    Screen.Settings -> {
                        BackHandler { screen = Screen.Game }
                        SettingsScreen(settings, onBack = { screen = Screen.Game }, onShowAbout = { screen = Screen.About })
                    }
                    Screen.About -> {
                        BackHandler { screen = Screen.Settings }
                        AboutScreen(onBack = { screen = Screen.Settings })
                    }
                }
            }
        }
    }
}
