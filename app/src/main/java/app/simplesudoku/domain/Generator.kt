package app.simplesudoku.domain

import kotlin.random.Random

class Puzzle(val spec: BoardSpec, val level: Level, val solution: IntArray, val given: BooleanArray)

/** Makes puzzles on the device (PRD 6). Call off the main thread. */
object Generator {

    /** How many numbers a puzzle of this size and level starts with. */
    fun givenRange(size: Int, level: Level): IntRange = when (size) {
        6 -> when (level) {
            Level.Gentle -> 20..22
            Level.Medium -> 16..18
            Level.Harder -> 12..14
        }
        else -> when (level) {
            Level.Gentle -> 42..46
            Level.Medium -> 34..38
            Level.Harder -> 28..32
        }
    }

    fun generate(spec: BoardSpec, level: Level, random: Random = Random.Default): Puzzle {
        while (true) {
            val solution = Solver.randomSolution(spec, random)
            val given = dig(spec, level, solution, random)
            if (given != null) return Puzzle(spec, level, solution, given)
        }
    }

    /**
     * Removes numbers one at a time in random order, keeping a removal only while the puzzle still
     * meets the level's rule, until a count inside the level's range is reached. Null when this
     * grid cannot be dug that far.
     */
    private fun dig(spec: BoardSpec, level: Level, solution: IntArray, random: Random): BooleanArray? {
        val range = givenRange(spec.size, level)
        val target = random.nextInt(range.first, range.last + 1)
        val puzzle = solution.copyOf()
        var count = spec.cells
        for (cell in (0 until spec.cells).shuffled(random)) {
            if (count == target) break
            puzzle[cell] = 0
            val ok = when (level) {
                Level.Harder -> Solver.countSolutions(spec, puzzle) == 1
                else -> Solver.solvableBySingles(spec, puzzle)
            }
            if (ok) count-- else puzzle[cell] = solution[cell]
        }
        return if (count in range) BooleanArray(spec.cells) { puzzle[it] != 0 } else null
    }
}
