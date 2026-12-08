package com.mokhalad.ps1engineer

import android.content.Context
import java.time.LocalDate
import java.util.Locale

internal data class ExportTable(val title:String,val headers:List<String>,val rows:List<List<String>>)
internal data class ExportReport(val title:String,val notes:String,val tables:List<ExportTable>)
internal fun dailyDetails(ctx:Context,date:LocalDate):ReportDetails {
    val k=date.toString()
    return ReportDetails(decodeTable(ctx.getSharedPreferences("daily_web_tanks",0).getString(k,null)),loadFlow(ctx.getSharedPreferences("daily_web_flows",0).getString(k,null)),decodeBranches(ctx.getSharedPreferences("daily_web_branches",0).getString(k,null)))
}
internal fun reportNumber(v:Double?):String = v?.let{String.format(Locale.US,"%.2f",it)}?:""
internal fun reportTables(date:LocalDate,d:ReportDetails,sections:Set<String>,tanks:Set<String>,received:Set<String>,pumped:Set<String>,hours:Set<String>,units:String,levels:Boolean=true,diffs:Boolean=true,acc:Boolean=true):List<ExportTable>{
    val result=mutableListOf<ExportTable>()
    val prefix=date.toString()
    fun quantityHeaders(label:String)=when(units){"m3"->listOf(label+" M3");"bbl"->listOf(label+" BBL");else->listOf(label+" M3",label+" BBL")}
    fun quantity(v:Double?)=when(units){"m3"->listOf(reportNumber(v));"bbl"->listOf(reportNumber(v?.times(WebTankMath.M3_TO_BARREL)));else->listOf(reportNumber(v),reportNumber(v?.times(WebTankMath.M3_TO_BARREL)))}
    val keys=d.summary.tanks.filter{it in tanks}
    val selectedRows=d.summary.rows.filter{it.row.hour in hours}
    val rec=d.receive.filter{it.row.hour in hours}
    val pump=d.pump.filter{it.row.hour in hours}
    val rk=WebFlowMath.receive.filter{it in received};val pk=WebFlowMath.pump.filter{it in pumped}
    if("summary" in sections){
        val latest=selectedRows.lastOrNull{it.m3[0]!=null}
        val vals=listOf("Stock" to latest?.m3?.get(0),"Unavailable" to latest?.m3?.get(1),"Available" to latest?.m3?.get(2),"Free" to latest?.m3?.get(3),"Selected receive" to rec.takeIf{rr->rr.any{r->rk.any{r.row.values[it]!=null}}}?.sumOf{r->rk.sumOf{r.row.values[it]?:0.0}},"Selected pump" to pump.takeIf{rr->rr.any{r->pk.any{r.row.values[it]!=null}}}?.sumOf{r->pk.sumOf{r.row.values[it]?:0.0}})
        result+=ExportTable(prefix+" Summary",listOf("Metric")+quantityHeaders("Value"),vals.map{listOf(it.first)+quantity(it.second)})
    }
    if("tanks" in sections)result+=ExportTable(prefix+" Tanks",listOf("HR")+keys.flatMap{k->(if(levels)listOf(k+" Level")else emptyList())+(if(diffs)listOf(k+" Delta")else emptyList())}+listOf("Stock","Unavailable","Available","Free").flatMap{quantityHeaders(it)},selectedRows.map{r->listOf(r.row.hour)+keys.flatMap{k->(if(levels)listOf(reportNumber(r.row.levels[k]))else emptyList())+(if(diffs)listOf(reportNumber(r.diffs[k]))else emptyList())}+r.m3.flatMap{quantity(it)}})
    fun flow(title:String,rows:List<WebFlowMath.Result>,keys:List<String>)=ExportTable(prefix+" "+title,listOf("HR")+keys.flatMap{k->quantityHeaders(k+" 2HR")+(if(acc)quantityHeaders(k+" ACC")else emptyList())},rows.map{r->listOf(r.row.hour)+keys.flatMap{k->quantity(r.row.values[k])+(if(acc)quantity(r.accum[k])else emptyList())}})
    if("receive" in sections)result+=flow("Received",rec,rk)
    if("pump" in sections)result+=flow("Pumped",pump,pk)
    if("branches" in sections)result+=ExportTable(prefix+" Branches",listOf("Station","Available BBL","Free BBL","Pump M3","Receive M3"),d.branchRows.map{listOf(it.name,reportNumber(it.availBbl),reportNumber(it.freeM3?.times(WebTankMath.M3_TO_BARREL)),reportNumber(it.pump),reportNumber(it.receive))}+listOf(listOf("TOTAL")+BranchMath.totals(d.branchRows).map{reportNumber(it)}))
    return result
}
internal fun bocExport(date:LocalDate,b:BocReportData):ExportReport{
    val labels=listOf("Tot. Rec","Tot. Pump","Tot. Stock","Avail","Free Vol")
    fun flow(name:String,lines:List<BocLine>)=ExportTable(name,listOf("Location","M3","BBL"),lines.map{listOf(it.name,reportNumber(it.m3),reportNumber(it.m3*WebTankMath.M3_TO_BARREL))}+listOf(listOf("TOTAL",reportNumber(lines.sumOf{it.m3}),reportNumber(lines.sumOf{it.m3}*WebTankMath.M3_TO_BARREL))))
    return ExportReport("PS-1 Daily Operations Summary - "+date,"Latest reading: "+b.hour+" | Original level label mm; current entry cm; verify units. Legacy calculations not operationally validated. Shift Supervisor: __________  Station Engineer: __________",listOf(ExportTable("Stock & Flow",listOf("Metric","M3","BBL"),labels.zip(b.summary).map{listOf(it.first,reportNumber(it.second),reportNumber(it.second*WebTankMath.M3_TO_BARREL))}),ExportTable("Tank Inventory",listOf("Tank","Level (mm)*","Stock M3","BBL"),b.tanks.map{listOf(it.name,reportNumber(it.level),reportNumber(it.stock),reportNumber(it.stock?.times(WebTankMath.M3_TO_BARREL)))}),flow("Receiving Records",b.receive),flow("Pumping & Export Records",b.pump)))
}
