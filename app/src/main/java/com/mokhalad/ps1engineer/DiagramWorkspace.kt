package com.mokhalad.ps1engineer

import android.content.ClipData
import android.content.Intent
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier

@Composable
internal fun DiagramWorkspace(
    ar: Boolean,
    modifier: Modifier = Modifier,
    startWithGuide: Boolean = false,
    initialPage: Int = 0,
    locate: DiagramLocate? = null,
) {
    var guide by rememberSaveable(startWithGuide) { mutableStateOf(startWithGuide) }
    var pendingPage by remember(startWithGuide, initialPage) { mutableIntStateOf(initialPage) }
    var pendingLocate by remember(locate) { mutableStateOf(locate) }
    Column(modifier) {
        TabRow(selectedTabIndex = if (guide) 1 else 0) {
            Tab(selected = !guide, onClick = {
                if (guide) {
                    pendingPage = 0
                    pendingLocate = null
                    guide = false
                }
            }, text = { Text(if (ar) "المخطط" else "Diagram") })
            Tab(selected = guide, onClick = {
                if (!guide) {
                    pendingPage = 0
                    pendingLocate = null
                    guide = true
                }
            }, text = { Text(if (ar) "الدليل الفني" else "Technical guide") })
        }
        key(guide) {
            DiagramScreen(ar, pendingPage, Modifier.weight(1f).fillMaxWidth(), guide, pendingLocate)
        }
    }
}

@Composable
internal fun GuideCopyActions(ar: Boolean, source: File?, blocked: Boolean, notify: (String) -> Unit) {
    fun tr(a: String, e: String) = if (ar) a else e
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val original = pendingFile
        pendingFile = null
        if (uri != null && original != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        original.inputStream().use { input ->
                            checkNotNull(context.contentResolver.openOutputStream(uri, "w")).use { input.copyTo(it) }
                        }
                    }
                    notify(tr("انحفظت نسخة الدليل.", "Guide copy saved."))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("GuideExport", "Could not save guide copy", e)
                    notify(tr("تعذر حفظ نسخة الدليل.", "Could not save guide copy."))
                } finally {
                    busy = false
                }
            }
        }
    }
    Row {
        TextButton(enabled = source != null && !busy && !blocked, onClick = {
            pendingFile = source
            save.launch("PS1-Technical-Guide.pdf")
        }) { Text(tr("حفظ نسخة", "Save copy")) }
        TextButton(enabled = source != null && !busy && !blocked, onClick = {
            val original = source ?: return@TextButton
            busy = true
            scope.launch {
                try {
                    val copy = withContext(Dispatchers.IO) {
                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                        val old = System.currentTimeMillis() - 2 * 24 * 60 * 60 * 1000L
                        dir.listFiles()?.filter {
                            it.name.startsWith("PS1-Technical-Guide-") && it.lastModified() < old
                        }?.forEach { if (!it.delete()) Log.w("GuideExport", "Could not clear old shared copy") }
                        File.createTempFile("PS1-Technical-Guide-", ".pdf", dir).also {
                            original.copyTo(it, overwrite = true)
                        }
                    }
                    val shared = FileProvider.getUriForFile(context, "${context.packageName}.exports", copy)
                    val intent = Intent(Intent.ACTION_SEND).setType("application/pdf")
                        .putExtra(Intent.EXTRA_STREAM, shared).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    intent.clipData = ClipData.newUri(context.contentResolver, "PS1 Technical Guide", shared)
                    context.startActivity(Intent.createChooser(intent, tr("مشاركة نسخة الدليل", "Share guide copy")))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("GuideExport", "Could not share guide copy", e)
                    notify(tr("تعذرت مشاركة الدليل.", "Could not share guide copy."))
                } finally {
                    busy = false
                }
            }
        }) { Text(tr("مشاركة نسخة", "Share copy")) }
    }
}
