package com.mokhalad.ps1engineer

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun openPsPdf(file: File): PdfRenderer {
    val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    return try { PdfRenderer(fd) } catch (e: Exception) { fd.close(); throw e }
}

internal data class DiagramLocate(val query: String, val page: Int)

private data class PdfFit(val left: Float, val top: Float, val width: Float, val height: Float)

private fun pdfFit(view: IntSize, image: ImageBitmap, zoom: Float, offset: Offset): PdfFit? {
    if (view.width <= 0 || view.height <= 0) return null
    val ratio = minOf(view.width.toFloat() / image.width, view.height.toFloat() / image.height) * zoom
    val width = image.width * ratio
    val height = image.height * ratio
    return PdfFit((view.width - width) / 2 + offset.x, (view.height - height) / 2 + offset.y, width, height)
}

private data class PdfTile(val fit: PdfFit, val image: ImageBitmap, val x: Int, val y: Int, val width: Int, val height: Int)
private data class PdfPreview(val page: Int, val count: Int, val image: ImageBitmap)

private fun renderPdfPage(file: File, page: Int): PdfPreview = openPsPdf(file).use { renderer ->
    val count = renderer.pageCount
    require(count > 0)
    val index = page.coerceIn(0, count - 1)
    renderer.openPage(index).use { pdfPage ->
        val ratio = (2000f / maxOf(pdfPage.width, pdfPage.height)).coerceAtMost(3f)
        val bitmap = Bitmap.createBitmap(
            (pdfPage.width * ratio).toInt().coerceAtLeast(1),
            (pdfPage.height * ratio).toInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        try {
            bitmap.eraseColor(android.graphics.Color.WHITE)
            pdfPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            PdfPreview(index, count, bitmap.asImageBitmap())
        } catch (e: Exception) {
            bitmap.recycle()
            throw e
        }
    }
}

private fun renderPdfDetail(file: File, page: Int, screen: IntSize, fit: PdfFit): PdfTile? {
    val left = fit.left.roundToInt().coerceIn(0, screen.width)
    val top = fit.top.roundToInt().coerceIn(0, screen.height)
    val right = (fit.left + fit.width).roundToInt().coerceIn(0, screen.width)
    val bottom = (fit.top + fit.height).roundToInt().coerceIn(0, screen.height)
    val width = right - left
    val height = bottom - top
    if (width <= 1 || height <= 1) return null
    val quality = minOf(1.5f, 2048f / maxOf(width, height))
    val bitmap = Bitmap.createBitmap(
        (width * quality).toInt().coerceAtLeast(1),
        (height * quality).toInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888,
    )
    try {
        openPsPdf(file).use { renderer ->
            renderer.openPage(page.coerceIn(0, renderer.pageCount - 1)).use { pdfPage ->
                val matrix = Matrix().apply {
                    setScale(fit.width / pdfPage.width * quality, fit.height / pdfPage.height * quality)
                    postTranslate((fit.left - left) * quality, (fit.top - top) * quality)
                }
                bitmap.eraseColor(android.graphics.Color.WHITE)
                pdfPage.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
        return PdfTile(fit, bitmap.asImageBitmap(), left, top, width, height)
    } catch (e: Exception) {
        bitmap.recycle()
        throw e
    }
}

@Composable
internal fun DiagramScreen(
    ar: Boolean,
    initialPage: Int,
    modifier: Modifier = Modifier,
    guide: Boolean = false,
    locate: DiagramLocate? = null,
) {
    fun tr(a: String, e: String) = if (ar) a else e
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val local = remember(guide) { File(context.filesDir, if (guide) "technical-guide.pdf" else "diagram-override.pdf") }
    val readerPrefs = remember(context) { context.getSharedPreferences("local_pdf_viewer", android.content.Context.MODE_PRIVATE) }
    val pageKey = if (guide) "guide_page" else "diagram_page"
    val startingPage = remember(guide, initialPage) {
        (if (initialPage > 0) initialPage - 1 else readerPrefs.getInt(pageKey, 0)).coerceAtLeast(0)
    }
    var override by remember(guide) { mutableStateOf(local.isFile && (!guide || !readerPrefs.getBoolean("use_bundled_guide", false))) }
    var importing by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf("") }
    var revision by remember { mutableIntStateOf(0) }
    var page by rememberSaveable(guide, initialPage, locate?.query) { mutableIntStateOf(startingPage) }
    var source by remember { mutableStateOf<File?>(null) }
    var sourceError by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<PdfPreview?>(null) }
    var count by remember { mutableIntStateOf(0) }
    var pageError by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var screen by remember { mutableStateOf(IntSize.Zero) }
    var tile by remember { mutableStateOf<PdfTile?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            importError = ""
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        installLocalPdf(local, { checkNotNull(context.contentResolver.openInputStream(uri)) }) { file ->
                            openPsPdf(file).use { require(it.pageCount > 0) }
                        }
                    }
                    override = true
                    if (guide) readerPrefs.edit().putBoolean("use_bundled_guide", false).apply()
                    page = 0
                    revision++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("PdfViewer", "Import unsuccessful", e)
                    importError = tr("تعذر الاستيراد. بقي الملف السابق محفوظاً.", "Import failed. The previous file was kept.")
                } finally {
                    importing = false
                }
            }
        }
    }

    LaunchedEffect(guide, override, revision) {
        source = null
        count = 0
        sourceError = false
        try {
            source = withContext(Dispatchers.IO) {
                when {
                    override -> local
                    else -> {
                        val asset = if (guide) "technical_guide.pdf" else "diagram.pdf"
                        val cacheName = if (guide) "bundled-technical-guide-v1.pdf" else "bundled-diagram-v2.pdf"
                        val bundled = File(context.cacheDir, cacheName)
                        if (!bundled.isFile) installLocalPdf(bundled, { context.assets.open(asset) }) { file ->
                            openPsPdf(file).use { require(it.pageCount > 0) }
                        }
                        bundled
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PdfViewer", "Could not prepare PDF", e)
            sourceError = true
        }
    }

    LaunchedEffect(source, page, revision) {
        preview = null
        pageError = false
        zoom = 1f
        pan = Offset.Zero
        val file = source ?: return@LaunchedEffect
        try {
            val result = withContext(Dispatchers.IO) { renderPdfPage(file, page) }
            count = result.count
            if (page != result.page) page = result.page
            preview = result
            readerPrefs.edit().putInt(pageKey, result.page).apply()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PdfViewer", "Could not render PDF page", e)
            pageError = true
        }
    }

    val currentPreview = preview?.takeIf { it.page == page }
    val fit = currentPreview?.let { pdfFit(screen, it.image, zoom, pan) }
    LaunchedEffect(source, page, revision, fit, screen) {
        tile = null
        val file = source ?: return@LaunchedEffect
        val geometry = fit ?: return@LaunchedEffect
        if (zoom < 1.65f) return@LaunchedEffect
        delay(160)
        try {
            tile = withContext(Dispatchers.IO) { renderPdfDetail(file, page, screen, geometry) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PdfViewer", "Detail render unavailable; retaining preview", e)
        }
    }

    var query by rememberSaveable(guide, locate?.query) { mutableStateOf(locate?.query.orEmpty()) }
    var submitted by rememberSaveable(guide, locate?.query) { mutableStateOf(locate?.query.orEmpty()) }
    var searchOpen by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var searchFailed by remember { mutableStateOf(false) }
    var searchedFile by remember { mutableStateOf<File?>(null) }
    var indexed by remember { mutableStateOf<List<DiagramHit>?>(null) }
    var resultNumber by remember { mutableIntStateOf(0) }
    val wantsIndex = !guide && submitted.isNotBlank()
    LaunchedEffect(source, revision, wantsIndex) {
        indexed = null
        searchedFile = null
        searchFailed = false
        progress = ""
        val file = source ?: return@LaunchedEffect
        if (!wantsIndex) return@LaunchedEffect
        try {
            val result = withContext(Dispatchers.IO) {
                loadDiagramIndex(context, file) { done, total -> progress = "$done / $total" }
            }
            searchedFile = file
            indexed = result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PdfViewer", "Diagram search unavailable", e)
            searchFailed = true
        }
    }
    val hits = remember(indexed, submitted, locate) {
        diagramMatches(indexed.orEmpty(), submitted, locate?.page ?: 0)
    }
    var hint by remember { mutableStateOf("") }
    fun gotoHit(index: Int) {
        val hit = hits.getOrNull(index) ?: return
        resultNumber = index
        page = hit.page - 1
    }
    LaunchedEffect(hits, submitted, indexed, searchedFile, searchFailed, count) {
        if (guide || submitted.isBlank()) {
            hint = ""
            return@LaunchedEffect
        }
        val fallback = diagramFallbackPage(locate?.page ?: 0, count)
        hint = when {
            searchFailed -> tr("تعذر فهرسة المخطط؛ يمكن فتح الصفحات يدوياً.", "Could not index diagram; pages still open manually.")
            indexed == null -> ""
            hits.isNotEmpty() -> ""
            locate != null && submitted == locate.query && fallback != null ->
                tr("ما لكيت نصاً مطابقاً؛ هذه الصفحة المرتبطة بالسجل.", "No matching text; showing the record’s linked page.")
            locate != null && submitted == locate.query ->
                tr("ما لكيت نصاً مطابقاً، ولا توجد صفحة مرتبطة بالسجل.", "No matching text or linked page for this record.")
            else -> tr("ماكو نتائج للكلمة كاملة.", "No whole-token matches.")
        }
        if (hits.isNotEmpty() && searchedFile == source) {
            gotoHit(0)
            if (locate != null && hits.size > 1) selecting = true
        } else if (indexed != null && locate != null && submitted == locate.query && fallback != null) {
            page = fallback - 1
        }
    }

    val guideMatches by produceState<Result<GuideResults>?>(null, source, submitted, searchOpen, revision) {
        value = null
        val file = source
        if (!guide || !searchOpen || submitted.isBlank() || file == null) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                Result.success(searchGuideDetailed(context, file, submitted, aliases = !override))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("PdfViewer", "Guide search unavailable", e)
                Result.failure(e)
            }
        }
    }
    if (guide && searchOpen) {
        AlertDialog(
            onDismissRequest = { searchOpen = false },
            title = { Text(tr("بحث في الدليل الفني", "Search technical guide")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(query, { query = it.take(150) }, singleLine = true, label = { Text(tr("كلمة أو عبارة", "Word or phrase")) })
                    Button(enabled = normalizeGuideText(query).isNotBlank(), onClick = { submitted = query.trim() }) { Text(tr("بحث", "Search")) }
                    val result = guideMatches
                    if (submitted.isNotBlank()) {
                        if (result == null) CircularProgressIndicator()
                        else if (result.isFailure) Text(tr("تعذر استخراج النص", "Unable to extract text"))
                        else {
                            val (pages, hasText) = result.getOrThrow()
                            Text(if (hasText) tr("الصفحات المطابقة: ", "Matching pages: ") + pages.size
                                else tr("لا توجد طبقة نصية قابلة للبحث", "No searchable text layer"))
                            LazyColumn(Modifier.heightIn(max = 220.dp)) {
                                itemsIndexed(pages) { _, hit ->
                                    TextButton(onClick = { page = hit.page - 1; searchOpen = false }) {
                                        Column {
                                            Text(tr("صفحة ", "Page ") + hit.page)
                                            Text(hit.snippet, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { searchOpen = false }) { Text(tr("إغلاق", "Close")) } },
        )
    }

    if (!guide && selecting) {
        AlertDialog(
            onDismissRequest = { selecting = false },
            title = { Text(tr("نتائج المخطط (${hits.size})", "Diagram matches (${hits.size})")) },
            text = {
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    itemsIndexed(hits) { index, hit ->
                        TextButton(onClick = { gotoHit(index); selecting = false }) {
                            Text(tr("صفحة ${hit.page}، موضع ${index + 1}", "Page ${hit.page}, match ${index + 1}"))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selecting = false }) { Text(tr("إغلاق", "Close")) } },
        )
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            if (guide) tr("الدليل الفني — نسخة خاصة محفوظة داخل التطبيق", "Technical guide — private local copy")
            else tr("المخطط مرجع، وليس بياناً حياً.", "Diagram reference only; not live equipment state."),
            style = MaterialTheme.typography.bodySmall,
        )
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton(enabled = !importing, onClick = { picker.launch(arrayOf("application/pdf")) }) {
                Text(if (guide) tr("استبدال الدليل PDF", "Replace guide PDF") else tr("استبدال المخطط PDF", "Replace diagram PDF"))
            }
            if (override) {
                TextButton(enabled = !importing, onClick = {
                    importing = true
                    scope.launch {
                        val removed = guide || withContext(Dispatchers.IO) { !local.exists() || local.delete() }
                        if (removed) {
                            override = false
                            if (guide) readerPrefs.edit().putBoolean("use_bundled_guide", true).apply()
                            page = 0
                            revision++
                        } else importError = tr("تعذر الرجوع للأصلي", "Unable to restore original")
                        importing = false
                    }
                }) { Text(if (guide) tr("الدليل المضمّن", "Bundled guide") else tr("المخطط الأصلي", "Original diagram")) }
            }
            if (guide && !override && local.isFile) {
                TextButton(enabled = !importing, onClick = {
                    readerPrefs.edit().putBoolean("use_bundled_guide", false).apply()
                    override = true
                    page = 0
                    revision++
                }) { Text(tr("عرض الدليل المستورد", "Open imported guide")) }
            }
            if (guide && source != null) {
                TextButton(enabled = !importing, onClick = { submitted = ""; searchOpen = true }) {
                    Text(tr("بحث في الدليل", "Search guide"))
                }
            }
        }
        if (guide) GuideCopyActions(ar, source, importing) { importError = it }
        if (importing) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!guide) {
            if (!override) {
                val zoneLabels = listOf(tr("منطقة 36", "Zone 36"), tr("الخزانات", "Tanks"),
                    tr("التوربينات", "Turbines"), tr("منطقة 37", "Zone 37"))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    zoneLabels.forEachIndexed { index, label ->
                        FilterChip(page == index, { page = index }, label = { Text(label) }, enabled = index < count)
                    }
                }
            }
            Row {
                OutlinedTextField(query, { query = it.take(80) }, singleLine = true,
                    modifier = Modifier.weight(1f), label = { Text(tr("اسم أو رقم الصمام", "Valve name or number")) })
                TextButton(enabled = diagramQuery(query) != null, onClick = { submitted = query.trim() }) {
                    Text(tr("بحث", "Search"))
                }
                if (submitted.isNotBlank()) TextButton(onClick = { query = ""; submitted = ""; hint = "" }) {
                    Text(tr("مسح", "Clear"))
                }
            }
            if (wantsIndex && indexed == null && !searchFailed) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(tr("فهرسة المخطط ", "Indexing diagram ") + progress, style = MaterialTheme.typography.labelSmall)
            }
            if (hits.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    TextButton(onClick = { selecting = true }) { Text(tr("نتائج: ${hits.size}", "Matches: ${hits.size}")) }
                    TextButton(enabled = resultNumber > 0, onClick = { gotoHit(resultNumber - 1) }) { Text(tr("السابق", "Previous")) }
                    TextButton(enabled = resultNumber + 1 < hits.size, onClick = { gotoHit(resultNumber + 1) }) { Text(tr("التالي", "Next")) }
                }
            }
            if (hint.isNotBlank()) Text(hint, style = MaterialTheme.typography.bodySmall)
        }

        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton(enabled = page > 0, onClick = { page-- }) { Text("◀") }
            TextButton(enabled = page + 1 < count, onClick = { page++ }) { Text("▶") }
            TextButton(onClick = { zoom = (zoom * 1.3f).coerceAtMost(8f) }) { Text("+") }
            TextButton(onClick = { zoom = (zoom / 1.3f).coerceAtLeast(1f); if (zoom == 1f) pan = Offset.Zero }) { Text("−") }
            TextButton(onClick = { zoom = 1f; pan = Offset.Zero }) { Text(tr("إعادة", "Reset")) }
            Text(if (count > 0) "${page + 1} / $count" else "—", Modifier.padding(top = 13.dp))
        }
        if (importError.isNotBlank()) Text(importError, color = MaterialTheme.colorScheme.error)
        if (sourceError || pageError) {
            Text(tr("تعذر فتح PDF.", "Unable to open PDF."), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { revision++ }) { Text(tr("إعادة المحاولة", "Retry")) }
        }
        var jump by remember { mutableStateOf("") }
        val target = pdfPageFromInput(jump, count)
        if (count > 4 || guide && count > 0) Row {
            OutlinedTextField(jump, { jump = it.take(8) }, Modifier.weight(1f), singleLine = true,
                label = { Text(tr("رقم الصفحة", "Page number")) })
            TextButton(enabled = target != null, onClick = { target?.let { page = it } }) { Text(tr("انتقال", "Go")) }
        }
        if (currentPreview != null) {
            val active = hits.getOrNull(resultNumber)
            val marks = remember(hits, page) { hits.filter { it.page == page + 1 } }
            Canvas(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().onSizeChanged { screen = it }
                    .pointerInput(page) {
                        detectTransformGestures { center, delta, factor, _ ->
                            val previous = zoom
                            zoom = (zoom * factor).coerceIn(1f, 8f)
                            val relative = center - Offset(size.width / 2f, size.height / 2f)
                            val moved = (pan - relative) * (zoom / previous) + relative + delta
                            val limitX = size.width * zoom * .65f
                            val limitY = size.height * zoom * .65f
                            pan = if (zoom == 1f) Offset.Zero else Offset(
                                moved.x.coerceIn(-limitX, limitX), moved.y.coerceIn(-limitY, limitY),
                            )
                        }
                    },
            ) {
                val geometry = pdfFit(IntSize(size.width.toInt(), size.height.toInt()), currentPreview.image, zoom, pan)
                    ?: return@Canvas
                drawImage(currentPreview.image, dstOffset = IntOffset(geometry.left.roundToInt(), geometry.top.roundToInt()),
                    dstSize = IntSize(geometry.width.roundToInt().coerceAtLeast(1), geometry.height.roundToInt().coerceAtLeast(1)))
                tile?.takeIf { it.fit == geometry }?.let {
                    drawImage(it.image, dstOffset = IntOffset(it.x, it.y), dstSize = IntSize(it.width, it.height))
                }
                marks.forEach { mark ->
                    val start = Offset(geometry.left + mark.left * geometry.width, geometry.top + mark.top * geometry.height)
                    val box = Size((mark.right - mark.left) * geometry.width, (mark.bottom - mark.top) * geometry.height)
                    drawRect(if (mark == active) Color(0x78FF9800) else Color(0x60FFEB3B), start, box)
                    drawRect(Color(0xCC9C5200), start, box, style = Stroke(if (mark == active) 2.5f else 1f))
                }
            }
        } else if (!sourceError && !pageError) {
            CircularProgressIndicator()

        }
    }
}
