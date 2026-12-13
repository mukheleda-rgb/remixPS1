package com.mokhalad.ps1engineer

import java.time.LocalDate
import java.util.Locale

internal data class ExportTable(val title:String,val headers:List<String>,val rows:List<List<String>>)
internal data class ExportReport(val title:String,val notes:String,val tables:List<ExportTable>)
internal fun reportNumber(v:Double?):String = v?.let{String.format(Locale.US,"%.2f",it)}?:""

internal fun bocExport(date:LocalDate,b:BocReportData):ExportReport{
    val labels=listOf("Tot. Rec","Tot. Pump","Tot. Stock","Avail","Free Vol")
    fun flow(name:String,lines:List<BocLine>)=ExportTable(name,listOf("Location","M3","BBL"),lines.map{listOf(it.name,reportNumber(it.m3),reportNumber(it.m3*WebTankMath.M3_TO_BARREL))}+listOf(listOf("TOTAL",reportNumber(lines.sumOf{it.m3}),reportNumber(lines.sumOf{it.m3}*WebTankMath.M3_TO_BARREL))))
    return ExportReport("PS-1 Daily Operations Summary - "+date,"Latest reading: "+b.hour+" | Tank levels shown in cm. Legacy calculations not operationally validated. Shift Supervisor: __________  Station Engineer: __________",listOf(ExportTable("Stock & Flow",listOf("Metric","M3","BBL"),labels.zip(b.summary).map{listOf(it.first,reportNumber(it.second),reportNumber(it.second*WebTankMath.M3_TO_BARREL))}),ExportTable("Tank Inventory",listOf("Tank",BOC_LEVEL_HEADER,"Stock M3","BBL"),b.tanks.map{listOf(it.name,reportNumber(it.level),reportNumber(it.stock),reportNumber(it.stock?.times(WebTankMath.M3_TO_BARREL)))}),flow("Receiving Records",b.receive),flow("Pumping & Export Records",b.pump)))
}
