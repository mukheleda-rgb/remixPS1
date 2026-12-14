package com.mokhalad.ps1engineer

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfNotePagesTest {
    private val fits: (String, Int) -> Int = { line, start -> line.length - start }

    @Test fun keepsAllNotesInOrderOnA4AndA3() {
        val rows = (1..35).map { "ملاحظة $it" } + "END OF SYNTHETIC NOTES"
        for (capacity in listOf(21, 32)) {
            val pages = pdfNotePages(rows.joinToString("\n"), capacity, fits)
            assertEquals(listOf(capacity, rows.size - capacity), pages.map { it.size })
            assertEquals(rows, pages.flatten())
        }
    }

    @Test fun exactBoundaryDoesNotCreateAnotherPage() {
        for (capacity in listOf(21, 32)) {
            val rows = List(capacity) { "Note $it" }
            assertEquals(listOf(rows), pdfNotePages(rows.joinToString("\n"), capacity, fits))
        }
    }

    @Test fun handlesEmptyNotesAndKeepsBlankLines() {
        assertEquals(listOf(emptyList<String>()), pdfNotePages("", 21, fits))
        assertEquals(listOf("one", "", "two", ""), pdfNotePages("one\r\n\r\ntwo\n", 21, fits).flatten())
    }

    @Test fun wrappingSpillsAcrossPagesWithoutClippingOrSplittingSurrogates() {
        val text = "abc defghij🎧k"
        val pages = pdfNotePages(text, 2) { _, _ -> 4 }
        assertEquals(listOf(listOf("abc ", "defg"), listOf("hij", "🎧k")), pages)
        assertEquals(text, pages.flatten().joinToString(""))
        assertEquals(listOf("🎧", "a"), pdfNotePages("🎧a", 2) { _, _ -> 1 }.flatten())
    }
}
