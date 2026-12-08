package com.mokhalad.ps1engineer
import org.junit.Test
import org.junit.Assert.assertEquals
class ReadingCoverageTest {
    @Test fun countsMissingAndZeroSeparately(){
        assertEquals(ReadingCoverage(3,1,1),readingCoverage(listOf(null,0.0,12.0,Double.NaN)))
    }
    @Test fun emptyInput(){assertEquals(ReadingCoverage(0,0,0),readingCoverage(emptyList()))}
}
