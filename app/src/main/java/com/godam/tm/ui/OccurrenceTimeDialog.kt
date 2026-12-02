package com.godam.tm.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.ScheduleTime
import com.godam.tm.domain.scheduleTimeError
import com.godam.tm.domain.timeLabel
import java.time.LocalDate

@Composable
internal fun OccurrenceTimeDialog(
    day: LocalDate,
    time: ScheduleTime,
    saving: Boolean,
    dismiss: () -> Unit,
    save: (ScheduleTime, (String?) -> Unit) -> Unit,
) {
    var start by rememberSaveable { mutableIntStateOf(time.startMinute) }
    var end by rememberSaveable { mutableIntStateOf(time.endMinute) }
    var saveError by rememberSaveable { mutableStateOf<String?>(null) }
    val timeError = scheduleTimeError(start, end)
    val changed = start != time.startMinute || end != time.endMinute

    AlertDialog(
        onDismissRequest = { if (!saving) dismiss() },
        title = { Text("이 회차 시간만 수정") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${day.year}년 ${day.monthValue}월 ${day.dayOfMonth}일")
                ScheduleTimeButton(start, "시작 ${timeLabel(start)}", !saving) { start = it; saveError = null }
                ScheduleTimeButton(end, "종료 ${timeLabel(end)}", !saving) { end = it; saveError = null }
                (timeError ?: saveError)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton({
                save(ScheduleTime(start, end)) { error ->
                    if (error == null) dismiss() else saveError = error
                }
            }, enabled = !saving && changed && timeError == null) {
                Text(if (saving) "저장 중…" else "저장")
            }
        },
        dismissButton = { TextButton(dismiss, enabled = !saving) { Text("취소") } },
    )
}
