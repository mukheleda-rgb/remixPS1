package com.mokhalad.ps1engineer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

internal data class ReadingCoverage(val entered:Int,val missing:Int,val invalid:Int)
internal fun readingCoverage(values:List<Double?>):ReadingCoverage =
    ReadingCoverage(values.count{it!=null},values.count{it==null},values.count{it!=null&&!it.isFinite()})

@Composable internal fun AdvisoryScreen(ar:Boolean,date:LocalDate,modifier:Modifier=Modifier,openGuide:()->Unit){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    var revision by remember{mutableIntStateOf(0)}
    val result by produceState<Result<List<Pair<String,ReadingCoverage>>>?>(null,date,revision){
        value=null
        value=withContext(Dispatchers.IO){runCatching{
            val key=date.toString()
            val tank=decodeTable(ctx.getSharedPreferences("daily_web_tanks",0).getString(key,null))
            val flow=loadFlow(ctx.getSharedPreferences("daily_web_flows",0).getString(key,null))
            val keys=WebTankMath.keys+tank.extra.keys
            listOf(
                "tank" to readingCoverage(tank.rows.flatMap{r->keys.map{r.levels[it]}}),
                "receive" to readingCoverage(flow.received.flatMap{r->WebFlowMath.receive.filter{it!=flow.balanced}.map{r.values[it]}}),
                "pump" to readingCoverage(flow.pumped.flatMap{r->WebFlowMath.pump.map{r.values[it]}})
            )
        }}
    }
    Column(modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text(tr("مراجعة محلية للقراءات","Local reading review"),style=MaterialTheme.typography.titleLarge)
        Text(date.toString())
        Text(tr("مساعد قائم على قواعد فحص البيانات، وليس نموذج ذكاء اصطناعي أو نظام تحكم. لا يثبت سلامة التشغيل ولا يغير القراءات.","Rule-based data review, not an AI model or control system. It does not establish operational safety or change readings."))
        OutlinedButton(onClick={revision++}){Text(tr("تحديث المراجعة","Refresh review"))}
        val loaded=result
        if(loaded==null)CircularProgressIndicator()
        else if(loaded.isFailure)Text(tr("تعذر قراءة السجل المحلي","Unable to read local register"))
        else loaded.getOrThrow().forEach{(kind,c)->
            Card(Modifier.fillMaxWidth()){
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text(when(kind){"tank"->tr("الخزانات","Tanks");"receive"->tr("الاستلام","Receive");else->tr("الضخ","Pump")},style=MaterialTheme.typography.titleMedium)
                    Text(tr("مدخلة: ","Entered: ")+c.entered)
                    Text(tr("فارغة: ","Missing: ")+c.missing)
                    Text(tr("غير رقمية منتهية: ","Non-finite: ")+c.invalid)
                    if(c.entered==0)Text(tr("لا توجد قراءات مدخلة","No entered readings"))
                }
            }
        }
        Text(tr("لا تشمل المراجعة خانة الموازنة المحسوبة. الخانات الفارغة ليست دليلاً على خلل ميداني.","Calculated balancing cells are excluded. Missing cells do not establish a field fault."))
        OutlinedButton(onClick=openGuide){Text(tr("فتح الدليل الفني المعتمد","Open technical guide"))}
    }
}
