package com.mokhalad.ps1engineer

import android.app.DatePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

@Composable
internal fun StationDashboard(ar:Boolean,panel:Color,accent:Color,alpha:Float,grid:Boolean,open:(Section)->Unit){
    fun tr(a:String,e:String)=if(ar)a else e
    val context=LocalContext.current
    val dao=remember{EngineerDatabase.get(context).tanks()}
    val tanks by remember{dao.tanks()}.collectAsState(initial=emptyList())
    val prefs=remember{context.getSharedPreferences("station_dashboard",0)}
    var date by remember{mutableStateOf(runCatching{LocalDate.parse(prefs.getString("date",null))}.getOrDefault(LocalDate.now()))}
    Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),modifier=Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            Text(tr("تاريخ التقرير التشغيلي","Operational report date"),modifier=Modifier.weight(1f))
            OutlinedButton(onClick={DatePickerDialog(context,{_,y,m,d->date=LocalDate.of(y,m+1,d);prefs.edit().putString("date",date.toString()).apply()},date.year,date.monthValue-1,date.dayOfMonth).show()}){Text(date.toString())}
        }
    }
    Text(tr("مؤشرات المحطة","Station overview"),style=MaterialTheme.typography.titleLarge)
    val labels=listOf(tr("المخزون الكلي","Total stock"),tr("المتاح للضخ","Available to pump"),tr("غير المتاح للضخ","Unavailable to pump"),tr("السعة الفارغة","Free volume"),tr("النفط المستلم","Oil received"),tr("النفط المضخوخ","Oil pumped"))
    labels.chunked(if(grid)2 else 1).forEach{pair->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            pair.forEach{label->
                Card(modifier=Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),shape=RoundedCornerShape(16.dp)){
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        Text(label,style=MaterialTheme.typography.labelMedium)
                        Text("—",color=accent,fontSize=28.sp,fontWeight=FontWeight.Bold)
                        Text(tr("غير محسوب","Not calculated"),style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(tr("خزانات المحطة","Station tanks"),style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
        TextButton(onClick={open(Section("الخزانات","Tanks","▤"))}){Text(tr("إدارة","Manage"))}
    }
    val display=if(tanks.isEmpty())listOf<String>() else tanks.map{it.code}
    if(display.isEmpty()) Text(tr("أضف الخزانات من السجل المحلي","Add tanks from the local register"),style=MaterialTheme.typography.bodySmall)
    (display+ "+").chunked(if(grid)4 else 2).forEach{row->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            row.forEach{code->
                Card(onClick={open(Section("الخزانات","Tanks","▤"))},modifier=Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha))){
                    Column(Modifier.fillMaxWidth().padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        if(code=="+") Text("+",fontSize=36.sp,color=accent) else Canvas(Modifier.width(42.dp).height(60.dp)){
                            val w=size.width;val h=size.height
                            drawRect(accent.copy(alpha=.12f),Offset(w*.1f,h*.17f),Size(w*.8f,h*.7f))
                            drawRect(accent.copy(alpha=.7f),Offset(w*.1f,h*.17f),Size(w*.8f,h*.7f),style=Stroke(1.dp.toPx()))
                            drawOval(accent.copy(alpha=.7f),Offset(w*.1f,h*.08f),Size(w*.8f,h*.18f),style=Stroke(1.dp.toPx()))
                        }
                        Text(code,fontWeight=FontWeight.Bold,maxLines=1)
                        if(code!="+") Text("—",color=accent)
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
                Canvas(Modifier.fillMaxSize()){for(i in 1..4){val y=size.height*i/5;drawLine(accent.copy(alpha=.2f),Offset(0f,y),Offset(size.width,y))}}
                Text(tr("بانتظار الحسابات المعتمدة","Awaiting validated calculations"),style=MaterialTheme.typography.labelMedium)
            }
        }
    }
    StationLinks(ar,listOf(Section("جدول التفرعات","Branches","⇄"),Section("تسليم واستلام المناوبة","Shifts","◷"),Section("التقارير","Reports","▧"),Section("تقرير BOC","BOC report","▧"),Section("التقارير المخصصة","Custom reports","▧"),Section("المساعد الذكي","AI assistant","✦")),accent,panel,alpha,open)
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
internal fun ReadingOverview(ar:Boolean,panel:Color,accent:Color,alpha:Float,open:(Section)->Unit){
    fun tr(a:String,e:String)=if(ar)a else e
    Text(tr("جداول القراءات التشغيلية","Operational readings"),style=MaterialTheme.typography.titleLarge)
    Text(tr("معاينة هيكل الجدول — لا توجد قراءات مرتبطة بالتاريخ بعد","Table layout preview — no date-linked readings yet"),style=MaterialTheme.typography.bodySmall)
    listOf(Triple(tr("قراءات الخزانات","Tank readings"),"Tanks",tr("المستوى (سم)","Level (cm)")),Triple(tr("النفط المستلم","Oil received"),"Oil received","2HR / ACC"),Triple(tr("النفط المضخوخ","Oil pumped"),"Oil pumped","2HR / ACC")).forEach{(title,key,unit)->
        Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha)),modifier=Modifier.fillMaxWidth()){
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text(title,style=MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(tr("الوقت","Time"),color=accent);Text(unit,color=accent)}
                (0..12).forEach{h->
                    HorizontalDivider(color=accent.copy(alpha=.15f))
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                        Text((h*2).toString().padStart(2,'0')+":00",style=MaterialTheme.typography.bodySmall)
                        Text("—",style=MaterialTheme.typography.bodySmall)
                    }
                }
                TextButton(onClick={open(Section(title,key,"▤"))}){Text(tr("فتح السجل المحلي","Open local register"))}
            }
        }
    }
    StationLinks(ar,listOf(Section("الحسابات","Calculations","∑"),Section("ملاحظات القراءات","Readings","≡")),accent,panel,alpha,open)
}
