package com.mokhalad.ps1engineer

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

internal const val VALVE_SEED_VERSION = 1
private const val SEED_COUNT_V1 = 144
private const val SEED_MAX_BYTES = 128 * 1024
internal const val VALVE_SEED_SOURCE = "seed"
internal const val VALVE_LOCAL_SOURCE = "local"

internal data class ValveEntry(
    val id: String,
    val name: String,
    val area: String,
    val type: String,
    val condition: String,
    val status: String,
    val notes: String,
    val page: Int,
    val updated: Long,
    val source: String = VALVE_LOCAL_SOURCE,
)

internal data class ValveLedger(
    val rows: List<ValveEntry>,
    val version: Int,
    val excludedIds: Set<String> = emptySet(),
)

internal data class ValveMerge(val ledger: ValveLedger, val added: Int)

internal fun mergeValveSeed(ledger: ValveLedger, seed: List<ValveEntry>): ValveMerge {
    val present = ledger.rows.mapTo(HashSet()) { it.id }
    val additions = seed.filter { it.id !in ledger.excludedIds && present.add(it.id) }
    return ValveMerge(
        ledger.copy(rows = ledger.rows + additions, version = maxOf(ledger.version, VALVE_SEED_VERSION)),
        additions.size,
    )
}

internal fun restoreValveSeed(ledger: ValveLedger, seed: List<ValveEntry>): ValveLedger {
    val seedIds = seed.mapTo(HashSet()) { it.id }
    return ledger.copy(
        rows = ledger.rows.filterNot { it.id in seedIds } + seed,
        version = maxOf(ledger.version, VALVE_SEED_VERSION),
        excludedIds = ledger.excludedIds - seedIds,
    )
}

internal fun initialValveLedger(ledger: ValveLedger, readSeed: () -> List<ValveEntry>): ValveLedger = when {
    ledger.version >= VALVE_SEED_VERSION -> ledger
    ledger.rows.isNotEmpty() -> ledger.copy(version = VALVE_SEED_VERSION)
    else -> mergeValveSeed(ledger, readSeed()).ledger
}

internal fun ValveLedger.put(entry: ValveEntry): ValveLedger {
    val next = rows.map { if (it.id == entry.id) entry else it }
    return copy(
        rows = if (rows.any { it.id == entry.id }) next else next + entry,
        excludedIds = excludedIds - entry.id,
    )
}

internal fun ValveLedger.remove(id: String): ValveLedger =
    copy(rows = rows.filterNot { it.id == id }, excludedIds = excludedIds + id)

internal fun valveStatus(status: String): String = when (status.trim().lowercase(Locale.ROOT)) {
    "open" -> "open"
    "closed" -> "closed"
    else -> "unknown"
}

internal fun filterValves(
    rows: List<ValveEntry>,
    query: String,
    state: String,
    area: String?,
): List<ValveEntry> {
    val search = query.trim()
    return rows.filter { valve ->
        (state == "all" || valveStatus(valve.status) == state) &&
            (area == null || valve.area.trim().equals(area, ignoreCase = true)) &&
            (search.isEmpty() || listOf(valve.name, valve.area, valve.type, valve.condition, valve.notes)
                .any { it.contains(search, ignoreCase = true) })
    }.sortedWith(compareBy({ it.name.lowercase(Locale.ROOT) }, { it.area }, { it.id }))
}

internal fun decodeValves(raw: String?): List<ValveEntry> {
    val array = JSONArray(raw ?: "[]")
    return List(array.length()) { index ->
        val row = array.getJSONObject(index)
        ValveEntry(
            row.getString("id"), row.getString("name"), row.optString("area"),
            row.optString("type"), row.optString("condition"), row.optString("status", "unknown"),
            row.optString("notes"), row.optInt("page", 0), row.optLong("updated"),
            row.optString("source", VALVE_LOCAL_SOURCE),
        )
    }.also { records ->
        require(records.all { it.id.isNotBlank() } && records.map { it.id }.distinct().size == records.size)
    }
}

internal fun encodeValves(rows: List<ValveEntry>): String = JSONArray().apply {
    rows.forEach { v ->
        put(
            JSONObject().put("id", v.id).put("name", v.name).put("area", v.area).put("type", v.type)
                .put("condition", v.condition).put("status", v.status).put("notes", v.notes)
                .put("page", v.page).put("updated", v.updated).put("source", v.source),
        )
    }
}.toString()

internal class ValveStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("local_valve_register", Context.MODE_PRIVATE)

    fun readSeed(): List<ValveEntry> {
        val bytes = app.assets.open("valves_seed.json").use { stream ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                require(output.size() + count <= SEED_MAX_BYTES)
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        return decodeValves(bytes.toString(Charsets.UTF_8)).also { rows ->
            require(rows.size == SEED_COUNT_V1)
            require(rows.all { it.name.isNotBlank() && it.page in 0..4 && it.status in setOf("open", "closed") })
        }.map { it.copy(source = VALVE_SEED_SOURCE, updated = 0) }
    }

    fun initialize(): ValveLedger = change { initialValveLedger(it, ::readSeed) }

    fun change(transform: (ValveLedger) -> ValveLedger): ValveLedger = synchronized(lock) {
        val previous = ValveLedger(
            decodeValves(prefs.getString("rows", null)),
            prefs.getInt("seedVersion", 0),
            prefs.getStringSet("seedExcludedIds", emptySet()).orEmpty().toSet(),
        )
        val next = transform(previous)
        if (next != previous) {
            check(
                prefs.edit().putString("rows", encodeValves(next.rows))
                    .putInt("seedVersion", next.version)
                    .putStringSet("seedExcludedIds", next.excludedIds)
                    .commit(),
            ) { "Could not persist valve register" }
        }
        next
    }

    private companion object {
        val lock = Any()
    }
}
