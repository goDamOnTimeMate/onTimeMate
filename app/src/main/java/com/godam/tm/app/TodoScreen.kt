package com.godam.tm.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.TaskItem
import com.godam.tm.domain.matchesCompletionFilter
import com.godam.tm.domain.checklistNameError
import com.godam.tm.ui.ScheduleDateButton
import java.time.LocalDate

/** 할 일을 기한 기준으로 묶는다. 완료한 것은 맨 아래에 접어 둔다. */
internal data class TaskGroups(val overdue: List<TaskItem>, val today: List<TaskItem>, val later: List<TaskItem>, val done: List<TaskItem>)

internal fun List<TaskItem>.grouped(today: LocalDate): TaskGroups {
    val open = filter { !it.completed }.sortedBy { it.day }
    return TaskGroups(
        overdue = open.filter { it.day.isBefore(today) },
        today = open.filter { it.day == today },
        later = open.filter { it.day.isAfter(today) },
        done = filter { it.completed }.sortedByDescending { it.day },
    )
}

@Composable
internal fun TodoScreen(model: AppModel, day: LocalDate, selectDay: (LocalDate) -> Unit) {
    val rows by model.rows.collectAsState()
    val today = model.today()
    var showPreparations by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val tasks = model.tasks.filter { it.day == day && matchesCompletionFilter(it.completed, filter) }

    Column(Modifier.fillMaxSize()) {
    // 제목은 다른 탭과 같은 여백을 쓰도록 목록 밖에 둔다.
    TabTitle("준비물 · 할 일") { ScheduleDateButton(day, dayLabel(day, today), true, selectDay) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(showPreparations, { showPreparations = true }, label = { Text("준비물") })
                FilterChip(!showPreparations, { showPreparations = false }, label = { Text("할 일") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("전체", "미완료", "완료").forEachIndexed { index, label ->
                    FilterChip(filter == index, { filter = index }, label = { Text(label) })
                }
            }
        }
        if (showPreparations) {
            if (model.preparationError) item {
                Panel {
                    Text("준비물 상태 확인 필요")
                    TextButton(model::retryPreparations) { Text("준비물 다시 읽기") }
                }
            }
            val occurrences = rows.filter { it.occursOn(day) }
            if (occurrences.isEmpty()) item { EmptyNote("이 날짜에 일정이 없어요.") }
            if (!model.preparationError) occurrences.forEach { schedule ->
                item(key = "prep-${schedule.id}") {
                    val items = model.preparations.forSchedule(schedule.id)
                        .filter { matchesCompletionFilter(model.preparations.isChecked(it.id, day), filter) }
                    Panel {
                        Text(schedule.title, fontWeight = FontWeight.Bold)
                        if (items.isEmpty()) EmptyNote("표시할 준비물이 없어요.")
                        items.forEach { preparation ->
                            Row(Modifier.fillMaxWidth().clickable { model.togglePreparation(preparation, day) },
                                verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(model.preparations.isChecked(preparation.id, day), { model.togglePreparation(preparation, day) })
                                Text(preparation.name)
                            }
                        }
                    }
                }
            }
        } else {
            item { AddTask(day, !model.busy) { name, date -> model.addTask(name, date) } }
            if (tasks.isEmpty()) item { EmptyNote("표시할 할 일이 없어요.") }
            taskItems(tasks, rows, today, model)
        }
    }
    }
}

private fun LazyListScope.section(title: String, tasks: List<TaskItem>, rows: List<Schedule>, today: LocalDate, model: AppModel) {
    if (tasks.isEmpty()) return
    item(key = "header-$title") {
        Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            color = if (title.startsWith("기한")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    }
    taskItems(tasks, rows, today, model)
}

private fun LazyListScope.taskItems(tasks: List<TaskItem>, rows: List<Schedule>, today: LocalDate, model: AppModel) {
    items(tasks, key = { it.id }) { task ->
        TaskLine(task, today, rows.find { it.id == task.scheduleId }, toggle = { model.toggleTask(task) }) {
            IconButton({ model.deleteTask(task) }) {
                Icon(Icons.Filled.Close, contentDescription = "${task.name} 삭제", tint = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun AddTask(today: LocalDate, enabled: Boolean, add: (String, LocalDate) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable(today.toEpochDay()) { mutableLongStateOf(today.toEpochDay()) }
    val date = LocalDate.ofEpochDay(day)
    val error = name.takeIf { it.isNotEmpty() }?.let { checklistNameError(it, "할 일") }
    fun submit() {
        if (name.isBlank() || error != null) return
        add(name, date)
        name = ""
    }
    Panel {
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
            placeholder = { Text("예) 자료구조 과제 제출") }, isError = error != null,
            supportingText = error?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { submit() }))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("기한", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            ScheduleDateButton(date, dayLabel(date, today), enabled) { day = it.toEpochDay() }
            Spacer(Modifier.weight(1f))
            Button(::submit, enabled = enabled && name.isNotBlank() && error == null) { Text("추가") }
        }
    }
}
