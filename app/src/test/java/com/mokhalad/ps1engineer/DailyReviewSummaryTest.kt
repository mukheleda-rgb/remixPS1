package com.mokhalad.ps1engineer
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate
class DailyReviewSummaryTest {
    @Test fun finiteCoverageExcludesInvalid() {
        val summary=dailyReviewSummary(LocalDate.of(2027,1,1),listOf("tank" to readingCoverage(listOf(1.0,Double.NaN,null,2.0))),false)
        assertTrue(summary.contains("2/4 (50%)"))
        assertTrue(summary.contains("Missing 1"))
        assertTrue(summary.contains("Non-finite 1"))
    }
    @Test fun emptyGroupDoesNotDivideByZero(){
        assertTrue(dailyReviewSummary(LocalDate.of(2027,1,1),listOf("pump" to readingCoverage(emptyList())),false).contains("0/0 (—)"))
    }
}
