package com.mokhalad.ps1engineer

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

// Both the old and new files live in the same app-private directory.
internal fun installLocalPdf(target: File, openSource: () -> InputStream, validate: (File) -> Unit) {
    val temp = File.createTempFile("ps1-pdf-", ".tmp", target.parentFile)
    try {
        openSource().use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
        validate(temp)
        Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    } finally {
        temp.delete()
    }
}

internal fun pdfPageFromInput(input: String, pageCount: Int): Int? =
    input.trim().map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")
        .toIntOrNull()?.takeIf { it in 1..pageCount }?.minus(1)
