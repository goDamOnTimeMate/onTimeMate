package com.godam.tm.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.TaskItem
import com.godam.tm.domain.checklistNameError
import com.godam.tm.domain.matchesCompletionFilter
import com.godam.tm.domain.timeLabel
import com.godam.tm.ui.ScheduleDateButton
import java.time.LocalDate

/** 모든 날짜를 볼 때 할 일을 기한 기준으로 묶는다. */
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TodoScreen(
    model: AppModel,
    day: LocalDate,
    selectDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    guideMove: (GuideStep, GuideStep) -> Unit = { _, _ -> },
    onCompletionTarget: (Boolean) -> Unit = {},
    onGuideInputDone: () -> Unit = {},
    onGuideSkip: () -> Unit = {},
    onGuideCheck: () -> Unit = {},
) {
    val rows by model.rows.collectAsState()
    val prefs by model.prefs.collectAsState()
    val today = model.today()
    var showPreparations by rememberSaveable { mutableStateOf(false) }
    var filterByDate by rememberSaveable { mutableStateOf(false) }
    var filterMinute by rememberSaveable { mutableStateOf<Int?>(null) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var formOpen by rememberSaveable { mutableStateOf(true) }
    var guideTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    val formState = rememberSaveableStateHolder()
    val guideStep = LocalGuideStep.current
    val guidingInput = guideStep == GuideStep.TODO_INPUT
    val tasks = model.tasks.filter {
        (!filterByDate || it.day == day && (filterMinute == null || filterMinute == it.dueMinute)) &&
            matchesCompletionFilter(it.completed, filter)
    }
    val openTasks = if (showPreparations) emptyList() else tasks.filterNot { it.completed }
    val completionTarget = openTasks.firstOrNull { it.id == guideTaskId } ?: openTasks.minByOrNull { it.day }
    val listState = rememberLazyListState()
    SideEffect { onCompletionTarget(completionTarget != null) }
    LaunchedEffect(guideStep, completionTarget?.id) {
        when (guideStep) {
            GuideStep.TODO_DATE -> {
                showPreparations = false
                filter = 0
                guideTaskId = null
                listState.scrollToItem(0)
            }
            GuideStep.TODO_ADD, GuideStep.TODO_INPUT -> listState.scrollToItem(1)
            GuideStep.TODO_CHECK -> if (completionTarget != null) {
                val index = if (filterByDate) 2 + tasks.indexOf(completionTarget) else 3
                listState.scrollToItem(index)
            }
            else -> Unit
        }
    }
    val guidedTaskId = completionTarget?.id.takeIf { guideStep == GuideStep.TODO_CHECK }

    Column(modifier.fillMaxSize()) {
        Box(Modifier.padding(horizontal = 16.dp)) { BrandHeader() }
        TabTitle("준비물 · 할 일")
        prefs.mascot?.let { kind ->
            MascotImage(kind, MascotPose.CHECK, Modifier.padding(start = 16.dp).size(56.dp))
        }
        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            state = listState,
            userScrollEnabled = guideStep == null || guidingInput,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(showPreparations, { showPreparations = true }, enabled = !guidingInput, label = { Text("준비물") })
                    FilterChip(!showPreparations, { showPreparations = false }, enabled = !guidingInput, label = { Text("할 일") })
                    if (showPreparations) {
                        ScheduleDateButton(day, dayLabel(day, today), enabled = !guidingInput, select = selectDay)
                    } else {
                        TaskDateTimeButton(day, filterMinute, today, !guidingInput, filtering = true, showValue = filterByDate,
                            buttonModifier = { open -> Modifier.guideAnchor(GuideStep.TODO_DATE, action = open) }) { date, minute ->
                            selectDay(date)
                            filterByDate = true
                            filterMinute = minute
                            guideMove(GuideStep.TODO_DATE, GuideStep.TODO_ADD)
                        }
                    }
                    if (!showPreparations && filterByDate) TextButton({
                        filterByDate = false
                        filterMinute = null
                    }, enabled = !guidingInput) { Text("모든 날짜") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("전체", "미완료", "완료").forEachIndexed { index, label ->
                        FilterChip(filter == index, { filter = index }, enabled = !guidingInput, label = { Text(label) })
                    }
                }
            }
            if (showPreparations) {
                preparationItems(model, rows, day, filter)
            } else {
                item {
                    val openForm = {
                        formOpen = true
                        guideMove(GuideStep.TODO_ADD, GuideStep.TODO_INPUT)
                    }
                    if (!formOpen || guideStep == GuideStep.TODO_ADD) {
                        OutlinedButton(openForm, Modifier.fillMaxWidth().guideAnchor(GuideStep.TODO_ADD, action = openForm)) {
                            Text("할 일 추가")
                        }
                    } else {
                        formState.SaveableStateProvider("task-input") {
                            AddTask(if (filterByDate) day else today, rows, !model.busy, collapse = { formOpen = false },
                                skipGuide = onGuideSkip.takeIf { guidingInput }) { name, date, scheduleId, minute, added ->
                                model.addTask(name, date, scheduleId, minute) { task ->
                                    if (filterByDate) {
                                        selectDay(date)
                                        if (filterMinute != null) filterMinute = minute
                                    }
                                    added()
                                    if (guidingInput) {
                                        guideTaskId = task.id
                                        onGuideInputDone()
                                    }
                                }
                            }
                        }
                    }
                }
                if (tasks.isEmpty()) item { EmptyNote("표시할 할 일이 없어요.") }
                val edit: (TaskItem) -> Unit = { editing = it.id }
                if (filterByDate) {
                    taskItems(tasks, rows, today, model, edit, guidedTaskId, onGuideCheck)
                } else {
                    val groups = tasks.grouped(today)
                    section("기한 지난 할 일", groups.overdue, rows, today, model, edit, guidedTaskId, onGuideCheck)
                    section("오늘", groups.today, rows, today, model, edit, guidedTaskId, onGuideCheck)
                    section("다가오는 할 일", groups.later, rows, today, model, edit, guidedTaskId, onGuideCheck)
                    if (groups.done.isNotEmpty() && filter == 0) item {
                        Row(Modifier.fillMaxWidth().clickable { showDone = !showDone }.padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("완료 ${groups.done.size}개", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Icon(if (showDone) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null)
                        }
                    }
                    if (showDone || filter == 2) taskItems(groups.done, rows, today, model, edit)
                }
            }
        }
    }
    val task = model.tasks.firstOrNull { it.id == editing }
    if (task != null) key(task.id) {
        EditTask(task, today, rows, !model.busy, { editing = null }) { name, date, scheduleId, minute ->
            model.editTask(task.id, name, date, scheduleId, minute) {
                if (filterByDate) {
                    selectDay(date)
                    if (filterMinute != null) filterMinute = minute
                }
                editing = null
            }
        }
    }
}

