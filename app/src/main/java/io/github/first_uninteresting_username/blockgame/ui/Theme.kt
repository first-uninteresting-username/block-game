package io.github.first_uninteresting_username.blockgame.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import io.github.first_uninteresting_username.blockgame.color.PiecePalette
import io.github.first_uninteresting_username.blockgame.game.Family

/** Compose colors of one piece family. */
data class PieceColors(val fill: Color, val light: Color, val shade: Color)

data class GamePalette(val pieces: Map<Family, PieceColors>, val ghost: Color) {
    /** Colors for a board cell value: 0 is empty, otherwise family ordinal + 1. */
    fun cell(value: Int): PieceColors = pieces.getValue(Family.entries[value - 1])

    fun of(family: Family): PieceColors = pieces.getValue(family)
}

val LocalGamePalette = staticCompositionLocalOf<GamePalette> { error("No GamePalette provided") }

/** Material 3 Expressive with Material You colors, plus piece colors harmonized to them. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val colors = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    val primary = colors.primary.toArgb()
    val palette = remember(primary, dark) {
        GamePalette(
            pieces = PiecePalette.build(primary, dark).mapValues { (_, c) ->
                PieceColors(Color(c.fill), Color(c.light), Color(c.shade))
            },
            ghost = Color(PiecePalette.ghost(primary, dark)),
        )
    }
    MaterialExpressiveTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalGamePalette provides palette) {
            content()
        }
    }
}
