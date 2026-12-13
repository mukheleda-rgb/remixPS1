package com.mokhalad.ps1engineer

internal const val BOC_LEVEL_HEADER = "Level (cm)"

internal data class BocTank(val name:String,val level:Double?,val stock:Double?)
internal data class BocLine(val name:String,val m3:Double)
internal data class BocReportData(val hour:String,val summary:List<Double>,val tanks:List<BocTank>,val receive:List<BocLine>,val pump:List<BocLine>)
internal fun buildBocReport(tank:DailyTable,flow:FlowDay):BocReportData {
    val rows=WebTankMath.compute(tank.rows,tank.extra.keys.toList(),tank.extra.values.sum())
    val keys=(WebTankMath.keys+tank.extra.keys).distinct()
    val index=tank.rows.indexOfLast{r->keys.any{r.levels[it]!=null}}
    val reading=tank.rows.getOrNull(index)
    val latest=rows.getOrNull(index)
    val rec=WebFlowMath.compute(flow.received,WebFlowMath.receive,if(flow.balanced in WebFlowMath.receive)mapOf(flow.balanced to WebFlowMath.balance(flow.balanced,flow.received,flow.pumped,tank))else emptyMap())
    val pump=WebFlowMath.compute(flow.pumped,WebFlowMath.pump)
    return BocReportData(reading?.hour?:"—",listOf(WebFlowMath.total(rec,WebFlowMath.receive),WebFlowMath.total(pump,WebFlowMath.pump),latest?.m3?.get(0)?:0.0,latest?.m3?.get(2)?:0.0,latest?.m3?.get(3)?:0.0),
        keys.map{k->val level=reading?.levels?.get(k);BocTank(k,level,level?.let{it*WebTankMath.LEVEL_TO_M3_FACTOR-WebTankMath.LEGACY_STOCK_DEDUCTION_PER_TANK_M3})},
        WebFlowMath.receive.map{BocLine(it,rec.lastOrNull()?.accum?.get(it)?:0.0)},WebFlowMath.pump.map{BocLine(it,pump.lastOrNull()?.accum?.get(it)?:0.0)})
}
