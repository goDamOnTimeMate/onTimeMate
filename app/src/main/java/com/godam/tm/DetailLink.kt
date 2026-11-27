package com.godam.tm

import android.content.Intent
import java.time.LocalDate
import java.time.format.DateTimeParseException

internal data class DetailLink(val id: String, val date: LocalDate)

internal fun Intent.scheduleDetailLink(): DetailLink? {
    val id = getStringExtra("scheduleId")?.takeIf { it.isNotBlank() } ?: return null
    val text = getStringExtra("day") ?: return null
    return try {
        LocalDate.parse(text).takeIf { it.year in 1900..2100 }?.let { DetailLink(id, it) }
    } catch (_: DateTimeParseException) {
        null
    }
}
