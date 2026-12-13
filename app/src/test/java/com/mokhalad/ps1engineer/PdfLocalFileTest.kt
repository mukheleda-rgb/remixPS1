package com.mokhalad.ps1engineer

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PdfLocalFileTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun invalidReplacementPreservesPreviousFile() {
        val file = temp.newFile("guide.pdf").apply { writeText("previous") }
        val result = runCatching {
            installLocalPdf(file, { "invalid".byteInputStream() }) { error("invalid PDF") }
        }
        assertTrue(result.isFailure)
        assertEquals("previous", file.readText())
        assertEquals(listOf("guide.pdf"), temp.root.list()?.toList())
    }

    @Test fun validatedReplacementBecomesTheOnlyFile() {
        val file = temp.newFile("guide.pdf").apply { writeText("previous") }
        installLocalPdf(file, { "%PDF-test".byteInputStream() }) { assertEquals("%PDF-test", it.readText()) }
        assertEquals("%PDF-test", file.readText())
        assertEquals(listOf("guide.pdf"), temp.root.list()?.toList())
    }

    @Test fun pageJumpSupportsUserDigitsAndBounds() {
        assertEquals(1, pdfPageFromInput("٢",4))
        assertEquals(2, pdfPageFromInput(" ۳ ",4))
        assertEquals(3, pdfPageFromInput("4",4))
        assertNull(pdfPageFromInput("٥",4))
        assertNull(pdfPageFromInput("0",4))
        assertNull(pdfPageFromInput("1",0))
    }
}
