package com.mokhalad.ps1engineer

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.text.Normalizer
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

internal data class GuideHit(val page: Int, val snippet: String)
internal data class GuideResults(val matches: List<GuideHit>, val hasText: Boolean)

internal fun normalizeGuideText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFKC)
        .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
        .replace(Regex("[أإآٱ]"), "ا")
        .replace(Regex("\\s+"), " ").trim().lowercase(Locale.ROOT)

private val guideAliases = mapOf(
    "صمام" to listOf("valve"),
    "صمامات" to listOf("valve"),
    "خزان" to listOf("tank"),
    "خزانات" to listOf("tank"),
    "مخزون" to listOf("stock", "inventory"),
    "توربينات" to listOf("turbine"),
    "مضخات" to listOf("pump"),
    "ضخ" to listOf("pumping"),
    "استلام" to listOf("receive", "receipt"),
    "تدفق" to listOf("flow"),
    "قراءات" to listOf("readings"),
    "معادلات" to listOf("equation"),
    "سلامة" to listOf("safety"),
    "سعة" to listOf("capacity"),
    "حرارة" to listOf("temperature"),
    "كثافة" to listOf("density"),
    "موازنة" to listOf("balance", "balancing"),
)

internal fun guideQueryTerms(query: String, aliases: Boolean): List<String> {
    val normalized = normalizeGuideText(query)
    if (normalized.isEmpty()) return emptyList()
    val translations = if (aliases) guideAliases[normalized.removePrefix("ال")].orEmpty() else emptyList()
    return (listOf(normalized) + translations).distinct()
}

internal fun guideSnippet(text: String, terms: List<String>): String? {
    if (terms.isEmpty()) return null
    val full = normalizeGuideText(text)
    val at = terms.map { full.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: return null
    val start = (at - 45).coerceAtLeast(0)
    val end = (at + 95).coerceAtMost(full.length)
    return (if (start > 0) "…" else "") + full.substring(start, end) + (if (end < full.length) "…" else "")
}

internal suspend fun searchGuideDetailed(context: Context, file: File, query: String, aliases: Boolean): GuideResults {
    PDFBoxResourceLoader.init(context.applicationContext)
    val terms = guideQueryTerms(query, aliases)
    require(terms.isNotEmpty())
    val hits = mutableListOf<GuideHit>()
    var hasText = false
    val memory = MemoryUsageSetting.setupTempFileOnly().setTempDir(context.cacheDir)
    PDDocument.load(file, memory).use { doc ->
        require(doc.numberOfPages in 1..250) { "Guide search page limit" }
        val stripper = PDFTextStripper()
        for (page in 1..doc.numberOfPages) {
            coroutineContext.ensureActive()
            stripper.startPage = page
            stripper.endPage = page
            val text = stripper.getText(doc)
            if (text.isNotBlank()) hasText = true
            val snippet = guideSnippet(text, terms)
            if (snippet != null) hits.add(GuideHit(page, snippet))
        }
    }
    return GuideResults(hits, hasText)
}

// Keep the advisory screen's page-only local guide search contract.
internal suspend fun searchGuide(context: Context, file: File, query: String): Pair<List<Int>, Boolean> {
    val result = searchGuideDetailed(context, file, query, aliases = false)
    return result.matches.map { it.page } to result.hasText
}
