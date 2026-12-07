package com.mokhalad.ps1engineer

internal data class DashboardSnapshot(val rows:List<WebTankMath.Result>,val tanks:List<String>,val latest:WebTankMath.Result?,val received:Double?,val pumped:Double?,val fill:Double?)
internal fun dashboardSnapshot(tank:DailyTable,flow:FlowDay):DashboardSnapshot {
    val rows=WebTankMath.compute(tank.rows,tank.extra.keys.toList(),tank.extra.values.sum())
    val latest=rows.lastOrNull{it.m3[0]!=null}
    val override=if(flow.balanced in WebFlowMath.receive)mapOf(flow.balanced to WebFlowMath.balance(flow.balanced,flow.received,flow.pumped,tank))else emptyMap()
    val received=WebFlowMath.compute(flow.received,WebFlowMath.receive,override)
    val pumped=WebFlowMath.compute(flow.pumped,WebFlowMath.pump)
    fun total(rows:List<WebFlowMath.Result>,keys:List<String>):Double? = if(rows.any{r->keys.any{r.row.values[it]!=null}})WebFlowMath.total(rows,keys)else null
    val capacity=WebTankMath.TOTAL_CAPACITY_M3+tank.extra.values.sum()
    return DashboardSnapshot(rows,WebTankMath.keys+tank.extra.keys,latest,total(received,WebFlowMath.receive),total(pumped,WebFlowMath.pump),latest?.m3?.get(0)?.let{it/capacity*100})
}
