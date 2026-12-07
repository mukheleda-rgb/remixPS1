package com.mokhalad.ps1engineer
import org.junit.Assert.*
import org.junit.Test
class DashboardSnapshotTest {
 @Test fun latestNonemptyAndNoInventedFlow(){
    val tank=DailyTable(listOf(WebTankMath.Row("00:00",mapOf("B1" to 1000.0)),WebTankMath.Row("02:00",mapOf("B1" to 1010.0)),WebTankMath.Row("04:00",emptyMap())),emptyMap())
    val result=dashboardSnapshot(tank,FlowDay(WebFlowMath.empty(),WebFlowMath.empty(),""))
    assertEquals("02:00",result.latest?.row?.hour)
    assertEquals(10.0,result.latest?.diffs?.get("B1")!!,0.0)
    assertNull(result.received)
    assertNull(result.pumped)
    assertEquals(10,result.tanks.size)
 }
}
