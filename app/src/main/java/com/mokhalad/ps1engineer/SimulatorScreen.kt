package com.mokhalad.ps1engineer

import android.annotation.SuppressLint
import android.graphics.Color
import android.util.AtomicFile
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val MAX_SIMULATOR_BYTES = 2 * 1024 * 1024

internal fun validateSimulatorHtml(input: InputStream): ByteArray {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        require(result.size() + count <= MAX_SIMULATOR_BYTES) { "HTML exceeds size limit" }
        result.write(buffer, 0, count)
    }
    val bytes = result.toByteArray()
    val html = Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
    require(html.contains("<html", ignoreCase = true) &&
        html.contains("</html>", ignoreCase = true) &&
        html.contains("<script", ignoreCase = true) &&
        html.contains("Content-Security-Policy", ignoreCase = true)) { "Expected offline simulator HTML" }
    return bytes
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
private fun createSimulatorWebView(context: android.content.Context, html: String): WebView =
    WebView(context).apply {
        setBackgroundColor(Color.TRANSPARENT)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.blockNetworkLoads = true
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)
        settings.setGeolocationEnabled(false)
        settings.mediaPlaybackRequiresUserGesture = true
        settings.allowFileAccessFromFileURLs = false
        settings.allowUniversalAccessFromFileURLs = false
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
                WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))
        }
        // No JavaScript interface, no credentialed origin, no network or filesystem access.
        loadDataWithBaseURL("https://local-simulator.invalid/", html, "text/html", "UTF-8", null)
    }

@Composable
internal fun SimulatorScreen(ar: Boolean, modifier: Modifier = Modifier) {
    fun tr(a: String, e: String) = if (ar) a else e
    val ctx = LocalContext.current
    val source = remember(ctx) { AtomicFile(File(ctx.noBackupFilesDir, "local-hydraulic-simulator.html")) }
    val scope = rememberCoroutineScope()
    var html by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }

    LaunchedEffect(source) {
        try {
            html = withContext(Dispatchers.IO) {
                if (source.baseFile.isFile) {
                    source.openRead().use { validateSimulatorHtml(it).toString(Charsets.UTF_8) }
                } else null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = true
        } finally {
            busy = false
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            busy = true
            error = false
            scope.launch {
                try {
                    val newHtml = withContext(Dispatchers.IO) {
                        val bytes = checkNotNull(ctx.contentResolver.openInputStream(uri)).use(::validateSimulatorHtml)
                        // Do not replace the saved copy until the new file has been validated.
                        val out = source.startWrite()
                        try {
                            out.write(bytes)
                            source.finishWrite(out)
                        } catch (e: Exception) {
                            source.failWrite(out)
                            throw e
                        }
                        bytes.toString(Charsets.UTF_8)
                    }
                    html = newHtml
                    revision++
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = true
                } finally {
                    busy = false
                }
            }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("محاكاة تدريبية محلية، لا تتصل بمنظومات المحطة ولا تستخدم للتحكم أو التشغيل.",
            "Local training simulation only; no connection to station systems or operational control."),
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy, onClick = { picker.launch(arrayOf("text/html", "application/xhtml+xml", "application/octet-stream")) }) {
                Text(tr(if (html == null) "استيراد المحاكي" else "استبدال المحاكي", if (html == null) "Import simulator" else "Replace simulator"))
            }
            OutlinedButton(enabled = html != null && !busy, onClick = { revision++ }) {
                Text(tr("إعادة ضبط", "Reset"))
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error) Text(tr("تعذر فتح الملف. استخدم ملف HTML المحلي المعدّل؛ لم يُستبدل الملف السابق.",
            "Could not open the file. Select the modified local HTML; the previous file was not replaced."),
            color = MaterialTheme.colorScheme.error)
        val current = html
        if (current == null) {
            if (!busy) Text(tr("اختر ملف المحاكي المعدّل مرة واحدة، وسيبقى محفوظاً داخل التطبيق دون اتصال بالإنترنت.",
                "Select the modified simulator HTML once; it will remain available inside the app offline."))
        } else {
            key(revision) {
                AndroidView(
                    factory = { createSimulatorWebView(it, current) },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    onRelease = { view -> view.stopLoading(); view.destroy() },
                    update = {}
                )
            }
        }
    }
}
