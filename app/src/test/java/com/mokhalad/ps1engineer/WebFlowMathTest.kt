package com.mokhalad.ps1engineer
import org.junit.Assert.*
import org.junit.Test
class WebFlowMathTest {
    @Test fun cumulativeAndOverride(){
        val rows=listOf(WebFlowMath.Row("02:00",mapOf("A" to 12.0,"B" to 0.0)),WebFlowMath.Row("04:00",mapOf("A" to 8.0)))
        val result=WebFlowMath.compute(rows,listOf("A","B"),mapOf("B" to listOf(null,5.0)))
        assertNull(result.first().row.values["B"])
        assertEquals(20.0,result.last().accum["A"]!!,0.0)
        assertEquals(25.0,WebFlowMath.total(result,listOf("A","B")),0.0)
    }
    @Test fun noActivityIsNull(){
        val tank=DailyTable(WebTankMath.hours.map{WebTankMath.Row(it,emptyMap())},emptyMap())
        assertTrue(WebFlowMath.balance("WQ",WebFlowMath.empty(),WebFlowMath.empty(),tank).all{it==null})
    }
}
