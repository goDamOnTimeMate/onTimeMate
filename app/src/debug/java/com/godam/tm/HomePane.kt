package com.godam.tm

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import com.godam.tm.domain.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun HomePane(model: SkeletonModel, open: (String) -> Unit, calculate: (String) -> Unit) {
    Text("오늘의 다음 일정", style = MaterialTheme.typography.titleLarge)
    val clock = model.app.clock
    val row = nextTodaySchedule(model.rows, clock.instant(), clock.zone)
    if (row == null) { Text("오늘 남은 일정이 없습니다."); return }
    Text(row.title)
    row.departure?.let {
        val time = departureAt(model.day, row.startMinute, clock.zone, it).atZone(clock.zone)
        Text("권장 출발 ${time.format(DateTimeFormatter.ofPattern("HH:mm"))}")
    }
    ChecklistPane(model, row, model.day)
    Button({ open(row.id) }) { Text("일정 상세") }
    TextButton({ calculate(row.id) }) { Text("이동·출발 설정") }
}

@Composable
internal fun ChecklistPane(model: SkeletonModel, row: Schedule, date: LocalDate) {
    if (model.preparationError) {
        Text("준비물 상태 확인 필요")
        TextButton({ model.simulatePreparationFailure(false) }) { Text("준비물 다시 읽기") }
        return
    }
    val summary = model.items.summary(row.id, date)
    Text(summary.percent?.let { "준비도 ${it}%" } ?: summary.label)
    model.items.forSchedule(row.id).forEach { item ->
        TextButton({ model.check(item, date) }) {
            Text((if (model.items.isChecked(item.id, date)) "완료 · " else "미확인 · ") + item.name)
        }
    }
}

