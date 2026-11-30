package app.simplesudoku.domain

/**
 * The shape of a board. Cells are numbered row by row from the top left.
 * 9 x 9 has nine 3 x 3 boxes; 6 x 6 has six boxes, each 3 wide and 2 tall, 2 across and 3 down.
 */
class BoardSpec private constructor(val size: Int, val boxWidth: Int, val boxHeight: Int) {
    val cells: Int = size * size
    val boxesAcross: Int = size / boxWidth
    val boxesDown: Int = size / boxHeight

    /** Bit `d - 1` set for every digit `d` of this board. */
    val allDigits: Int = (1 shl size) - 1

    val rowOf: IntArray = IntArray(cells) { it / size }
    val colOf: IntArray = IntArray(cells) { it % size }
    val boxOf: IntArray = IntArray(cells) { (rowOf[it] / boxHeight) * boxesAcross + colOf[it] / boxWidth }

    /** Every row, column and box, as lists of cells. */
    val units: List<IntArray> = buildList<IntArray> {
        val size = this@BoardSpec.size
        for (r in 0 until size) add(IntArray(size) { r * size + it })
        for (c in 0 until size) add(IntArray(size) { it * size + c })
        for (b in 0 until size) add((0 until cells).filter { boxOf[it] == b }.toIntArray())
    }

    /** True when the two cells share a row, a column or a box (a cell sees itself). */
    fun sees(a: Int, b: Int): Boolean =
        rowOf[a] == rowOf[b] || colOf[a] == colOf[b] || boxOf[a] == boxOf[b]

    companion object {
        val Nine = BoardSpec(size = 9, boxWidth = 3, boxHeight = 3)
        val Six = BoardSpec(size = 6, boxWidth = 3, boxHeight = 2)

        fun of(size: Int): BoardSpec? = when (size) {
            9 -> Nine
            6 -> Six
            else -> null
        }
    }
}
