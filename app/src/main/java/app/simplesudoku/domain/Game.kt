package app.simplesudoku.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the headline shows: the title, one of the three encouragement lines, or the Help me line. */
@Serializable
enum class Headline { Title, Try1, Try2, Try3, Help }

/** One change of hers: [cell] held [previous] (0 for empty) before it. */
@Serializable
data class Move(val cell: Int, val previous: Int)

/**
 * The whole saved state of the puzzle in progress (PRD 11). Immutable: every action returns the
 * new game, or the same instance when the action does nothing.
 */
@Serializable
data class Game(
    val size: Int,
    val level: Level,
    val solution: List<Int>,
    val given: List<Boolean>,
    val values: List<Int>,
    val history: List<Move> = emptyList(),
    val selected: Int = NONE,
    val headline: Headline = Headline.Title,
    /** Mistakes so far, used only to rotate the encouragement lines. Never shown. */
    val tries: Int = 0,
) {
    val finished: Boolean get() = values == solution

    /** A number of hers that differs from the solution. */
    fun isMistake(cell: Int): Boolean = !given[cell] && values[cell] != 0 && values[cell] != solution[cell]

    val hasMistake: Boolean get() = values.indices.any(::isMistake)

    /** True once [digit] is correctly placed in every row. */
    fun isComplete(digit: Int): Boolean =
        values.indices.count { values[it] == digit && solution[it] == digit } == size

    fun select(cell: Int): Game =
        if (cell == selected || cell !in values.indices) this else copy(selected = cell)

    fun place(digit: Int): Game {
        if (selected !in values.indices || given[selected] || digit !in 1..size) return this
        if (values[selected] == digit) return this
        val wrong = digit != solution[selected]
        return write(selected, digit).copy(
            headline = if (wrong) TRIES[tries % TRIES.size] else Headline.Title,
            tries = if (wrong) tries + 1 else tries,
        )
    }

    fun erase(): Game {
        if (selected !in values.indices || given[selected] || values[selected] == 0) return this
        return write(selected, 0).copy(headline = Headline.Title)
    }

    fun undo(): Game {
        val last = history.lastOrNull() ?: return this
        return copy(
            values = values.toMutableList().also { it[last.cell] = last.previous },
            history = history.dropLast(1),
            selected = last.cell,
            headline = Headline.Title,
        )
    }

    /** Fills one square with its correct number and selects it (PRD 5.5). */
    fun help(): Game {
        val target = helpTarget()
        if (target < 0) return this
        return write(target, solution[target]).copy(selected = target, headline = Headline.Help)
    }

    private fun helpTarget(): Int {
        val hasSelection = selected in values.indices
        if (hasSelection && !given[selected] && values[selected] != solution[selected]) return selected
        values.indices.firstOrNull(::isMistake)?.let { return it }
        val empty = values.indices.filter { values[it] == 0 }
        if (empty.isEmpty()) return NONE
        val spec = BoardSpec.of(size)
        if (hasSelection && spec != null) {
            empty.firstOrNull { spec.boxOf[it] == spec.boxOf[selected] }?.let { return it }
            empty.firstOrNull { spec.rowOf[it] == spec.rowOf[selected] }?.let { return it }
        }
        return empty.first()
    }

    private fun write(cell: Int, value: Int): Game = copy(
        values = values.toMutableList().also { it[cell] = value },
        history = history + Move(cell, values[cell]),
    )

    companion object {
        const val NONE = -1
        private val TRIES = listOf(Headline.Try1, Headline.Try2, Headline.Try3)

        fun start(puzzle: Puzzle): Game = Game(
            size = puzzle.spec.size,
            level = puzzle.level,
            solution = puzzle.solution.toList(),
            given = puzzle.given.toList(),
            values = List(puzzle.spec.cells) { if (puzzle.given[it]) puzzle.solution[it] else 0 },
        )
    }
}

/** Saves and restores a [Game] as JSON. A save that is damaged in any way reads as null. */
object GameCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(game: Game): String = json.encodeToString(Game.serializer(), game)

    fun decode(text: String): Game? = try {
        json.decodeFromString(Game.serializer(), text).takeIf(::valid)
    } catch (_: Exception) {
        null
    }

    private fun valid(game: Game): Boolean {
        val spec = BoardSpec.of(game.size) ?: return false
        val cells = 0 until spec.cells
        if (game.solution.size != spec.cells || game.given.size != spec.cells || game.values.size != spec.cells) return false
        if (!Solver.isSolution(spec, game.solution.toIntArray())) return false
        if (game.values.any { it !in 0..spec.size }) return false
        if (cells.any { game.given[it] && game.values[it] != game.solution[it] }) return false
        if (game.selected != Game.NONE && game.selected !in cells) return false
        if (game.tries < 0) return false
        return game.history.all { it.cell in cells && !game.given[it.cell] && it.previous in 0..spec.size }
    }
}
