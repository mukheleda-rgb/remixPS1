package com.mokhalad.ps1engineer
import org.junit.Assert.assertEquals
import org.junit.Test
class GuideSearchTest {
    @Test fun normalizesArabicAndLatin(){
        assertEquals("اختبار pump",normalizeGuideText("إِخْتِبَار   PUMP"))
    }
    @Test fun ignoresTatweel(){assertEquals("نص",normalizeGuideText("نـص"))}
}
