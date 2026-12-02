package com.godam.tm

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Row
import com.godam.tm.domain.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun HomePane(model: SkeletonModel, open: (String) -> Unit, calculate: (String) -> Unit, create: () -> Unit) {
    Text("오늘의 다음 일정", style = MaterialTheme.typography.titleLarge)
    val clock = model.app.clock
    val row = nextTodaySchedule(model.rows, clock.instant(), clock.zone)
    if (row == null) {
        Text("오늘 남은 일정이 없습니다.")
        OutlinedButton(create) { Text("일정 추가") }
        return
    }
    Text(row.title)
    row.departure?.let {
        val time = departureAt(model.day, row.timeOn(model.day).startMinute, clock.zone, it).atZone(clock.zone)
        Text("권장 출발 ${time.format(DateTimeFormatter.ofPattern("HH:mm"))}")
        val seconds = java.time.Duration.between(clock.instant(), time.toInstant()).seconds
        Text(if (seconds > 0) "출발까지 ${(seconds + 59) / 60}분" else "지금 출발")
    }
    ChecklistPane(model, row, model.day)
    Button({ open(row.id) }) { Text("일정 상세") }
    TextButton({ calculate(row.id) }) { Text("이동·출발 설정") }
    model.rows.filter { it.id != row.id && it.occursOn(model.day) }.forEach {
        TextButton({ open(it.id) }) { Text("${timeLabel(it.timeOn(model.day).startMinute)}  ${it.title}") }
    }
}

internal enum class ChecklistFilter(val label: String) {
    ALL("전체"), OPEN("미완료만"), DONE("완료만");
    fun includes(done: Boolean) = this == ALL || (this == DONE) == done
}

@Composable
internal fun ChecklistsScreen(model: SkeletonModel, date: LocalDate) {
    var showTasks by rememberSaveable { mutableStateOf(true) }
    var filter by rememberSaveable { mutableStateOf(ChecklistFilter.ALL) }
    Text("준비물 · 할 일 · $date", style = MaterialTheme.typography.titleLarge)
    Row {
        FilterChip(!showTasks, { showTasks = false }, { Text("준비물 목록") })
        FilterChip(showTasks, { showTasks = true }, { Text("할 일 목록") })
    }
    Row {
        ChecklistFilter.entries.forEach { choice ->
            FilterChip(filter == choice, { filter = choice }, { Text(choice.label) })
        }
    }
    if (showTasks) {
        val rows = model.tasks.filter { it.day == date && filter.includes(it.completed) }
        if (rows.isEmpty()) Text("표시할 할 일이 없습니다.")
        rows.forEach { task ->
            TextButton({ model.toggle(task) }) { Text((if (task.completed) "완료 · " else "할 일 · ") + task.name) }
        }
    } else {
        val rows = model.rows.filter { it.occursOn(date) }
        if (rows.isEmpty()) Text("이 날짜에 일정이 없습니다.")
        rows.forEach { Text(it.title); ChecklistPane(model, it, date, filter) }
    }
}

@Composable
internal fun ChecklistPane(model: SkeletonModel, row: Schedule, date: LocalDate, filter: ChecklistFilter = ChecklistFilter.ALL) {
    if (model.preparationError) {
        Text("준비물 상태 확인 필요")
        TextButton({ model.simulatePreparationFailure(false) }) { Text("준비물 다시 읽기") }
        return
    }
    val summary = model.items.summary(row.id, date)
    Text(summary.percent?.let { "준비도 ${it}%" } ?: summary.label)
    model.items.forSchedule(row.id).filter { filter.includes(model.items.isChecked(it.id, date)) }.forEach { item ->
        TextButton({ model.check(item, date) }) {
            Text((if (model.items.isChecked(item.id, date)) "완료 · " else "미확인 · ") + item.name)
        }
    }
}

