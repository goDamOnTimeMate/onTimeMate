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
internal fun TodoScreen(model: AppModel) {
    val rows by model.rows.collectAsState()
    val prefs by model.prefs.collectAsState()
    val today = model.today()
    val groups = model.tasks.grouped(today)
    var showDone by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
    // 제목은 다른 탭과 같은 여백을 쓰도록 목록 밖에 둔다.
    TabTitle("할 일") { Text("남은 ${groups.overdue.size + groups.today.size + groups.later.size}개",
        color = MaterialTheme.colorScheme.onSurfaceVariant) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        prefs.mascot?.let { kind ->
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MascotImage(kind, MascotPose.CHECK, Modifier.size(56.dp))
                    Text("챙길 일을 하나씩 확인해요.", Modifier.padding(start = 8.dp))
                }
            }
        }
        item { AddTask(today, !model.busy) { name, day -> model.addTask(name, day) } }
        if (model.tasks.isEmpty()) item { EmptyNote("과제나 챙길 일을 적어 두면 홈에서도 함께 보여 드려요.") }
        section("기한 지난 할 일", groups.overdue, rows, today, model)
        section("오늘", groups.today, rows, today, model)
        section("다가오는 할 일", groups.later, rows, today, model)
        if (groups.done.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth().clickable { showDone = !showDone }.padding(top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("완료 ${groups.done.size}개", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(if (showDone) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null)
                }
            }
            if (showDone) taskItems(groups.done, rows, today, model)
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
    var day by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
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
