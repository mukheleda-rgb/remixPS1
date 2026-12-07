package com.mokhalad.ps1engineer

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale
import java.text.NumberFormat

private data class DailyTable(val rows:List<WebTankMath.Row>,val extra:Map<String,Double>)
private fun emptyTable()=DailyTable(WebTankMath.hours.map{WebTankMath.Row(it,emptyMap())},emptyMap())
private fun decodeTable(raw:String?):DailyTable {
    if(raw==null)return emptyTable()
    val obj=JSONObject(raw)
    val arr=obj.getJSONArray("rows")
    val extras=obj.getJSONObject("extra")
    return DailyTable((0 until arr.length()).map{i->
        val r=arr.getJSONObject(i);val levels=r.getJSONObject("levels")
        WebTankMath.Row(r.getString("hour"),levels.keys().asSequence().associateWith{k->if(levels.isNull(k))null else levels.getDouble(k)})
    },extras.keys().asSequence().associateWith{extras.getDouble(it)})
}
private fun encodeTable(t:DailyTable):String {
    val rows=JSONArray()
    t.rows.forEach{r->val levels=JSONObject();r.levels.forEach{(k,v)->levels.put(k,v?:JSONObject.NULL)};rows.put(JSONObject().put("hour",r.hour).put("levels",levels))}
    val extras=JSONObject();t.extra.forEach{(k,v)->extras.put(k,v)}
    return JSONObject().put("rows",rows).put("extra",extras).toString()
}
private fun parseNumber(s:String):Double?=s.trim().map{c->when{c in '٠'..'٩'||c in '۰'..'۹'->Character.digit(c,10).toString();c=='٫'||c==','->".";else->c.toString()}}.joinToString("").toDoubleOrNull()?.takeIf{it.isFinite()}
@Composable
internal fun WebTankTable(ar:Boolean,panel:Color,accent:Color,alpha:Float){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val dates=remember{ctx.getSharedPreferences("station_dashboard",0)}
    val prefs=remember{ctx.getSharedPreferences("daily_web_tanks",0)}
    var date by remember{mutableStateOf(runCatching{LocalDate.parse(dates.getString("date",null))}.getOrDefault(LocalDate.now()))}
    var error by remember{mutableStateOf("")}
    var table by remember(date){mutableStateOf(runCatching{decodeTable(prefs.getString(date.toString(),null))}.getOrElse{error=tr("تعذر قراءة السجل المحفوظ","Saved table could not be read");emptyTable()})}
    fun save(next:DailyTable){if(prefs.edit().putString(date.toString(),encodeTable(next)).commit())table=next else error=tr("تعذر حفظ الجدول","Unable to save table")}
    var filter by remember{mutableStateOf("")}
    var editing by remember{mutableStateOf<Pair<Int,String>?>(null)}
    var input by remember{mutableStateOf("")}
    var addTank by remember{mutableStateOf(false)}
    var tankName by remember{mutableStateOf("")}
    var bonus by remember{mutableStateOf("")}
    var clipboard by remember{mutableStateOf<Map<String,Double?>?>(null)}
    var confirm by remember{mutableStateOf<(() -> Unit)?>(null)}
    val keys=WebTankMath.keys+table.extra.keys
    val shown=if(filter in keys)listOf(filter) else keys
    val computed=remember(table){WebTankMath.compute(table.rows,table.extra.keys.toList(),table.extra.values.sum())}
    val fmt=remember{NumberFormat.getNumberInstance(Locale.US).apply{maximumFractionDigits=0;minimumFractionDigits=0}}
    fun display(v:Double?)=v?.let{fmt.format(it)}?:"—"
    fun replaceRow(i:Int,r:WebTankMath.Row){save(table.copy(rows=table.rows.mapIndexed{j,old->if(i==j)r else old}))}
    Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(tr("جدول قراءات الخزانات","Tank readings table"),style=MaterialTheme.typography.titleLarge)
            Text(tr("معادلات نسخة الويب كما هي — غير معتمدة تشغيلياً بعد","Legacy web equations — not yet operationally validated"),style=MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick={DatePickerDialog(ctx,{_,y,m,d->date=LocalDate.of(y,m+1,d);dates.edit().putString("date",date.toString()).apply();filter=""},date.year,date.monthValue-1,date.dayOfMonth).show()}){Text(date.toString())}
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                FilterChip(filter=="",{filter=""},{Text(tr("الكل","All"))})
                keys.forEach{k->FilterChip(filter==k,{filter=k},{Text(k)})}
            }
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedButton(onClick={tankName="";bonus="";addTank=true}){Text(tr("إضافة خزان","Add tank"))}
                OutlinedButton(onClick={
                    val h=table.rows.lastOrNull()?.hour?.substringBefore(":")?.toIntOrNull()?:-2
                    val next=(if(h+2>24)h+2-24 else h+2).toString().padStart(2,'0')+":00"
                    save(table.copy(rows=table.rows+WebTankMath.Row(next,emptyMap())))
                }){Text(tr("إضافة قراءة","Add row"))}
                OutlinedButton(onClick={confirm={save(table.copy(rows=table.rows.map{it.copy(levels=emptyMap())}))}}){Text(tr("مسح القراءات","Clear readings"))}
                if(filter in table.extra)OutlinedButton(onClick={val k=filter;confirm={save(table.copy(extra=table.extra-k,rows=table.rows.map{it.copy(levels=it.levels-k)}));filter=""}}){Text(tr("حذف الخزان الإضافي","Remove extra tank"))}
            }
            Row(Modifier.fillMaxWidth()){
                Column(Modifier.width(78.dp)){
                    Cell(tr("الوقت","Time"),78,64,accent)
                    computed.forEachIndexed{i,r->Cell(r.row.hour,78,48,accent){input=r.row.hour;editing=i to "@hour"}}
                }
                Column(Modifier.weight(1f).horizontalScroll(rememberScrollState())){
                    Row {
                        shown.forEach{k->Column{Cell(k,156,32,accent);Row{Cell(tr("مستوى","Level"),88,32,accent);Cell(tr("فرق","Diff"),68,32,accent)}}}
                        listOf("BBL","M³").forEach{u->Column{Cell(u,440,32,accent);Row{listOf(tr("الكلي","Total"),tr("غير متاح","Unavailable"),tr("المتاح","Available"),tr("الفراغ","Free")).forEach{Cell(it,110,32,accent)}}}}
                        Cell(tr("إجراءات","Actions"),232,64,accent)
                    }
                    computed.forEachIndexed{i,r->
                        Row(verticalAlignment=Alignment.CenterVertically){
                            shown.forEach{k->
                                Cell(r.row.levels[k]?.toString()?:"—",88,48,accent){input=r.row.levels[k]?.toString()?:"";editing=i to k}
                                val diff=r.diffs[k]
                                Cell(display(diff),68,48,when{diff==null->MaterialTheme.colorScheme.onSurfaceVariant;diff>0->Color(0xFF44A66B);diff<0->MaterialTheme.colorScheme.error;else->MaterialTheme.colorScheme.onSurfaceVariant})
                            }
                            (r.barrels+r.m3).forEach{Cell(display(it),110,48,accent)}
                            Row(Modifier.width(232.dp).height(48.dp),verticalAlignment=Alignment.CenterVertically){
                                listOf(tr("نسخ","Copy"),tr("قص","Cut"),tr("لصق","Paste"),tr("حذف","Delete")).forEachIndexed{j,label->
                                    Box(Modifier.weight(1f).fillMaxHeight().clickable(enabled=j!=2||clipboard!=null){
                                        when(j){
                                            0->clipboard=shown.associateWith{r.row.levels[it]}
                                            1->{clipboard=shown.associateWith{r.row.levels[it]};replaceRow(i,r.row.copy(levels=r.row.levels-shown.toSet()))}
                                            2->replaceRow(i,r.row.copy(levels=r.row.levels+shown.associateWith{clipboard?.get(it)}))
                                            3->confirm={save(table.copy(rows=table.rows.filterIndexed{index,_->index!=i}))}
                                        }
                                    },contentAlignment=Alignment.Center){Text(label,fontSize=11.sp)}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    editing?.let{(i,k)->
        val value=parseNumber(input)
        val valid=if(k=="@hour")Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]|24:00").matches(input.trim()) else input.isBlank()||value!=null
        AlertDialog(onDismissRequest={editing=null},title={Text(if(k=="@hour")tr("وقت القراءة","Reading time") else k)},text={OutlinedTextField(input,{input=it.take(24)},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=if(k=="@hour")KeyboardType.Text else KeyboardType.Decimal),isError=!valid,label={Text(if(k=="@hour")"HH:MM" else tr("المستوى","Level"))})},confirmButton={TextButton(enabled=valid,onClick={
            val r=table.rows[i];replaceRow(i,if(k=="@hour")r.copy(hour=input.trim())else r.copy(levels=r.levels+(k to value)));editing=null
        }){Text(tr("حفظ","Save"))}},dismissButton={TextButton(onClick={editing=null}){Text(tr("إلغاء","Cancel"))}})
    }
    if(addTank){
        val name=tankName.trim().uppercase(Locale.ROOT)
        val capacity=parseNumber(bonus)
        AlertDialog(onDismissRequest={addTank=false},title={Text(tr("إضافة خزان","Add tank"))},text={Column{
            OutlinedTextField(tankName,{tankName=it.take(40)},label={Text(tr("رمز الخزان","Tank code"))})
            OutlinedTextField(bonus,{bonus=it.take(20)},label={Text(tr("الطاقة الإضافية م³","Bonus capacity m³"))},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
        }},confirmButton={TextButton(enabled=name.isNotBlank()&&name !in keys&&(bonus.isBlank()||capacity!=null&&capacity>=0),onClick={save(table.copy(extra=table.extra+(name to (capacity?:0.0))));addTank=false}){Text(tr("إضافة","Add"))}},dismissButton={TextButton(onClick={addTank=false}){Text(tr("إلغاء","Cancel"))}})
    }
    confirm?.let{action->AlertDialog(onDismissRequest={confirm=null},title={Text(tr("تأكيد المسح أو الحذف؟","Confirm removal?"))},confirmButton={TextButton(onClick={confirm=null;action()}){Text(tr("تأكيد","Confirm"))}},dismissButton={TextButton(onClick={confirm=null}){Text(tr("إلغاء","Cancel"))}})}
    if(error.isNotBlank())AlertDialog(onDismissRequest={error=""},text={Text(error)},confirmButton={TextButton(onClick={error=""}){Text("OK")}})
}
@Composable private fun Cell(text:String,width:Int,height:Int,color:Color,click:(()->Unit)?=null){
    val mod=Modifier.width(width.dp).height(height.dp).border(.5.dp,MaterialTheme.colorScheme.outline.copy(alpha=.25f))
    Box(if(click!=null)mod.clickable{click()}else mod,contentAlignment=Alignment.Center){
        Text(text,color=color,fontSize=11.sp,textAlign=TextAlign.Center,modifier=Modifier.padding(3.dp),maxLines=2)
    }
}
