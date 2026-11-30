package app.simplesudoku.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import app.simplesudoku.R
import app.simplesudoku.domain.BoardSpec
import app.simplesudoku.domain.Game
import app.simplesudoku.domain.NumberSize
import app.simplesudoku.domain.Settings

/**
 * Where everything on the board is, for drawing and for finding the tapped square (PRD 5.2).
 * [side] is the board's side and [px] one mockup pixel, both in real pixels.
 */
private class BoardGeometry(side: Float, val spec: BoardSpec, px: Float) {
    private val pad = 8f * px
    private val thick = 8f * px
    private val thin = 3f * px
    private val boxWidth = (side - 2 * pad - thick * (spec.boxesAcross - 1)) / spec.boxesAcross
    private val boxHeight = (side - 2 * pad - thick * (spec.boxesDown - 1)) / spec.boxesDown
    private val cellWidth = (boxWidth - thin * (spec.boxWidth - 1)) / spec.boxWidth
    private val cellHeight = (boxHeight - thin * (spec.boxHeight - 1)) / spec.boxHeight

    val boxes: List<Rect> = List(spec.size) { b ->
        val left = pad + (b % spec.boxesAcross) * (boxWidth + thick)
        val top = pad + (b / spec.boxesAcross) * (boxHeight + thick)
        Rect(left, top, left + boxWidth, top + boxHeight)
    }

    val cells: List<Rect> = List(spec.cells) { i ->
        val box = boxes[spec.boxOf[i]]
        val left = box.left + (spec.colOf[i] % spec.boxWidth) * (cellWidth + thin)
        val top = box.top + (spec.rowOf[i] % spec.boxHeight) * (cellHeight + thin)
        Rect(left, top, left + cellWidth, top + cellHeight)
    }

    /** The square under a tap; a tap on a line or the frame goes to the nearest square. */
    fun cellAt(point: Offset): Int =
        cells.indices.minBy { (cells[it].center - point).getDistanceSquared() }
}

/**
 * The board. With [game] null it draws the empty frame for a board of [Settings.boardSize], which
 * is all that shows while a puzzle takes long to make.
 */
@Composable
fun BoardView(game: Game?, settings: Settings, onCell: (Int) -> Unit, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    val measurer = rememberTextMeasurer()
    val spec = BoardSpec.of(game?.size ?: settings.boardSize) ?: BoardSpec.Nine
    val large = settings.numberSize == NumberSize.Large
    val digitPx = if (spec.size == 6) (if (large) 88 else 100) else (if (large) 58 else 66)
    val style = s.text(digitPx, lineHeight = 1f)
    val digits = remember(style, spec) { (1..spec.size).map { measurer.measure(it.toString(), style) } }
    val tap by rememberUpdatedState(onCell)
    val label = stringResource(R.string.board)

    Canvas(
        modifier
            .semantics { contentDescription = label }
            .pointerInput(spec, s) {
                val geometry = BoardGeometry(size.width.toFloat(), spec, s.dp(1).toPx())
                detectTapGestures { tap(geometry.cellAt(it)) }
            },
    ) {
        val px = s.dp(1).toPx()
        val geometry = BoardGeometry(size.width, spec, px)
        drawRoundRect(Palette.Ink, cornerRadius = CornerRadius(22f * px))

        val selected = game?.selected ?: Game.NONE
        val selectedValue = if (game != null && selected >= 0) game.values[selected] else 0

        for ((b, box) in geometry.boxes.withIndex()) {
            val rounded = Path().apply { addRoundRect(RoundRect(box, CornerRadius(8f * px))) }
            clipPath(rounded) {
                drawRect(Palette.ThinLine, box.topLeft, box.size)
                for (i in 0 until spec.cells) {
                    if (spec.boxOf[i] != b) continue
                    val cell = geometry.cells[i]
                    val value = game?.values?.get(i) ?: 0
                    val mistake = game != null && settings.showMistakes && game.isMistake(i)

                    // PRD 5.2: later states win.
                    var fill = if (game?.given?.get(i) == true) Palette.Given else Palette.White
                    if (settings.guide && selected >= 0 && spec.sees(selected, i)) fill = Palette.Guide
                    if (value != 0 && value == selectedValue) fill = Palette.Strong
                    if (i == selected) fill = Palette.Strong
                    if (mistake) fill = Palette.White
                    drawRect(fill, cell.topLeft, cell.size)

                    if (value != 0) {
                        val digit = digits[value - 1]
                        drawText(
                            digit,
                            topLeft = Offset(
                                cell.center.x - digit.size.width / 2f,
                                cell.center.y - digit.size.height / 2f,
                            ),
                        )
                    }
                    if (mistake) {
                        // PRD 5.4: a diagonal line across the digit and a dashed frame. No red.
                        clipRect(cell.left, cell.top, cell.right, cell.bottom) {
                            drawLine(Palette.Ink, cell.bottomLeft, cell.topRight, strokeWidth = cell.width * 0.08f)
                        }
                        val inset = (9f + 2.5f) * px
                        drawRect(
                            Palette.Ink,
                            topLeft = cell.topLeft + Offset(inset, inset),
                            size = Size(cell.width - 2 * inset, cell.height - 2 * inset),
                            style = Stroke(5f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(13f * px, 9f * px))),
                        )
                    }
                    if (i == selected) {
                        val inset = 3f * px
                        drawRect(
                            Palette.Ink,
                            topLeft = cell.topLeft + Offset(inset, inset),
                            size = Size(cell.width - 2 * inset, cell.height - 2 * inset),
                            style = Stroke(6f * px),
                        )
                    }
                }
            }
        }
    }
}
