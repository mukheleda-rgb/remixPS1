package com.mokhalad.ps1engineer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import androidx.room.withTransaction

@Composable
internal fun BackupScreen(ar:Boolean, modifier:Modifier=Modifier) {
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Uri?>(null) }
    var pendingDaily by remember { mutableStateOf<Uri?>(null) }
    fun runWithMessage(action:suspend ()->String) {
        if(busy)return
        busy=true
        scope.launch {
            try { message=withContext(Dispatchers.IO){action()} }
            catch(e:CancellationException){throw e}
            catch(e:Exception){message=tr("تعذرت العملية؛ تحقق من الملف والمساحة","Operation failed; check file and storage")}
            finally {busy=false}
        }
    }
    fun run(action:suspend ()->Unit) = runWithMessage { action(); tr("تمت العملية","Operation completed") }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){ uri ->
        if(uri!=null)run {
            val db=EngineerDatabase.get(ctx)
            val data=db.withTransaction {
                val result=JSONObject().put("format","PS1-room-4")
                for(table in backupTables){
                    val rows=JSONArray()
                    db.openHelper.readableDatabase.query("SELECT * FROM "+table).use { c ->
                        while(c.moveToNext()){
                            val row=JSONObject()
                            for(i in 0 until c.columnCount)row.put(c.getColumnName(i),when(c.getType(i)){
                                android.database.Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                                android.database.Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                                android.database.Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                                else -> c.getString(i)
                            })
                            rows.put(row)
                        }
                    }
                    result.put(table,rows)
                }
                result.toString().also { require(it.length <= BACKUP_CHAR_LIMIT) }
            }
            requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use{it.write(data)}
        }
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){pending=it}
    val dailyExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runWithMessage {
            val n = DailyReadingsBackup.export(ctx, uri)
            if (n == 0) tr("لا توجد قراءات يومية لحفظها", "No daily readings to back up")
            else tr("تصدير القراءات لعدد التواريخ: ", "Daily reading dates exported: ") + n
        }
    }
    val dailyImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingDaily = it }
    Column(modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text(tr("نسخة محلية لقاعدة البيانات: السجلات والخزانات وقراءات الخزانات وأرشيف التقارير. لا تشمل الخلفيات أو ملفات الدليل أو القراءات غير المؤرشفة.","Local database backup: records, tanks, tank readings and report archive. Excludes backgrounds, guide files and unarchived readings."))
        Text(tr("الملف غير مشفر. احفظه في مكان مصرح وآمن.","The file is not encrypted. Store it in a secure authorized location."))
        Button(enabled=!busy,onClick={export.launch("PS1-backup.json")}){Text(tr("إنشاء نسخة احتياطية","Export backup"))}
        OutlinedButton(enabled=!busy,onClick={importer.launch(arrayOf("application/json","text/plain"))}){Text(tr("استعادة نسخة","Restore backup"))}
        HorizontalDivider()
        Text(tr("نسخة القراءات اليومية", "Daily readings backup"), style = MaterialTheme.typography.titleMedium)
        Text(tr("تحفظ كل التواريخ الموجودة في جداول الخزانات والاستلام والضخ والفروع. الاستيراد يضيف النسخ إلى أرشيف التقارير فقط؛ يمكنك استعادة تاريخ تختاره من الأرشيف.",
            "Exports all saved dates from the daily tank, receiving, pumping and branch tables. Import adds snapshots to the Report Archive; restore a date separately from the archive."))
        Button(enabled = !busy, onClick = { dailyExport.launch("PS1-daily-readings.json") }) {
            Text(tr("تصدير القراءات اليومية", "Export daily readings"))
        }
        OutlinedButton(enabled = !busy, onClick = { dailyImport.launch(arrayOf("application/json", "text/plain")) }) {
            Text(tr("استيراد القراءات إلى الأرشيف", "Import readings to archive"))
        }
        if(busy)CircularProgressIndicator()
        Text(message)
    }
    pendingDaily?.let { uri ->
        AlertDialog(onDismissRequest = { pendingDaily = null },
            title = { Text(tr("إضافة القراءات إلى الأرشيف؟", "Add readings to the archive?")) },
            text = { Text(tr("لن تتغير القراءات الحالية. النسخ المستوردة سابقاً لن تتكرر.",
                "Your current readings will not change. Previously imported snapshots will not be duplicated.")) },
            confirmButton = { TextButton(onClick = {
                pendingDaily = null
                runWithMessage {
                    val (added, skipped) = DailyReadingsBackup.importToArchive(ctx, uri) { date ->
                        tr("قراءات مستوردة · ", "Imported readings · ") + date
                    }
                    tr("أضيف إلى الأرشيف: ", "Added to archive: ") + added +
                        tr("، موجود سابقاً: ", ", already imported: ") + skipped
                }
            }) { Text(tr("استيراد", "Import")) } },
            dismissButton = { TextButton(onClick = { pendingDaily = null }) { Text(tr("إلغاء", "Cancel")) } })
    }
    pending?.let { uri ->
        AlertDialog(onDismissRequest={pending=null},title={Text(tr("استبدال قاعدة البيانات؟","Replace database?"))},
            text={Text(tr("ستستبدل السجلات الحالية. أنشئ نسخة احتياطية أولاً.","Current records will be replaced. Export a backup first."))},
            confirmButton={TextButton(onClick={
                pending=null
                run {
                    val raw=requireNotNull(ctx.contentResolver.openInputStream(uri)).bufferedReader().use { reader ->
                        val out=StringBuilder(); val buffer=CharArray(8192)
                        while(true){val n=reader.read(buffer);if(n<0)break;out.append(buffer,0,n);require(out.length<=BACKUP_CHAR_LIMIT)}
                        out.toString()
                    }
                    val data=JSONObject(raw)
                    require(data.getString("format")=="PS1-room-4")
                    val db=EngineerDatabase.get(ctx)
                    db.withTransaction {
                        val sql=db.openHelper.writableDatabase
                        val columns=backupTables.associateWith { table ->
                            sql.query("SELECT * FROM "+table+" LIMIT 0").use{it.columnNames.toSet()}
                        }
                        for(table in backupTables){
                            val rows=data.getJSONArray(table)
                            for(i in 0 until rows.length()){
                                val row=rows.getJSONObject(i)
                                require(row.keys().asSequence().toSet()==columns.getValue(table))
                                for(key in columns.getValue(table)){
                                    val value=row.get(key)
                                    require(value==JSONObject.NULL || value is String || value is Number)
                                }
                            }
                        }
                        for(table in backupTables.reversed())sql.execSQL("DELETE FROM "+table)
                        for(table in backupTables){
                            val rows=data.getJSONArray(table)
                            for(i in 0 until rows.length()){
                                val row=rows.getJSONObject(i)
                                val keys=columns.getValue(table).toList()
                                val args=keys.map{ key -> row.get(key).let{if(it==JSONObject.NULL)null else it} }.toTypedArray()
                                sql.execSQL("INSERT INTO "+table+" ("+keys.joinToString(",")+") VALUES ("+keys.joinToString(","){"?"}+")",args)
                            }
                        }
                    }
                }
            }){Text(tr("استعادة","Restore"))}},
            dismissButton={TextButton(onClick={pending=null}){Text(tr("إلغاء","Cancel"))}})
    }
}
private const val BACKUP_CHAR_LIMIT=20_000_000
private val backupTables=listOf("local_records","tanks","tank_readings","report_snapshots")
