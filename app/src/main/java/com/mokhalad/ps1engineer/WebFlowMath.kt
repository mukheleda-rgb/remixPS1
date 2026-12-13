package com.mokhalad.ps1engineer

import kotlin.math.floor

internal object WebFlowMath {
    val receive=listOf("N. RUMAILA","WQ","LUHAIS","MUSHRIF","SHAM / QURI","ARTAWI","SUBA","TRANS 2")
    val pump=listOf("TRANS","FAW","STRATIGIC PIPE")
    val hours=WebTankMath.hours.drop(1)
    data class Row(val hour:String,val values:Map<String,Double?>)
    data class Result(val row:Row,val accum:Map<String,Double>)
    fun empty()=hours.map{Row(it,emptyMap())}
    fun compute(rows:List<Row>,pipes:List<String>,override:Map<String,List<Double?>> = emptyMap()):List<Result>{
        val running=pipes.associateWith{0.0}.toMutableMap()
        return rows.mapIndexed{i,r->
            val values=r.values.toMutableMap()
            pipes.forEach{k->
                if(k in override)values[k]=override[k]?.getOrNull(i)
                running[k]=(running[k]?:0.0)+(values[k]?:0.0)
            }
            Result(r.copy(values=values),running.toMap())
        }
    }
    fun total(rows:List<Result>,pipes:List<String>)=pipes.sumOf{rows.lastOrNull()?.accum?.get(it)?:0.0}
    fun balance(pipe:String,received:List<Row>,pumped:List<Row>,tank:DailyTable):List<Double?>{
        val computed=WebTankMath.compute(tank.rows,tank.extra.keys.toList(),tank.extra.values.sum())
        val keys=WebTankMath.keys+tank.extra.keys
        return received.mapIndexed{i,r->
            val pumpSum=pump.sumOf{pumped.getOrNull(i)?.values?.get(it)?:0.0}
            val other=receive.filter{it!=pipe}.sumOf{r.values[it]?:0.0}
            val delta=keys.sumOf{k->val b=tank.rows.getOrNull(i)?.levels?.get(k);val a=tank.rows.getOrNull(i+1)?.levels?.get(k);if(a!=null&&b!=null)a-b else 0.0}
            val has=pumpSum!=0.0||other!=0.0||(computed.getOrNull(i)?.m3?.get(0)!=null&&computed.getOrNull(i+1)?.m3?.get(0)!=null)
            if(!has)null else floor((pumpSum+delta*WebTankMath.LEVEL_TO_M3_FACTOR-other)*100+0.5)/100
        }
    }
}
