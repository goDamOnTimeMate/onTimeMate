package com.godam.tm

import android.content.Intent
import java.time.LocalDate
import java.time.format.DateTimeParseException

internal data class DetailLink(val id: String, val date: LocalDate)

internal fun Intent.scheduleDetailLink(): DetailLink? {
    val id = getStringExtra("scheduleId") ?: return null
    val text = getStringExtra("day") ?: return null
    return try {
        DetailLink(id, LocalDate.parse(text))
    } catch (_: DateTimeParseException) {
        null
    }
}
