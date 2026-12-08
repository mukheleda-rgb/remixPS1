package com.mokhalad.ps1engineer

import java.time.LocalDate

internal fun dailyReviewSummary(date:LocalDate, groups:List<Pair<String,ReadingCoverage>>, ar:Boolean):String {
    fun tr(a:String,e:String)=if(ar)a else e
    return buildString {
        appendLine(tr("ملخص اكتمال القراءات","Reading completeness summary"))
        appendLine(date.toString())
        groups.forEach { (kind,c) ->
            val name=when(kind){"tank"->tr("الخزانات","Tanks");"receive"->tr("الاستلام","Receive");"pump"->tr("الضخ","Pump");else->kind}
            val valid=c.entered-c.invalid
            val total=c.entered+c.missing
            val percent=if(total==0) "—" else (100L*valid/total).toString()+"%"
            appendLine("$name: "+tr("صالحة رقمياً","Finite")+" $valid/$total ($percent), "+tr("فارغة","Missing")+" ${c.missing}, "+tr("غير منتهية","Non-finite")+" ${c.invalid}")
        }
        appendLine(tr("خانات الموازنة المحسوبة مستثناة. هذا فحص اكتمال فقط وليس اعتماداً هندسياً أو إثباتاً لسلامة التشغيل.","Calculated balancing cells excluded. Completeness check only; not engineering validation or proof of safe operation."))
    }.trimEnd()
}
