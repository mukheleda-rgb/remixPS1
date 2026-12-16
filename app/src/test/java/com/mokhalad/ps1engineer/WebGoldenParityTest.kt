package com.mokhalad.ps1engineer

import org.junit.Assert.*
import org.junit.Test

/**
 * Synthetic inputs run against web calculations.ts at 120c47664193fe359fd4a5127eb22153427cbc4a.
 * Native-specific assertions preserve the user's entered-tank requirement, not an operating reference.
 */
class WebGoldenParityTest {
    private val readings = listOf(
        WebTankMath.Row("00:00", mapOf("B1" to 2000.0, "B2" to 0.0, "K3" to null, "X1" to 300.0)),
        WebTankMath.Row("02:00", mapOf("B1" to 2020.0, "B2" to 0.0, "K3" to null, "X1" to 299.0)),
        WebTankMath.Row("04:00", mapOf("B1" to 0.0, "K3" to null)),
        WebTankMath.Row("06:00", emptyMap()),
    )
    private val extras = mapOf("X1" to 76_000.0)
    private val tank = DailyTable(readings, extras)
    private val incoming = listOf(
        WebFlowMath.Row("02:00", mapOf("N. RUMAILA" to 123.0, "WQ" to 999.0)),
        WebFlowMath.Row("04:00", mapOf("WQ" to 444.0, "LUHAIS" to 12.0)),
    )
    private val outgoing = listOf(
        WebFlowMath.Row("02:00", mapOf("TRANS" to 250.0, "FAW" to 20.0)),
        WebFlowMath.Row("04:00", mapOf("TRANS" to 10.0)),
    )
    private val eps = .000001

    @Test fun stockFreeSpaceConversionsAndConsecutiveDiffMatchWeb() {
        val rows = WebTankMath.compute(readings, extras.keys.toList(), extras.values.sum())
        assertEquals(97_100.0, rows[0].m3[0]!!, eps)
        assertEquals(610_739.58, rows[0].barrels[0]!!, eps)
        assertEquals(492_900.0, rows[0].m3[3]!!, eps)
        assertEquals(3_100_242.42, rows[0].barrels[3]!!, eps)
        assertEquals(97_917.0, rows[1].m3[0]!!, eps)
        assertEquals(615_878.3466, rows[1].barrels[0]!!, eps)
        assertEquals(492_083.0, rows[1].m3[3]!!, eps)
        assertEquals(20.0, rows[1].diffs["B1"]!!, eps)
        assertEquals(-1.0, rows[1].diffs["X1"]!!, eps)
        assertNull(rows[1].diffs["K3"])
    }

    @Test fun nativeUnavailableCountsEnteredReadingsAndRetainsDistinctZeroAndBlank() {
        val rows = WebTankMath.compute(readings, extras.keys.toList(), extras.values.sum())
        assertEquals(30_000.0, rows[0].m3[1]!!, eps)
        assertEquals(67_100.0, rows[0].m3[2]!!, eps)
        assertEquals(188_694.0, rows[0].barrels[1]!!, eps)
        assertEquals(67_917.0, rows[1].m3[2]!!, eps)
        assertEquals(10_000.0, rows[2].m3[1]!!, eps)
        assertNull(rows[2].m3[0])
        assertNull(rows[3].m3[1])
    }

    @Test fun flowBalanceAndAccumulationMatchPublicReference() {
        val adjusted = WebFlowMath.balance("WQ", incoming, outgoing, tank)
        assertEquals(listOf(964.0, -86_862.0), adjusted)
        val receive = WebFlowMath.compute(incoming, WebFlowMath.receive, mapOf("WQ" to adjusted))
        val pump = WebFlowMath.compute(outgoing, WebFlowMath.pump)
        assertEquals(-85_763.0, WebFlowMath.total(receive, WebFlowMath.receive), eps)
        assertEquals(280.0, WebFlowMath.total(pump, WebFlowMath.pump), eps)
        assertEquals(1_761.144, WebFlowMath.total(pump, WebFlowMath.pump) * WebTankMath.M3_TO_BARREL, eps)
        assertEquals(999.0, incoming.first().values["WQ"]!!, eps)
    }

    @Test fun branchUsesLatestPositiveReceiveIntervalNotDailyTotal() {
        val branch = BranchMath.auto(tank, FlowDay(incoming, outgoing, "WQ"))
        assertEquals(1_087.0, branch.receive!!, eps)
        assertEquals(0.0, branch.pump!!, eps)
        assertEquals(492_083.0, branch.freeM3!!, eps)
        assertEquals(67_917.0 * 6.2898, branch.availBbl!!, eps)
    }

    @Test fun defaultIntervalsAndExtraCapacityOptionsStayAligned() {
        assertEquals((0..24 step 2).map { "%02d:00".format(java.util.Locale.ROOT, it) }, WebTankMath.hours)
        assertEquals(WebTankMath.hours.drop(1), WebFlowMath.hours)
        val row = readings.take(1)
        val capacity70 = WebTankMath.compute(row, listOf("X1"), 70_000.0).single().m3[3]
        val capacity76 = WebTankMath.compute(row, listOf("X1"), 76_000.0).single().m3[3]
        assertEquals(6000.0, capacity76!! - capacity70!!, eps)
    }

    @Test fun renamedColumnStillExposesOriginalKey() {
        assertEquals("الخط أ · WQ", displayColumnLabel("WQ", "  الخط أ "))
        assertEquals("WQ", displayColumnLabel("WQ", " "))
        assertEquals("WQ", displayColumnLabel("WQ", "WQ"))
    }
}
