package com.mokhalad.ps1engineer
import org.junit.Assert.*
import org.junit.Test
class WebTankMathTest {
    @Test fun missingReadingsAreExcludedAndExplicitZeroCounts() {
        val rows=listOf(
            WebTankMath.Row("00:00",mapOf("B1" to null)),
            WebTankMath.Row("02:00",mapOf("B1" to 0.0)),
            WebTankMath.Row("04:00",mapOf("B2" to 1500.0)),
            WebTankMath.Row("06:00",emptyMap())
        )
        val results=WebTankMath.compute(rows,listOf("UNREAD_EXTRA"))
        assertEquals(listOf(null,10000.0,10000.0,null),results.map{it.m3[1]})
        assertEquals(listOf(null,10000.0,null,null),results[1].m3)
        assertEquals(10000.0*WebTankMath.M3_TO_BARREL,results[2].barrels[1]!!,0.000001)
    }
    @Test fun countsOnlyTanksEnteredInTheCurrentRow() {
        val a=WebTankMath.Row("00:00",mapOf("B1" to 1000.0,"B2" to 0.0))
        val b=WebTankMath.Row("02:00",mapOf("B1" to 990.0,"B2" to 0.0,"EXAMPLE" to 500.0))
        val r=WebTankMath.compute(listOf(a,b),listOf("EXAMPLE"),76000.0).last()
        assertEquals(-10.0,r.diffs["B1"]!!,0.0)
        assertNull(r.diffs["EXAMPLE"])
        assertEquals(62270.0,r.m3[0]!!,0.0)
        assertEquals(30000.0,r.m3[1]!!,0.0)
        assertEquals(32270.0,r.m3[2]!!,0.0)
        assertEquals(527730.0,r.m3[3]!!,0.0)
        assertEquals(62270.0*6.2898,r.barrels[0]!!,0.000001)
    }
}
