package com.mokhalad.ps1engineer

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.StringReader

class DailyReadingsBackupTest {
    private val tanks = """{"rows":[{"hour":"00:00","levels":{"A":0,"B":null}}],"extra":{}}"""
    private val flows = """{"received":[{"hour":"00:00","values":{"WQ":0,"other":null}}],"pumped":[],"balanced":"WQ"}"""
    private val branches = """{"rows":[],"notes":"ملاحظة عربية — retained"}"""

    @Test fun exportsUnionOfDatesAndRestoresRawFieldsToArchiveRows() {
        val copies = collectDailyReadingCopies(
            mapOf("2026-12-03" to tanks, "unrelated" to "ignored", "2026-02-30" to "invalid"),
            mapOf("2026-12-03" to flows, "2026-12-04" to flows),
            mapOf("2026-12-04" to branches),
        )
        assertEquals(listOf("2026-12-03", "2026-12-04"), copies.map { it.date })
        val restored = decodeDailyReadingBackup(encodeDailyReadingBackup(copies))
        assertEquals(copies, restored)
        val first = restored[0].archiveEntry("Test day", 1)
        assertEquals(tanks, first.tanksJson)
        assertEquals(flows, first.flowsJson)
        assertNull(first.branchesJson)
        val levels = decodeTable(first.tanksJson).rows.single().levels
        assertEquals(0.0, levels["A"]!!, 0.0)
        assertTrue(levels.containsKey("B"))
        assertNull(levels["B"])
        val second = restored[1].archiveEntry("Test day", 2)
        assertNull(second.tanksJson)
        assertEquals(branches, second.branchesJson)
        assertEquals("ملاحظة عربية — retained", decodeBranches(second.branchesJson).notes)
    }

    @Test fun repeatedContentSharesIdWhileChangedCopyRemainsSeparate() {
        val day = DailyReadingCopy("2026-12-03", tanks, null, branches)
        val next = DailyReadingCopy("2026-12-03", tanks, flows, branches)
        val existing = day.archiveEntry("First import", 100)
        val repeated = decodeDailyReadingBackup(encodeDailyReadingBackup(listOf(day)))
            .single().archiveEntry("Second import", 200)
        assertEquals(existing.id, repeated.id)
        assertNotEquals(existing.id, next.archiveId())
        assertNotEquals(existing.id, day.copy(date = "2026-12-04").archiveId())
    }

    @Test fun rejectsWrongFormatDuplicateDatesAndIncompletePayloads() {
        val day = DailyReadingCopy("2026-12-03", tanks, null, null)
        val wellFormed = encodeDailyReadingBackup(listOf(day))
        assertTrue(runCatching { decodeDailyReadingBackup(wellFormed.replace("PS1-daily-readings-1", "PS1-room-4")) }.isFailure)
        assertTrue(runCatching { decodeDailyReadingBackup(wellFormed + "{}") }.isFailure)
        fun mutate(change: (JSONObject, JSONArray) -> Unit): String {
            val root = JSONObject(wellFormed)
            val days = root.getJSONArray("days")
            change(days.getJSONObject(0), days)
            return root.toString()
        }
        listOf(
            mutate { first, rows -> rows.put(first) },
            mutate { first, _ -> first.remove("flows") },
            mutate { first, _ -> first.put("tanks", """{"rows":"not a table"}""") },
            mutate { first, _ -> first.put("tanks", JSONObject.NULL) },
            mutate { first, _ -> first.put("date", "2026-02-30") },
        ).forEach { assertTrue(runCatching { decodeDailyReadingBackup(it) }.isFailure) }
    }

    @Test fun boundedReaderDoesNotAcceptOversizedInput() {
        assertEquals("abcd", readDailyBackupText(StringReader("abcd"), 4))
        assertTrue(runCatching { readDailyBackupText(StringReader("abcde"), 4) }.isFailure)
    }
}
