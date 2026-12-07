package com.mokhalad.ps1engineer

// Direct port of main/src/lib/calculations.ts, compute(). Legacy parity, not operational certification.
internal object WebTankMath {
    val keys = listOf("B1","B2","K3","K4","R1","R2","R4","K1","K2","R3")
    val hours = (0..12).map { (it*2).toString().padStart(2,'0')+":00" }
    const val LEVEL_TO_M3_FACTOR = 43.0
    const val M3_OFFSET = 4200.0 // legacy exported constant; compute does not use it
    const val M3_TO_BARREL = 6.2898
    const val DEAD_STOCK_M3 = 70000.0
    const val TOTAL_CAPACITY_M3 = 514000.0
    const val DEAD_STOCK_PER_EXTRA_TANK_M3 = 10000.0
    const val CAPACITY_PER_EXTRA_TANK_M3 = 76000.0
    const val CAPACITY_PER_EXTRA_TANK_ALT_M3 = 70000.0
    data class Row(val hour:String,val levels:Map<String,Double?>)
    data class Result(val row:Row,val diffs:Map<String,Double?>,val m3:List<Double?>,val barrels:List<Double?>)
    fun compute(rows:List<Row>,extra:List<String> = emptyList(),bonus:Double=0.0):List<Result>{
        val all=keys+extra
        return rows.mapIndexed { i,r ->
            val prev=rows.getOrNull(i-1)
            val diffs=all.associateWith { k -> val a=r.levels[k];val b=prev?.levels?.get(k);if(a==null||b==null)null else a-b }
            val sum=all.sumOf { r.levels[it]?:0.0 }
            val m3:List<Double?> = if(sum==0.0) List(4){null} else {
                val total=sum*LEVEL_TO_M3_FACTOR-600*all.count{r.levels[it]!=null}
                val unavailable=DEAD_STOCK_M3+extra.size*DEAD_STOCK_PER_EXTRA_TANK_M3
                listOf(total,unavailable,total-unavailable,TOTAL_CAPACITY_M3+bonus-total)
            }
            Result(r,diffs,m3,m3.map{it?.times(M3_TO_BARREL)})
        }
    }
}
