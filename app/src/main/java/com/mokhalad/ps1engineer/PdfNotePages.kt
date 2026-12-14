package com.mokhalad.ps1engineer

/** Wrap before paginating so every note row reaches the PDF, in input order. */
internal fun pdfNotePages(
    notes: String,
    rowsPerPage: Int,
    fittingLength: (line: String, start: Int) -> Int,
): List<List<String>> {
    require(rowsPerPage > 0)
    if (notes.isEmpty()) return listOf(emptyList())

    val rows = buildList {
        for (line in notes.lineSequence()) {
            if (line.isEmpty()) add("")
            var start = 0
            while (start < line.length) {
                var end = start + fittingLength(line, start).coerceIn(1, line.length - start)
                if (end < line.length && Character.isSurrogatePair(line[end - 1], line[end])) end--
                if (end == start) end += Character.charCount(Character.codePointAt(line, start))
                if (end < line.length) {
                    val space = line.lastIndexOf(' ', end - 1)
                    if (space > start) end = space + 1
                }
                add(line.substring(start, end))
                start = end
            }
        }
    }
    return rows.chunked(rowsPerPage)
}
