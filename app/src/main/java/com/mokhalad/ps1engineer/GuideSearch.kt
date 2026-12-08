package com.mokhalad.ps1engineer

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

internal fun normalizeGuideText(value:String):String =
    Normalizer.normalize(value,Normalizer.Form.NFKC)
        .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"),"")
        .replace(Regex("[أإآ]"),"ا")
        .replace(Regex("\\s+")," ").trim().lowercase(Locale.ROOT)

internal suspend fun searchGuide(context:Context,file:File,query:String):Pair<List<Int>,Boolean>{
    PDFBoxResourceLoader.init(context.applicationContext)
    val needle=normalizeGuideText(query)
    require(needle.isNotEmpty())
    val hits=mutableListOf<Int>()
    var hasText=false
    PDDocument.load(file).use{doc->
        val stripper=PDFTextStripper()
        for(i in 1..doc.numberOfPages){
            coroutineContext.ensureActive()
            stripper.startPage=i
            stripper.endPage=i
            val content=normalizeGuideText(stripper.getText(doc))
            if(content.isNotBlank())hasText=true
            if(content.contains(needle))hits.add(i)
        }
    }
    return hits to hasText
}
