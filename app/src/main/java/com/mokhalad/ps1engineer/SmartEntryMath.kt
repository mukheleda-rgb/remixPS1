package com.mokhalad.ps1engineer

// OCR is a transcription aid only. No guessed locations or silent replacement.
internal data class OcrEdit(val row:Int,val column:String,val value:Double)
internal fun ocrTokens(text:String):List<String> = Regex("(?<![\\p{L}\\p{N}])[-+−]?[0-9٠-٩۰-۹]+(?:[.,٫][0-9٠-٩۰-۹]+)?(?![\\p{L}\\p{N}])").findAll(text).map{it.value.replace('−','-')}.take(500).toList()
internal fun applyTankEdits(table:DailyTable,edits:List<OcrEdit>):DailyTable {
    val keys=(WebTankMath.keys+table.extra.keys).toSet()
    require(edits.isNotEmpty()&&edits.distinctBy{it.row to it.column}.size==edits.size)
    require(edits.all{it.row in table.rows.indices&&it.column in keys&&it.value.isFinite()&&it.value>=0})
    return table.copy(rows=table.rows.mapIndexed{i,r->r.copy(levels=r.levels+edits.filter{it.row==i}.associate{it.column to it.value})})
}
internal fun applyFlowEdits(day:FlowDay,received:Boolean,edits:List<OcrEdit>):FlowDay{
    val rows=if(received)day.received else day.pumped
    val keys=if(received)WebFlowMath.receive.filter{it!=day.balanced}else WebFlowMath.pump
    require(edits.isNotEmpty()&&edits.distinctBy{it.row to it.column}.size==edits.size)
    require(edits.all{it.row in rows.indices&&it.column in keys&&it.value.isFinite()})
    val next=rows.mapIndexed{i,r->r.copy(values=r.values+edits.filter{it.row==i}.associate{it.column to it.value})}
    return if(received)day.copy(received=next)else day.copy(pumped=next)
}
