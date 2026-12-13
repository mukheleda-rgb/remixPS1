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
 @Test fun onlyKnownReadingsDetermineLatestHour(){
    val tank=DailyTable(listOf(
        WebTankMath.Row("00:00",mapOf("B1" to 270.25)),
        WebTankMath.Row("02:00",mapOf("unknown" to 35.0))
    ),mapOf("B1" to 0.0,"EXTRA" to 76000.0))
    val flow=FlowDay(emptyList(),emptyList(),"")
    val r=buildBocReport(tank,flow)
    assertEquals("00:00",r.hour)
    assertEquals(1,r.tanks.count{it.name=="B1"})
    assertTrue(r.tanks.any{it.name=="EXTRA"})
    val table=bocExport(java.time.LocalDate.of(2026,1,1),r).tables.first{it.title=="Tank Inventory"}
    assertEquals("Level (cm)",table.headers[1])
    assertEquals("270.25",table.rows.first()[1])
 }
 @Test fun emptyDayDoesNotClaimAReadingHour(){
    val tank=DailyTable(listOf(WebTankMath.Row("00:00",mapOf("B1" to null))),emptyMap())
    val r=buildBocReport(tank,FlowDay(emptyList(),emptyList(),""))
    assertEquals("—",r.hour)
    assertTrue(r.tanks.all{it.level==null})
 }
}
