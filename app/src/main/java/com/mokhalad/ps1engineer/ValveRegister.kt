package com.mokhalad.ps1engineer

import android.util.Log
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.UUID

private val states = listOf("unknown", "open", "closed")
private typealias ValveLabels = (String, String) -> String

private fun statusLabel(value: String, tr: ValveLabels) = when (valveStatus(value)) {
    "open" -> tr("مفتوح", "Open")
    "closed" -> tr("مغلق", "Closed")
    else -> tr("غير معلوم", "Unknown")
}

private fun stateNotice(tr: ValveLabels) = tr(
    "سجل محلي للحالات المبلّغ عنها. لا يتحكم بالمعدات ولا يؤكد حالتها الميدانية.",
    "Local reported-state register. It cannot control equipment or verify field conditions.",
)

@Composable
internal fun ValveRegister(ar: Boolean, modifier: Modifier = Modifier, locate: (Int) -> Unit) {
    val tr: ValveLabels = { a, e -> if (ar) a else e }
    val context = LocalContext.current
    val store = remember(context) { ValveStore(context) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var ledger by remember { mutableStateOf<ValveLedger?>(null) }
    var busy by remember { mutableStateOf(true) }
    var readFailed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var state by rememberSaveable { mutableStateOf("all") }
    var area by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<ValveEntry?>(null) }
    var deleting by remember { mutableStateOf<ValveEntry?>(null) }
    var quickState by remember { mutableStateOf<ValveEntry?>(null) }
    var restoring by remember { mutableStateOf(false) }
    var unlocated by remember { mutableStateOf<ValveEntry?>(null) }

    LaunchedEffect(store, reload) {
        busy = true
        readFailed = false
        try {
            ledger = withContext(Dispatchers.IO) { store.initialize() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ValveRegister", "Could not read saved register", e)
            readFailed = true
        } finally {
            busy = false
        }
    }

    fun persist(
        operation: (ValveLedger) -> ValveLedger,
        success: (ValveLedger) -> String,
        done: () -> Unit = {},
    ) {
        if (busy || ledger == null) return
        busy = true
        scope.launch {
            val message = try {
                val newLedger = withContext(Dispatchers.IO) { store.change(operation) }
                ledger = newLedger
                done()
                success(newLedger)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("ValveRegister", "Could not save register change", e)
                tr("تعذر حفظ التغيير.", "Could not save the change.")
            } finally {
                busy = false
            }
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    val rows = ledger?.rows.orEmpty()
    val areas = remember(rows) {
        rows.map { it.area.trim() }.distinctBy { it.lowercase(java.util.Locale.ROOT) }.sorted()
    }
    val shown = remember(rows, query, state, area) { filterValves(rows, query, state, area) }

    Box(modifier) {
        Column(Modifier.fillMaxSize()) {
            Text(
                stateNotice(tr),
                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
            )
            if (ledger == null) {
                if (readFailed) {
                    Text(tr("تعذرت قراءة السجل. لم تُستبدل البيانات المحفوظة.", "Could not read the saved register."))
                    TextButton(onClick = { reload++ }) { Text(tr("إعادة المحاولة", "Retry")) }
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item("filters") {
                        ValveFilters(query, { query = it }, state, { state = it }, area, { area = it }, areas, tr)
                    }
                    item("tools") {
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            Button(
                                onClick = {
                                    editing = ValveEntry(UUID.randomUUID().toString(), "", "", "", "", "unknown", "", 0, 0)
                                },
                                enabled = !busy,
                            ) { Text(tr("إضافة سجل", "Add record")) }
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    var added = 0
                                    persist(
                                        operation = { prior ->
                                            mergeValveSeed(prior, store.readSeed())
                                                .also { added = it.added }.ledger
                                        },
                                        success = { tr("أُضيف ${added} من القائمة الأساسية.", "Added ${added} baseline records.") },
                                    )
                                },
                            ) { Text(tr("دمج القائمة الأساسية", "Merge baseline list")) }
                            TextButton(enabled = !busy, onClick = { restoring = true }) {
                                Text(tr("استعادة القيم الأصلية", "Restore baseline values"))
                            }
                        }
                        Text(tr("المعروض: ${shown.size} من ${rows.size}", "Showing ${shown.size} of ${rows.size}"))
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    if (shown.isEmpty()) {
                        item("empty") { Text(tr("ماكو سجلات مطابقة.", "No matching records.")) }
                    }
                    items(shown, key = { "valve:${it.id}" }) { valve ->
                        ValveCard(
                            valve, tr, !busy,
                            edit = { editing = valve },
                            delete = { deleting = valve },
                            update = { quickState = valve },
                            locate = { if (valve.page > 0) locate(valve.page) else unlocated = valve },
                        )
                    }
                    if (shown.isNotEmpty()) {
                        item("exports") { ValveExports(shown, ar, tr) }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    editing?.let { valve ->
        ValveEditor(valve, tr, busy, { editing = null }) { entry ->
            persist({ it.put(entry) }, { tr("تم حفظ السجل.", "Record saved.") }, { editing = null })
        }
    }
    deleting?.let { valve ->
        ValveConfirm(
            tr("حذف السجل؟", "Delete record?"), valve.name,
            tr("حذف", "Delete"), tr, busy, { deleting = null },
        ) {
            persist({ it.remove(valve.id) }, { tr("تم حذف السجل.", "Record deleted.") }, {
                deleting = null
            })
        }
    }
    quickState?.let { valve ->
        var selected by remember(valve.id) { mutableStateOf(valveStatus(valve.status)) }
        AlertDialog(
            onDismissRequest = { if (!busy) quickState = null },
            title = { Text(tr("تحديث الحالة المسجلة", "Update recorded state")) },
            text = { ValveStatePicker(selected, { selected = it }, tr) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    persist(
                        { prior ->
                            val current = prior.rows.firstOrNull { it.id == valve.id } ?: return@persist prior
                            prior.put(
                                current.copy(status = selected, updated = System.currentTimeMillis(), source = VALVE_LOCAL_SOURCE),
                            )
                        },
                        { tr("تم حفظ الحالة المسجلة.", "Recorded state saved.") },
                        { quickState = null },
                    )
                }) { Text(tr("حفظ", "Save")) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { quickState = null }) { Text(tr("إلغاء", "Cancel")) }
            },
        )
    }
    if (restoring) {
        ValveConfirm(
            tr("استعادة القائمة الأساسية؟", "Restore the baseline list?"),
            tr(
                "تُستبدل تعديلات الصمامات الأساسية وتعود المحذوفة منها. سجلاتك المضافة تبقى.",
                "Baseline edits are replaced and deleted baseline records return. Your own records stay.",
            ),
            tr("استعادة", "Restore"), tr, busy, { restoring = false },
        ) {
            persist({ restoreValveSeed(it, store.readSeed()) }, { tr("تمت الاستعادة.", "Baseline restored.") }, {
                restoring = false
            })
        }
    }
    unlocated?.let {
        AlertDialog(
            onDismissRequest = { unlocated = null },
            title = { Text(tr("لا توجد صفحة محددة", "No linked diagram page")) },
            text = {
                Text(tr("يمكنك إدخال رقم صفحة من تعديل السجل.", "You can enter a page by editing this record."))
            },
            confirmButton = { TextButton(onClick = { unlocated = null }) { Text(tr("حسناً", "OK")) } },
        )
    }
}

@Composable
private fun ValveFilters(
    query: String,
    changeQuery: (String) -> Unit,
    state: String,
    changeState: (String) -> Unit,
    area: String?,
    changeArea: (String?) -> Unit,
    areas: List<String>,
    tr: ValveLabels,
) {
    var showAreas by remember { mutableStateOf(false) }
    OutlinedTextField(
        query, changeQuery, singleLine = true, modifier = Modifier.fillMaxWidth(),
        label = { Text(tr("بحث بالاسم أو الموقع أو الملاحظات", "Search name, area or notes")) },
    )
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (listOf("all") + states).forEach { value ->
            val label = if (value == "all") tr("كل الحالات", "All states") else statusLabel(value, tr)
            FilterChip(state == value, { changeState(value) }, label = { Text(label) })
        }
    }
    val noArea = tr("بلا موقع مسجل", "No recorded area")
    Box {
        FilterChip(area != null, { showAreas = true }, label = { Text(area?.ifBlank { noArea } ?: tr("كل المواقع", "All areas")) })
        DropdownMenu(expanded = showAreas, onDismissRequest = { showAreas = false }) {
            DropdownMenuItem(text = { Text(tr("كل المواقع", "All areas")) }, onClick = {
                changeArea(null)
                showAreas = false
            })
            areas.forEach { name ->
                DropdownMenuItem(text = { Text(name.ifBlank { noArea }) }, onClick = {
                    changeArea(name)
                    showAreas = false
                })
            }
        }
    }
}

@Composable
private fun ValveCard(
    valve: ValveEntry,
    tr: ValveLabels,
    enabled: Boolean,
    edit: () -> Unit,
    delete: () -> Unit,
    update: () -> Unit,
    locate: () -> Unit,
) {
    val source = if (valve.source == VALVE_SEED_SOURCE) tr("القائمة الأساسية", "Baseline list") else tr("سجل محلي", "Local record")
    val lastEdit = remember(valve.updated, tr("تاريخ غير متوفر", "Date unavailable")) {
        if (valve.updated > 0) DateFormat.getDateTimeInstance().format(Date(valve.updated))
        else tr("تاريخ غير متوفر", "Date unavailable")
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(valve.name, style = MaterialTheme.typography.titleMedium)
            val details = listOf(valve.area, valve.type, valve.condition).filter(String::isNotBlank)
            if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            Text(tr("آخر حالة مسجلة: ", "Last recorded state: ") + statusLabel(valve.status, tr))
            Text("$source · $lastEdit", style = MaterialTheme.typography.labelSmall)
            if (valve.notes.isNotBlank()) Text(valve.notes, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(enabled = enabled, onClick = update) { Text(tr("تحديث الحالة", "Update state")) }
                TextButton(enabled = enabled, onClick = edit) { Text(tr("تعديل", "Edit")) }
                TextButton(enabled = enabled, onClick = delete) { Text(tr("حذف", "Delete")) }
                TextButton(onClick = locate) { Text(tr("حدد على المخطط", "Locate on diagram")) }
            }
        }
    }
}

@Composable
private fun ValveExports(shown: List<ValveEntry>, ar: Boolean, tr: ValveLabels) {
    val exported = remember(shown, ar) {
        ExportReport(
            tr("سجل صمامات PS1", "PS1 Valve register"),
            stateNotice(tr),
            listOf(
                ExportTable(
                    tr("الصمامات", "Valves"),
                    listOf("Name", "Area", "Type", "Condition", "Recorded status", "Notes", "Page"),
                    shown.map {
                        listOf(it.name, it.area, it.type, it.condition, statusLabel(it.status, tr), it.notes, it.page.toString())
                    },
                ),
            ),
        )
    }
    ExportActions(ar, exported)
}

@Composable
private fun ValveEditor(
    valve: ValveEntry,
    tr: ValveLabels,
    busy: Boolean,
    cancel: () -> Unit,
    save: (ValveEntry) -> Unit,
) {
    var name by remember(valve.id) { mutableStateOf(valve.name) }
    var area by remember(valve.id) { mutableStateOf(valve.area) }
    var type by remember(valve.id) { mutableStateOf(valve.type) }
    var condition by remember(valve.id) { mutableStateOf(valve.condition) }
    var state by remember(valve.id) { mutableStateOf(valveStatus(valve.status)) }
    var notes by remember(valve.id) { mutableStateOf(valve.notes) }
    var page by remember(valve.id) { mutableStateOf(if (valve.page > 0) valve.page.toString() else "") }
    val pageNumber = page.trim().toIntOrNull()
    AlertDialog(
        onDismissRequest = { if (!busy) cancel() },
        title = { Text(tr("بيانات الصمام", "Valve record")) },
        text = {
            Column(Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text(tr("الاسم", "Name")) })
                OutlinedTextField(area, { area = it }, label = { Text(tr("الموقع", "Area")) })
                OutlinedTextField(type, { type = it }, label = { Text(tr("النوع", "Type")) })
                OutlinedTextField(condition, { condition = it }, label = { Text(tr("الوضع الفني المسجل", "Recorded condition")) })
                ValveStatePicker(state, { state = it }, tr)
                OutlinedTextField(notes, { notes = it }, label = { Text(tr("ملاحظات", "Notes")) })
                OutlinedTextField(page, { page = it }, label = { Text(tr("رقم صفحة المخطط", "Diagram page number")) })
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && name.isNotBlank() && (page.isBlank() || (pageNumber ?: 0) > 0),
                onClick = {
                    save(
                        valve.copy(
                            name = name.trim(), area = area, type = type, condition = condition,
                            status = state, notes = notes, page = pageNumber ?: 0,
                            updated = System.currentTimeMillis(), source = VALVE_LOCAL_SOURCE,
                        ),
                    )
                },
            ) { Text(tr("حفظ السجل", "Save record")) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = cancel) { Text(tr("إلغاء", "Cancel")) } },
    )
}

@Composable
private fun ValveStatePicker(selected: String, change: (String) -> Unit, tr: ValveLabels) {
    Column {
        states.forEach { value ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected == value, { change(value) })
                Text(statusLabel(value, tr))
            }
        }
    }
}

@Composable
private fun ValveConfirm(
    title: String,
    message: String,
    action: String,
    tr: ValveLabels,
    busy: Boolean,
    cancel: () -> Unit,
    confirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) cancel() },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(enabled = !busy, onClick = confirm) { Text(action) } },
        dismissButton = { TextButton(enabled = !busy, onClick = cancel) { Text(tr("إلغاء", "Cancel")) } },
    )
}
