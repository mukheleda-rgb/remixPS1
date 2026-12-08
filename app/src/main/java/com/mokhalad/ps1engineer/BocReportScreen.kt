package com.mokhalad.ps1engineer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.text.NumberFormat
import java.util.Locale

private val bocInk=Color(0xFF17243A)
private val bocGreen=Color(0xFF166534)
private val bocBlue=Color(0xFF1D4ED8)
@Composable internal fun BocReportScreen(ar:Boolean,date:LocalDate,modifier:Modifier=Modifier){
    val ctx=LocalContext.current
    val data=remember(date){runCatching{buildBocReport(decodeTable(ctx.getSharedPreferences("daily_web_tanks",0).getString(date.toString(),null)),loadFlow(ctx.getSharedPreferences("daily_web_flows",0).getString(date.toString(),null)))}}
    Column(modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(if(ar)"معاينة نموذج BOC المنقول من الويب — لا يمثل اعتماداً رسمياً أو تحققاً هندسياً. القيم الفارغة في ملخص الويب تظهر صفراً. وحدة المستوى في النموذج الأصلي mm، بينما جدول الإدخال الحالي يعرض cm؛ لم يتم تحويل القيمة." else "Web BOC template preview — not official certification. Missing summary values follow the original zero fallback. Original level label is mm while current input uses cm; values are not converted.",style=MaterialTheme.typography.bodySmall)
        val report=data.getOrNull()
        ExportActions(ar,report?.let{bocExport(date,it)})
        if(report==null)Text(if(ar)"تعذر قراءة البيانات" else "Unable to load data",color=MaterialTheme.colorScheme.error)
        else CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
            Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
                Column(Modifier.width(960.dp).background(Color.White).padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){
                            BocText("Date: "+date.format(DateTimeFormatter.ofPattern("yyyy/MM/dd")),true)
                            BocText("Day: "+date.format(DateTimeFormatter.ofPattern("EEEE",Locale.ENGLISH)),true)
                            BocText("Latest Reading Hour: "+report.hour,true)
                        }
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                            Text("PS-1",color=bocInk,fontSize=30.sp,fontWeight=FontWeight.Black)
                            BocText("Pumping Station One Summary",true)
                        }
                        Spacer(Modifier.weight(1f))
                    }
                    BocBand("Daily Operations Summary - 24 Hours",bocInk)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Column(Modifier.weight(1f).border(1.dp,bocInk)){
                            BocBand("Stock & Flow (Cubic Meters - M³)",bocInk)
                            BocSummary(report.summary)
                        }
                        Column(Modifier.weight(1f).border(1.dp,bocInk)){
                            BocBand("Stock & Flow (Barrels - BBL)",bocInk)
                            BocSummary(report.summary.map{it*WebTankMath.M3_TO_BARREL})
                        }
                    }
                    val count=maxOf(12,report.tanks.size)
                    Row(Modifier.fillMaxWidth()){
                        Column(Modifier.weight(1.18f).border(1.dp,bocInk)){
                            BocBand("Tank Inventory Status ("+report.hour+")",bocInk)
                            BocRow(listOf("Tank","Level (mm)*","Stock (m³)","BBL"),true)
                            report.tanks.forEach{BocRow(listOf(it.name,bocFmt(it.level),bocFmt(it.stock),bocFmt(it.stock?.times(WebTankMath.M3_TO_BARREL))))}
                            repeat(count-report.tanks.size){BocRow(List(4){""})}
                            BocRow(List(4){""})
                        }
                        Column(Modifier.weight(1f).border(1.dp,bocInk)){BocFlows("Receiving Records (24 Hours)","Source Location","Total Received",report.receive,count,bocGreen)}
                        Column(Modifier.weight(1f).border(1.dp,bocInk)){BocFlows("Pumping & Export Records (24 Hours)","Destination","Total Exported",report.pump,count,bocBlue)}
                    }
                    BocText("* Original web unit label retained; input values copied without conversion. Verify unit before use.")
                    Spacer(Modifier.height(24.dp))
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(100.dp)){
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){HorizontalDivider(color=bocInk);BocText("Shift Supervisor",true);BocText("Signature / Verification")}
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){HorizontalDivider(color=bocInk);BocText("Station Engineer",true);BocText("Official Seal & Date")}
                    }
                    Spacer(Modifier.height(24.dp))
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){BocText("Pumping Station One, Operational Dashboard");BocText("FORM: PS1-SUMMARY-REV24")}
                }
            }
        }
    }
}
private fun bocFmt(v:Double?):String=v?.let{NumberFormat.getNumberInstance(Locale.US).apply{maximumFractionDigits=0}.format(it)}?:"—"
@Composable private fun BocText(s:String,bold:Boolean=false){Text(s,color=bocInk,fontSize=11.sp,fontWeight=if(bold)FontWeight.Bold else FontWeight.Normal)}
@Composable private fun BocBand(s:String,color:Color){Text(s,Modifier.fillMaxWidth().background(color).padding(7.dp),color=Color.White,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center,fontSize=12.sp)}
@Composable private fun BocRow(values:List<String>,header:Boolean=false){
    Row(Modifier.fillMaxWidth().height(29.dp)){
        values.forEach{v->Box(Modifier.weight(1f).fillMaxHeight().background(if(header)Color(0xFFEAF0F5) else Color.White).border(.5.dp,Color(0xFFC5CED8)).padding(2.dp),contentAlignment=Alignment.Center){Text(v,color=bocInk,fontSize=10.sp,fontWeight=if(header)FontWeight.Bold else FontWeight.Normal,textAlign=TextAlign.Center,maxLines=2)}}
    }
}
@Composable private fun BocSummary(values:List<Double>){BocRow(listOf("Tot. Rec","Tot. Pump","Tot. Stock","Avail","Free Vol"),true);BocRow(values.map{bocFmt(it)})}
@Composable private fun BocFlows(title:String,label:String,total:String,lines:List<BocLine>,count:Int,color:Color){
    BocBand(title,color);BocRow(listOf(label,"M³","BBL"),true)
    lines.forEach{BocRow(listOf(it.name,bocFmt(it.m3),bocFmt(it.m3*WebTankMath.M3_TO_BARREL)))}
    repeat(count-lines.size){BocRow(List(3){""})}
    val sum=lines.sumOf{it.m3};BocRow(listOf(total,bocFmt(sum),bocFmt(sum*WebTankMath.M3_TO_BARREL)),true)
}
