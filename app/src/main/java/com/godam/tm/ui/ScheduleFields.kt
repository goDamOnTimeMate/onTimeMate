package com.godam.tm.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.godam.tm.data.readPlan
import com.godam.tm.data.toJson
import com.godam.tm.domain.*
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

internal fun ScheduleDraft.toBundle() = Bundle().apply {
    putString("title", title)
    putLong("date", date.toEpochDay())
    putInt("start", startMinute)
    putInt("end", endMinute)
    putString("location", location)
    putInt("repeat", repeatMask)
    putString("plan", departure?.toJson()?.toString())
    putBoolean("alerts", alertEnabled)
}

internal fun Bundle.scheduleDraft() = ScheduleDraft(
    getString("title").orEmpty(), LocalDate.ofEpochDay(getLong("date")), getInt("start"), getInt("end"),
    getString("location").orEmpty(), getInt("repeat"), getString("plan")?.let { JSONObject(it).readPlan() },
    getBoolean("alerts"),
)

internal val DraftSaver = Saver<ScheduleDraft, Bundle>({ it.toBundle() }, { it.scheduleDraft() })

@Composable
internal fun ScheduleFields(draft: ScheduleDraft, enabled: Boolean, edit: (ScheduleDraft) -> Unit) {
    val context = LocalContext.current
    OutlinedTextField(draft.title, { edit(draft.copy(title = it)) }, Modifier.fillMaxWidth(),
        label = { Text("일정 이름") }, singleLine = true, enabled = enabled)
    OutlinedButton(onClick = {
        val date = draft.date
        DatePickerDialog(context, { _, year, month, day -> edit(draft.copy(date = LocalDate.of(year, month + 1, day))) },
            date.year, date.monthValue - 1, date.dayOfMonth).apply {
            val zone = ZoneId.systemDefault()
            datePicker.minDate = LocalDate.of(1900, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
            datePicker.maxDate = LocalDate.of(2100, 12, 31).atStartOfDay(zone).toInstant().toEpochMilli()
        }.show()
    }, enabled = enabled) { Text("날짜  ${draft.date}") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (start in listOf(true, false)) {
            val minute = if (start) draft.startMinute else draft.endMinute
            OutlinedButton(onClick = {
                TimePickerDialog(context, { _, h, m ->
                    val value = h * 60 + m
                    edit(if (start) draft.copy(startMinute = value) else draft.copy(endMinute = value))
                }, minute / 60, minute % 60, true).show()
            }, enabled = enabled) { Text("${if (start) "시작" else "종료"}  ${timeLabel(minute)}") }
        }
    }
    Text("반복 요일", style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("월", "화", "수", "목", "금", "토", "일").forEachIndexed { index, day ->
            val bit = 1 shl index
            FilterChip(draft.repeatMask and bit != 0, { edit(draft.copy(repeatMask = draft.repeatMask xor bit)) },
                { Text(day) }, enabled = enabled)
        }
    }
    OutlinedTextField(draft.location, { edit(draft.copy(location = it)) }, Modifier.fillMaxWidth(),
        label = { Text("장소 (선택)") }, singleLine = true, enabled = enabled)
    draft.error()?.takeIf { draft.title.isNotBlank() }?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}
