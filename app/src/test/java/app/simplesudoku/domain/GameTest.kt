package app.simplesudoku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameTest {

    private val game = Game.start(Generator.generate(BoardSpec.Nine, Level.Gentle, Random(1)))
    private val empties = game.values.indices.filter { game.values[it] == 0 }
    private val givenCell = game.given.indexOf(true)

    private fun wrongFor(cell: Int) = game.solution[cell] % 9 + 1

    @Test
    fun numberKeysNeedASelectedSquareOfHers() {
        assertSame(game, game.place(5))
        val onGiven = game.select(givenCell)
        assertSame(onGiven, onGiven.place(wrongFor(givenCell)))
        assertSame(onGiven, onGiven.erase())
    }

    @Test
    fun placingReplacesAndCanBeErased() {
        val cell = empties[0]
        val placed = game.select(cell).place(game.solution[cell])
        assertEquals(game.solution[cell], placed.values[cell])
        assertFalse(placed.isMistake(cell))
        val replaced = placed.place(wrongFor(cell))
        assertEquals(wrongFor(cell), replaced.values[cell])
        assertTrue(replaced.isMistake(cell))
        assertEquals(0, replaced.erase().values[cell])
    }

    @Test
    fun mistakesRotateTheEncouragementAndClear() {
        val (a, b, c) = empties
        var g = game.select(a).place(wrongFor(a))
        assertEquals(Headline.Try1, g.headline)
        g = g.select(b).place(wrongFor(b))
        assertEquals(Headline.Try2, g.headline)
        g = g.select(c).place(wrongFor(c))
        assertEquals(Headline.Try3, g.headline)
        assertTrue(g.hasMistake)
        // Selecting another square leaves the line; a correct number clears it.
        assertEquals(Headline.Try3, g.select(a).headline)
        assertEquals(Headline.Title, g.select(a).place(game.solution[a]).headline)
        assertEquals(Headline.Title, g.erase().headline)
        assertEquals(Headline.Title, g.undo().headline)
        // The crossed-out squares stay until she changes them.
        assertTrue(g.select(a).place(game.solution[a]).isMistake(b))
    }

    @Test
    fun undoStepsBackThroughEverythingInOrder() {
        val (a, b, c) = empties
        var g = game.select(a).place(wrongFor(a))   // a number
        g = g.erase()                               // an erasure
        g = g.select(b).help()                      // a Help me fill
        g = g.select(c).place(game.solution[c])
        g = g.undo()
        assertEquals(c, g.selected)
        assertEquals(0, g.values[c])
        g = g.undo()
        assertEquals(b, g.selected)
        assertEquals(0, g.values[b])
        g = g.undo()
        assertEquals(a, g.selected)
        assertEquals(wrongFor(a), g.values[a])
        g = g.undo()
        assertEquals(game.values, g.values)
        assertSame(g, g.undo())
    }

    @Test
    fun helpFillsTheSelectedSquareFirst() {
        val cell = empties[5]
        val helped = game.select(cell).help()
        assertEquals(game.solution[cell], helped.values[cell])
        assertEquals(cell, helped.selected)
        assertEquals(Headline.Help, helped.headline)
        // A selected mistake is corrected in place.
        val fixed = game.select(cell).place(wrongFor(cell)).help()
        assertEquals(game.solution[cell], fixed.values[cell])
    }

    @Test
    fun helpThenPrefersTheFirstMistake() {
        val (a, b) = empties
        val g = game.select(b).place(wrongFor(b)).select(givenCell).help()
        assertEquals(b, g.selected)
        assertEquals(game.solution[b], g.values[b])
        assertEquals(0, g.values[a])
    }

    @Test
    fun helpThenPrefersTheSelectedBoxThenRow() {
        val spec = BoardSpec.Nine
        val g = game.select(givenCell).help()
        val box = empties.firstOrNull { spec.boxOf[it] == spec.boxOf[givenCell] }
        val row = empties.firstOrNull { spec.rowOf[it] == spec.rowOf[givenCell] }
        assertEquals(box ?: row ?: empties.first(), g.selected)
        // With nothing selected, the first empty square.
        assertEquals(empties.first(), game.help().selected)
    }

    @Test
    fun helpedNumbersAreHers() {
        val cell = empties[0]
        val g = game.select(cell).help()
        assertEquals(0, g.erase().values[cell])
    }

    @Test
    fun finishingAndNumberKeysFading() {
        var g = game
        assertFalse(g.finished)
        for (cell in empties) g = g.select(cell).place(game.solution[cell])
        assertTrue(g.finished)
        assertTrue((1..9).all(g::isComplete))
        assertSame(g, g.help())
        val digit = game.solution[empties[0]]
        assertFalse(game.isComplete(digit))
    }

    @Test
    fun savesAndRestores() {
        val (a, b) = empties
        val g = game.select(a).place(wrongFor(a)).select(b).help().select(a)
        assertEquals(g, GameCodec.decode(GameCodec.encode(g)))
    }

    @Test
    fun aDamagedSaveReadsAsNothing() {
        val text = GameCodec.encode(game)
        assertNotNull(GameCodec.decode(text))
        assertNull(GameCodec.decode(""))
        assertNull(GameCodec.decode("{"))
        assertNull(GameCodec.decode(text.dropLast(20)))
        assertNull(GameCodec.decode(GameCodec.encode(game.copy(size = 7))))
        assertNull(GameCodec.decode(GameCodec.encode(game.copy(selected = 81))))
        assertNull(GameCodec.decode(GameCodec.encode(game.copy(values = game.values.dropLast(1)))))
        assertNull(GameCodec.decode(GameCodec.encode(game.copy(solution = game.solution.map { 1 }))))
        assertNull(GameCodec.decode(GameCodec.encode(game.copy(history = listOf(Move(givenCell, 0))))))
    }
}
