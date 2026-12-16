package com.mokhalad.ps1engineer

import android.content.Context
import android.util.Log
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

internal fun displayColumnLabel(key: String, alias: String?): String {
    val value = alias?.trim().orEmpty()
    return if (value.isEmpty() || value == key) key else "$value · $key"
}

@Composable
internal fun rememberColumnLabels(section: String, ids: List<String>): ColumnLabels {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("table_column_labels", Context.MODE_PRIVATE) }
    val map = remember(section, ids) {
        mutableStateMapOf<String, String>().apply {
            ids.forEach { key -> prefs.getString("$section:$key", null)?.let { put(key, it) } }
        }
    }
    return ColumnLabels(map) { key, value ->
        val cleaned = value.trim().take(40)
        val target = "$section:$key"
        try {
            val edit = prefs.edit()
            if (cleaned.isEmpty() || cleaned == key) {
                edit.remove(target).apply()
                map.remove(key)
            } else {
                edit.putString(target, cleaned).apply()
                map[key] = cleaned
            }
            true
        } catch (e: Exception) {
            Log.w("TableLabels", "Could not save a display label", e)
            false
        }
    }
}

internal class ColumnLabels(
    private val aliases: Map<String, String>,
    val save: (String, String) -> Boolean,
) {
    fun label(key: String): String = displayColumnLabel(key, aliases[key])
    fun alias(key: String): String = aliases[key].orEmpty()
}

@Composable
internal fun RenameTableColumn(ar: Boolean, key: String, labels: ColumnLabels, dismiss: () -> Unit) {
    fun tr(a: String, e: String) = if (ar) a else e
    var input by remember(key) { mutableStateOf(labels.alias(key)) }
    var error by remember(key) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr("اسم عرض العمود", "Column display name")) },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(tr("المعرّف الأصلي محفوظ: ", "Original identifier is kept: ") + key)
                OutlinedTextField(
                    input, { input = it.take(40); error = false }, singleLine = true,
                    label = { Text(tr("اسم العرض؛ اتركه فارغاً للرجوع", "Display name; leave blank to reset")) },
                )
                if (error) Text(tr("تعذر حفظ الاسم.", "Could not save the label."))
            }
        },
        confirmButton = { TextButton(onClick = { if (labels.save(key, input)) dismiss() else error = true }) {
            Text(tr("حفظ", "Save"))
        } },
        dismissButton = { TextButton(onClick = dismiss) { Text(tr("إلغاء", "Cancel")) } },
    )
}
