package com.godam.tm.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.godam.tm.domain.*
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.format.DateTimeFormatter

@Composable
internal fun HomeScreen(model: AppModel, nav: Navigator) {
    val rows by model.rows.collectAsState()
    val now by produceState(model.clock.instant()) {
        while (true) { delay(30_000); value = model.clock.instant() }
    }
    val zone = model.clock.zone
    val today = now.atZone(zone).toLocalDate()
    val next = rows.upcoming(now, zone)
    val todayRows = rows.on(today)
    val openTasks = model.tasks.filter { !it.completed && !it.day.isAfter(today) }.sortedBy { it.day }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OfflineNotice("저장된 값 사용 중")
            BrandHeader()
        }
        item {
            if (!model.loaded) {
                if (model.busy) StateRows("일정을 불러오는 중")
                else InlineProblem("저장된 일정을 불러오지 못했어요.", "다시 불러오기", model::load)
            } else if (next == null) {
                Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        MateIllustration()
                        Text("다음 일정이 없어요", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("일정을 등록하면 권장 출발 시각을 계산해 드려요.", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Button({ nav.register(today) }, Modifier.fillMaxWidth()) { Text("＋ 일정 등록") }
                    }
                }
            } else NextCard(model, next, now, today) { nav.open(Page.Detail(next.schedule.id, next.day)) }
        }
        item {
            SectionHeader("오늘 일정", Modifier.padding(top = 12.dp)) {
                TextButton({ nav.select(Tab.CALENDAR) }) { Text("상세보기") }
            }
        }
        if (todayRows.isEmpty()) item { EmptyNote("오늘은 등록된 일정이 없어요.") }
        items(todayRows, key = { "today-" + it.schedule.id }) { occurrence ->
            val past = occurrence.arrival(zone) <= now
            TodayRow(occurrence, past) { nav.open(Page.Detail(occurrence.schedule.id, occurrence.day)) }
        }
        if (next != null) item {
            Button({ nav.register(today) }, Modifier.fillMaxWidth()) { Text("＋ 일정 빠른 등록") }
        }
        item {
            SectionHeader("할 일", Modifier.padding(top = 12.dp)) {
                TextButton({ nav.select(Tab.TODO) }) { Text("전체 보기") }
            }
        }
        if (openTasks.isEmpty()) item { EmptyNote("남은 할 일이 없어요.") }
        items(openTasks.take(5), key = { "task-" + it.id }) { task ->
            TaskLine(task, today, schedule = rows.find { it.id == task.scheduleId }, toggle = { model.toggleTask(task) })
        }
        if (openTasks.size > 5) item {
            Text("외 ${openTasks.size - 5}개", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

private val clockFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun NextCard(model: AppModel, next: Occurrence, now: Instant, today: java.time.LocalDate, open: () -> Unit) {
    val schedule = next.schedule
    val zone = model.clock.zone
    val plan = schedule.departure
    val leave = next.leaveAt(zone)
    val prepare = next.prepareAt(zone)
    val items = model.preparations.forSchedule(schedule.id)
    val summary = model.preparations.summary(schedule.id, next.day)
    var checklistOpen by rememberSaveable(schedule.id, next.day.toString()) { mutableStateOf(false) }
    val alerts by model.alerts.collectAsState()
    val departed = alerts.entries.any { it.scheduleId == schedule.id && it.day == next.day && it.phase == AlarmPhase.DEPARTED }

    val colors = MaterialTheme.colorScheme
    Panel(Modifier.clickable(onClick = open), color = colors.primaryContainer) {
        Text(schedule.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("${dayLabel(next.day, today)} ${timeLabel(schedule.startMinute)}", style = MaterialTheme.typography.bodyMedium)
        if (schedule.location.isNotBlank()) Text(schedule.location, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        if (prepare != null && leave != null && plan != null) {
            Surface(shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerLowest) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1.25f)) {
                        Text("권장 출발 시각", style = MaterialTheme.typography.labelMedium)
                        Text(clockFormat.format(prepare.atZone(zone)), style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold, color = colors.onPrimaryContainer)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (departed) "출발 완료 · 도착까지" else "출발까지", style = MaterialTheme.typography.labelMedium)
                        val target = if (departed) next.arrival(zone) else prepare
                        Text(if (!departed && !now.isBefore(target)) "지금 출발" else remainingLabel(now, target),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text("이동 시작 ${clockFormat.format(leave.atZone(zone))} · ${plan.route.mode.label} ${minutesLabel((plan.estimate.seconds + 59) / 60)}",
                Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
        } else Text("이동 시간을 입력하면 권장 출발 시각을 볼 수 있어요.", style = MaterialTheme.typography.bodySmall)
        if (model.preparationError) {
            InlineProblem("준비물을 불러오지 못했어요.", "다시 불러오기", model::retryPreparations)
        } else {
            Box {
                Surface(onClick = { checklistOpen = true }, shape = MaterialTheme.shapes.small, color = colors.surfaceContainerLowest) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("준비물 체크", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Text(summary.percent?.let { "${summary.total}개 중 ${summary.completed}개 · 준비도 ${it}%" } ?: summary.label,
                            style = MaterialTheme.typography.labelMedium)
                        Icon(Icons.Filled.KeyboardArrowDown, null)
                    }
                }
                DropdownMenu(expanded = checklistOpen, onDismissRequest = { checklistOpen = false }) {
                    Text("준비물 확인", Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.Bold)
                    if (items.isEmpty()) Text(summary.label, Modifier.padding(16.dp))
                    items.forEach { item ->
                        DropdownMenuItem(text = { Text(item.name) }, leadingIcon = {
                            Checkbox(model.preparations.isChecked(item.id, next.day), null)
                        }, onClick = { model.togglePreparation(item, next.day) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayRow(occurrence: Occurrence, past: Boolean, open: () -> Unit) {
    val schedule = occurrence.schedule
    val faded = if (past) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Surface(Modifier.fillMaxWidth().clickable(onClick = open), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(timeLabel(schedule.startMinute), fontWeight = FontWeight.Bold,
                color = if (past) faded else MaterialTheme.colorScheme.primary, modifier = Modifier.width(56.dp))
            Column(Modifier.weight(1f)) {
                Text(schedule.title, color = faded, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                if (schedule.location.isNotBlank()) {
                    Text(schedule.location, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (past) Text("지남", style = MaterialTheme.typography.labelSmall, color = faded)
        }
    }
}

/** 홈과 할 일 탭이 같은 모양의 줄을 쓴다. */
@Composable
internal fun TaskLine(task: TaskItem, today: java.time.LocalDate, schedule: Schedule?, toggle: () -> Unit,
                      trailing: @Composable () -> Unit = {}) {
    Surface(Modifier.fillMaxWidth().clickable(onClick = toggle), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(task.completed, { toggle() })
            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                Text(task.name, color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                val overdue = !task.completed && task.day.isBefore(today)
                val meta = listOfNotNull(dayLabel(task.day, today), schedule?.title).joinToString(" · ")
                Text(if (overdue) "$meta · 기한 지남" else meta, style = MaterialTheme.typography.bodySmall,
                    color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            trailing()
        }
    }
}
