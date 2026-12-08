package io.github.first_uninteresting_username.blockgame.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toPath
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.graphics.shapes.Morph
import io.github.first_uninteresting_username.blockgame.game.Piece

/** A filled cell: a soft rounded block with a shaded base and a highlight. */
fun DrawScope.drawBlock(topLeft: Offset, size: Float, colors: PieceColors, alpha: Float = 1f, scale: Float = 1f) {
    val s = size * scale
    val o = topLeft + Offset((size - s) / 2, (size - s) / 2)
    val inset = s * 0.05f
    val radius = CornerRadius(s * 0.26f)
    val body = Size(s - 2 * inset, s - 2 * inset)
    drawRoundRect(colors.shade, o + Offset(inset, inset), body, radius, alpha = alpha)
    drawRoundRect(colors.fill, o + Offset(inset, inset), Size(body.width, body.height - s * 0.1f), radius, alpha = alpha)
    drawRoundRect(
        colors.light,
        o + Offset(s * 0.22f, s * 0.15f),
        Size(s * 0.34f, s * 0.1f),
        CornerRadius(s * 0.05f),
        alpha = alpha * 0.85f,
    )
}

/** An empty board cell. */
fun DrawScope.drawSlot(topLeft: Offset, size: Float, color: Color) {
    val inset = size * 0.05f
    drawRoundRect(color, topLeft + Offset(inset, inset), Size(size - 2 * inset, size - 2 * inset), CornerRadius(size * 0.26f))
}

/** A cell outline, for hints. */
fun DrawScope.drawOutline(topLeft: Offset, size: Float, color: Color, alpha: Float) {
    val inset = size * 0.1f
    drawRoundRect(
        color,
        topLeft + Offset(inset, inset),
        Size(size - 2 * inset, size - 2 * inset),
        CornerRadius(size * 0.24f),
        alpha = alpha,
        style = Stroke(width = size * 0.08f),
    )
}

/** Draw [piece] with its top-left at [topLeft], using cells of [cell] pixels. */
fun DrawScope.drawPiece(piece: Piece, topLeft: Offset, cell: Float, colors: PieceColors, alpha: Float = 1f) {
    for ((r, c) in piece.cells) drawBlock(topLeft + Offset(c * cell, r * cell), cell, colors, alpha)
}

/** Clearing cells morph from the block's square into a cookie shape as they burst. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object ClearShape {
    private val morph = Morph(MaterialShapes.Square, MaterialShapes.Cookie9Sided)
    private val path = Path()

    /** [t] runs 0..1 over the cell's animation. */
    fun DrawScope.drawBursting(topLeft: Offset, size: Float, colors: PieceColors, t: Float) {
        if (t >= 1f) return
        val shapeT = (t * 2.2f).coerceAtMost(1f)
        val scale = if (t < 0.4f) 1f + 0.3f * (t / 0.4f) else 1.3f * (1f - (t - 0.4f) / 0.6f)
        val alpha = if (t < 0.5f) 1f else 1f - (t - 0.5f) / 0.5f
        morph.toPath(shapeT, path)
        val bounds = path.getBounds()
        val fit = size / maxOf(bounds.width, bounds.height)
        val center = topLeft + Offset(size / 2, size / 2)
        translate(center.x, center.y) {
            rotate(90f * t, pivot = Offset.Zero) {
                scale(fit * scale * 0.9f, pivot = Offset.Zero) {
                    translate(-bounds.center.x, -bounds.center.y) {
                        drawPath(path, colors.fill, alpha = alpha)
                    }
                }
            }
        }
    }
}
