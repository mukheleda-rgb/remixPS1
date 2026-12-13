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
import java.io.File
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import kotlinx.coroutines.CancellationException

@Composable internal fun AdvisoryScreen(ar:Boolean,date:LocalDate,modifier:Modifier=Modifier,openGuide:(Int)->Unit){
    fun tr(a:String,e:String)=if(ar)a else e
    fun group(kind:String)=when(kind){"tank"->tr("الخزانات","Tanks");"receive"->tr("الاستلام","Receive");else->tr("الضخ","Pump")}
    val ctx=LocalContext.current
    var revision by remember{mutableIntStateOf(0)}
    val result by produceState<Result<ReadingReview>?>(null,date,revision){
        value=null
        value=withContext(Dispatchers.IO){runCatching{
            val key=date.toString()
            val tank=decodeTable(ctx.getSharedPreferences("daily_web_tanks",0).getString(key,null))
            val flow=loadFlow(ctx.getSharedPreferences("daily_web_flows",0).getString(key,null))
            reviewReadings(tank,flow)
        }}
    }
    val guide=remember{File(ctx.filesDir,"technical-guide.pdf")}
    var query by remember{mutableStateOf("")}
    var request by remember{mutableStateOf("")}
    var searchRevision by remember{mutableIntStateOf(0)}
    val hits by produceState<Result<Pair<List<Int>,Boolean>>?>(null,request,searchRevision){
        value=null
        if(request.isNotBlank()&&guide.exists())value=withContext(Dispatchers.IO){try{Result.success(searchGuide(ctx,guide,request))}catch(e:CancellationException){throw e}catch(e:Exception){Result.failure(e)}}
    }
    Column(modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text(tr("مراجعة محلية للقراءات","Local reading review"),style=MaterialTheme.typography.titleLarge)
        Text(date.toString())
        Text(tr("مساعد قائم على قواعد فحص البيانات، وليس نموذج ذكاء اصطناعي أو نظام تحكم. لا يثبت سلامة التشغيل ولا يغير القراءات.","Rule-based data review, not an AI model or control system. It does not establish operational safety or change readings."))
        OutlinedButton(onClick={revision++}){Text(tr("تحديث المراجعة","Refresh review"))}
        val loaded=result
        if(loaded==null)CircularProgressIndicator()
        else if(loaded.isFailure)Text(tr("تعذر قراءة السجل المحلي","Unable to read local register"))
        else loaded.getOrThrow().coverage.forEach{(kind,c)->
            Card(Modifier.fillMaxWidth()){
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text(group(kind),style=MaterialTheme.typography.titleMedium)
                    Text(tr("مدخلة: ","Entered: ")+c.entered)
                    Text(tr("فارغة: ","Missing: ")+c.missing)
                    Text(tr("غير رقمية منتهية: ","Non-finite: ")+c.invalid)
                    if(c.entered==0)Text(tr("لا توجد قراءات مدخلة","No entered readings"))
                }
            }
        }
        if(loaded?.isSuccess==true){
            val review=loaded.getOrThrow()
            var showGaps by remember(date){mutableStateOf(false)}
            if(review.gaps.isNotEmpty()){
                OutlinedButton(onClick={showGaps=!showGaps}){Text(
                    if(showGaps)tr("إخفاء تفاصيل القراءات","Hide reading details")
                    else tr("عرض القراءات الناقصة حسب الساعة","Show reading gaps by hour")
                )}
                if(showGaps)Card(Modifier.fillMaxWidth()){
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        review.gaps.forEach{gap->
                            Text("${gap.hour} · ${group(gap.kind)}: "+
                                tr("فارغة","Missing")+" ${gap.missing} · "+tr("غير صالحة","Invalid")+" ${gap.invalid}")
                        }
                    }
                }
            }
            val summary=remember(date,review,ar){dailyReviewSummary(date,review.coverage,ar)}
            var confirmShare by remember{mutableStateOf(false)}
            var copied by remember(summary){mutableStateOf(false)}
            Card(Modifier.fillMaxWidth()){
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(summary)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedButton(onClick={
                            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Reading review",summary))
                            copied=true
                        }){Text(tr("نسخ","Copy"))}
                        OutlinedButton(onClick={confirmShare=true}){Text(tr("مشاركة","Share"))}
                    }
                    if(copied)Text(tr("تم النسخ","Copied"))
                }
            }
            if(confirmShare)AlertDialog(onDismissRequest={confirmShare=false},
                title={Text(tr("مشاركة الملخص؟","Share summary?"))},
                text={Text(tr("قد يحتوي الملخص على معلومات تشغيلية خاصة. اختر جهة مشاركة مصرحاً لها فقط.","The summary may contain private operational information. Choose only an authorized recipient."))},
                confirmButton={TextButton(onClick={
                    confirmShare=false
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,summary)},null))
                }){Text(tr("متابعة","Continue"))}},
                dismissButton={TextButton(onClick={confirmShare=false}){Text(tr("إلغاء","Cancel"))}})
        }
        Text(tr("لا تشمل المراجعة خانة الموازنة المحسوبة. الخانات الفارغة ليست دليلاً على خلل ميداني.","Calculated balancing cells are excluded. Missing cells do not establish a field fault."))
        Text(tr("البحث المرجعي في الدليل المحلي","Local guide reference search"),style=MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick={openGuide(1)}){Text(tr("فتح الدليل الفني","Open technical guide"))}
        if(guide.exists()){
            OutlinedTextField(query,{query=it.take(200)},label={Text(tr("كلمة أو عبارة","Word or phrase"))},singleLine=true,modifier=Modifier.fillMaxWidth())
            Button(enabled=normalizeGuideText(query).isNotBlank(),onClick={request=query.trim();searchRevision++}){Text(tr("بحث","Search"))}
            if(request.isNotBlank()){
                val found=hits
                if(found==null)CircularProgressIndicator()
                else if(found.isFailure)Text(tr("تعذر البحث في الدليل","Unable to search guide"))
                else{
                    val (pages,hasText)=found.getOrThrow()
                    Text(if(!hasText)tr("لا توجد طبقة نصية قابلة للبحث","No searchable text layer")else tr("الصفحات المطابقة: ","Matching pages: ")+pages.size)
                    pages.forEach{n->TextButton(onClick={openGuide(n)}){Text(tr("الدليل الفني — صفحة ","Technical guide — page ")+n)}}
                }
            }
        }else Text(tr("استورد الدليل الخاص أولاً","Import your private guide first"))
        Text(tr("نتائج البحث مراجع نصية وليست توصيات تشغيلية.","Search results are textual references, not operating recommendations."))
    }
}
