package com.mokhalad.ps1engineer

import java.time.LocalDate

internal fun validWorkDate(value: String): Boolean = value.isBlank() || (Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(value) && runCatching { LocalDate.parse(value) }.isSuccess)