private fun LazyListScope.preparationItems(model: AppModel, rows: List<Schedule>, day: LocalDate, filter: Int) {
    if (model.preparationError) {
        item { InlineProblem("준비물 상태 확인 필요", "준비물 다시 읽기", model::retryPreparations) }
        return
    }
    val occurrences = rows.on(day)
    if (occurrences.isEmpty()) item { EmptyNote("이 날짜에 일정이 없어요.") }
    items(occurrences, key = { "prep-${it.schedule.id}" }) { occurrence ->
        val schedule = occurrence.schedule
        val items = model.preparations.forSchedule(schedule.id)
            .filter { matchesCompletionFilter(model.preparations.isChecked(it.id, day), filter) }
        Panel {
            Text(schedule.title, fontWeight = FontWeight.Bold)
            if (items.isEmpty()) EmptyNote("표시할 준비물이 없어요.")
            items.forEach { preparation ->
                val checked = model.preparations.isChecked(preparation.id, day)
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { model.togglePreparation(preparation, day) },
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked, { model.togglePreparation(preparation, day) })
                    Text(preparation.name)
                }
            }
        }
    }
}

private fun LazyListScope.section(title: String, tasks: List<TaskItem>, rows: List<Schedule>, today: LocalDate,
                                 model: AppModel, edit: (TaskItem) -> Unit, guidedTaskId: String?, onGuideCheck: () -> Unit) {
    if (tasks.isEmpty()) return
    item(key = "header-$title") {
        Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            color = if (title.startsWith("기한")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    }
    taskItems(tasks, rows, today, model, edit, guidedTaskId, onGuideCheck)
}

private fun LazyListScope.taskItems(tasks: List<TaskItem>, rows: List<Schedule>, today: LocalDate,
                                   model: AppModel, edit: (TaskItem) -> Unit, guidedTaskId: String? = null, onGuideCheck: () -> Unit = {}) {
    items(tasks, key = { it.id }) { task ->
        val toggle = {
            model.toggleTask(task)
            if (task.id == guidedTaskId) onGuideCheck()
        }
        TaskLine(task, today, rows.find { it.id == task.scheduleId }, toggle = toggle,
            checkboxModifier = if (task.id == guidedTaskId) Modifier.guideAnchor(GuideStep.TODO_CHECK, action = toggle) else Modifier) {
            IconButton({ edit(task) }, enabled = !model.busy) {
                Icon(Icons.Filled.Edit, contentDescription = "${task.name} 수정")
            }
            IconButton({ model.deleteTask(task) }, enabled = !model.busy) {
                Icon(Icons.Filled.Close, contentDescription = "${task.name} 삭제", tint = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTask(today: LocalDate, schedules: List<Schedule>, enabled: Boolean, collapse: () -> Unit, skipGuide: (() -> Unit)?,
                    add: (String, LocalDate, String?, Int?, () -> Unit) -> Unit) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var name by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable(today.toEpochDay()) { mutableLongStateOf(today.toEpochDay()) }
    var linkedId by rememberSaveable { mutableStateOf<String?>(null) }
    var minute by rememberSaveable { mutableStateOf<Int?>(null) }
    val date = LocalDate.ofEpochDay(day)
    val error = name.takeIf { it.isNotEmpty() }?.let { checklistNameError(it, "할 일") }
    val canSubmit = enabled && name.isNotBlank() && error == null &&
        (linkedId == null || schedules.any { it.id == linkedId })
    fun submit() {
        if (!canSubmit) return
        add(name, date, linkedId, minute) {
            name = ""
            linkedId = null
            minute = null
            focus.clearFocus()
            keyboard?.hide()
        }
    }
    Panel {
        if (skipGuide != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("할 일 사용법  3 / 4", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary)
                TextButton(skipGuide) { Text("건너뛰기") }
            }
            Text(GuideStep.TODO_INPUT.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            Text(GuideStep.TODO_INPUT.detail, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
            label = { Text("할 일 이름") }, isError = error != null, supportingText = error?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { submit() }))
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.Center) {
            TaskDateTimeButton(date, minute, today, enabled) { chosenDate, chosenMinute ->
                day = chosenDate.toEpochDay()
                minute = chosenMinute
            }
            Button(::submit, enabled = canSubmit) { Text("추가") }
        }
        TaskScheduleButton(schedules, date, linkedId, enabled) { linkedId = it }
        if (skipGuide == null && name.isBlank() && linkedId == null && date == today && minute == null) {
            TextButton(collapse, Modifier.align(Alignment.End)) { Text("입력 접기") }
        }
    }
}

@Composable
private fun EditTask(task: TaskItem, today: LocalDate, schedules: List<Schedule>, enabled: Boolean,
                     close: () -> Unit, save: (String, LocalDate, String?, Int?) -> Unit) {
    var name by rememberSaveable { mutableStateOf(task.name) }
    var day by rememberSaveable { mutableLongStateOf(task.day.toEpochDay()) }
    var linkedId by rememberSaveable(task.scheduleId) { mutableStateOf(task.scheduleId) }
    var minute by rememberSaveable { mutableStateOf(task.dueMinute) }
    val date = LocalDate.ofEpochDay(day)
    val error = checklistNameError(name, "할 일")
    val changed = name.trim() != task.name || date != task.day || linkedId != task.scheduleId || minute != task.dueMinute
    val canSave = enabled && error == null && changed && (linkedId == null || schedules.any { it.id == linkedId })
    AlertDialog(
        onDismissRequest = { if (enabled) close() },
        title = { Text("할 일 수정") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
                    label = { Text("할 일 이름") }, isError = error != null, supportingText = error?.let { { Text(it) } })
                TaskDateTimeButton(date, minute, today, enabled) { chosenDate, chosenMinute ->
                    day = chosenDate.toEpochDay()
                    minute = chosenMinute
                }
                TaskScheduleButton(schedules, date, linkedId, enabled) { linkedId = it }
            }
        },
        confirmButton = {
            TextButton({ save(name, date, linkedId, minute) }, enabled = canSave) {
                Text("저장")
            }
        },
        dismissButton = { TextButton(close, enabled = enabled) { Text("취소") } },
    )
}

@Composable
private fun TaskDateTimeButton(
    date: LocalDate, minute: Int?, today: LocalDate, enabled: Boolean,
    filtering: Boolean = false, showValue: Boolean = true,
    buttonModifier: @Composable (() -> Unit) -> Modifier = { Modifier },
    select: (LocalDate, Int?) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val launchPicker = { open = true }
    OutlinedButton(launchPicker, modifier = buttonModifier(launchPicker), enabled = enabled) {
        Column {
            Text("날짜 및 시간 선택")
            if (showValue) Text(listOfNotNull(dayLabel(date, today), minute?.let(::timeLabel)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall)
        }
    }
    if (open) {
        var chosenDay by rememberSaveable { mutableLongStateOf(date.toEpochDay()) }
        var chosenMinute by rememberSaveable { mutableStateOf(minute) }
        var editingTime by rememberSaveable { mutableStateOf(false) }
        val chosenDate = LocalDate.ofEpochDay(chosenDay)
        val initialTime = chosenMinute ?: 9 * 60
        var hourInput by rememberSaveable { mutableStateOf("") }
        var minuteInput by rememberSaveable { mutableStateOf("") }
        val hour = hourInput.toIntOrNull()?.takeIf { it in 0..23 }
        val timeMinute = minuteInput.toIntOrNull()?.takeIf { it in 0..59 }
        AlertDialog(
            onDismissRequest = { if (editingTime) editingTime = false else open = false },
            title = { Text(if (editingTime) "시간 선택" else "날짜 및 시간 선택") },
            text = {
                if (editingTime) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(hourInput, { if (it.length <= 2 && it.all(Char::isDigit)) hourInput = it },
                        Modifier.weight(1f), label = { Text("시 (0–23)") }, singleLine = true,
                        isError = hourInput.isNotEmpty() && hour == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(minuteInput, { if (it.length <= 2 && it.all(Char::isDigit)) minuteInput = it },
                        Modifier.weight(1f), label = { Text("분 (0–59)") }, singleLine = true,
                        isError = minuteInput.isNotEmpty() && timeMinute == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScheduleDateButton(chosenDate, "날짜 · ${fullDayLabel(chosenDate)}") { chosenDay = it.toEpochDay() }
                    OutlinedButton({
                        hourInput = (initialTime / 60).toString().padStart(2, '0')
                        minuteInput = (initialTime % 60).toString().padStart(2, '0')
                        editingTime = true
                    }) { Text(chosenMinute?.let { "시간 · ${timeLabel(it)}" } ?: "시간 선택 (선택 사항)") }
                    if (chosenMinute != null) TextButton({ chosenMinute = null }) {
                        Text(if (filtering) "모든 시간" else "시간 없음")
                    }
                }
            },
            confirmButton = {
                if (editingTime) TextButton({
                    if (hour != null && timeMinute != null) {
                        chosenMinute = hour * 60 + timeMinute
                        editingTime = false
                    }
                }, enabled = hour != null && timeMinute != null) { Text("시간 적용") }
                else TextButton({ select(chosenDate, chosenMinute); open = false }) { Text("적용") }
            },
            dismissButton = { TextButton({ if (editingTime) editingTime = false else open = false }) { Text("취소") } },
        )
    }
}

@Composable
private fun TaskScheduleButton(schedules: List<Schedule>, day: LocalDate, linkedId: String?, enabled: Boolean,
                               select: (String?) -> Unit) {
    val options = schedules.on(day)
    if (linkedId == null && options.isEmpty()) return
    val linked = schedules.find { it.id == linkedId }
    val label = when {
        linked != null -> "연결 일정 · ${linked.title}"
        linkedId != null -> "연결 일정을 다시 선택해 주세요"
        else -> "일정 연결 (선택)"
    }
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(text = { Text("연결하지 않음") }, onClick = { select(null); open = false })
            for (occurrence in options) {
                val schedule = occurrence.schedule
                DropdownMenuItem(
                    text = { Text("${timeLabel(occurrence.time.startMinute)} · ${schedule.title}") },
                    onClick = { select(schedule.id); open = false },
                )
            }
        }
    }
}
