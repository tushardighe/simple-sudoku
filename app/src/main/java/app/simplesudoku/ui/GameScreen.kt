package app.simplesudoku.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.simplesudoku.GameViewModel
import app.simplesudoku.R
import app.simplesudoku.UiState
import app.simplesudoku.domain.Game
import app.simplesudoku.domain.Headline
import app.simplesudoku.domain.Settings

/** Her one screen (PRD 5). Sizes are mockup pixels through [LocalScale]. */
@Composable
@Suppress("ModifierParameter") // [insets] goes on the layout only; the cards cover the whole screen.
fun GameScreen(state: UiState, vm: GameViewModel, insets: Modifier = Modifier) {
    val game = state.game
    Box(Modifier.fillMaxSize()) {
        if (game != null || state.showFrame) Box(insets.fillMaxSize()) { GameLayout(game, state.settings, vm) }

        Card(visible = state.askNew, onOutside = vm::dismissNewGame) { NewGameCard(vm) }
        Card(visible = game?.finished == true, onOutside = {}) { WinCard(vm) }
    }
}

@Composable
private fun GameLayout(game: Game?, settings: Settings, vm: GameViewModel) {
    val s = LocalScale.current
    val rows = Arrangement.spacedBy(s.dp(18))
    val buttons = Arrangement.spacedBy(s.dp(12))
    BoxWithConstraints(Modifier.fillMaxSize().padding(s.dp(40))) {
        if (maxWidth > maxHeight) {
            // Landscape: the board on the left, everything else in a column on the right.
            val side = minOf(maxHeight, s.dp(770))
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(s.dp(36)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BoardView(game, settings, vm::onCell, Modifier.size(side))
                if (game != null) Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = rows) {
                    HeadlineRow(game, settings, vm, Modifier.fillMaxWidth().height(s.dp(84)))
                    NumberKeys(game, columns = 3, fontPx = 72, vm, Modifier.fillMaxWidth().weight(1f))
                    Row(Modifier.fillMaxWidth().height(s.dp(100)), horizontalArrangement = buttons) {
                        EraseAndUndo(vm)
                    }
                    Row(Modifier.fillMaxWidth().height(s.dp(100)), horizontalArrangement = buttons) {
                        HelpAndNewGame(game, settings, vm)
                    }
                }
            }
        } else {
            // Portrait: one column. The board gives way before the number keys drop under 100.
            val others = s.dp(84 + 100 + 100) + s.dp(18) * 3
            val side = minOf(maxWidth, maxHeight - others).coerceAtLeast(0.dp)
            Column(Modifier.fillMaxSize(), verticalArrangement = rows, horizontalAlignment = Alignment.CenterHorizontally) {
                if (game == null) {
                    Spacer(Modifier.height(s.dp(84)))
                    BoardView(null, settings, vm::onCell, Modifier.size(side))
                } else {
                    HeadlineRow(game, settings, vm, Modifier.fillMaxWidth().height(s.dp(84)))
                    BoardView(game, settings, vm::onCell, Modifier.size(side))
                    NumberKeys(game, columns = game.size, fontPx = 62, vm, Modifier.fillMaxWidth().weight(1f))
                    Row(Modifier.fillMaxWidth().height(s.dp(100)), horizontalArrangement = buttons) {
                        Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = buttons) { EraseAndUndo(vm) }
                        Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = buttons) {
                            HelpAndNewGame(game, settings, vm)
                        }
                    }
                }
            }
        }
    }
}

/** "Sudoku", or an encouragement or Help me line, with the flower on the right. */
@Composable
private fun HeadlineRow(game: Game, settings: Settings, vm: GameViewModel, modifier: Modifier) {
    val s = LocalScale.current
    val line = when (game.headline) {
        Headline.Title -> null
        Headline.Try1 -> R.string.try_1.takeIf { settings.showMistakes }
        Headline.Try2 -> R.string.try_2.takeIf { settings.showMistakes }
        Headline.Try3 -> R.string.try_3.takeIf { settings.showMistakes }
        Headline.Help -> R.string.here_is_one
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val space = Modifier.weight(1f).fillMaxHeight().padding(end = s.dp(16))
        if (line == null) {
            FitText(stringResource(R.string.title), s.text(60, color = LocalAccent.current), space, align = Alignment.CenterStart)
        } else {
            FitText(stringResource(line), s.text(30), space, maxLines = 2, align = Alignment.CenterStart)
        }
        HoldFlower(s.dp(80), onHeld = vm::openSetup)
    }
}

