package com.mokhalad.ps1engineer

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

private const val INDEX_VERSION = 1
private const val MAX_ENTRIES = 80_000
private const val MAX_PAGES = 80
private const val MAX_INDEX_BYTES = 8L * 1024 * 1024
private val idPattern = Regex("[A-Z0-9]+(?:[_.-][A-Z0-9]+)*")

internal data class DiagramHit(
    val token: String,
    val page: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal fun diagramText(source: String): String = Normalizer.normalize(source, Normalizer.Form.NFKC)
    .map { c ->
        if (c.isDigit()) Character.digit(c, 10).let { if (it >= 0) '0' + it else c } else c
    }.joinToString("").uppercase(Locale.ROOT)

internal fun diagramQuery(source: String): String? = diagramText(source.trim()).takeIf { idPattern.matches(it) }

internal fun doubledDiagramToken(token: String): String? {
    if (token.length < 4 || token.length % 2 != 0 || token.toSet().size < 2) return null
    if (token.indices.step(2).any { token[it] != token[it + 1] }) return null
    return token.indices.step(2).map { token[it] }.joinToString("")
}

internal fun diagramMatches(
    hits: List<DiagramHit>,
    query: String,
    preferredPage: Int = 0,
): List<DiagramHit> {
    val key = diagramQuery(query) ?: return emptyList()
    return hits.asSequence().filter { it.token == key || doubledDiagramToken(it.token) == key }
        .distinctBy { listOf(it.page, (it.left * 1000).toInt(), (it.top * 1000).toInt()) }
        .sortedWith(compareBy({ it.page != preferredPage }, { it.page }, { it.top }, { it.left }))
        .toList()
}

internal fun diagramFallbackPage(preferred: Int, pageCount: Int): Int? =
    preferred.takeIf { it in 1..pageCount }

private class DiagramStripper(private val entries: MutableList<DiagramHit>) : PDFTextStripper() {
    var pageNumber: Int = 1
    var width = 1f
    var height = 1f

    init {
        sortByPosition = true
        suppressDuplicateOverlappingText = true
    }

    override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
        // PDFBox calls this per word. Keep its glyph boxes, not the reordered display string.
        val chars = mutableListOf<Pair<Char, TextPosition>>()
        textPositions.forEach { pos ->
            diagramText(pos.unicode.orEmpty()).forEach { c -> chars.add(c to pos) }
        }
        val flat = chars.joinToString("") { it.first.toString() }
        idPattern.findAll(flat).forEach { match ->
            if (entries.size >= MAX_ENTRIES || match.value.length > 80) return@forEach
            val glyphs = chars.subList(match.range.first, match.range.last + 1).map { it.second }
            val left = (glyphs.minOf { it.x } / width).coerceIn(0f, 1f)
            val right = (glyphs.maxOf { it.x + it.width } / width).coerceIn(0f, 1f)
            val top = (glyphs.minOf { it.y - it.height } / height).coerceIn(0f, 1f)
            val bottom = (glyphs.maxOf { it.y + it.height * .22f } / height).coerceIn(0f, 1f)
            if (left < right && top < bottom) {
                entries += DiagramHit(match.value, pageNumber, left, top, right, bottom)
            }
        }
    }
}

internal suspend fun loadDiagramIndex(
    context: Context,
    file: File,
    progress: (Int, Int) -> Unit,
): List<DiagramHit> {
    val cache = File(context.cacheDir, "diagram-word-index-v${INDEX_VERSION}.bin")
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { input ->
        val bytes = ByteArray(32 * 1024)
        while (true) {
            coroutineContext.ensureActive()
            val count = input.read(bytes)
            if (count < 0) break
            digest.update(bytes, 0, count)
        }
    }
    val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    val atomic = AtomicFile(cache)
    readDiagramCache(atomic, cache, hash)?.let { return it }

    PDFBoxResourceLoader.init(context.applicationContext)
    val entries = ArrayList<DiagramHit>()
    PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
        require(doc.numberOfPages in 1..MAX_PAGES) { "Diagram search page limit" }
        val stripper = DiagramStripper(entries)
        for (index in 0 until doc.numberOfPages) {
            coroutineContext.ensureActive()
            val pdfPage = doc.getPage(index)
            val box = pdfPage.cropBox
            val rotate = pdfPage.rotation % 180 != 0
            stripper.width = (if (rotate) box.height else box.width).coerceAtLeast(1f)
            stripper.height = (if (rotate) box.width else box.height).coerceAtLeast(1f)
            stripper.pageNumber = index + 1
            stripper.startPage = index + 1
            stripper.endPage = index + 1
            stripper.getText(doc)
            progress(index + 1, doc.numberOfPages)
        }
        check(entries.size < MAX_ENTRIES) { "Diagram search entry limit" }
    }
    writeDiagramCache(atomic, hash, entries)
    return entries
}

private fun readDiagramCache(atomic: AtomicFile, cache: File, hash: String): List<DiagramHit>? {
    if (!cache.isFile || cache.length() > MAX_INDEX_BYTES) return null
    return try {
        DataInputStream(atomic.openRead().buffered()).use { data ->
            if (data.readUTF() != hash) return null
            val count = data.readInt()
            require(count in 0..MAX_ENTRIES)
            List(count) {
                DiagramHit(
                    data.readUTF(), data.readInt(), data.readFloat(), data.readFloat(),
                    data.readFloat(), data.readFloat(),
                )
            }
        }
    } catch (e: Exception) {
        Log.w("DiagramIndex", "Ignoring an unreadable search cache", e)
        null
    }
}

private fun writeDiagramCache(atomic: AtomicFile, hash: String, entries: List<DiagramHit>) {
    val stream = try {
        atomic.startWrite()
    } catch (e: Exception) {
        Log.w("DiagramIndex", "Could not start saving search cache", e)
        return
    }
    try {
        val data = DataOutputStream(stream.buffered())
        data.writeUTF(hash)
        data.writeInt(entries.size)
        entries.forEach {
            data.writeUTF(it.token)
            data.writeInt(it.page)
            data.writeFloat(it.left)
            data.writeFloat(it.top)
            data.writeFloat(it.right)
            data.writeFloat(it.bottom)
        }
        data.flush()
        atomic.finishWrite(stream)
    } catch (e: Exception) {
        atomic.failWrite(stream)
        Log.w("DiagramIndex", "Could not persist search cache", e)
    }
}
