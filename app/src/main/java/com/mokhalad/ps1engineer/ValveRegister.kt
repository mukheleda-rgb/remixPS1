package com.mokhalad.ps1engineer
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class ValveEntry(val id:String,val name:String,val area:String,val type:String,val condition:String,val status:String,val notes:String,val page:Int,val updated:Long)
internal fun decodeValves(raw:String?):List<ValveEntry>{
    val a=JSONArray(raw?:"[]")
    return (0 until a.length()).map{i->val o=a.getJSONObject(i);ValveEntry(o.getString("id"),o.getString("name"),o.optString("area"),o.optString("type"),o.optString("condition"),o.optString("status","unknown"),o.optString("notes"),o.optInt("page",0),o.optLong("updated"))}
}
internal fun encodeValves(rows:List<ValveEntry>)=JSONArray().apply{rows.forEach{v->put(JSONObject().put("id",v.id).put("name",v.name).put("area",v.area).put("type",v.type).put("condition",v.condition).put("status",v.status).put("notes",v.notes).put("page",v.page).put("updated",v.updated))}}.toString()
@Composable internal fun ValveRegister(ar:Boolean,modifier:Modifier=Modifier,locate:(Int)->Unit){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current;val prefs=remember{ctx.getSharedPreferences("local_valve_register",0)}
    var rows by remember{mutableStateOf(runCatching{decodeValves(prefs.getString("rows",null))}.getOrDefault(emptyList()))}
    var query by remember{mutableStateOf("")};var filter by remember{mutableStateOf("all")};var editing by remember{mutableStateOf<ValveEntry?>(null)};var deleting by remember{mutableStateOf<ValveEntry?>(null)};var msg by remember{mutableStateOf("")}
    fun save(next:List<ValveEntry>){if(prefs.edit().putString("rows",encodeValves(next)).commit())rows=next else msg=tr("تعذر الحفظ","Save failed")}
    fun status(s:String)=when(s){"open"->tr("مفتوح","Open");"closed"->tr("مغلق","Closed");else->tr("غير معلوم","Unknown")}
    val shown=rows.filter{v->(filter=="all"||v.status==filter)&&listOf(v.name,v.area,v.type,v.condition,v.notes).any{it.contains(query,ignoreCase=true)}}.sortedBy{it.name}
    Column(modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(tr("سجل محلي للحالات المبلغ عنها فقط. لا يوجد اتصال أو تحكم بالمعدات ولا تحقق من الحالة الميدانية.","Local reported-state register only. No equipment connection, control or live state verification."),style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(query,{query=it},label={Text(tr("بحث بالاسم أو الموقع أو النوع","Search name, area or type"))},modifier=Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState())){listOf("all","unknown","open","closed").forEach{s->FilterChip(filter==s,{filter=s},{Text(if(s=="all")tr("الكل","All")else status(s))});Spacer(Modifier.width(4.dp))}}
        Button(onClick={editing=ValveEntry(UUID.randomUUID().toString(),"","","","","unknown","",0,0)}){Text(tr("إضافة سجل صمام","Add valve record"))}
        Text(tr("عدد السجلات: ","Records: ")+shown.size)
        if(msg.isNotBlank())Text(msg)
        shown.forEach{v->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
            Text(v.name,style=MaterialTheme.typography.titleMedium);Text(v.area+" · "+v.type);Text(tr("الحالة المسجلة: ","Recorded state: ")+status(v.status)+" · "+v.condition);Text(v.notes);if(v.updated>0)Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(v.updated)),style=MaterialTheme.typography.labelSmall)
            Row{TextButton(onClick={editing=v}){Text(tr("تعديل","Edit"))};TextButton(onClick={deleting=v}){Text(tr("حذف","Delete"))};TextButton(enabled=v.page>0,onClick={locate(v.page)}){Text(tr("صفحة المخطط","Diagram page"))}}
        }}}
        ExportActions(ar,ExportReport("PS1 Valve register","Reported records only; not verified live equipment state.",listOf(ExportTable("Valves",listOf("Name","Area","Type","Condition","Recorded status","Notes","Page"),shown.map{listOf(it.name,it.area,it.type,it.condition,it.status,it.notes,it.page.toString())}))))
    }
    editing?.let{v->
        var name by remember(v.id){mutableStateOf(v.name)};var area by remember(v.id){mutableStateOf(v.area)};var type by remember(v.id){mutableStateOf(v.type)};var condition by remember(v.id){mutableStateOf(v.condition)};var state by remember(v.id){mutableStateOf(v.status)};var notes by remember(v.id){mutableStateOf(v.notes)};var page by remember(v.id){mutableStateOf(if(v.page>0)v.page.toString()else "")}
        AlertDialog(onDismissRequest={editing=null},title={Text(tr("بيانات الصمام","Valve record"))},text={Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState())){
            OutlinedTextField(name,{name=it},label={Text(tr("الاسم","Name"))});OutlinedTextField(area,{area=it},label={Text(tr("الموقع","Area"))});OutlinedTextField(type,{type=it},label={Text(tr("النوع","Type"))});OutlinedTextField(condition,{condition=it},label={Text(tr("الوضع الفني المسجل","Recorded condition"))})
            listOf("unknown","open","closed").forEach{s->Row{RadioButton(state==s,{state=s});Text(status(s),Modifier.padding(top=12.dp))}}
            OutlinedTextField(notes,{notes=it},label={Text(tr("ملاحظات","Notes"))});OutlinedTextField(page,{page=it},label={Text(tr("رقم صفحة المخطط","Diagram page number"))})
        }},confirmButton={TextButton(enabled=name.isNotBlank()&&(page.isBlank()||(page.toIntOrNull()?:0)>0),onClick={val next=v.copy(name=name.trim(),area=area,type=type,condition=condition,status=state,notes=notes,page=page.toIntOrNull()?:0,updated=System.currentTimeMillis());save(rows.filterNot{it.id==v.id}+next);editing=null}){Text(tr("حفظ السجل","Save record"))}},dismissButton={TextButton(onClick={editing=null}){Text(tr("إلغاء","Cancel"))}})
    }
    deleting?.let{v->AlertDialog(onDismissRequest={deleting=null},title={Text(tr("حذف السجل؟","Delete record?"))},text={Text(v.name)},confirmButton={TextButton(onClick={save(rows.filterNot{it.id==v.id});deleting=null}){Text(tr("حذف","Delete"))}},dismissButton={TextButton(onClick={deleting=null}){Text(tr("إلغاء","Cancel"))}})}
}
