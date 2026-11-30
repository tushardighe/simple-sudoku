package app.simplesudoku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {

    private val id = "1AbCdEfGhIjKlMnOpQrStUvWxYz0123456789-_abcde"

    @Test
    fun noSheetGivesTheDefaults() {
        val report = SheetSettings.parse(null)
        assertEquals(Settings(), report.settings)
        assertFalse(report.recognised)
        assertTrue(report.lines.none { it.fromSheet })
        assertEquals(SettingKey.entries, report.lines.map { it.key })
    }

    @Test
    fun readsEverySetting() {
        val csv = """
            "setting","value"
            "board_size","6"
            "level","harder"
            "show_mistakes","no"
            "help_button","no"
            "guide","no"
            "number_size","extra_large"
            "colour","plum"
            "sounds","no"
        """.trimIndent()
        val report = SheetSettings.parse(csv)
        assertEquals(
            Settings(6, Level.Harder, false, false, false, NumberSize.ExtraLarge, Accent.Plum, false),
            report.settings,
        )
        assertTrue(report.recognised)
        assertTrue(report.lines.all { it.fromSheet && it.rejected == null })
    }

    @Test
    fun parsingIsForgiving() {
        val csv = "Setting,Value\r\n  Board_Size , 6 \r\nLEVEL,Medium\r\nshow mistakes,FALSE\r\n" +
            "help-button,Off\r\nguide,0\r\nnumber_size,Extra Large\r\ncolor,LAVENDER\r\nsounds,TRUE\r\n" +
            "something_else,42\r\n,\r\n"
        assertEquals(
            Settings(6, Level.Medium, false, false, false, NumberSize.ExtraLarge, Accent.Lavender, true),
            SheetSettings.parse(csv).settings,
        )
    }

    @Test
    fun anInvalidValueFallsBackAndIsReported() {
        val report = SheetSettings.parse("setting,value\nboard_size,7\nlevel,harder\nguide,\n")
        assertEquals(Settings(level = Level.Harder), report.settings)
        val size = report.lines.first { it.key == SettingKey.BoardSize }
        assertEquals(SettingLine(SettingKey.BoardSize, "9", fromSheet = false, rejected = "7"), size)
        assertEquals("", report.lines.first { it.key == SettingKey.Guide }.rejected)
        assertTrue(report.lines.first { it.key == SettingKey.Level }.fromSheet)
        assertNull(report.lines.first { it.key == SettingKey.Sounds }.rejected)
    }

    @Test
    fun aTabWithNoSettingsIsNotRecognised() {
        assertFalse(SheetSettings.parse("Type,Label,Link\nApp,,WhatsApp\n").recognised)
    }

    @Test
    fun findsTheSheetIdInAnyLink() {
        val expected = "https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv&sheet=Sudoku&headers=1"
        for (link in listOf(
            "https://docs.google.com/spreadsheets/d/$id/edit?usp=sharing",
            "https://docs.google.com/spreadsheets/d/$id/edit#gid=123",
            "docs.google.com/spreadsheets/d/$id",
            "https://docs.google.com/spreadsheets/u/0/d/$id/htmlview",
            "  https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv&sheet=Sudoku ",
            id,
        )) assertEquals(link, expected, SheetSettings.fetchUrl(link))
    }

    @Test
    fun rejectsWhatIsNotASheetLink() {
        for (link in listOf("", "hello", "https://example.com/sheet", "https://docs.google.com/spreadsheets/d/e/2PACX-1vQ/pubhtml")) {
            assertNull(link, SheetSettings.fetchUrl(link))
        }
    }

    @Test
    fun csvHandlesQuotes() {
        assertEquals(
            listOf(listOf("a", "b,c", "d\"e"), listOf("f", "")),
            SheetSettings.parseCsv(Char(0xFEFF) + "a,\"b,c\",\"d\"\"e\"\nf,"),
        )
    }
}
