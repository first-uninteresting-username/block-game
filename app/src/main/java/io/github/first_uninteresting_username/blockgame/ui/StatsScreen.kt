package io.github.first_uninteresting_username.blockgame.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.first_uninteresting_username.blockgame.R
import io.github.first_uninteresting_username.blockgame.Stats

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StatsScreen(stats: Stats, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stats") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Tile("Best score", "${stats.bestScore}", colors.primaryContainer, colors.onPrimaryContainer, Modifier.fillMaxWidth(), big = true)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile("Games played", "${stats.gamesPlayed}", colors.secondaryContainer, colors.onSecondaryContainer, Modifier.weight(1f))
                Tile("Longest streak", "×${stats.bestStreak}", colors.tertiaryContainer, colors.onTertiaryContainer, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile("Most lines at once", "${stats.mostLinesAtOnce}", colors.surfaceContainerHigh, colors.onSurface, Modifier.weight(1f))
                Tile("Lines cleared", "${stats.totalLines}", colors.surfaceContainerHigh, colors.onSurface, Modifier.weight(1f))
            }
            Text(
                "A game counts once you start a new one.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Tile(label: String, value: String, container: Color, content: Color, modifier: Modifier, big: Boolean = false) {
    Surface(modifier, shape = RoundedCornerShape(28.dp), color = container, contentColor = content) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(
                value,
                style = if (big) MaterialTheme.typography.displayMediumEmphasized else MaterialTheme.typography.headlineMediumEmphasized,
            )
        }
    }
}
