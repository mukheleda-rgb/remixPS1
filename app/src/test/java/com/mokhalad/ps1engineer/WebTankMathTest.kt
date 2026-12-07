package com.mokhalad.ps1engineer
import org.junit.Assert.*
import org.junit.Test
class WebTankMathTest {
    @Test fun emptyAndZero() {
        val rows=listOf(WebTankMath.Row("00:00",emptyMap()),WebTankMath.Row("02:00",mapOf("B1" to 0.0)))
        assertTrue(WebTankMath.compute(rows).all{it.m3.all{v->v==null}})
    }
    @Test fun exactLegacyParity(){
        val a=WebTankMath.Row("00:00",mapOf("B1" to 1000.0,"B2" to 0.0))
        val b=WebTankMath.Row("02:00",mapOf("B1" to 990.0,"B2" to 0.0,"EXAMPLE" to 500.0))
        val r=WebTankMath.compute(listOf(a,b),listOf("EXAMPLE"),76000.0).last()
        assertEquals(-10.0,r.diffs["B1"]!!,0.0)
        assertNull(r.diffs["EXAMPLE"])
        assertEquals(62270.0,r.m3[0]!!,0.0)
        assertEquals(80000.0,r.m3[1]!!,0.0)
        assertEquals(-17730.0,r.m3[2]!!,0.0)
        assertEquals(527730.0,r.m3[3]!!,0.0)
        assertEquals(62270.0*6.2898,r.barrels[0]!!,0.000001)
    }
}
