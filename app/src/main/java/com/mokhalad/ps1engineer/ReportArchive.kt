package com.mokhalad.ps1engineer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun ReportArchive(ar:Boolean,panel:Color,alpha:Float,date:LocalDate,onRestored:(LocalDate)->Unit,modifier:Modifier=Modifier){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val dao=remember{EngineerDatabase.get(ctx).reports()}
    val reports by remember{dao.observe()}.collectAsState(initial=emptyList())
    val scope=rememberCoroutineScope()
    var name by remember(date){mutableStateOf(date.toString())}
    var search by remember{mutableStateOf("")}
    var preview by remember{mutableStateOf<ReportSnapshot?>(null)}
    var restoring by remember{mutableStateOf<ReportSnapshot?>(null)}
    var deleting by remember{mutableStateOf<ReportSnapshot?>(null)}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    val fmt=remember{NumberFormat.getNumberInstance(Locale.US).apply{maximumFractionDigits=2}}
    fun show(v:Double?)=v?.let{fmt.format(it)}?:"—"
    Column(modifier.verticalScroll(rememberScrollState()).padding(8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),modifier=Modifier.fillMaxWidth()){
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(tr("حفظ نسخة من التقرير الحالي","Save current report snapshot"),style=MaterialTheme.typography.titleMedium)
                Text(date.toString())
                OutlinedTextField(name,{name=it.take(120)},label={Text(tr("اسم التقرير","Report name"))},singleLine=true,modifier=Modifier.fillMaxWidth())
                Button(enabled=!busy&&name.isNotBlank(),onClick={
                    val key=date.toString()
                    val snapshot=ReportSnapshot(UUID.randomUUID().toString(),name.trim(),key,System.currentTimeMillis(),
                        ctx.getSharedPreferences("daily_web_tanks",0).getString(key,null),
                        ctx.getSharedPreferences("daily_web_flows",0).getString(key,null),
                        ctx.getSharedPreferences("daily_web_branches",0).getString(key,null))
                    busy=true
                    scope.launch{
                        try{snapshot.details();dao.insert(snapshot);message=tr("تم حفظ النسخة محلياً","Snapshot saved locally")}
                        catch(e:Exception){message=tr("تعذر حفظ التقرير","Unable to save report")}
                        finally{busy=false}
                    }
                }){Text(tr("حفظ التقرير","Save report"))}
            }
        }
        if(message.isNotEmpty())Text(message)
        OutlinedTextField(search,{search=it},label={Text(tr("بحث بالاسم أو التاريخ","Search name or date"))},singleLine=true,modifier=Modifier.fillMaxWidth())
        Text(tr("أرشيف التقارير","Saved reports")+" ("+reports.size+")",style=MaterialTheme.typography.titleMedium)
        val filtered=reports.filter{it.matches(search)}
        if(filtered.isEmpty())Text(tr("لا توجد تقارير مطابقة","No matching reports"))
        filtered.forEach{r->
            Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),modifier=Modifier.fillMaxWidth()){
                Column(Modifier.padding(12.dp)){
                    Text(r.name,style=MaterialTheme.typography.titleMedium)
                    Text(r.reportDate)
                    Row{
                        TextButton(onClick={preview=r}){Text(tr("عرض","View"))}
                        TextButton(enabled=!busy,onClick={restoring=r}){Text(tr("استعادة","Restore"))}
                        TextButton(enabled=!busy,onClick={deleting=r}){Text(tr("حذف","Delete"))}
                    }
                }
            }
        }
    }
    preview?.let{FullReportPreview(ar,it){preview=null}}
    restoring?.let{r->
        AlertDialog(onDismissRequest={restoring=null},title={Text(tr("استعادة التقرير؟","Restore report?"))},text={Text(tr("سيتم استبدال بيانات التاريخ ","Replace data for ")+r.reportDate+tr(" بالنسخة المحفوظة. تحفظ نسخة احتياطية من البيانات الحالية المختلفة أولاً."," with this snapshot. Different existing data is backed up first."))},confirmButton={TextButton(onClick={
            restoring=null;busy=true
            scope.launch{
                try{val restored=ReportRestore.restore(ctx,dao,r);message=tr("تمت الاستعادة","Report restored");onRestored(restored)}
                catch(e:Exception){message=tr("تعذرت الاستعادة؛ راجع النسخة الاحتياطية","Restore failed; check backup")}
                finally{busy=false}
            }
        }){Text(tr("استعادة","Restore"))}},dismissButton={TextButton(onClick={restoring=null}){Text(tr("إلغاء","Cancel"))}})
    }
    deleting?.let{r->AlertDialog(onDismissRequest={deleting=null},title={Text(tr("حذف النسخة المحفوظة؟","Delete saved snapshot?"))},text={Text(r.name)},confirmButton={TextButton(onClick={deleting=null;busy=true;scope.launch{try{dao.delete(r);message=tr("تم الحذف","Deleted")}catch(e:Exception){message=tr("تعذر الحذف","Unable to delete")}finally{busy=false}}}){Text(tr("حذف","Delete"))}},dismissButton={TextButton(onClick={deleting=null}){Text(tr("إلغاء","Cancel"))}})}
}
