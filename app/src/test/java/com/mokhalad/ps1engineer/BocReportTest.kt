package com.mokhalad.ps1engineer
import org.junit.Assert.*
import org.junit.Test
class BocReportTest {
 @Test fun latestEnteredZeroIsNotPreviousStock(){
    val tank=DailyTable(listOf(WebTankMath.Row("00:00",mapOf("B1" to 100.0)),WebTankMath.Row("02:00",mapOf("B1" to 0.0))),emptyMap())
    val flow=FlowDay(listOf(WebFlowMath.Row("02:00",mapOf("WQ" to 5.0))),listOf(WebFlowMath.Row("02:00",mapOf("FAW" to 7.0))),"")
    val r=buildBocReport(tank,flow)
    assertEquals("02:00",r.hour)
    assertEquals(-600.0,r.tanks.first().stock!!,0.0)
    assertEquals(0.0,r.summary[2],0.0)
    assertEquals(5.0,r.summary[0],0.0)
    assertEquals(7.0,r.summary[1],0.0)
 }
}
