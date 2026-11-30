package com.godam.tm.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
    val prefs by model.prefs.collectAsState()
    LaunchedEffect(model.welcomeMascot) {
        if (model.welcomeMascot) {
            delay(5_000)
            model.finishMascotWelcome()
        }
    }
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
            Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
                Text("onTimeMate", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                Text(fullDayLabel(today), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            prefs.mascot?.takeIf { model.welcomeMascot || next == null }?.let { kind ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MascotImage(kind, if (model.welcomeMascot) MascotPose.WAVE else MascotPose.IDLE, Modifier.size(64.dp))
                    if (model.welcomeMascot) Text("${kind.title}와 함께 시작해요!", Modifier.padding(start = 8.dp))
                }
            }
            if (!model.loaded) {
                Panel { if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth()) else TextButton(model::load) { Text("다시 불러오기") } }
            } else if (next == null) {
                Panel {
                    Text("다가오는 일정이 없어요", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("수업이나 약속을 등록하면 출발할 시간을 알려 드릴게요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Button({ nav.register(today) }) { Text("일정 등록하기") }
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
    val prefs by model.prefs.collectAsState()
    val departed = alerts.entries.any { it.scheduleId == schedule.id && it.day == next.day && it.phase == AlarmPhase.DEPARTED }

    Panel(Modifier.clickable(onClick = open)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(4.dp).height(22.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(8.dp))
                    Text(schedule.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                Text("${dayLabel(next.day, today)} ${timeLabel(schedule.startMinute)} 도착", style = MaterialTheme.typography.bodyLarge)
                if (schedule.location.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Place, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(schedule.location, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 12.dp)) {
                val target = leave ?: next.arrival(zone)
                val late = leave != null && leave <= now
                if (departed) {
                    // 이미 "지금 출발했어요"를 눌렀다면 남은 시간 대신 도착 시각까지 남은 시간을 차분하게 보여 준다.
                    Text("출발 완료", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                    Text("도착까지 ${remainingLabel(now, next.arrival(zone))}", fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary, maxLines = 1)
                } else {
                    Text(if (leave != null) "출발까지" else "도착까지", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (late) "지금!" else remainingLabel(now, target), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                        color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, maxLines = 1)
                }
            }
        }
        // 출발·준비 시각은 오른쪽 숫자에 밀려 줄바꿈되지 않도록 카드 전체 폭을 쓴다.
        if (plan != null && leave != null && prepare != null) {
            Spacer(Modifier.height(10.dp))
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text("${clockFormat.format(leave.atZone(zone))} 출발 · ${clockFormat.format(prepare.atZone(zone))}부터 준비",
                        fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("${plan.route.mode.label} ${minutesLabel((plan.estimate.seconds + 59) / 60)} · 준비 ${plan.preparationMinutes}분",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
        if (plan == null) {
            Spacer(Modifier.height(8.dp))
            Text("이동 시간을 넣으면 출발 알림을 받을 수 있어요.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
        prefs.mascot?.takeUnless { model.welcomeMascot }?.let { kind ->
            val pose = when {
                summary.percent == 100 -> MascotPose.HAPPY
                checklistOpen -> MascotPose.CHECK
                else -> MascotPose.IDLE
            }
            MascotImage(kind, pose, Modifier.size(56.dp))
        }
        Row(Modifier.fillMaxWidth().clickable { checklistOpen = !checklistOpen }.padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("준비물 체크", fontWeight = FontWeight.SemiBold)
            Icon(if (checklistOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null)
            if ((summary.remaining ?: 0) > 0) {
                Text("!", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            }
            Spacer(Modifier.weight(1f))
            Text(summary.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedVisibility(checklistOpen) {
            Column {
                if (items.isEmpty()) EmptyNote("일정 수정에서 챙길 물건을 추가해 보세요.")
                items.forEach { item ->
                    Row(Modifier.fillMaxWidth().clickable { model.togglePreparation(item, next.day) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(model.preparations.isChecked(item.id, next.day), { model.togglePreparation(item, next.day) })
                        Text(item.name)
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
