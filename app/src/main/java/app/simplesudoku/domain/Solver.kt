package app.simplesudoku.domain

import kotlin.random.Random

/** A working grid with the digits used in each row, column and box kept as bit masks. 0 is empty. */
private class Grid(val spec: BoardSpec, source: IntArray) {
    val cells = IntArray(spec.cells)
    private val rows = IntArray(spec.size)
    private val cols = IntArray(spec.size)
    private val boxes = IntArray(spec.size)

    /** False when the source repeats a digit in a row, column or box, or holds a digit out of range. */
    var consistent = true
        private set

    init {
        for (i in 0 until spec.cells) {
            val d = source[i]
            if (d == 0) continue
            if (d !in 1..spec.size || candidates(i) and (1 shl (d - 1)) == 0) consistent = false else set(i, d)
        }
    }

    fun candidates(i: Int): Int =
        spec.allDigits and (rows[spec.rowOf[i]] or cols[spec.colOf[i]] or boxes[spec.boxOf[i]]).inv()

    fun set(i: Int, d: Int) {
        val bit = 1 shl (d - 1)
        cells[i] = d
        rows[spec.rowOf[i]] = rows[spec.rowOf[i]] or bit
        cols[spec.colOf[i]] = cols[spec.colOf[i]] or bit
        boxes[spec.boxOf[i]] = boxes[spec.boxOf[i]] or bit
    }

    fun clear(i: Int) {
        val mask = (1 shl (cells[i] - 1)).inv()
        cells[i] = 0
        rows[spec.rowOf[i]] = rows[spec.rowOf[i]] and mask
        cols[spec.colOf[i]] = cols[spec.colOf[i]] and mask
        boxes[spec.boxOf[i]] = boxes[spec.boxOf[i]] and mask
    }

    /** The empty cell with the fewest candidates, or -1 when the grid is full. */
    fun tightestEmpty(): Int {
        var best = -1
        var bestCount = Int.MAX_VALUE
        for (i in 0 until spec.cells) {
            if (cells[i] != 0) continue
            val count = Integer.bitCount(candidates(i))
            if (count < bestCount) {
                best = i
                bestCount = count
                if (count <= 1) break
            }
        }
        return best
    }
}

object Solver {

    /** The number of solutions of [puzzle] (0 is an empty cell), counting no further than [limit]. */
    fun countSolutions(spec: BoardSpec, puzzle: IntArray, limit: Int = 2): Int {
        val grid = Grid(spec, puzzle)
        return if (grid.consistent) count(grid, limit) else 0
    }

    private fun count(grid: Grid, limit: Int): Int {
        val cell = grid.tightestEmpty()
        if (cell < 0) return 1
        var left = grid.candidates(cell)
        var total = 0
        while (left != 0 && total < limit) {
            val bit = left and -left
            left = left xor bit
            grid.set(cell, Integer.numberOfTrailingZeros(bit) + 1)
            total += count(grid, limit - total)
            grid.clear(cell)
        }
        return total
    }

    /**
     * True when the puzzle can be finished using only "this is the one number that fits here"
     * and "this is the one place this number fits". Such a puzzle always has exactly one solution.
     */
    fun solvableBySingles(spec: BoardSpec, puzzle: IntArray): Boolean {
        val grid = Grid(spec, puzzle)
        if (!grid.consistent) return false
        var empty = grid.cells.count { it == 0 }
        var progress = true
        while (empty > 0 && progress) {
            progress = false
            // The one number that fits here.
            for (i in 0 until spec.cells) {
                if (grid.cells[i] != 0) continue
                val candidates = grid.candidates(i)
                if (candidates == 0) return false
                if (candidates and (candidates - 1) == 0) {
                    grid.set(i, Integer.numberOfTrailingZeros(candidates) + 1)
                    empty--
                    progress = true
                }
            }
            // The one place this number fits.
            for (unit in spec.units) {
                for (d in 1..spec.size) {
                    val bit = 1 shl (d - 1)
                    var place = -1
                    var places = 0
                    var present = false
                    for (i in unit) {
                        if (grid.cells[i] == d) {
                            present = true
                            break
                        }
                        if (grid.cells[i] == 0 && grid.candidates(i) and bit != 0) {
                            place = i
                            places++
                        }
                    }
                    if (present) continue
                    if (places == 0) return false
                    if (places == 1) {
                        grid.set(place, d)
                        empty--
                        progress = true
                    }
                }
            }
        }
        return empty == 0
    }

    /** A random complete grid, built by backtracking. */
    fun randomSolution(spec: BoardSpec, random: Random): IntArray {
        val grid = Grid(spec, IntArray(spec.cells))
        check(fill(grid, random))
        return grid.cells.copyOf()
    }

    private fun fill(grid: Grid, random: Random): Boolean {
        val cell = grid.tightestEmpty()
        if (cell < 0) return true
        val candidates = grid.candidates(cell)
        val digits = (1..grid.spec.size).filter { candidates and (1 shl (it - 1)) != 0 }.shuffled(random)
        for (d in digits) {
            grid.set(cell, d)
            if (fill(grid, random)) return true
            grid.clear(cell)
        }
        return false
    }

    /** True when [grid] is completely filled and breaks no rule. */
    fun isSolution(spec: BoardSpec, grid: IntArray): Boolean =
        grid.size == spec.cells && grid.none { it == 0 } && Grid(spec, grid).consistent
}
