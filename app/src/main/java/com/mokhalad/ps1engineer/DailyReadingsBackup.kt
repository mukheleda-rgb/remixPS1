package com.mokhalad.ps1engineer

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.Reader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.LocalDate

internal const val DAILY_BACKUP_LIMIT = 20_000_000
private const val DAILY_DATE_LIMIT = 10_000
private const val DAILY_FORMAT = "PS1-daily-readings-1"
internal val dailyReadingStores = listOf("daily_web_tanks", "daily_web_flows", "daily_web_branches")
private val datePattern = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

private fun isBackupDate(value: String) =
    datePattern.matches(value) && runCatching { LocalDate.parse(value).year in 1..9999 }.getOrDefault(false)

internal data class DailyReadingCopy(
    val date: String,
    val tanks: String?,
    val flows: String?,
    val branches: String?,
) {
    private fun payload() = JSONArray().put(date).put(tanks ?: JSONObject.NULL)
        .put(flows ?: JSONObject.NULL).put(branches ?: JSONObject.NULL).toString()

    // Exclude generated name and import time so an exact reimport is idempotent.
    fun archiveId(): String = "daily-import-" +
        MessageDigest.getInstance("SHA-256").digest(payload().toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    fun archiveEntry(name: String, importedAt: Long) =
        ReportSnapshot(archiveId(), name, date, importedAt, tanks, flows, branches)
}

internal fun collectDailyReadingCopies(
    tanks: Map<String, *>,
    flows: Map<String, *>,
    branches: Map<String, *>,
): List<DailyReadingCopy> {
    val dates = (tanks.keys + flows.keys + branches.keys).filter(::isBackupDate).sorted()
    fun raw(store: Map<String, *>, date: String): String? =
        if (date !in store) null else requireNotNull(store[date] as? String)
    return dates.map { DailyReadingCopy(it, raw(tanks, it), raw(flows, it), raw(branches, it)) }
}

private fun checkedJson(raw: String): JSONObject {
    val tokens = JSONTokener(raw)
    val obj = tokens.nextValue() as? JSONObject ?: throw IllegalArgumentException("Expected a JSON object")
    require(tokens.nextClean() == '\u0000') { "Unexpected data after JSON object" }
    return obj
}

private fun validateCopy(copy: DailyReadingCopy) {
    require(isBackupDate(copy.date))
    require(copy.tanks != null || copy.flows != null || copy.branches != null)
    // Validate syntax and schema via the same readers used by the live tables, without normalizing the source.
    copy.tanks?.let { checkedJson(it); decodeTable(it) }
    copy.flows?.let { checkedJson(it); loadFlow(it) }
    copy.branches?.let { checkedJson(it); decodeBranches(it) }
}

internal fun encodeDailyReadingBackup(copies: List<DailyReadingCopy>): String {
    require(copies.size in 1..DAILY_DATE_LIMIT)
    require(copies.distinctBy { it.date }.size == copies.size)
    val rows = JSONArray()
    copies.sortedBy { it.date }.forEach { copy ->
        validateCopy(copy)
        rows.put(JSONObject().put("date", copy.date)
            .put("tanks", copy.tanks ?: JSONObject.NULL)
            .put("flows", copy.flows ?: JSONObject.NULL)
            .put("branches", copy.branches ?: JSONObject.NULL))
    }
    return JSONObject().put("format", DAILY_FORMAT).put("days", rows).toString().also {
        require(it.length <= DAILY_BACKUP_LIMIT)
    }
}

internal fun decodeDailyReadingBackup(raw: String): List<DailyReadingCopy> {
    require(raw.length <= DAILY_BACKUP_LIMIT)
    val obj = checkedJson(raw)
    require(obj.get("format") == DAILY_FORMAT)
    val rows = obj.getJSONArray("days")
    require(rows.length() in 1..DAILY_DATE_LIMIT)
    val dates = HashSet<String>()
    return (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        fun rawValue(key: String): String? {
            val value = row.get(key)
            return if (value === JSONObject.NULL) null else value as? String
                ?: throw IllegalArgumentException("Invalid value: " + key)
        }
        val date = requireNotNull(row.get("date") as? String)
        require(dates.add(date)) { "Duplicate date" }
        DailyReadingCopy(date, rawValue("tanks"), rawValue("flows"), rawValue("branches")).also(::validateCopy)
    }
}

internal fun readDailyBackupText(reader: Reader, maxChars: Int = DAILY_BACKUP_LIMIT): String {
    require(maxChars > 0)
    val data = StringBuilder()
    val buffer = CharArray(8192)
    while (true) {
        val count = reader.read(buffer)
        if (count < 0) break
        require(count <= maxChars - data.length) { "Backup is too large" }
        data.append(buffer, 0, count)
    }
    return data.toString()
}

internal object DailyReadingsBackup {
    fun export(context: Context, uri: Uri): Int {
        val (tanks, flows, branches) = dailyReadingStores.map {
            context.getSharedPreferences(it, Context.MODE_PRIVATE).all
        }
        val copies = collectDailyReadingCopies(tanks, flows, branches)
        if (copies.isEmpty()) return 0
        val raw = encodeDailyReadingBackup(copies)
        requireNotNull(context.contentResolver.openOutputStream(uri, "wt"))
            .bufferedWriter(StandardCharsets.UTF_8).use { it.write(raw) }
        return copies.size
    }

    suspend fun importToArchive(context: Context, uri: Uri, nameFor: (String) -> String): Pair<Int, Int> {
        val raw = requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            InputStreamReader(input, StandardCharsets.UTF_8.newDecoder()).buffered().use { readDailyBackupText(it) }
        }
        val now = System.currentTimeMillis()
        val entries = decodeDailyReadingBackup(raw).map { it.archiveEntry(nameFor(it.date), now) }
        val db = EngineerDatabase.get(context)
        // No daily preference is written here; restoration remains a separate per-date action.
        val inserted = db.withTransaction { db.reports().insertImported(entries).count { it != -1L } }
        return inserted to (entries.size - inserted)
    }
}
