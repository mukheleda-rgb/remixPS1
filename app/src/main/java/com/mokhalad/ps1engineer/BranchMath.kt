package com.mokhalad.ps1engineer

// Legacy BranchesTable.tsx and index.tsx interval rules, not operational certification.
internal data class BranchEntry(val name:String,val availBbl:Double?=null,val freeM3:Double?=null,val pump:Double?=null,val receive:Double?=null)
internal object BranchMath {
    val names=listOf("PS1","ZUB.1","ZUB.2","TUBA")
    fun empty()=names.map{BranchEntry(it)}
    fun auto(tank:DailyTable,flow:FlowDay):BranchEntry {
        val latest=WebTankMath.compute(tank.rows,tank.extra.keys.toList(),tank.extra.values.sum()).lastOrNull{it.m3[0]!=null}
        val override=if(flow.balanced in WebFlowMath.receive)mapOf(flow.balanced to WebFlowMath.balance(flow.balanced,flow.received,flow.pumped,tank))else emptyMap()
        val receive=WebFlowMath.compute(flow.received,WebFlowMath.receive,override)
        val pump=WebFlowMath.compute(flow.pumped,WebFlowMath.pump)
        val r=receive.asReversed().map{row->WebFlowMath.receive.sumOf{row.row.values[it]?:0.0}}.firstOrNull{it>0}?:0.0
        val p=pump.lastOrNull{row->WebFlowMath.pump.any{(row.row.values[it]?:0.0)>0}}?.let{(it.row.values["STRATIGIC PIPE"]?:0.0)+(it.row.values["FAW"]?:0.0)}?:0.0
        return BranchEntry("PS1",latest?.m3?.get(2)?.times(WebTankMath.M3_TO_BARREL),latest?.m3?.get(3),p,r)
    }
    fun totals(rows:List<BranchEntry>)=listOf(rows.sumOf{it.availBbl?:0.0},rows.sumOf{it.freeM3?:0.0}*WebTankMath.M3_TO_BARREL,rows.sumOf{it.pump?:0.0},rows.sumOf{it.receive?:0.0})
}
