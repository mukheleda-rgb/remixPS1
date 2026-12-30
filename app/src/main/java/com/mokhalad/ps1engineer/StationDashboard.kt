package com.mokhalad.ps1engineer

import android.app.DatePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.yield
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import android.content.SharedPreferences
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun StationDashboard(ar:Boolean,panel:Color,accent:Color,alpha:Float,grid:Boolean,date:LocalDate,changeDate:(LocalDate)->Unit,open:(Section)->Unit,openReadings:()->Unit){
    fun tr(a:String,e:String)=if(ar)a else e
    val context=LocalContext.current
    val tankPrefs=remember{context.getSharedPreferences("daily_web_tanks",0)}
    val flowPrefs=remember{context.getSharedPreferences("daily_web_flows",0)}
    var revision by remember{mutableIntStateOf(0)}
    DisposableEffect(tankPrefs,flowPrefs){
        val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,_->revision++}
        tankPrefs.registerOnSharedPreferenceChangeListener(listener)
        flowPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose{tankPrefs.unregisterOnSharedPreferenceChangeListener(listener);flowPrefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val result=remember(date,revision){runCatching{dashboardSnapshot(decodeTable(tankPrefs.getString(date.toString(),null)),loadFlow(flowPrefs.getString(date.toString(),null)))}}
    val snap=result.getOrNull()
    val latest=snap?.latest
    val fmt=remember{NumberFormat.getNumberInstance(Locale.US).apply{maximumFractionDigits=0}}
    fun show(v:Double?)=v?.let{fmt.format(it)}?:"—"
    if(result.isFailure)Text(tr("تعذر قراءة بيانات اليوم","Unable to read daily records"),color=MaterialTheme.colorScheme.error)
    Text(tr("نتائج المعادلات الأصلية — غير معتمدة تشغيلياً بعد","Legacy calculation results — not operationally validated"),style=MaterialTheme.typography.bodySmall)
    Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),modifier=Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            Text(tr("تاريخ التقرير التشغيلي","Operational report date"),modifier=Modifier.weight(1f))
            OutlinedButton(onClick={DatePickerDialog(context,{_,y,m,d->changeDate(LocalDate.of(y,m+1,d))},date.year,date.monthValue-1,date.dayOfMonth).show()}){Text(date.toString())}
        }
    }
    Text(tr("مؤشرات المحطة","Station overview"),style=MaterialTheme.typography.titleLarge)
    val labels=listOf(tr("المخزون الكلي","Total stock"),tr("المتاح للضخ","Available to pump"),tr("غير المتاح للضخ","Unavailable to pump"),tr("السعة الفارغة","Free volume"),tr("النفط المستلم","Oil received"),tr("النفط المضخوخ","Oil pumped"))
    val values=listOf(latest?.m3?.get(0),latest?.m3?.get(2),latest?.m3?.get(1),latest?.m3?.get(3),snap?.received,snap?.pumped)
    labels.zip(values).chunked(if(grid)2 else 1).forEach{pair->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            pair.forEach{(label,value)->
                Card(modifier=Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),shape=RoundedCornerShape(16.dp)){
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        Text(label,style=MaterialTheme.typography.labelMedium)
                        Text(show(value)+" m³",color=accent,fontSize=22.sp,fontWeight=FontWeight.Bold)
                        Text(if(value==null)tr("لا توجد بيانات","No data") else show(value*WebTankMath.M3_TO_BARREL)+" BBL",style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(tr("خزانات المحطة","Station tanks"),style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
        TextButton(onClick={open(Section("الخزانات","Tanks","▤"))}){Text(tr("إدارة","Manage"))}
    }
    val display=snap?.tanks?:WebTankMath.keys
    Text(tr("آخر قراءة: ","Latest reading: ")+(latest?.row?.hour?:"—"),style=MaterialTheme.typography.labelMedium)
    Text(tr("نسبة الامتلاء: ","Fill rate: ")+(snap?.fill?.let{String.format(Locale.US,"%.1f%%",it)}?:"—"),style=MaterialTheme.typography.labelMedium)
    (display+ "+").chunked(if(grid)4 else 2).forEach{row->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            row.forEach{code->
                Card(onClick={if(code=="+")open(Section("الخزانات","Tanks","▤")) else openReadings()},modifier=Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha))){
                    Column(Modifier.fillMaxWidth().padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        if(code=="+") Text("+",fontSize=36.sp,color=accent) else Canvas(Modifier.width(42.dp).height(60.dp)){
                            val w=size.width;val h=size.height
                            drawRect(accent.copy(alpha=.12f),Offset(w*.1f,h*.17f),Size(w*.8f,h*.7f))
                            val level=latest?.row?.levels?.get(code)
                            if(level!=null){
                                val max=if(code in WebTankMath.keys&&(code.startsWith("K")||code=="R3"))1400.0 else 1800.0
                                val fraction=(level/max).coerceIn(0.0,1.0).toFloat()
                                drawRect(accent.copy(alpha=.4f),Offset(w*.1f,h*(.87f-.7f*fraction)),Size(w*.8f,h*.7f*fraction))
                            }
                            drawRect(accent.copy(alpha=.7f),Offset(w*.1f,h*.17f),Size(w*.8f,h*.7f),style=Stroke(1.dp.toPx()))
                            drawOval(accent.copy(alpha=.7f),Offset(w*.1f,h*.08f),Size(w*.8f,h*.18f),style=Stroke(1.dp.toPx()))
                        }
                        Text(code,fontWeight=FontWeight.Bold,maxLines=1)
                        if(code!="+"){
                            Text(show(latest?.row?.levels?.get(code))+" cm",color=accent,fontSize=11.sp)
                            val diff=latest?.diffs?.get(code)
                            Text(if(diff==null)"—" else (if(diff>0)"+" else "")+show(diff),color=when{diff==null->MaterialTheme.colorScheme.onSurfaceVariant;diff>0->Color(0xFF44A66B);diff<0->MaterialTheme.colorScheme.error;else->MaterialTheme.colorScheme.onSurfaceVariant},fontSize=10.sp)
                        }
                    }
                }
            }
            repeat((if(grid)4 else 2)-row.size){Spacer(Modifier.weight(1f))}
        }
    }
    Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(tr("منحنى المخزون","Stock trend"),style=MaterialTheme.typography.titleMedium)
            Box(Modifier.fillMaxWidth().height(110.dp),contentAlignment=Alignment.Center){
                val points=snap?.rows.orEmpty().mapIndexedNotNull{i,r->r.m3[0]?.let{i to it}}
                Canvas(Modifier.fillMaxSize()){
                    for(i in 1..4){val y=size.height*i/5;drawLine(accent.copy(alpha=.2f),Offset(0f,y),Offset(size.width,y))}
                    if(points.isNotEmpty()){
                        val low=points.minOf{it.second};val high=points.maxOf{it.second}
                        val spread=(high-low).coerceAtLeast(1.0)
                        val count=(snap?.rows?.size?:1).coerceAtLeast(2)-1
                        val coords=points.map{(i,v)->Offset(8.dp.toPx()+(size.width-16.dp.toPx())*i/count,8.dp.toPx()+(size.height-16.dp.toPx())*(if(high==low).5f else (1-(v-low)/spread).toFloat()))}
                        coords.zipWithNext().forEachIndexed{i,(x,y)->if(points[i+1].first==points[i].first+1)drawLine(accent,x,y,2.dp.toPx())}
                        coords.forEach{drawCircle(accent,3.dp.toPx(),it)}
                    }
                }
                if(points.isEmpty())Text(tr("لا توجد قراءات","No readings"),style=MaterialTheme.typography.labelMedium)
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Text(snap?.rows?.firstOrNull()?.row?.hour?:"—",style=MaterialTheme.typography.labelSmall)
                Text("m³",style=MaterialTheme.typography.labelSmall)
                Text(snap?.rows?.lastOrNull()?.row?.hour?:"—",style=MaterialTheme.typography.labelSmall)
            }
        }
    }
    val branchAuto=remember(date,revision){runCatching{BranchMath.auto(decodeTable(tankPrefs.getString(date.toString(),null)),loadFlow(flowPrefs.getString(date.toString(),null)))}.getOrNull()}
    key(date){BranchTable(ar,panel,accent,alpha,date,branchAuto)}
    StationLinks(ar,listOf(Section("تسليم واستلام المناوبة","Shifts","◷"),Section("التقارير","Reports","▧"),Section("تقرير BOC","BOC report","▧"),Section("التقارير المخصصة","Custom reports","▧"),Section("المساعد الذكي","AI assistant","✦"),Section("محاكي الضخ","Hydraulic simulator","⇄")),accent,panel,alpha,open)
}
@Composable
internal fun StationLinks(ar:Boolean,items:List<Section>,accent:Color,panel:Color,alpha:Float,open:(Section)->Unit){
    items.forEach{item->
        Card(onClick={open(item)},modifier=Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha))){
            Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Text(item.symbol,color=accent,fontSize=24.sp)
                Text(if(ar)item.ar else item.en,modifier=Modifier.weight(1f),fontWeight=FontWeight.Medium)
                Text("›",color=accent,fontSize=24.sp)
            }
        }
    }
}
@Composable
internal fun ReadingOverview(ar:Boolean,panel:Color,accent:Color,alpha:Float,date:LocalDate,changeDate:(LocalDate)->Unit,open:(Section)->Unit,active:Boolean=true){
    fun tr(a:String,e:String)=if(ar)a else e
    Text(tr("جداول القراءات التشغيلية","Operational readings"),style=MaterialTheme.typography.titleLarge)
    val ctx=LocalContext.current
    var tankVersion by remember{mutableIntStateOf(0)}
    var stage by remember(date){mutableIntStateOf(0)}
    LaunchedEffect(active,date){if(active){if(stage<1){withFrameNanos{};stage=1};if(stage<2){withFrameNanos{};stage=2}}}
    OutlinedButton(onClick={DatePickerDialog(ctx,{_,y,m,d->changeDate(LocalDate.of(y,m+1,d))},date.year,date.monthValue-1,date.dayOfMonth).show()}){Text(date.toString())}
    OutlinedButton(onClick={open(Section("الإدخال الذكي من الصور","Smart entry","▣"))}){Text(tr("الإدخال الذكي من الصور","Smart entry from images"))}
    key(date){
        if(stage>=1)WebTankTable(ar,panel,accent,alpha,date){tankVersion++}
        else Text(tr("قراءات الخزانات","Tank readings"),style=MaterialTheme.typography.titleMedium)
        if(stage>=2)WebFlowTables(ar,panel,accent,alpha,date,tankVersion)
        else Text(tr("الاستلام والضخ","Receive & pump"),style=MaterialTheme.typography.titleMedium)
    }
    StationLinks(ar,listOf(Section("الحسابات","Calculations","∑"),Section("ملاحظات القراءات","Readings","≡")),accent,panel,alpha,open)
}
