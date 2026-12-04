package io.github.payne10.mypolar.ui.insights

import io.github.payne10.mypolar.data.MoodEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression tests for [buildCsv] field quoting (notes with commas/quotes). */
class ExportTest {

    private fun row(note: String): String =
        buildCsv(
            listOf(MoodEntry(date = 0, mood = 1, energy = 3, anxiety = 1, irritability = 1, sleepHours = 7.5f, note = note))
        ).trim().lines()[1]

    @Test
    fun noteWithCommaDoesNotSplitColumns() {
        val r = row("a, b, c")
        val noteQuoted = "\"'a, b, c\""
        assertTrue("note must be quoted: $r", r.endsWith(noteQuoted))
        // 6 commas before the quoted note => exactly 7 columns; the note's commas add none.
        assertEquals(6, r.removeSuffix(noteQuoted).count { it == ',' })
    }

    @Test
    fun noteWithDoubleQuoteIsDoubled() {
        assertTrue(row("say \"hi\"").endsWith("\"'say \"\"hi\"\"\""))
    }
}