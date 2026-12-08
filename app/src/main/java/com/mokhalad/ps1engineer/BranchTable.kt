package com.mokhalad.ps1engineer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.text.NumberFormat
import java.util.Locale
import org.json.JSONObject
import org.json.JSONArray

internal data class BranchDay(val rows:List<BranchEntry>,val notes:String="")
internal fun decodeBranches(raw:String?):BranchDay {
    if(raw==null)return BranchDay(BranchMath.empty())
    val obj=JSONObject(raw);val arr=obj.getJSONArray("rows")
    val rows=(0 until arr.length()).map{i->
        val r=arr.getJSONObject(i)
        fun n(k:String)=if(r.isNull(k))null else r.getDouble(k)
        BranchEntry(r.getString("name"),n("avail"),n("free"),n("pump"),n("receive"))
    }
    return BranchDay(BranchMath.names.map{k->rows.firstOrNull{it.name==k}?:BranchEntry(k)},obj.optString("notes"))
}
private fun encodeBranches(day:BranchDay):String{
    val arr=JSONArray()
    day.rows.forEach{r->arr.put(JSONObject().put("name",r.name).put("avail",r.availBbl?:JSONObject.NULL).put("free",r.freeM3?:JSONObject.NULL).put("pump",r.pump?:JSONObject.NULL).put("receive",r.receive?:JSONObject.NULL))}
    return JSONObject().put("rows",arr).put("notes",day.notes).toString()
}
@Composable
internal fun BranchTable(ar:Boolean,panel:Color,accent:Color,alpha:Float,date:LocalDate,auto:BranchEntry?){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val prefs=remember{ctx.getSharedPreferences("daily_web_branches",0)}
    var error by remember(date){mutableStateOf("")}
    var day by remember(date){mutableStateOf(runCatching{decodeBranches(prefs.getString(date.toString(),null))}.getOrElse{error=tr("تعذر قراءة السجل","Unable to read register");BranchDay(BranchMath.empty())})}
    fun save(next:BranchDay){if(prefs.edit().putString(date.toString(),encodeBranches(next)).commit())day=next else error=tr("تعذر الحفظ","Unable to save")}
    fun update(i:Int,r:BranchEntry){save(day.copy(rows=day.rows.mapIndexed{j,v->if(i==j)r else v}))}
    val rows=day.rows.map{if(it.name=="PS1")auto?:BranchEntry("PS1")else it}
    val totals=BranchMath.totals(rows)
    val fmt=remember{NumberFormat.getNumberInstance(Locale.US).apply{maximumFractionDigits=0}}
    fun show(v:Double?)=v?.let{fmt.format(it)}?:"—"
    val focus=remember(date){List(12){FocusRequester()}}
    var clip by remember(date){mutableStateOf<BranchEntry?>(null)}
    var clear by remember(date){mutableStateOf(false)}
    Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(tr("جدول التفرعات","Branches / Stations"),style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                TextButton(onClick={clear=true}){Text(tr("مسح","Clear"))}
            }
            Text(tr("صف PS1 تلقائي من آخر فترة ساعتين، وليس الإجمالي اليومي. حسابات نسخة الويب غير معتمدة تشغيلياً.","PS1 is automatic from the last qualifying two-hour interval, not the daily total. Legacy calculations are not operationally validated."),style=MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth()){
                Column(Modifier.width(78.dp)){
                    Cell(tr("المحطة","Station"),78,64,accent)
                    rows.forEach{Cell(it.name,78,48,accent)}
                    Cell(tr("المجموع","Total"),78,48,accent)
                }
                Column(Modifier.weight(1f).horizontalScroll(rememberScrollState())){
                    Row{
                        listOf(tr("متاح BBL","Available BBL"),tr("فراغ BBL","Free BBL"),tr("ضخ 2HR M³","Pump 2HR M³"),tr("استلام 2HR M³","Receive 2HR M³")).forEach{Cell(it,110,64,accent)}
                        Cell(tr("إجراءات","Actions"),174,64,accent)
                    }
                    rows.forEachIndexed{i,r->
                        Row(verticalAlignment=Alignment.CenterVertically){
                            if(i==0){
                                listOf(r.availBbl,r.freeM3?.times(WebTankMath.M3_TO_BARREL),r.pump,r.receive).forEach{Cell(show(it),110,48,accent)}
                            }else{
                                listOf(r.availBbl,r.freeM3,r.pump,r.receive).forEachIndexed{j,v->
                                    val index=(i-1)*4+j
                                    InlineReadingCell(v?.toString()?:"",110,focus[index],focus.getOrNull(index+1)){s->
                                        val n=parseNumber(s);val old=day.rows[i]
                                        update(i,when(j){0->old.copy(availBbl=n);1->old.copy(freeM3=n);2->old.copy(pump=n);else->old.copy(receive=n)})
                                    }
                                }
                            }
                            Row(Modifier.width(174.dp).height(48.dp),verticalAlignment=Alignment.CenterVertically){
                                TextButton(onClick={clip=r},modifier=Modifier.weight(1f),contentPadding=PaddingValues(0.dp)){Text(tr("نسخ","Copy"),style=MaterialTheme.typography.labelSmall)}
                                TextButton(onClick={clip=r;update(i,BranchEntry(r.name))},enabled=i!=0,modifier=Modifier.weight(1f),contentPadding=PaddingValues(0.dp)){Text(tr("قص","Cut"),style=MaterialTheme.typography.labelSmall)}
                                TextButton(onClick={clip?.let{update(i,it.copy(name=r.name))}},enabled=i!=0&&clip!=null,modifier=Modifier.weight(1f),contentPadding=PaddingValues(0.dp)){Text(tr("لصق","Paste"),style=MaterialTheme.typography.labelSmall)}
                            }
                        }
                    }
                    Row{totals.forEach{Cell(show(it),110,48,accent)};Cell("",174,48,accent)}
                }
            }
            Text(tr("تنبيه الوحدات: عمود الفراغ اليدوي يحفظ القيمة الخام كما في الويب، ويحوّل المجموع من M³ إلى BBL.","Unit note: manual free-volume input stores the raw value as in the web version; total converts from M³ to BBL."),style=MaterialTheme.typography.bodySmall)
            OutlinedTextField(day.notes,{save(day.copy(notes=it.take(8000)))},label={Text(tr("ملاحظات مشتركة","Shared notes"))},modifier=Modifier.fillMaxWidth(),minLines=3,maxLines=5)
        }
    }
    if(clear)AlertDialog(onDismissRequest={clear=false},title={Text(tr("مسح الإدخال اليدوي والملاحظات؟","Clear manual entries and notes?"))},confirmButton={TextButton(onClick={save(BranchDay(BranchMath.empty()));clear=false}){Text(tr("تأكيد","Confirm"))}},dismissButton={TextButton(onClick={clear=false}){Text(tr("إلغاء","Cancel"))}})
    if(error.isNotEmpty())AlertDialog(onDismissRequest={error=""},text={Text(error)},confirmButton={TextButton(onClick={error=""}){Text("OK")}})
}
