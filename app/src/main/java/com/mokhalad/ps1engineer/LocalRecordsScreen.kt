package com.mokhalad.ps1engineer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
internal fun LocalRecordsScreen(category: String, ar: Boolean, panel: Color, alpha: Float, modifier: Modifier = Modifier) {
    fun tr(a: String, e: String) = if (ar) a else e
    val context = LocalContext.current
    val dao = remember { EngineerDatabase.get(context).records() }
    val flow = remember(category) { dao.observe(category) }
    val records by flow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var editing by remember(category) { mutableStateOf<LocalRecord?>(null) }
    var deleting by remember(category) { mutableStateOf<LocalRecord?>(null) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var search by remember(category) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun edit(record: LocalRecord) { title = record.title; notes = record.notes; editing = record }
    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try { action() } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { error = tr("تعذر حفظ التغيير","Unable to save change") }
            finally { busy = false }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr("سجلات محلية يدوية — لا اتصال بالسيطرة المركزية", "Manual local records — no control system connection"), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text(tr("بحث","Search")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = { edit(LocalRecord(category = category, title = "", notes = "")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(tr("إضافة سجل","Add record")) }
        val filtered = records.filter { it.title.contains(search,true) || it.notes.contains(search,true) }
        Text(tr("عدد السجلات: ","Records: ") + records.size, style = MaterialTheme.typography.labelMedium)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (filtered.isEmpty()) item { Text(tr("لا توجد سجلات مطابقة","No matching records")) }
            items(filtered, key = { it.id }) { record ->
                Card(colors = CardDefaults.cardColors(containerColor = panel.copy(alpha = alpha)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(record.title, fontWeight = FontWeight.Bold)
                        if (record.notes.isNotBlank()) Text(record.notes)
                        Text(DateFormat.getDateTimeInstance().format(Date(record.updatedAt)), style = MaterialTheme.typography.labelSmall)
                        if (category == "Tasks") Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(record.completed, { done -> perform { dao.update(record.copy(completed = done, updatedAt = System.currentTimeMillis())) } }, enabled = !busy)
                            Text(if (record.completed) tr("مكتملة","Completed") else tr("غير مكتملة","Pending"))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { edit(record) }, enabled = !busy) { Text(tr("تعديل","Edit")) }
                            TextButton(onClick = { deleting = record }, enabled = !busy) { Text(tr("حذف","Delete"), color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
    }
    editing?.let { record ->
        AlertDialog(onDismissRequest = { if (!busy) editing = null },
            title = { Text(if (record.id == 0L) tr("إضافة سجل","New record") else tr("تعديل سجل","Edit record")) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it.take(160) }, label = { Text(tr("العنوان","Title")) }, singleLine = true)
                OutlinedTextField(notes, { notes = it.take(8000) }, label = { Text(tr("الملاحظات","Notes")) }, minLines = 3, maxLines = 6)
            } },
            confirmButton = { TextButton(enabled = !busy && title.isNotBlank(), onClick = {
                val next = record.copy(title = title.trim(), notes = notes.trim(), updatedAt = System.currentTimeMillis())
                perform { if (record.id == 0L) dao.insert(next) else dao.update(next); editing = null }
            }) { Text(tr("حفظ","Save")) } },
            dismissButton = { TextButton(enabled = !busy,onClick = { editing = null }) { Text(tr("إلغاء","Cancel")) } })
    }
    deleting?.let { record ->
        AlertDialog(onDismissRequest = { if (!busy) deleting = null }, title = { Text(tr("حذف السجل؟","Delete record?")) },
            text = { Text(record.title) }, confirmButton = { TextButton(enabled = !busy,onClick = { perform { dao.delete(record); deleting = null } }) { Text(tr("حذف","Delete")) } },
            dismissButton = { TextButton(enabled = !busy,onClick = { deleting = null }) { Text(tr("إلغاء","Cancel")) } })
    }
    if (error.isNotEmpty()) AlertDialog(onDismissRequest = { error = "" }, text = { Text(error) }, confirmButton = { TextButton(onClick = { error = "" }) { Text("OK") } })
}
