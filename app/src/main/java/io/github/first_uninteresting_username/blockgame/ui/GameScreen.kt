package io.github.first_uninteresting_username.blockgame.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.first_uninteresting_username.blockgame.GameViewModel
import io.github.first_uninteresting_username.blockgame.R
import io.github.first_uninteresting_username.blockgame.Settings
import io.github.first_uninteresting_username.blockgame.Sfx
import io.github.first_uninteresting_username.blockgame.game.Board
import io.github.first_uninteresting_username.blockgame.game.MoveResult
import io.github.first_uninteresting_username.blockgame.ui.ClearShape.drawBursting
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val TRAY_SCALE = 0.55f

/** A piece being dragged from the tray; [pointer] is in root coordinates. */
private data class Drag(val slot: Int, val pointer: Offset)

/** Cells bursting after a clear, staggered outward from where the piece landed. */
private class Burst(val cells: Map<Int, Int>, val origin: Offset, val progress: Animatable<Float, *>)

/** The "+points" label that floats up after a move. */
private data class Gain(val text: String, val id: Long)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GameScreen(vm: GameViewModel, settings: Settings, onShowStats: () -> Unit, onShowSettings: () -> Unit) {
    val session by vm.session.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val hint by vm.hint.collectAsStateWithLifecycle()
    val soundOn by settings.sound.collectAsStateWithLifecycle()
    val hapticsOn by settings.haptics.collectAsStateWithLifecycle()
    val state = session.current
    val board = state.board
    val tray = state.trayPieces
    val over = remember(state) { state.isOver }
    val palette = LocalGamePalette.current
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val density = LocalDensity.current

    val sfx = remember { Sfx() }
    DisposableEffect(Unit) { onDispose { sfx.release() } }
    val sound by rememberUpdatedState(soundOn)
    val haptics by rememberUpdatedState(hapticsOn)
    fun buzz(type: Int) {
        if (haptics) view.performHapticFeedback(type)
    }

    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    var boardRect by remember { mutableStateOf(Rect.Zero) }
    val slotRects = remember { mutableStateListOf(Rect.Zero, Rect.Zero, Rect.Zero) }
    var drag by remember { mutableStateOf<Drag?>(null) }
    val boardPad = with(density) { 8.dp.toPx() }
    val cell = if (boardRect.width > 0) (boardRect.width - 2 * boardPad) / Board.SIZE else 0f
    val origin = boardRect.topLeft + Offset(boardPad, boardPad)
    val lift = cell * 1.4f

    // Where the dragged piece would land: (row, col) and whether it fits.
    fun snap(d: Drag): Triple<Int, Int, Boolean>? {
        val piece = tray.getOrNull(d.slot) ?: return null
        if (cell <= 0f) return null
        val topLeft = d.pointer - Offset(piece.cols * cell / 2, piece.rows * cell + lift)
        val col = ((topLeft.x - origin.x) / cell).roundToInt()
        val row = ((topLeft.y - origin.y) / cell).roundToInt()
        return Triple(row, col, Board.fits(board, piece, row, col))
    }

    val pop = remember { Animatable(1f) }
    var popMask by remember { mutableLongStateOf(0L) }
    val bursts = remember { mutableStateListOf<Burst>() }
    var gain by remember { mutableStateOf<Gain?>(null) }
    val gainAnim = remember { Animatable(1f) }

