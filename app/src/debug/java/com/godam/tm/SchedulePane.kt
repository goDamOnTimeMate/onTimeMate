package com.godam.tm

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import com.godam.tm.domain.*
import java.time.LocalDate

@Composable
internal fun CalendarPane(rows: List<Schedule>, date: LocalDate, changeDay: (LocalDate) -> Unit, open: (String) -> Unit) {
    Text("캘린더 · $date", style = MaterialTheme.typography.titleLarge)
    androidx.compose.foundation.layout.Row {
        TextButton({ changeDay(date.minusMonths(1)) }, enabled = date.year > 1900 || date.monthValue > 1) { Text("이전 달") }
        TextButton({ changeDay(date.plusMonths(1)) }, enabled = date.year < 2100 || date.monthValue < 12) { Text("다음 달") }
    }
    TextButton({ changeDay(date.minusDays(1)) }) { Text("이전 날짜") }
    TextButton({ changeDay(date.plusDays(1)) }) { Text("다음 날짜") }
    val events = rows.filter { it.occursOn(date) }
    if (events.isEmpty()) Text("선택한 날짜에 일정이 없습니다.")
    events.forEach { row -> OutlinedButton({ open(row.id) }) { Text("${timeLabel(row.startMinute)}  ${row.title}") } }
}

@Composable
internal fun EditorPane(title: String, edit: (String) -> Unit, preset: () -> Unit, calculate: () -> Unit, saving: Boolean, save: () -> Unit) {
    Text("일정 편집", style = MaterialTheme.typography.titleLarge)
    OutlinedTextField(title, edit, label = { Text("일정 이름") }, singleLine = true, enabled = !saving)
    TextButton(preset, enabled = !saving) { Text("자주 쓰는 항목") }
    TextButton(calculate, enabled = !saving) { Text("출발 시각 계산") }
    Button(save, enabled = !saving && title.trim().length in 1..100) { Text(if (saving) "저장 중" else "일정 저장") }
}

