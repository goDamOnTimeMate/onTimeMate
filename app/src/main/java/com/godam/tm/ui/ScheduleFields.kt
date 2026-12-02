package com.godam.tm.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.*

@Composable
internal fun ScheduleEditor(
    draft: ScheduleDraft,
    saving: Boolean,
    onEdit: (ScheduleDraft) -> Unit,
    onSave: () -> Unit,
    departureActions: @Composable () -> Unit = {},
) {
    ScheduleFields(draft, !saving, onEdit)
    departureActions()
    Button(onSave, enabled = !saving && draft.error() == null) {
        Text(if (saving) "저장 중" else "일정 저장")
    }
}

@Composable
private fun ScheduleFields(draft: ScheduleDraft, enabled: Boolean, edit: (ScheduleDraft) -> Unit) {
    OutlinedTextField(draft.title, { edit(draft.copy(title = it)) }, Modifier.fillMaxWidth(),
        label = { Text("일정 이름") }, singleLine = true, enabled = enabled)
    ScheduleDateButton(draft.date, "날짜  ${draft.date}", enabled) { edit(draft.copy(date = it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ScheduleTimeButton(draft.startMinute, "시작  ${timeLabel(draft.startMinute)}", enabled) {
            edit(draft.copy(startMinute = it))
        }
        ScheduleTimeButton(draft.endMinute, "종료  ${timeLabel(draft.endMinute)}", enabled) {
            edit(draft.copy(endMinute = it))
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
