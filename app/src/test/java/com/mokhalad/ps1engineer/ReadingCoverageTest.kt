package com.mokhalad.ps1engineer
import org.junit.Test
import org.junit.Assert.assertEquals
class ReadingCoverageTest {
    @Test fun countsMissingAndZeroSeparately(){
        assertEquals(ReadingCoverage(3,1,1),readingCoverage(listOf(null,0.0,12.0,Double.NaN)))
    }
    @Test fun emptyInput(){assertEquals(ReadingCoverage(0,0,0),readingCoverage(emptyList()))}
    @Test fun listsIncompleteGroupsByHourAndExcludesCalculatedCell(){
        val tank=DailyTable(
            listOf(WebTankMath.Row("04:00", mapOf("B1" to 0.0,"B2" to Double.NaN))),
            mapOf("B1" to 0.0)
        )
        val flow=FlowDay(
            listOf(WebFlowMath.Row("02:00",WebFlowMath.receive.filterNot{it=="WQ"}.associateWith{0.0})),
            listOf(WebFlowMath.Row("02:00",mapOf("FAW" to 0.0,"STRATIGIC PIPE" to 0.0))),
            "WQ"
        )
        val review=reviewReadings(tank,flow)
        assertEquals(ReadingCoverage(7,0,0),review.coverage.toMap()["receive"])
        assertEquals(listOf(ReadingGap("pump","02:00",1,0),ReadingGap("tank","04:00",8,1)),review.gaps)
    }
}
