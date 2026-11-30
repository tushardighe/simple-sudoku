package app.simplesudoku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GeneratorTest {

    /** PRD 6: 500 puzzles per level and board size, each with one solution and the right number of givens. */
    private fun prove(spec: BoardSpec, level: Level) {
        val random = Random(spec.size * 100 + level.ordinal)
        val range = Generator.givenRange(spec.size, level)
        val counts = HashSet<Int>()
        repeat(500) {
            val puzzle = Generator.generate(spec, level, random)
            val grid = IntArray(spec.cells) { if (puzzle.given[it]) puzzle.solution[it] else 0 }
            val given = puzzle.given.count { it }
            counts += given
            assertTrue("$given givens outside $range", given in range)
            assertTrue(Solver.isSolution(spec, puzzle.solution))
            assertEquals(1, Solver.countSolutions(spec, grid))
            if (level != Level.Harder) assertTrue(Solver.solvableBySingles(spec, grid))
        }
        assertEquals("every count in the range should turn up", range.toSet(), counts)
    }

    @Test fun nineGentle() = prove(BoardSpec.Nine, Level.Gentle)
    @Test fun nineMedium() = prove(BoardSpec.Nine, Level.Medium)
    @Test fun nineHarder() = prove(BoardSpec.Nine, Level.Harder)
    @Test fun sixGentle() = prove(BoardSpec.Six, Level.Gentle)
    @Test fun sixMedium() = prove(BoardSpec.Six, Level.Medium)
    @Test fun sixHarder() = prove(BoardSpec.Six, Level.Harder)

    @Test
    fun sixBoardHasBoxesThreeWideAndTwoTall() {
        val spec = BoardSpec.Six
        assertEquals(listOf(0, 1, 2, 6, 7, 8), spec.units[12].toList())
        assertEquals(listOf(3, 4, 5, 9, 10, 11), spec.units[13].toList())
        assertEquals(listOf(27, 28, 29, 33, 34, 35), spec.units[17].toList())
    }

    @Test
    fun solverCountsSolutions() {
        val spec = BoardSpec.Nine
        val puzzle = "53..7....6..195....98....6.8...6...34..8.3..17...2...6.6....28....419..5....8..79"
            .map { if (it == '.') 0 else it - '0' }.toIntArray()
        assertEquals(1, Solver.countSolutions(spec, puzzle))
        assertTrue(Solver.solvableBySingles(spec, puzzle))
        assertEquals(2, Solver.countSolutions(spec, IntArray(81)))
        assertFalse(Solver.solvableBySingles(spec, IntArray(81)))
        // Two 5s in the first row.
        assertEquals(0, Solver.countSolutions(spec, puzzle.copyOf().also { it[2] = 5 }))
    }
}
