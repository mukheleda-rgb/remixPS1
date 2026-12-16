package com.mokhalad.ps1engineer

import org.junit.Assert.*
import org.junit.Test

class ValveSeedTest {
    private fun valve(id: String, name: String = "8", area: String = "منطقة الاختبار") = ValveEntry(
        id = id, name = name, area = area, type = "يدوي", condition = "مسجل",
        status = "open", notes = "ملاحظة اختبار", page = 1, updated = 0,
        source = VALVE_SEED_SOURCE,
    )

    @Test fun mergeKeepsEditedEntryAndAddsOtherIdsEvenIfNamesMatch() {
        val edited = valve("one").copy(status = "closed", notes = "تم التعديل", source = VALVE_LOCAL_SOURCE)
        val seed = listOf(valve("one"), valve("two"))
        val result = mergeValveSeed(ValveLedger(listOf(edited), 0), seed)
        assertEquals(1, result.added)
        assertEquals(listOf(edited, seed.last()), result.ledger.rows)
        assertEquals(0, mergeValveSeed(result.ledger, seed).added)
    }

    @Test fun initialSeedLoadsOnceAndDoesNotResurrectDeletedRows() {
        var reads = 0
        val readSeed = { reads++; listOf(valve("one")) }
        val installed = initialValveLedger(ValveLedger(emptyList(), 0), readSeed)
        assertEquals(1, installed.rows.size)
        val deleted = installed.remove("one")
        assertEquals(deleted, initialValveLedger(deleted, readSeed))
        assertEquals(0, mergeValveSeed(deleted, listOf(valve("one"))).added)
        assertEquals(1, reads)
    }

    @Test fun upgradeDoesNotAutomaticallyMixBaselineIntoAnExistingRegister() {
        val existing = valve("local").copy(source = VALVE_LOCAL_SOURCE)
        val updated = initialValveLedger(ValveLedger(listOf(existing), 0)) {
            error("Seed should not be read for an existing register")
        }
        assertEquals(listOf(existing), updated.rows)
        assertEquals(VALVE_SEED_VERSION, updated.version)
    }

    @Test fun confirmedResetRestoresBaselineOnlyAndKeepsCustomRecords() {
        val user = valve("custom")
        val baseline = listOf(valve("one"), valve("two"))
        val previous = ValveLedger(listOf(user, valve("one").copy(notes = "edited")), 1, setOf("two", "other"))
        val reset = restoreValveSeed(previous, baseline)
        assertEquals(listOf(user) + baseline, reset.rows)
        assertEquals(setOf("other"), reset.excludedIds)
    }

    @Test fun filtersCombineAreaStateAndArabicNotesAndTreatUnknownAsUnknown() {
        val first = valve("one")
        val second = valve("two", area = "أخرى").copy(status = "closed")
        val third = valve("three").copy(status = "")
        assertEquals(listOf(first), filterValves(listOf(first, second, third), " اختبار ", "open", first.area))
        assertEquals(listOf(third), filterValves(listOf(first, second, third), "يدوي", "unknown", first.area))
        assertEquals(listOf(second), filterValves(listOf(first, second, third), "8", "all", second.area))
    }

    @Test fun updatePreservesPositionAndDoesNotReplaceASecondRecordWithSameName() {
        val first = valve("one")
        val second = valve("two")
        val ledger = ValveLedger(listOf(first, second), 1)
        val edited = first.copy(status = "closed")
        assertEquals(listOf(edited, second), ledger.put(edited).rows)
    }
}