@Composable
private fun NumberKeys(game: Game, columns: Int, fontPx: Int, vm: GameViewModel, modifier: Modifier) {
    val s = LocalScale.current
    val gap = Arrangement.spacedBy(s.dp(12))
    Column(modifier, verticalArrangement = gap) {
        for (row in (1..game.size).chunked(columns)) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = gap) {
                for (digit in row) {
                    NumberKey(
                        digit = digit,
                        faded = game.isComplete(digit),
                        fontPx = fontPx,
                        onClick = { vm.onKey(digit) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

/**
 * White with a pink border and a solid pink shadow 6 below (PRD 9). Drawn in one pass so that a
 * finished number can fade to 30 percent as a whole, shadow included.
 */
@Composable
private fun NumberKey(digit: Int, faded: Boolean, fontPx: Int, onClick: () -> Unit, modifier: Modifier) {
    val s = LocalScale.current
    val measurer = rememberTextMeasurer()
    val style = s.text(fontPx, lineHeight = 1f)
    val text = remember(digit, style) { measurer.measure(digit.toString(), style) }
    Pressable(onClick, modifier.semantics { contentDescription = digit.toString() }) {
        Canvas(Modifier.matchParentSize()) {
            val drop = s.dp(6).toPx()
            val border = s.dp(4).toPx()
            val radius = s.dp(24).toPx()
            val key = {
                drawRoundRect(Palette.KeyBorder, Offset(0f, drop), size, CornerRadius(radius))
                drawRoundRect(Palette.White, Offset.Zero, size, CornerRadius(radius))
                drawRoundRect(
                    Palette.KeyBorder,
                    Offset(border / 2, border / 2),
                    Size(size.width - border, size.height - border),
                    CornerRadius(radius - border / 2),
                    style = Stroke(border),
                )
                drawText(text, topLeft = Offset((size.width - text.size.width) / 2f, (size.height - text.size.height) / 2f))
            }
            if (faded) {
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(Rect(0f, 0f, size.width, size.height + drop), Paint().apply { alpha = 0.3f })
                    key()
                    canvas.restore()
                }
            } else {
                key()
            }
        }
    }
}

@Composable
private fun RowScope.EraseAndUndo(vm: GameViewModel) {
    val fill = Modifier.weight(1f).fillMaxHeight()
    ActionButton(stringResource(R.string.erase), vm::onErase, fill)
    ActionButton(stringResource(R.string.undo), vm::onUndo, fill)
}

/**
 * Help me turns strong yellow with a thicker border while a mistake is on the board; the border is
 * the cue that does not rely on colour. With Help me switched off, New game takes the whole space.
 */
@Composable
private fun RowScope.HelpAndNewGame(game: Game, settings: Settings, vm: GameViewModel) {
    val s = LocalScale.current
    val fill = Modifier.weight(1f).fillMaxHeight()
    if (settings.helpButton) {
        val alert = settings.showMistakes && game.hasMistake
        ActionButton(
            stringResource(R.string.help_me),
            vm::onHelp,
            fill,
            fill = if (alert) Palette.Strong else Palette.White,
            border = s.dp(if (alert) 7 else 4),
        )
    }
    ActionButton(
        stringResource(R.string.new_game),
        vm::onNewGame,
        fill,
        fill = LocalAccent.current,
        textColor = Palette.White,
        border = 0.dp,
    )
}

/** A centred white card over the dimmed screen, fading in and out over 150 ms. */
@Composable
private fun Card(visible: Boolean, onOutside: () -> Unit, content: @Composable () -> Unit) {
    val s = LocalScale.current
    AnimatedVisibility(visible, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Palette.Scrim)
                .pointerInput(onOutside) { detectTapGestures { onOutside() } },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(s.dp(640))
                    .clip(RoundedCornerShape(s.dp(40)))
                    .background(Palette.White)
                    // Taps on the card itself are not taps outside it.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(s.dp(48)),
            ) { content() }
        }
    }
}

@Composable
private fun NewGameCard(vm: GameViewModel) {
    val s = LocalScale.current
    Column(verticalArrangement = Arrangement.spacedBy(s.dp(20)), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(
            stringResource(R.string.new_game_question),
            style = s.text(50, lineHeight = 1.1f).copy(textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(R.string.new_game_warning),
            style = s.text(30, weight = 700, color = Palette.SecondaryText).copy(textAlign = TextAlign.Center),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = s.dp(12)).height(s.dp(110)),
            horizontalArrangement = Arrangement.spacedBy(s.dp(16)),
        ) {
            val fill = Modifier.weight(1f).fillMaxHeight()
            ActionButton(stringResource(R.string.keep_playing), vm::onKeepPlaying, fill, fontPx = 34, radiusPx = 30)
            ActionButton(
                stringResource(R.string.new_game),
                vm::onConfirmNewGame,
                fill,
                fill = LocalAccent.current,
                textColor = Palette.White,
                border = 0.dp,
                fontPx = 34,
                radiusPx = 30,
            )
        }
    }
}

@Composable
private fun WinCard(vm: GameViewModel) {
    val s = LocalScale.current
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s.dp(18)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Flower(s.dp(150))
        BasicText(
            stringResource(R.string.well_done),
            style = s.text(60, color = LocalAccent.current, lineHeight = 1.1f).copy(textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(R.string.finished),
            style = s.text(30, weight = 700, color = Palette.SecondaryText).copy(textAlign = TextAlign.Center),
        )
        ActionButton(
            stringResource(R.string.new_game),
            vm::onConfirmNewGame,
            Modifier.padding(top = s.dp(12)).size(s.dp(330), s.dp(110)),
            fill = LocalAccent.current,
            textColor = Palette.White,
            border = 0.dp,
            fontPx = 36,
            radiusPx = 30,
        )
    }
}
