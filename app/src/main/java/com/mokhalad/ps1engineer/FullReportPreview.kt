package com.mokhalad.ps1engineer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.NumberFormat
import java.util.Locale

@Composable internal fun FullReportPreview(ar:Boolean,report:ReportSnapshot,onClose:()->Unit){
    fun tr(a:String,e:String)=if(ar)a else e
    val details=remember(report){runCatching{report.details()}.getOrNull()}
    val fmt=remember{NumberFormat.getNumberInstance(Locale.US).apply{maximumFractionDigits=2}}
    fun show(n:Double?)=n?.let{fmt.format(it)}?:"—"
    val accent=MaterialTheme.colorScheme.primary
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(modifier=Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surface){
            Column(Modifier.fillMaxSize().padding(12.dp)){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text(report.name,modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    TextButton(onClick=onClose){Text(tr("إغلاق","Close"))}
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Text(report.reportDate)
                    ExportActions(ar,details?.let{ExportReport(report.name,it.branches.notes+" | Legacy calculations; verify before use.",reportTables(java.time.LocalDate.parse(report.reportDate),it,setOf("summary","tanks","receive","pump","branches"),it.summary.tanks.toSet(),WebFlowMath.receive.toSet(),WebFlowMath.pump.toSet(),it.summary.rows.map{r->r.row.hour}.toSet()+it.flow.received.map{r->r.hour}+it.flow.pumped.map{r->r.hour},"both"))})
                    Text(tr("نسخة للعرض فقط — المعادلات الأصلية غير معتمدة تشغيلياً","Read-only snapshot — legacy calculations not operationally validated"))
                    if(details==null)Text(tr("تعذر قراءة التقرير","Unable to read report"))
                    else{
                        val s=details.summary
                        listOf(tr("المخزون الكلي","Total stock") to s.latest?.m3?.get(0),tr("غير المتاح","Unavailable") to s.latest?.m3?.get(1),tr("المتاح","Available") to s.latest?.m3?.get(2),tr("الفراغ","Free volume") to s.latest?.m3?.get(3),tr("الاستلام","Received") to s.received,tr("الضخ","Pumped") to s.pumped).forEach{(label,value)->
                            Text(label+": "+show(value)+" M³ / "+show(value?.times(WebTankMath.M3_TO_BARREL))+" BBL")
                        }
                        Text(tr("نسبة الامتلاء","Fill rate")+": "+show(s.fill)+" %")
                        Text(tr("خط الموازنة","Balancing line")+": "+details.flow.balanced.ifBlank{"—"})
                        Text(tr("قراءات الخزانات","Tank readings"),style=MaterialTheme.typography.titleMedium)
                        ReadOnlyGrid(listOf("HR")+s.tanks.flatMap{listOf(it+" LEVEL",it+" Δ")}+listOf("Stock M³","Unavailable M³","Available M³","Free M³","Stock BBL","Unavailable BBL","Available BBL","Free BBL"),s.rows.map{r->listOf(r.row.hour)+s.tanks.flatMap{listOf(show(r.row.levels[it]),show(r.diffs[it]))}+(r.m3+r.barrels).map{show(it)}},accent)
                        Text(tr("الاستلام","Received"),style=MaterialTheme.typography.titleMedium)
                        ReadOnlyGrid(listOf("HR")+WebFlowMath.receive.flatMap{listOf(it+" 2HR",it+" ACC")},details.receive.map{r->listOf(r.row.hour)+WebFlowMath.receive.flatMap{listOf(show(r.row.values[it]),show(r.accum[it]?.takeIf{v->v!=0.0}))}},accent)
                        Text(tr("الضخ","Pumped"),style=MaterialTheme.typography.titleMedium)
                        ReadOnlyGrid(listOf("HR")+WebFlowMath.pump.flatMap{listOf(it+" 2HR",it+" ACC")},details.pump.map{r->listOf(r.row.hour)+WebFlowMath.pump.flatMap{listOf(show(r.row.values[it]),show(r.accum[it]?.takeIf{v->v!=0.0}))}},accent)
                        Text(tr("التفرعات","Branches"),style=MaterialTheme.typography.titleMedium)
                        val b=details.branchRows
                        ReadOnlyGrid(listOf("Station","Available BBL","Free BBL","Pump M³","Receive M³"),b.map{listOf(it.name,show(it.availBbl),show(it.freeM3?.times(WebTankMath.M3_TO_BARREL)),show(it.pump),show(it.receive))}+listOf(listOf("TOTAL")+BranchMath.totals(b).map{show(it)}),accent)
                        Text(tr("الملاحظات","Notes"),style=MaterialTheme.typography.titleMedium)
                        Text(details.branches.notes.ifBlank{"—"})
                    }
                }
            }
        }
    }
}
@Composable private fun ReadOnlyGrid(headers:List<String>,rows:List<List<String>>,accent:Color){
    Column(Modifier.horizontalScroll(rememberScrollState())){
        Row{headers.forEach{Cell(it,110,56,accent)}}
        rows.forEach{row->Row{row.forEach{Cell(it,110,36,MaterialTheme.colorScheme.onSurface)}}}
    }
}
