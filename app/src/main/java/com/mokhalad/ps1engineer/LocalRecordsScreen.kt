package com.mokhalad.ps1engineer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.app.DatePickerDialog
import java.time.LocalDate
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
    val safety = category == "Safety"
    val trackCompletion = category == "Tasks" || safety
    val equipment = category in listOf("Pumps", "Turbines", "Auxiliary systems")
    val scheduled = category == "Tasks" || category == "Shifts" || safety || equipment
    var priority by remember { mutableIntStateOf(0) }
    var workDate by remember { mutableStateOf("") }
    var completionFilter by remember(category) { mutableIntStateOf(0) }
    var filterDate by remember(category) { mutableStateOf("") }
    var newestFirst by remember(category) { mutableStateOf(true) }
    fun priorityLabel(p: Int) = when(p) { 2 -> tr("عالية","High"); 1 -> tr("متوسطة","Medium"); else -> tr("عادية","Normal") }
    fun edit(record: LocalRecord) { title = record.title; notes = record.notes; priority = record.priority; workDate = record.workDate; editing = record }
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
        val hint = when(category) {
            "Pumps", "Turbines", "Auxiliary systems" -> tr("سجل المعدات: التعريف والحالة والملاحظات والصيانة","Equipment register: identifier, condition, notes and maintenance")
            "Safety" -> tr("سجل ملاحظات السلامة والمتابعة؛ ليس تصريح عمل أو نظام إنذار","Safety observations and follow-up; not a work permit or alarm system")
            else -> ""
        }
        if(hint.isNotEmpty()) Text(hint,style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text(tr("بحث","Search")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = { edit(LocalRecord(category = category, title = "", notes = "")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(tr("إضافة سجل","Add record")) }
        if (trackCompletion) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(tr("الكل","All"),tr("مفتوحة","Open"),tr("مكتملة","Done")).forEachIndexed { i,label ->
                FilterChip(selected=completionFilter==i,onClick={completionFilter=i},label={Text(label)})
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            if(scheduled) TextButton(onClick={
                val initial=runCatching{LocalDate.parse(filterDate)}.getOrDefault(LocalDate.now())
                DatePickerDialog(context,{_,y,m,d->filterDate=LocalDate.of(y,m+1,d).toString()},initial.year,initial.monthValue-1,initial.dayOfMonth).show()
            }){Text(filterDate.ifBlank{tr("تصفية بالتاريخ","Filter date")})}
            TextButton(onClick={newestFirst=!newestFirst}){Text(if(newestFirst)tr("الأحدث","Newest") else tr("الأقدم","Oldest"))}
            TextButton(onClick={search="";filterDate="";completionFilter=0;newestFirst=true}){Text(tr("مسح","Reset"))}
        }
        val filtered = remember(records, completionFilter, filterDate, newestFirst, search, category) {
            records.filter { (completionFilter == 0 || (completionFilter == 1 && !it.completed) || (completionFilter == 2 && it.completed)) && (filterDate.isBlank() || it.workDate == filterDate) && (it.title.contains(search,true) || it.notes.contains(search,true) || it.workDate.contains(search,true)) }
                .let { list -> if(newestFirst) list.sortedByDescending { it.updatedAt } else list.sortedBy { it.updatedAt } }
                .let { list -> if (trackCompletion) list.sortedWith(compareBy<LocalRecord> { it.completed }.thenByDescending { it.priority }) else list }
        }
        Text(tr("عدد السجلات: ","Records: ") + filtered.size + " / " + records.size, style = MaterialTheme.typography.labelMedium)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (filtered.isEmpty()) item { Text(tr("لا توجد سجلات مطابقة","No matching records")) }
            items(filtered, key = { it.id }) { record ->
                Card(colors = CardDefaults.cardColors(containerColor = panel.copy(alpha = alpha)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(record.title, fontWeight = FontWeight.Bold)
                        if (record.notes.isNotBlank()) Text(record.notes)
                        if (scheduled && record.workDate.isNotBlank()) Text(record.workDate)
                        if (trackCompletion) Text(tr("الأولوية: ","Priority: ") + priorityLabel(record.priority))
                        val updatedLabel = remember(record.updatedAt, ar) { DateFormat.getDateTimeInstance().format(Date(record.updatedAt)) }
                        Text(updatedLabel, style = MaterialTheme.typography.labelSmall)
                        if (trackCompletion) Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(record.completed, { done -> perform { dao.update(record.copy(completed = done, updatedAt = System.currentTimeMillis())) } }, enabled = !busy)
                            Text(if (safety) { if(record.completed) tr("تمت المتابعة","Followed up") else tr("بانتظار المتابعة","Awaiting follow-up") } else { if(record.completed) tr("مكتملة","Completed") else tr("غير مكتملة","Pending") })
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
            text = { Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it.take(160) }, label = { Text(if(equipment) tr("معرف المعدة / عنوان السجل","Equipment ID / record title") else tr("العنوان","Title")) }, singleLine = true)
                if (scheduled) {
                    OutlinedTextField(workDate, { workDate = it.take(10) }, label = { Text(if(equipment) tr("تاريخ الفحص YYYY-MM-DD","Inspection date YYYY-MM-DD") else tr("التاريخ YYYY-MM-DD","Date YYYY-MM-DD")) }, singleLine = true, isError = !validWorkDate(workDate))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            val initial = runCatching { LocalDate.parse(workDate) }.getOrDefault(LocalDate.now())
                            DatePickerDialog(context, { _, y, m, d -> workDate = LocalDate.of(y,m+1,d).toString() }, initial.year, initial.monthValue-1, initial.dayOfMonth).show()
                        }, enabled = !busy) { Text(tr("اختيار التاريخ","Pick date")) }
                        TextButton(onClick = { workDate = "" }, enabled = !busy) { Text(tr("مسح التاريخ","Clear date")) }
                    }
                }
                if (trackCompletion) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0..2).forEach { p -> FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(priorityLabel(p)) }) }
                }
                OutlinedTextField(notes, { notes = it.take(8000) }, label = { Text(if(equipment) tr("الحالة والملاحظات والصيانة","Condition, notes and maintenance") else tr("الملاحظات","Notes")) }, minLines = 3, maxLines = 6)
            } },
            confirmButton = { TextButton(enabled = !busy && title.isNotBlank() && (!scheduled || validWorkDate(workDate)), onClick = {
                val next = record.copy(title = title.trim(), notes = notes.trim(), priority = priority, workDate = workDate.trim(), updatedAt = System.currentTimeMillis())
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