    LaunchedEffect(vm) {
        vm.results.collect { r: MoveResult ->
            popMask = r.placed
            launch {
                pop.snapTo(0f)
                pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 600f))
            }
            if (r.lines.count > 0) {
                val placedCells = (0 until Board.CELLS).filter { r.placed and (1L shl it) != 0L }
                val center = Offset(
                    placedCells.map { it % Board.SIZE }.average().toFloat(),
                    placedCells.map { it / Board.SIZE }.average().toFloat(),
                )
                val burst = Burst(r.clearedColors, center, Animatable(0f))
                bursts.add(burst)
                launch {
                    burst.progress.animateTo(1f, tween(durationMillis = 750, easing = LinearEasing))
                    bursts.remove(burst)
                }
                if (sound) if (r.perfectClear) sfx.perfect() else sfx.clear(r.lines.count, r.multiplier)
                buzz(if (r.perfectClear) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.CONFIRM)
            } else {
                if (sound) sfx.place()
                buzz(HapticFeedbackConstants.CLOCK_TICK)
            }
            gain = Gain(
                buildString {
                    append("+${r.points}")
                    if (r.multiplier > 1) append("  ×${r.multiplier}")
                    if (r.perfectClear) append("\nPerfect clear!")
                },
                System.nanoTime(),
            )
            launch {
                gainAnim.snapTo(0f)
                gainAnim.animateTo(1f, tween(durationMillis = 1100))
            }
        }
    }

    LaunchedEffect(over) {
        if (over) {
            if (sound) sfx.gameOver()
            buzz(HapticFeedbackConstants.REJECT)
        }
    }

    val pulse by rememberInfiniteTransition(label = "hint").animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "hint-alpha",
    )
    val shownScore by animateIntAsState(state.score, tween(450), label = "score")
    var confirmNewGame by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.surface)
            .onGloballyPositioned { rootOffset = it.positionInRoot() },
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // Tall windows stack everything; wide ones put the board beside the controls.
            val wide = maxWidth > maxHeight
            val boardSize = if (wide) minOf(maxHeight, maxWidth * 0.55f) else minOf(maxWidth, 520.dp, maxHeight * 0.58f)

            // Score, best, streak, navigation.
            val header: @Composable () -> Unit = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onShowStats, shapes = IconButtonDefaults.shapes()) {
                            Icon(painterResource(R.drawable.ic_bar_chart), contentDescription = "Stats")
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "$shownScore",
                                style = MaterialTheme.typography.displayMediumEmphasized,
                                color = colors.onSurface,
                            )
                            Text(
                                "Best ${maxOf(stats.bestScore, state.score)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onShowSettings, shapes = IconButtonDefaults.shapes()) {
                            Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings")
                        }
                    }
                    Box(Modifier.height(36.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.streak > 0,
                            enter = scaleIn() + fadeIn(),
                            exit = fadeOut(),
                        ) {
                            Surface(shape = RoundedCornerShape(50), color = colors.tertiaryContainer) {
                                Text(
                                    "Next clear ×${state.streak + 1}",
                                    Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    color = colors.onTertiaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            val boardView: @Composable () -> Unit = {
                Box(contentAlignment = Alignment.TopCenter) {
                    Canvas(
                        Modifier
                            .size(boardSize)
                            .background(colors.surfaceContainerHigh, RoundedCornerShape(28.dp))
                            .onGloballyPositioned { boardRect = it.boundsInRoot() },
                    ) {
                        val c = (size.width - 2 * boardPad) / Board.SIZE
                        val o = Offset(boardPad, boardPad)
                        val d = drag
                        val target = d?.let { snap(it) }
                        val dragged = d?.let { tray.getOrNull(it.slot) }
                        var previewMask = 0L
                        var clearing = 0L
                        if (target != null && dragged != null && target.third) {
                            previewMask = Board.pieceMask(dragged, target.first, target.second)!!
                            clearing = Board.fullLines(board or previewMask).mask()
                        }
                        for (i in 0 until Board.CELLS) {
                            val at = o + Offset((i % Board.SIZE) * c, (i / Board.SIZE) * c)
                            val bit = 1L shl i
                            val v = state.cells[i]
                            when {
                                clearing and bit != 0L && dragged != null ->
                                    drawBlock(at, c, palette.of(dragged.family))
                                v != 0 -> drawBlock(
                                    at, c, palette.cell(v),
                                    scale = if (popMask and bit != 0L) 0.75f + 0.25f * pop.value else 1f,
                                )
                                previewMask and bit != 0L && dragged != null ->
                                    drawBlock(at, c, palette.of(dragged.family), alpha = 0.4f)
                                else -> drawSlot(at, c, colors.surfaceContainerHighest)
                            }
                        }
                        hint?.let { h ->
                            val piece = tray.getOrNull(h.slot)
                            if (piece != null && d == null) {
                                for ((r, cc) in piece.cells) {
                                    drawOutline(o + Offset((h.col + cc) * c, (h.row + r) * c), c, palette.ghost, pulse)
                                }
                            }
                        }
                        for (b in bursts) {
                            for ((i, color) in b.cells) {
                                val dist = hypot(i % Board.SIZE - b.origin.x, i / Board.SIZE - b.origin.y)
                                val t = ((b.progress.value - dist * 0.045f) / 0.6f).coerceIn(0f, 1f)
                                val at = o + Offset((i % Board.SIZE) * c, (i / Board.SIZE) * c)
                                if (state.cells[i] == 0 && previewMask and (1L shl i) == 0L) {
                                    drawBursting(at, c, palette.cell(color), t)
                                }
                            }
                        }
                    }
                    gain?.let { g ->
                        if (gainAnim.value < 1f) {
                            Text(
                                g.text,
                                Modifier
                                    .padding(top = 24.dp)
                                    .graphicsLayer {
                                        val t = gainAnim.value
                                        alpha = if (t < 0.7f) 1f else 1f - (t - 0.7f) / 0.3f
                                        translationY = -60.dp.toPx() * t
                                        val s = if (t < 0.15f) 0.6f + t / 0.15f * 0.5f else 1.1f
                                        scaleX = s
                                        scaleY = s
                                    },
                                style = MaterialTheme.typography.headlineMediumEmphasized,
                                fontWeight = FontWeight.Black,
                                color = colors.primary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            val trayView: @Composable () -> Unit = {
                Row(
                    Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .height(with(density) { (cell * TRAY_SCALE * 5).toDp() } + 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    for (slot in 0 until 3) {
                        val piece = tray.getOrNull(slot)
                        val fits = piece != null && Board.fitsAnywhere(board, piece)
                        val hinted = hint?.slot == slot
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .onGloballyPositioned { slotRects[slot] = it.boundsInRoot() }
                                .pointerInput(slot, piece, state) {
                                    if (piece == null) return@pointerInput
                                    detectDragGestures(
                                        onDragStart = { at ->
                                            vm.clearHint()
                                            drag = Drag(slot, slotRects[slot].topLeft + at)
                                            buzz(HapticFeedbackConstants.GESTURE_START)
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            drag = drag?.let { it.copy(pointer = it.pointer + amount) }
                                        },
                                        onDragEnd = {
                                            val d = drag
                                            drag = null
                                            val target = d?.let { snap(it) }
                                            if (target == null || !target.third || !vm.place(slot, target.first, target.second)) {
                                                if (target != null && boardRect.contains(d.pointer)) {
                                                    if (sound) sfx.reject()
                                                    buzz(HapticFeedbackConstants.REJECT)
                                                }
                                            }
                                        },
                                        onDragCancel = { drag = null },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (piece != null && drag?.slot != slot) {
                                val tc = cell * TRAY_SCALE
                                Canvas(
                                    Modifier.size(with(density) { (tc * piece.cols).toDp() }, with(density) { (tc * piece.rows).toDp() }),
                                ) {
                                    drawPiece(
                                        piece, Offset.Zero, tc, palette.of(piece.family),
                                        alpha = when {
                                            !fits -> 0.35f
                                            hinted -> 0.55f + 0.45f * pulse
                                            else -> 1f
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val actionsView: @Composable () -> Unit = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = vm::undo,
                        shapes = IconButtonDefaults.shapes(),
                        enabled = session.canUndo,
                        modifier = Modifier.size(56.dp),
                    ) { Icon(painterResource(R.drawable.ic_undo), contentDescription = "Undo") }
                    FilledTonalIconButton(
                        onClick = { if (hint == null) vm.showHint() else vm.clearHint() },
                        shapes = IconButtonDefaults.shapes(),
                        enabled = !over,
                        modifier = Modifier.size(56.dp),
                    ) { Icon(painterResource(R.drawable.ic_lightbulb), contentDescription = "Hint") }
                    FilledTonalIconButton(
                        onClick = { if (state.score > 0) confirmNewGame = true else vm.newGame() },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(56.dp),
                    ) { Icon(painterResource(R.drawable.ic_replay), contentDescription = "New game") }
                }
            }

            if (wide) {
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    boardView()
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        header()
                        Spacer(Modifier.weight(1f))
                        trayView()
                        Spacer(Modifier.weight(1f))
                        actionsView()
                    }
                }
            } else {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    header()
                    Spacer(Modifier.weight(1f))
                    boardView()
                    Spacer(Modifier.height(20.dp))
                    trayView()
                    Spacer(Modifier.weight(1f))
                    actionsView()
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        // The dragged piece, full size, lifted above the finger.
        drag?.let { d ->
            val piece = tray.getOrNull(d.slot) ?: return@let
            Canvas(Modifier.fillMaxSize()) {
                val topLeft = d.pointer - rootOffset - Offset(piece.cols * cell / 2, piece.rows * cell + lift)
                drawPiece(piece, topLeft, cell, palette.of(piece.family), alpha = 0.95f)
            }
        }

        if (over && drag == null) {
            GameOver(
                score = state.score,
                best = maxOf(stats.bestScore, state.score),
                canUndo = session.canUndo,
                onUndo = vm::undo,
                onNewGame = vm::newGame,
            )
        }
    }

    if (confirmNewGame) {
        AlertDialog(
            onDismissRequest = { confirmNewGame = false },
            title = { Text("Start a new game?") },
            text = { Text("This game ends with ${state.score} points.") },
            confirmButton = {
                TextButton(onClick = { confirmNewGame = false; vm.newGame() }) { Text("New game") }
            },
            dismissButton = { TextButton(onClick = { confirmNewGame = false }) { Text("Keep playing") } },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GameOver(score: Int, best: Int, canUndo: Boolean, onUndo: () -> Unit, onNewGame: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f))
            .pointerInput(Unit) {},
        contentAlignment = Alignment.Center,
    ) {
        ElevatedCard(shape = RoundedCornerShape(32.dp), modifier = Modifier.padding(32.dp)) {
            Column(
                Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("No moves left", style = MaterialTheme.typography.headlineSmallEmphasized)
                Text("$score", style = MaterialTheme.typography.displayLargeEmphasized, color = MaterialTheme.colorScheme.primary)
                Text(
                    if (score >= best && score > 0) "New best!" else "Best $best",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (canUndo) {
                        FilledTonalButton(onClick = onUndo, shapes = ButtonDefaults.shapes()) {
                            Icon(painterResource(R.drawable.ic_undo), contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text("Undo")
                        }
                    }
                    Button(onClick = onNewGame, shapes = ButtonDefaults.shapes()) {
                        Icon(painterResource(R.drawable.ic_replay), contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("New game")
                    }
                }
            }
        }
    }
}
