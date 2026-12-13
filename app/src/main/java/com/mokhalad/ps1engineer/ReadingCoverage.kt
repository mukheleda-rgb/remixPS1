package com.mokhalad.ps1engineer

internal data class ReadingCoverage(val entered:Int,val missing:Int,val invalid:Int)
internal fun readingCoverage(values:List<Double?>):ReadingCoverage =
    ReadingCoverage(values.count{it!=null},values.count{it==null},values.count{it!=null&&!it.isFinite()})

internal data class ReadingGap(val kind:String,val hour:String,val missing:Int,val invalid:Int)
internal data class ReadingReview(val coverage:List<Pair<String,ReadingCoverage>>,val gaps:List<ReadingGap>)

internal fun reviewReadings(tank:DailyTable,flow:FlowDay):ReadingReview {
    val gaps=mutableListOf<ReadingGap>()
    fun review(kind:String,rows:List<Pair<String,List<Double?>>>):Pair<String,ReadingCoverage> {
        rows.forEach{(hour,values)->
            val counts=readingCoverage(values)
            if(counts.missing>0||counts.invalid>0)gaps+=ReadingGap(kind,hour,counts.missing,counts.invalid)
        }
        return kind to readingCoverage(rows.flatMap{it.second})
    }
    val tanks=(WebTankMath.keys+tank.extra.keys).distinct()
    val incoming=WebFlowMath.receive.filterNot{it==flow.balanced}
    val totals=listOf(
        review("tank",tank.rows.map{r->r.hour to tanks.map{r.levels[it]}}),
        review("receive",flow.received.map{r->r.hour to incoming.map{r.values[it]}}),
        review("pump",flow.pumped.map{r->r.hour to WebFlowMath.pump.map{r.values[it]}})
    )
    return ReadingReview(totals,gaps.sortedBy{it.hour})
}
