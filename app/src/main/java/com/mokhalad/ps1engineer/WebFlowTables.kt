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
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.text.NumberFormat
import java.util.Locale

internal data class FlowDay(val received:List<WebFlowMath.Row>,val pumped:List<WebFlowMath.Row>,val balanced:String)
internal fun loadFlow(raw:String?):FlowDay{
    if(raw==null)return FlowDay(WebFlowMath.empty(),WebFlowMath.empty(),"WQ")
    val o=JSONObject(raw)
    fun rows(key:String):List<WebFlowMath.Row>{
        val a=o.getJSONArray(key)
        return (0 until a.length()).map{i->val r=a.getJSONObject(i);val v=r.getJSONObject("values");WebFlowMath.Row(r.getString("hour"),v.keys().asSequence().associateWith{if(v.isNull(it))null else v.getDouble(it)})}
    }
    return FlowDay(rows("received"),rows("pumped"),o.optString("balanced","WQ"))
}
internal fun encodeFlow(day:FlowDay):String{
    fun rows(list:List<WebFlowMath.Row>):JSONArray=JSONArray().apply{list.forEach{r->val v=JSONObject();r.values.forEach{(k,n)->v.put(k,n?:JSONObject.NULL)};put(JSONObject().put("hour",r.hour).put("values",v))}}
    return JSONObject().put("received",rows(day.received)).put("pumped",rows(day.pumped)).put("balanced",day.balanced).toString()
}
@Composable
internal fun WebFlowTables(ar:Boolean,panel:Color,accent:Color,alpha:Float,date:LocalDate,tankVersion:Int){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val prefs=remember{ctx.getSharedPreferences("daily_web_flows",0)}
    val tanks=remember{ctx.getSharedPreferences("daily_web_tanks",0)}
    var error by remember{mutableStateOf("")}
    var day by remember(date){mutableStateOf(runCatching{loadFlow(prefs.getString(date.toString(),null))}.getOrElse{error=tr("تعذر فتح السجل","Unable to open register");loadFlow(null)})}
    val tank=remember(date,tankVersion){runCatching{decodeTable(tanks.getString(date.toString(),null))}.getOrElse{decodeTable(null)}}
    fun save(next:FlowDay){runCatching{prefs.edit().putString(date.toString(),encodeFlow(next)).apply();day=next}.onFailure{error=tr("تعذر تحديث البيانات","Unable to update data")}}
    val receiveLabels = rememberColumnLabels("receive", WebFlowMath.receive)
    val pumpLabels = rememberColumnLabels("pump", WebFlowMath.pump)
    val overrides=remember(day,tank){if(day.balanced in WebFlowMath.receive)mapOf(day.balanced to WebFlowMath.balance(day.balanced,day.received,day.pumped,tank)) else emptyMap()}
    val receive=remember(day.received,overrides){WebFlowMath.compute(day.received,WebFlowMath.receive,overrides)}
    val pump=remember(day.pumped){WebFlowMath.compute(day.pumped,WebFlowMath.pump)}
    Text(tr("النفط المستلم","Oil received"),style=MaterialTheme.typography.titleLarge)
    Text(tr("محطة الموازنة — حساب نسخة الويب غير معتمد تشغيلياً","Balancing station — legacy formula, not operationally validated"),style=MaterialTheme.typography.bodySmall)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        (listOf("")+WebFlowMath.receive).forEach{k->FilterChip(day.balanced==k,{save(day.copy(balanced=k))},{Text(if(k.isBlank())tr("بدون موازنة","No balancing") else receiveLabels.label(k))})}
    }
    FlowGrid(ar,tr("جدول الاستلام","Receive table"),WebFlowMath.receive,day.received,receive,day.balanced,panel,Color(0xFF44A66B),alpha,receiveLabels,{save(day.copy(received=it))})
    Text(tr("النفط المضخوخ","Oil pumped"),style=MaterialTheme.typography.titleLarge)
    FlowGrid(ar,tr("جدول الضخ","Pump table"),WebFlowMath.pump,day.pumped,pump,"",panel,accent,alpha,pumpLabels,{save(day.copy(pumped=it))})
    if(error.isNotBlank())AlertDialog(onDismissRequest={error=""},text={Text(error)},confirmButton={TextButton(onClick={error=""}){Text("OK")}})
}
@Composable private fun FlowGrid(ar:Boolean,title:String,pipes:List<String>,raw:List<WebFlowMath.Row>,computed:List<WebFlowMath.Result>,readOnly:String,panel:Color,accent:Color,alpha:Float,labels:ColumnLabels,save:(List<WebFlowMath.Row>)->Unit){
    fun tr(a:String,e:String)=if(ar)a else e
    val writable=pipes.filter{it!=readOnly}
    val focus=remember(writable,raw.size){List(raw.size*writable.size){FocusRequester()}}
    val fmt=remember{NumberFormat.getNumberInstance(Locale.US).apply{maximumFractionDigits=0}}
    fun display(n:Double?)=n?.let{fmt.format(it)}?:"—"
    var renameColumn by remember { mutableStateOf<String?>(null) }
    var clip by remember{mutableStateOf<Map<String,Double?>?>(null)}
    var clear by remember{mutableStateOf(false)}
    fun replace(i:Int,row:WebFlowMath.Row){save(raw.mapIndexed{j,r->if(i==j)row else r})}
    Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(title,modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                TextButton(onClick={clear=true}){Text(tr("مسح الكل","Clear all"))}
            }
            Row(Modifier.fillMaxWidth()){
                Column(Modifier.width(78.dp)){
                    Cell(tr("الوقت","Time"),78,64,accent)
                    raw.forEachIndexed{i,r->InlineReadingCell(r.hour,78,null,null,true){replace(i,raw[i].copy(hour=it))}}
                    Cell(tr("المجموع","Total"),78,48,accent)
                }
                Column(Modifier.weight(1f).horizontalScroll(rememberScrollState())){
                    Row{
                        pipes.forEach{k->Column{Cell(labels.label(k),178,32,accent){renameColumn=k};Row{Cell("2HR",100,32,accent);Cell("ACC",78,32,accent)}}}
                        Cell(tr("إجراءات","Actions"),174,64,accent)
                    }
                    computed.forEachIndexed{i,r->
                        Row(verticalAlignment=Alignment.CenterVertically){
                            pipes.forEach{k->
                                if(k==readOnly)Cell(display(r.row.values[k]),100,48,accent)
                                else{
                                    val n=i*writable.size+writable.indexOf(k)
                                    InlineReadingCell(raw[i].values[k]?.toString()?:"",100,focus[n],focus.getOrNull(n+1)){s->
                                        replace(i,raw[i].copy(values=raw[i].values+(k to parseNumber(s))))
                                    }
                                }
                                Cell(display(r.accum[k]?.takeIf{it!=0.0}),78,48,accent)
                            }
                            Row(Modifier.width(174.dp).height(48.dp),verticalAlignment=Alignment.CenterVertically){
                                listOf(tr("نسخ","Copy"),tr("قص","Cut"),tr("لصق","Paste")).forEachIndexed{j,label->
                                    Box(Modifier.weight(1f).fillMaxHeight().clickable(enabled=j!=2||clip!=null){
                                        when(j){
                                            0->clip=writable.associateWith{raw[i].values[it]}
                                            1->{clip=writable.associateWith{raw[i].values[it]};replace(i,raw[i].copy(values=raw[i].values-writable.toSet()))}
                                            2->replace(i,raw[i].copy(values=raw[i].values+writable.associateWith{clip?.get(it)}))
                                        }
                                    },contentAlignment=Alignment.Center){Text(label,style=MaterialTheme.typography.labelSmall)}
                                }
                            }
                        }
                    }
                    Row{pipes.forEach{k->Cell(display(computed.lastOrNull()?.accum?.get(k)?.takeIf{it!=0.0}),178,48,accent)};Cell("",174,48,accent)}
                }
            }
            val total=WebFlowMath.total(computed,pipes)
            Text(tr("المجموع الكلي","Grand total")+" = "+display(total)+" M³ · "+display(total*WebTankMath.M3_TO_BARREL)+" BBL",color=accent,style=MaterialTheme.typography.titleSmall)
        }
    }
    renameColumn?.let { key -> RenameTableColumn(ar, key, labels) { renameColumn = null } }
    if(clear)AlertDialog(onDismissRequest={clear=false},title={Text(tr("مسح جميع القراءات؟","Clear all readings?"))},confirmButton={TextButton(onClick={save(raw.map{it.copy(values=emptyMap())});clear=false}){Text(tr("تأكيد","Confirm"))}},dismissButton={TextButton(onClick={clear=false}){Text(tr("إلغاء","Cancel"))}})
}
