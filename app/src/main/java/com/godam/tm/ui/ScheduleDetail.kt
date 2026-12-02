package com.godam.tm.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.repeatLabel
import com.godam.tm.domain.timeLabel
import java.time.LocalDate

@Composable
internal fun ScheduleDetail(
    schedule: Schedule?,
    occurrence: LocalDate,
    content: @Composable (Schedule, LocalDate) -> Unit = { _, _ -> },
) {
    if (schedule == null || !schedule.occursOn(occurrence)) {
        Text("해당 일정이 없습니다.")
        return
    }
    val time = schedule.timeOn(occurrence)
    Text(schedule.title, style = MaterialTheme.typography.headlineSmall)
    Text("${occurrence}   ${timeLabel(time.startMinute)} – ${timeLabel(time.endMinute)}")
    Text(repeatLabel(schedule.repeatMask))
    if (schedule.location.isNotBlank()) Text(schedule.location)
    content(schedule, occurrence)
}
