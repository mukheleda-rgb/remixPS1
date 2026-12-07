package com.mokhalad.ps1engineer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun TankRegister(ar:Boolean,panel:Color,alpha:Float,modifier:Modifier=Modifier) {
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val dao=remember { EngineerDatabase.get(ctx).tanks() }
    val tanks by remember { dao.tanks() }.collectAsState(initial=emptyList())
    val scope=rememberCoroutineScope()
    var selected by remember { mutableStateOf<Long?>(null) }
    val tank=tanks.firstOrNull { it.id==selected }
    val readings by remember(selected){selected?.let{dao.readings(it)}?:flowOf(emptyList<TankReading>())}.collectAsState(initial=emptyList())
    val statuses=listOf("unknown","in_service","isolated","out_of_service")
    fun label(s:String)=when(s){"in_service"->tr("في الخدمة","In service");"isolated"->tr("معزول","Isolated");"out_of_service"->tr("خارج الخدمة","Out of service");else->tr("غير محدد","Unknown")}
    var editTank by remember { mutableStateOf<TankRecord?>(null) }
    var editReading by remember { mutableStateOf<TankReading?>(null) }
    var deleteReading by remember { mutableStateOf<TankReading?>(null) }
    var code by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("unknown") }
    var notes by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun perform(action:suspend ()->Unit){
        if(busy)return
        busy=true
        scope.launch{
            try{action()}catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(e:Exception){error=tr("تعذر الحفظ؛ تحقق من عدم تكرار الرمز","Unable to save; check duplicate code")}
            finally{busy=false}
        }
    }
    fun openTank(t:TankRecord){code=t.code;status=t.status;notes=t.notes;editTank=t}
    fun openReading(r:TankReading){level=if(r.id==0L)"" else r.levelCm.toString();notes=r.notes;editReading=r}
    Column(modifier,verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(tr("إدخال يدوي فقط — لا توجد أوامر تحكم أو حسابات سعة معتمدة","Manual entry only — no control commands or validated capacity calculations"),style=MaterialTheme.typography.bodySmall)
        if(tank==null){
            OutlinedTextField(search,{search=it},label={Text(tr("بحث عن خزان","Search tanks"))},singleLine=true,modifier=Modifier.fillMaxWidth())
            Button(onClick={openTank(TankRecord(code="",status="unknown",notes=""))},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr("إضافة خزان","Add tank"))}
            Text(tr("عدد الخزانات: ","Tanks: ")+tanks.size)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                items(tanks.filter{it.code.contains(search,true)},key={it.id}){t->
                    Card(onClick={selected=t.id},modifier=Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha))){
                        Column(Modifier.padding(14.dp)){
                            Text(t.code,style=MaterialTheme.typography.titleLarge)
                            Text(label(t.status))
                            if(t.notes.isNotBlank())Text(t.notes,style=MaterialTheme.typography.bodySmall)
                            TextButton(onClick={openTank(t)}){Text(tr("تعديل","Edit"))}
                        }
                    }
                }
                if(tanks.isEmpty())item{Text(tr("أضف رموز الخزانات يدوياً","Enter tank identifiers manually"))}
            }
        }else{
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton(onClick={selected=null}){Text(tr("الخزانات","Tanks"))}
                Button(onClick={openReading(TankReading(tankId=tank.id,levelCm=0.0,recordedAt=System.currentTimeMillis(),notes=""))},enabled=!busy){Text(tr("قراءة جديدة","New reading"))}
            }
            Text(tank.code+" • "+label(tank.status),style=MaterialTheme.typography.titleLarge)
            Text(tr("سجل المستوى (سم)","Level history (cm)"))
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                items(readings,key={it.id}){r->
                    Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),modifier=Modifier.fillMaxWidth()){
                        Column(Modifier.padding(14.dp)){
                            Text(r.levelCm.toString()+" "+tr("سم","cm"),style=MaterialTheme.typography.titleLarge)
                            Text(DateFormat.getDateTimeInstance().format(Date(r.recordedAt)),style=MaterialTheme.typography.bodySmall)
                            if(r.notes.isNotBlank())Text(r.notes)
                            Row{TextButton(onClick={openReading(r)}){Text(tr("تعديل","Edit"))};TextButton(onClick={deleteReading=r}){Text(tr("حذف","Delete"))}}
                        }
                    }
                }
                if(readings.isEmpty())item{Text(tr("لا توجد قراءات","No readings"))}
            }
        }
    }
    editTank?.let{t->
        AlertDialog(onDismissRequest={if(!busy)editTank=null},title={Text(tr("بيانات الخزان","Tank details"))},text={
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedTextField(code,{code=it.take(40)},label={Text(tr("رمز الخزان","Tank code"))},singleLine=true)
                statuses.forEach{s->Row{RadioButton(selected=status==s,onClick={status=s});Text(label(s),Modifier.padding(top=12.dp))}}
                OutlinedTextField(notes,{notes=it.take(2000)},label={Text(tr("ملاحظات","Notes"))},maxLines=3)
            }
        },confirmButton={TextButton(enabled=!busy&&code.isNotBlank(),onClick={
            val next=t.copy(code=code.trim().uppercase(Locale.ROOT),status=status,notes=notes.trim())
            perform{if(t.id==0L)dao.insertTank(next)else dao.updateTank(next);editTank=null}
        }){Text(tr("حفظ","Save"))}},dismissButton={TextButton(onClick={editTank=null},enabled=!busy){Text(tr("إلغاء","Cancel"))}})
    }
    editReading?.let{r->
        val normalized=level.map{c->if(c in '٠'..'٩'||c in '۰'..'۹') Character.digit(c,10).toString() else if(c=='٫'||c==',') "." else c.toString()}.joinToString("")
        val number=normalized.toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0}
        AlertDialog(onDismissRequest={if(!busy)editReading=null},title={Text(tr("قراءة مستوى","Level reading"))},text={
            Column{
                OutlinedTextField(level,{level=it.take(20)},label={Text(tr("المستوى (سم)","Level (cm)"))},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,isError=level.isNotBlank()&&number==null)
                OutlinedTextField(notes,{notes=it.take(2000)},label={Text(tr("ملاحظات","Notes"))},maxLines=3)
                Text(tr("وقت القياس المسجل: ","Recorded time: ")+DateFormat.getDateTimeInstance().format(Date(r.recordedAt)))
            }
        },confirmButton={TextButton(enabled=!busy&&number!=null,onClick={
            val next=r.copy(levelCm=number?:return@TextButton,notes=notes.trim())
            perform{if(r.id==0L)dao.insertReading(next)else dao.updateReading(next);editReading=null}
        }){Text(tr("حفظ","Save"))}},dismissButton={TextButton(onClick={editReading=null},enabled=!busy){Text(tr("إلغاء","Cancel"))}})
    }
    deleteReading?.let{r->AlertDialog(onDismissRequest={deleteReading=null},title={Text(tr("حذف القراءة؟","Delete reading?"))},confirmButton={TextButton(enabled=!busy,onClick={perform{dao.deleteReading(r);deleteReading=null}}){Text(tr("حذف","Delete"))}},dismissButton={TextButton(onClick={deleteReading=null}){Text(tr("إلغاء","Cancel"))}})}
    if(error.isNotEmpty())AlertDialog(onDismissRequest={error=""},text={Text(error)},confirmButton={TextButton(onClick={error=""}){Text("OK")}})
}
