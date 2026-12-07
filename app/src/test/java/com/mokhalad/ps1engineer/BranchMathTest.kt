package com.mokhalad.ps1engineer
import org.junit.Assert.*
import org.junit.Test
class BranchMathTest {
 @Test fun legacyIntervalAndUnits(){
    val tank=DailyTable(listOf(WebTankMath.Row("00:00",mapOf("B1" to 1000.0))),emptyMap())
    val flow=FlowDay(listOf(WebFlowMath.Row("02:00",mapOf("WQ" to 12.0)),WebFlowMath.Row("04:00",emptyMap())),listOf(WebFlowMath.Row("02:00",mapOf("FAW" to 5.0,"STRATIGIC PIPE" to 3.0,"TRANS" to 99.0)),WebFlowMath.Row("04:00",emptyMap())),"")
    val auto=BranchMath.auto(tank,flow)
    assertEquals(12.0,auto.receive!!,0.0)
    assertEquals(8.0,auto.pump!!,0.0)
    val total=BranchMath.totals(listOf(BranchEntry("EXAMPLE",10.0,2.0,3.0,4.0)))
    assertEquals(2*6.2898,total[1],0.000001)
 }
}
