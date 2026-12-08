package com.mokhalad.ps1engineer

import android.net.Uri
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

@Composable internal fun SmartEntryScreen(ar:Boolean,date:LocalDate,modifier:Modifier=Modifier,onApplied:()->Unit){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val recognizer=remember{TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)}
    DisposableEffect(recognizer){onDispose{recognizer.close()}}
    val tp=remember{ctx.getSharedPreferences("daily_web_tanks",0)}
    val fp=remember{ctx.getSharedPreferences("daily_web_flows",0)}
    val bp=remember{ctx.getSharedPreferences("daily_web_branches",0)}
    val key=date.toString()
    val loaded=remember(date){runCatching{decodeTable(tp.getString(key,null)) to loadFlow(fp.getString(key,null))}}
    val tables=loaded.getOrNull()
    var raw by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var target by remember{mutableStateOf("tank")}
    var row by remember{mutableIntStateOf(0)}
    var col by remember{mutableStateOf("")}
    var value by remember{mutableStateOf("")}
    var queue by remember{mutableStateOf<List<OcrEdit>>(emptyList())}
    var confirm by remember{mutableStateOf(false)}
    var imageUri by remember{mutableStateOf<Uri?>(null)}
    val thumb=remember(imageUri){imageUri?.let{u->runCatching{ctx.contentResolver.openInputStream(u)?.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=4})}}.getOrNull()}}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null){imageUri=uri;busy=true;message="";raw=""
            scope.launch{
                try{
                    val input=withContext(Dispatchers.IO){InputImage.fromFilePath(ctx,uri)}
                    recognizer.process(input).addOnSuccessListener{r->raw=r.text;busy=false;if(raw.isBlank())message=tr("لم يتم التعرف على نص","No text recognized")}.addOnFailureListener{busy=false;message=tr("تعذر التعرف على الصورة","Recognition failed")}
                }catch(e:Exception){busy=false;message=tr("تعذر فتح الصورة","Unable to open image")}
            }
        }
    }
    val rows=when(target){"tank"->tables?.first?.rows?.map{it.hour};"receive"->tables?.second?.received?.map{it.hour};else->tables?.second?.pumped?.map{it.hour}}.orEmpty()
    val columns=when(target){"tank"->WebTankMath.keys+tables?.first?.extra?.keys.orEmpty();"receive"->WebFlowMath.receive.filter{it!=tables?.second?.balanced};else->WebFlowMath.pump}
    val selectedColumn=col.takeIf{it in columns}?:columns.firstOrNull().orEmpty()
    fun previous(e:OcrEdit):Double?=when(target){"tank"->tables?.first?.rows?.getOrNull(e.row)?.levels?.get(e.column);"receive"->tables?.second?.received?.getOrNull(e.row)?.values?.get(e.column);else->tables?.second?.pumped?.getOrNull(e.row)?.values?.get(e.column)}
    Column(modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(tr("استخراج الأرقام من الصور","Extract values from images"),style=MaterialTheme.typography.titleLarge)
        Text(tr("التاريخ: ","Date: ")+date)
        Text(tr("المعالجة على الجهاز. نموذج OCR الحالي للنص اللاتيني؛ الأرقام العربية قد تحتاج تصحيحاً يدوياً. لا تُعتمد أي قراءة تلقائياً.","On-device Latin OCR; Arabic digits may require manual correction. No readings are applied automatically."),style=MaterialTheme.typography.bodySmall)
        Button(enabled=!busy,onClick={picker.launch("image/*")}){Text(tr("اختيار صورة","Choose image"))}
        thumb?.let{Image(it.asImageBitmap(),tr("الصورة المحددة","Selected image"),Modifier.fillMaxWidth().heightIn(max=180.dp))}
        if(busy)CircularProgressIndicator()
        OutlinedTextField(raw,{raw=it},label={Text(tr("النص المستخرج أو الملصق","Recognized or pasted text"))},modifier=Modifier.fillMaxWidth(),minLines=3,maxLines=8)
        Text(tr("اختر رقماً ثم حدد خليته بنفسك","Select a number, then assign its cell"),style=MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState())){ocrTokens(raw).forEachIndexed{i,n->key(i){TextButton(onClick={value=n}){Text(n)}}}}
        if(tables==null)Text(tr("تعذر قراءة البيانات الحالية؛ الإدخال معطل","Existing data could not be read; import disabled"))
        Row(Modifier.horizontalScroll(rememberScrollState())){
            listOf("tank" to tr("الخزانات","Tanks"),"receive" to tr("الاستلام","Receive"),"pump" to tr("الضخ","Pump")).forEach{(id,label)->FilterChip(target==id,{if(target!=id&&queue.isEmpty()){target=id;row=0;col=""}},{Text(label)},enabled=queue.isEmpty()||target==id);Spacer(Modifier.width(4.dp))}
        }
        Text(tr("الصف / الساعة","Row / hour"))
        Row(Modifier.horizontalScroll(rememberScrollState())){rows.forEachIndexed{i,h->FilterChip(row==i,{row=i},{Text((i+1).toString()+" · "+h)});Spacer(Modifier.width(4.dp))}}
        Text(tr("العمود","Column"))
        Row(Modifier.horizontalScroll(rememberScrollState())){columns.forEach{k->FilterChip(selectedColumn==k,{col=k},{Text(k)});Spacer(Modifier.width(4.dp))}}
        OutlinedTextField(value,{value=it},label={Text(tr("القيمة بعد المراجعة","Reviewed value"))},modifier=Modifier.fillMaxWidth())
        val num=parseNumber(value)
        Button(enabled=!busy&&tables!=null&&row in rows.indices&&selectedColumn in columns&&num!=null&&(target!="tank"||num>=0),onClick={val e=OcrEdit(row,selectedColumn,num!!);queue=queue.filterNot{it.row==row&&it.column==selectedColumn}+e;value=""}){Text(tr("إضافة إلى قائمة المراجعة","Add to review queue"))}
        Text(tr("القيم المقترحة: ","Proposed edits: ")+queue.size,style=MaterialTheme.typography.titleMedium)
        queue.forEach{e->Card(Modifier.fillMaxWidth()){Row(Modifier.padding(8.dp)){Column(Modifier.weight(1f)){Text((rows.getOrNull(e.row)?:"—")+" / "+e.column);Text((previous(e)?.toString()?:"—")+" → "+e.value)};TextButton(onClick={queue=queue-e}){Text(tr("إزالة","Remove"))}}}}
        Button(enabled=queue.isNotEmpty()&&!busy,onClick={confirm=true}){Text(tr("مراجعة واعتماد القيم","Review and apply values"))}
        if(message.isNotBlank())Text(message)
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(tr("تأكيد إدخال القراءات؟","Confirm reading edits?"))},text={Text(tr("تأكد من مطابقة كل قيمة للصورة والوحدة والساعة. سيتم حفظ نسخة احتياطية من بيانات اليوم قبل استبدال الخلايا المحددة فقط.","Verify each value, unit and hour against the image. Today's data is backed up before only the selected cells are replaced."))},confirmButton={TextButton(onClick={
        confirm=false;busy=true;val edits=queue;val dest=target
        scope.launch{
            try{
                val oldT=tp.getString(key,null);val oldF=fp.getString(key,null);val oldB=bp.getString(key,null)
                val t=decodeTable(oldT);val f=loadFlow(oldF)
                val next=if(dest=="tank")encodeTable(applyTankEdits(t,edits))else encodeFlow(applyFlowEdits(f,dest=="receive",edits))
                EngineerDatabase.get(ctx).reports().insert(ReportSnapshot(UUID.randomUUID().toString(),"Backup before OCR · "+key,key,System.currentTimeMillis(),oldT,oldF,oldB))
                check((if(dest=="tank")tp else fp).edit().putString(key,next).commit())
                queue=emptyList();onApplied()
            }catch(e:Exception){message=tr("تعذر حفظ القراءات؛ تحقق من النسخة الاحتياطية","Unable to save readings; check archive backup")}
            finally{busy=false}
        }
    }){Text(tr("اعتماد","Apply"))}},dismissButton={TextButton(onClick={confirm=false}){Text(tr("إلغاء","Cancel"))}})
}
