package com.mokhalad.ps1engineer

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import org.json.JSONObject
import org.json.JSONArray

@Composable internal fun CustomReports(ar:Boolean,date:LocalDate,modifier:Modifier=Modifier){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val prefs=remember{ctx.getSharedPreferences("custom_report_templates",0)}
    var start by remember(date){mutableStateOf(date)};var end by remember(date){mutableStateOf(date)}
    var title by remember{mutableStateOf("PS1 Operational Report")};var notes by remember{mutableStateOf("")}
    var units by remember{mutableStateOf("both")}
    val allSections=listOf("summary","tanks","receive","pump","branches")
    var sections by remember{mutableStateOf(allSections.toSet())}
    val current=remember(date){runCatching{dailyDetails(ctx,date)}.getOrNull()}
    val tankKeys=(WebTankMath.keys+current?.tank?.extra?.keys.orEmpty()).distinct()
    var tanks by remember(date){mutableStateOf(tankKeys.toSet())}
    var received by remember{mutableStateOf(WebFlowMath.receive.toSet())};var pumped by remember{mutableStateOf(WebFlowMath.pump.toSet())}
    var hours by remember{mutableStateOf(WebTankMath.hours.toSet())}
    var levels by remember{mutableStateOf(true)};var diffs by remember{mutableStateOf(true)};var acc by remember{mutableStateOf(true)}
    var report by remember{mutableStateOf<ExportReport?>(null)}
    var message by remember{mutableStateOf("")}
    fun datePick(value:LocalDate,onChange:(LocalDate)->Unit){DatePickerDialog(ctx,{_,y,m,d->onChange(LocalDate.of(y,m+1,d))},value.year,value.monthValue-1,value.dayOfMonth).show()}
    Column(modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(tr("منشئ التقارير المخصصة","Custom report builder"),style=MaterialTheme.typography.titleLarge)
        Text(tr("المؤشرات تخص المخزون الكلي للمحطة، وحقول ACC تراكمية منذ بداية اليوم. التفرعات ملخص آخر فترة حسب الويب.","Stock KPIs cover the whole station. ACC is cumulative from start of day. Branches retain the web last-interval summary."),style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(title,{title=it},label={Text(tr("العنوان","Title"))},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(notes,{notes=it},label={Text(tr("الملاحظات والمرجع والمعد","Notes, reference, prepared by"))},modifier=Modifier.fillMaxWidth())
        Row{OutlinedButton(onClick={datePick(start){start=it}}){Text(start.toString())};Spacer(Modifier.width(4.dp));OutlinedButton(onClick={datePick(end){end=it}}){Text(end.toString())}}
        Row{listOf("m3","bbl","both").forEach{u->FilterChip(selected=units==u,onClick={units=u},label={Text(u.uppercase())});Spacer(Modifier.width(4.dp))}}
        Text(tr("أقسام التقرير","Sections"))
        SelectOptions(allSections,sections){sections=it}
        Text(tr("الخزانات","Tanks"));SelectOptions(tankKeys,tanks){tanks=it}
        Text(tr("خطوط الاستلام","Receiving lines"));SelectOptions(WebFlowMath.receive,received){received=it}
        Text(tr("خطوط الضخ","Pumping lines"));SelectOptions(WebFlowMath.pump,pumped){pumped=it}
        Text(tr("الساعات","Hours"));SelectOptions(WebTankMath.hours,hours){hours=it}
        Row{FilterChip(selected=levels,onClick={levels=!levels},label={Text("LEVEL")});FilterChip(selected=diffs,onClick={diffs=!diffs},label={Text("Δ")});FilterChip(selected=acc,onClick={acc=!acc},label={Text("ACC")})}
        Row{
            TextButton(onClick={val o=JSONObject().put("title",title).put("notes",notes).put("units",units).put("sections",JSONArray(sections.toList())).put("tanks",JSONArray(tanks.toList())).put("received",JSONArray(received.toList())).put("pumped",JSONArray(pumped.toList())).put("hours",JSONArray(hours.toList())).put("levels",levels).put("diffs",diffs).put("acc",acc);prefs.edit().putString("template",o.toString()).apply();message=tr("تم حفظ القالب","Template saved")}){Text(tr("حفظ القالب","Save template"))}
            TextButton(onClick={runCatching{val o=JSONObject(prefs.getString("template",null)?:error("No template"));fun set(k:String):Set<String>{val a=o.getJSONArray(k);return (0 until a.length()).map{a.getString(it)}.toSet()};title=o.getString("title");notes=o.optString("notes");units=o.getString("units");sections=set("sections");tanks=set("tanks");received=set("received");pumped=set("pumped");hours=set("hours");levels=o.optBoolean("levels",true);diffs=o.optBoolean("diffs",true);acc=o.optBoolean("acc",true)}.onFailure{message=tr("لا يوجد قالب صالح","No valid template")}}){Text(tr("استعادة القالب","Load template"))}
        }
        Button(onClick={report=null;runCatching{require(!end.isBefore(start)&&java.time.temporal.ChronoUnit.DAYS.between(start,end)<=30);require(sections.isNotEmpty()&&hours.isNotEmpty());val tables=mutableListOf<ExportTable>();var d=start;while(!d.isAfter(end)){val exists=listOf("daily_web_tanks","daily_web_flows","daily_web_branches").any{ctx.getSharedPreferences(it,0).contains(d.toString())};if(exists)tables+=reportTables(d,dailyDetails(ctx,d),sections,tanks,received,pumped,hours,units,levels,diffs,acc);d=d.plusDays(1)};require(tables.isNotEmpty());report=ExportReport(title,notes+" | Legacy calculations; verify units and data.",tables);message=tr("تم إنشاء المعاينة","Preview generated")}.onFailure{message=tr("لا توجد بيانات أو الفترة غير صالحة (31 يوماً كحد أقصى)","No saved data or invalid range (max 31 days)")}}){Text(tr("إنشاء المعاينة","Generate preview"))}
        if(message.isNotBlank())Text(message)
        report?.let{r->ExportActions(ar,r);r.tables.forEach{t->Text(t.title,style=MaterialTheme.typography.titleMedium);Column(Modifier.horizontalScroll(rememberScrollState())){Row{t.headers.forEach{Cell(it,110,48,MaterialTheme.colorScheme.primary)}};t.rows.forEach{row->Row{row.forEach{Cell(it.ifBlank{"—"},110,36,MaterialTheme.colorScheme.onSurface)}}}}}}
    }
}
@Composable private fun SelectOptions(options:List<String>,selected:Set<String>,update:(Set<String>)->Unit){
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        options.forEach{k->FilterChip(selected=k in selected,onClick={update(if(k in selected)selected-k else selected+k)},label={Text(k)})}
    }
}
