package com.mokhalad.ps1engineer

import android.content.Context
import java.time.LocalDate
import java.util.UUID

internal data class ReportDetails(val tank:DailyTable,val flow:FlowDay,val branches:BranchDay){
    val summary=dashboardSnapshot(tank,flow)
    val receive=WebFlowMath.compute(flow.received,WebFlowMath.receive,if(flow.balanced in WebFlowMath.receive)mapOf(flow.balanced to WebFlowMath.balance(flow.balanced,flow.received,flow.pumped,tank))else emptyMap())
    val pump=WebFlowMath.compute(flow.pumped,WebFlowMath.pump)
    val branchRows=branches.rows.map{if(it.name=="PS1")BranchMath.auto(tank,flow)else it}
}
internal fun ReportSnapshot.details():ReportDetails {
    LocalDate.parse(reportDate)
    return ReportDetails(decodeTable(tanksJson),loadFlow(flowsJson),decodeBranches(branchesJson))
}
internal object ReportRestore {
    private val stores=listOf("daily_web_tanks","daily_web_flows","daily_web_branches")
    suspend fun restore(context:Context,dao:ReportSnapshotDao,source:ReportSnapshot):LocalDate {
        source.details()
        val date=LocalDate.parse(source.reportDate)
        val key=date.toString()
        val prefs=stores.map{context.getSharedPreferences(it,0)}
        val old=prefs.map{it.getString(key,null)}
        val next=listOf(source.tanksJson,source.flowsJson,source.branchesJson)
        if(old.any{it!=null}&&old!=next){
            dao.insert(ReportSnapshot(UUID.randomUUID().toString(),"Backup before restore · "+key,key,System.currentTimeMillis(),old[0],old[1],old[2]))
        }
        fun write(values:List<String?>){
            prefs.forEachIndexed{i,p->
                val edit=p.edit()
                if(values[i]==null)edit.remove(key)else edit.putString(key,values[i])
                check(edit.commit()){"Unable to write local report"}
            }
        }
        try{write(next)}catch(e:Exception){
            runCatching{write(old)}
            throw e
        }
        return date
    }
}
