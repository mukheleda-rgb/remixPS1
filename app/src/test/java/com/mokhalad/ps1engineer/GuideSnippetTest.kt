package com.mokhalad.ps1engineer

import org.junit.Assert.*
import org.junit.Test

class GuideSnippetTest {
    @Test fun arabicSearchInAnImportedGuideIgnoresAlefAndDiacritics() {
        val terms = guideQueryTerms("إِرْشَاد", aliases = false)
        assertNotNull(guideSnippet("مقدمة، ارشاد الاستعمال.", terms))
        assertNull(guideSnippet("English operating instructions.", terms))
    }

    @Test fun bundledEnglishGuideCanBeSearchedWithCommonArabicTerms() {
        val terms = guideQueryTerms("الصَّمامات", aliases = true)
        assertTrue("valve" in terms)
        assertNotNull(guideSnippet("The Valve Register lists reported states.", terms))
        assertFalse("valve" in guideQueryTerms("الصمامات", aliases = false))
    }

    @Test fun snippetContainsTheMatchButDoesNotReturnAWholeLargePage() {
        val text = "before ".repeat(40) + "stock" + " after".repeat(40)
        val snippet = checkNotNull(guideSnippet(text, listOf("stock")))
        assertTrue(snippet.startsWith("…") && snippet.endsWith("…"))
        assertTrue(snippet.contains("stock"))
        assertTrue(snippet.length <= 150)
    }

    @Test fun emptyAndUnmatchedSearchesHaveNoSnippets() {
        assertNull(guideSnippet("specification", guideQueryTerms(" ", aliases = true)))
        assertNull(guideSnippet("specification", guideQueryTerms("خزان", aliases = true)))
    }
}
