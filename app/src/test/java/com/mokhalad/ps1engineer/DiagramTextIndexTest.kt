package com.mokhalad.ps1engineer

import org.junit.Assert.*
import org.junit.Test

class DiagramTextIndexTest {
    private fun hit(token: String, page: Int, x: Float = .1f) =
        DiagramHit(token, page, x, .2f, x + .03f, .23f)

    @Test fun numericNamesDoNotMatchInsideAnotherToken() {
        val wanted = hit("8", 2)
        val entries = listOf(hit("18", 1), hit("88", 1), hit("B8", 1), wanted)
        assertEquals(listOf(wanted), diagramMatches(entries, "٨"))
    }

    @Test fun collapsedAliasDoesNotEraseRepeatedDigitsFromLiteralIds() {
        val doubled = hit("FF2222", 4)
        val literal = hit("F22", 3)
        assertEquals(listOf(literal, doubled), diagramMatches(listOf(doubled, literal), "f22"))
        assertTrue(diagramMatches(listOf(literal), "F2").isEmpty())
        assertNull(doubledDiagramToken("11"))
    }

    @Test fun distinctLocationsRemainButPreferredPageComesFirst() {
        val other = hit("12", 1)
        val preferred = hit("12", 3, .2f)
        val next = hit("12", 3, .4f)
        assertEquals(listOf(preferred, next, other), diagramMatches(listOf(other, preferred, preferred, next), "12", 3))
    }

    @Test fun invalidFallbackAndPartialQueriesDoNotChooseAnUnrelatedLocation() {
        assertNull(diagramFallbackPage(0, 4))
        assertNull(diagramFallbackPage(5, 4))
        assertEquals(3, diagramFallbackPage(3, 4))
        assertNull(diagramQuery("12 13"))
        assertEquals("L_NW1", diagramQuery("l_nw١"))
    }
}
