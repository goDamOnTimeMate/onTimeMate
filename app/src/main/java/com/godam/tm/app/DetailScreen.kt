package com.godam.tm.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun DetailScreen(model: AppModel, nav: Navigator, page: Page.Detail) {
    val (id, day) = page
    val rows by model.rows.collectAsState()
    val schedule = rows.find { it.id == id }?.takeIf { it.occursOn(day) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        PageBar(if (page.fromNotification) "출발 확인" else "일정 상세", nav.back) {
            if (schedule != null) {
                IconButton({ nav.open(Page.Edit(id, day)) }) { Icon(Icons.Filled.Edit, contentDescription = "수정") }
                IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "삭제") }
            }
        }
        if (schedule == null) {
            Column(Modifier.padding(20.dp)) {
                if (model.loaded) EmptyNote("삭제되었거나 이 날에는 없는 일정이에요.")
                else if (model.busy) StateRows("일정을 불러오는 중")
                else InlineProblem("일정을 불러오지 못했어요.", "다시 불러오기", model::load)
                TextButton(nav.back) { Text("돌아가기") }
            }
            return
        }
        if (page.fromNotification) {
            ConfirmationScreen(model, schedule, day, nav)
        } else Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OfflineNotice("저장된 일정 표시 중")
            Column {
                Text(schedule.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("${fullDayLabel(day)} · ${timeLabel(schedule.startMinute)}까지 도착", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(repeatLabel(schedule.repeatMask), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (schedule.location.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Filled.Place, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(schedule.location)
                    }
                }
            }
            DepartureTimeline(Occurrence(schedule, day), model.clock.zone) { nav.open(Page.Edit(id, day)) }
            AlarmStatus(model, schedule, day, nav)
            Checklist(model, schedule, day) { nav.open(Page.Edit(id, day)) }
            OutlinedButton({ nav.open(Page.Edit(id, day)) }, Modifier.fillMaxWidth()) { Text("제목·이동 수단·시간 수정") }
        }
    }

    if (confirmDelete && schedule != null) {
        val recurring = schedule.repeatMask != 0
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text(if (recurring) "어떤 일정을 삭제할까요?" else "일정을 삭제할까요?") },
            text = {
                if (recurring) {
                    TextButton({
                        confirmDelete = false
                        model.excludeOccurrence(id, day) { nav.close(page) }
                    }, enabled = !model.busy) { Text("이 날짜만 제외") }
                } else Text("삭제하면 되돌릴 수 없어요.")
            },
            confirmButton = { TextButton({ confirmDelete = false; model.deleteSchedule(id) { nav.close(page) } }, enabled = !model.busy) {
                Text(if (recurring) "반복 일정 전체 삭제" else "삭제", color = MaterialTheme.colorScheme.error)
            } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("취소") } })
    }
}

@Composable
internal fun ConfirmationScreen(model: AppModel, schedule: Schedule, day: LocalDate, nav: Navigator,
                                loading: Boolean = !model.loaded && model.busy) {
    val alerts by model.alerts.collectAsState()
    val entry = alerts.entries.find { it.scheduleId == schedule.id && it.day == day }
    val occurrence = Occurrence(schedule, day)
    val plan = schedule.departure
    val denied = plan != null && schedule.alertEnabled && !alerts.access.allowed
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OfflineNotice("저장된 일정 표시 중")
            Text(schedule.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(fullDayLabel(day) + " · " + timeLabel(schedule.startMinute))
            if (schedule.location.isNotBlank()) Text(schedule.location, style = MaterialTheme.typography.bodyMedium)
            if (loading) {
                StateRows("출발 시각 확인 중", 2)
                SectionHeader("준비물 체크리스트")
                StateRows("준비물 확인 중")
                return@Column
            }
            if (denied) Surface(shape = MaterialTheme.shapes.small, color = colors.errorContainer) {
                Text("알림 권한이 꺼져 있어요. 출발 알림을 표시하지 못했어요.",
                    Modifier.fillMaxWidth().padding(12.dp), color = colors.onErrorContainer)
            }
            Panel(color = colors.primaryContainer) {
                Row(Modifier.fillMaxWidth()) {
                    Text("권장 출발 시각", Modifier.weight(1f))
                    Text(occurrence.prepareAt(model.clock.zone)?.atZone(model.clock.zone)?.let(hhmm::format) ?: "미설정",
                        fontWeight = FontWeight.Bold)
                }
                plan?.let {
                    Row(Modifier.fillMaxWidth()) {
                        Text("예상 이동", Modifier.weight(1f))
                        Text(minutesLabel((it.estimate.seconds + 59) / 60))
                    }
                }
                if (!model.preparationError) Text(model.preparations.summary(schedule.id, day).label, fontWeight = FontWeight.SemiBold)
            }
            Checklist(model, schedule, day) { nav.open(Page.Edit(schedule.id, day)) }
        }
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (loading) {
                Button({}, Modifier.fillMaxWidth(), enabled = false) { Text("지금 출발했어요") }
            } else if (denied) {
                Button({ nav.open(Page.Permissions) }, Modifier.fillMaxWidth()) { Text("알림 설정 열기") }
                OutlinedButton({ nav.select(Tab.HOME) }, Modifier.fillMaxWidth()) { Text("홈에서 시간 확인") }
            } else {
                Button({ model.complete(schedule.id, day) }, Modifier.fillMaxWidth(),
                    enabled = !model.busy && plan != null && entry?.phase != AlarmPhase.DEPARTED) {
                    Text(if (entry?.phase == AlarmPhase.DEPARTED) "출발 완료" else "지금 출발했어요")
                }
                OutlinedButton({ model.snooze(schedule.id, day) }, Modifier.fillMaxWidth(),
                    enabled = !model.busy && plan != null && schedule.alertEnabled && entry?.phase != AlarmPhase.DEPARTED) {
                    Text("5분 후 알림")
                }
            }
        }
    }
}

/** 준비 시작 → 출발 → 도착을 세로 타임라인으로 보여 준다. */
@Composable
private fun DepartureTimeline(occurrence: Occurrence, zone: ZoneId, edit: () -> Unit) {
    val plan = occurrence.schedule.departure
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        SectionHeader("출발 계획")
        Spacer(Modifier.height(8.dp))
        if (plan == null) {
            Text("이동 시간을 넣으면 언제 준비하고 출발해야 하는지 계산해 드려요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(edit) { Text("이동 시간 넣기") }
            return@Panel
        }
        val travel = (plan.estimate.seconds + 59) / 60
        TimelineStep(occurrence.prepareAt(zone), zone, "준비 시작", "준비 ${plan.preparationMinutes}분", highlight = false)
        TimelineStep(occurrence.leaveAt(zone), zone, "출발", "${plan.route.mode.label}로 ${minutesLabel(travel)}" +
            plan.route.origin.text.takeIf { it.isNotBlank() }?.let { " · ${it}에서" }.orEmpty(), highlight = true)
        TimelineStep(occurrence.arrival(zone), zone, "도착", occurrence.schedule.location.ifBlank { occurrence.schedule.title },
            highlight = false, last = true)
    }
}

@Composable
private fun TimelineStep(at: Instant?, zone: ZoneId, title: String, detail: String, highlight: Boolean, last: Boolean = false) {
    val color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Row(Modifier.height(IntrinsicSize.Min)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(20.dp)) {
            Box(Modifier.padding(top = 4.dp).size(12.dp).background(color, CircleShape))
            if (!last) Box(Modifier.width(2.dp).weight(1f).background(MaterialTheme.colorScheme.outlineVariant))
        }
        Spacer(Modifier.width(10.dp))
        Text(at?.atZone(zone)?.let(hhmm::format) ?: "--:--", fontWeight = FontWeight.Bold, color = color,
            modifier = Modifier.width(52.dp))
        Column(Modifier.padding(bottom = if (last) 0.dp else 14.dp)) {
            Text(title, fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AlarmStatus(model: AppModel, schedule: Schedule, day: LocalDate, nav: Navigator) {
    val alerts by model.alerts.collectAsState()
    val entry = alerts.entries.find { it.scheduleId == schedule.id && it.day == day }
    val zone = model.clock.zone
    val (text, tint) = when {
        schedule.departure == null -> "이동 시간이 없어서 알림이 울리지 않아요." to MaterialTheme.colorScheme.onSurfaceVariant
        !schedule.alertEnabled -> "이 일정은 알림을 껐어요." to MaterialTheme.colorScheme.onSurfaceVariant
        !alerts.access.allowed -> "알림 권한이 꺼져 있어서 울리지 않아요." to MaterialTheme.colorScheme.error
        entry?.phase == AlarmPhase.DEPARTED -> "출발 완료로 기록했어요." to MaterialTheme.colorScheme.tertiary
        entry?.phase == AlarmPhase.MISSED -> "알림 시각이 지났어요." to MaterialTheme.colorScheme.onSurfaceVariant
        entry?.phase == AlarmPhase.DELIVERED -> "지금 출발 알림이 와 있어요." to MaterialTheme.colorScheme.primary
        entry != null && entry.snoozed -> "${hhmm.format(entry.trigger.atZone(zone))}에 다시 알려 드려요." to MaterialTheme.colorScheme.primary
        entry != null -> "${hhmm.format(entry.trigger.atZone(zone))}에 준비 알림이 울려요." to MaterialTheme.colorScheme.primary
        else -> "이 날짜의 알림은 아직 예약 전이에요. 앞 회차가 끝나면 예약돼요." to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = MaterialTheme.shapes.medium, color = if (tint == MaterialTheme.colorScheme.error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Notifications, null, tint = tint)
            Spacer(Modifier.width(10.dp))
            Text(text, Modifier.weight(1f), color = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint)
            if (schedule.departure != null && !alerts.access.allowed) TextButton({ nav.open(Page.Permissions) }) { Text("알림 설정 열기") }
        }
    }
    if (entry?.phase == AlarmPhase.DELIVERED || (entry?.phase == AlarmPhase.WAITING && entry.snoozed)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ model.complete(schedule.id, day) }, Modifier.fillMaxWidth()) { Text("지금 출발했어요") }
            OutlinedButton({ model.snooze(schedule.id, day) }, Modifier.fillMaxWidth()) { Text("5분 후 알림") }
        }
    }
}

@Composable
private fun Checklist(model: AppModel, schedule: Schedule, day: LocalDate, edit: () -> Unit) {
    val items = model.preparations.forSchedule(schedule.id)
    val summary = model.preparations.summary(schedule.id, day)
    if (model.preparationError) {
        InlineProblem("준비물을 불러오지 못했어요. 출발 시각과 알림은 유지돼요.", "다시 불러오기", model::retryPreparations)
        return
    }
    Panel {
        SectionHeader("준비물") {
            summary.percent?.let { Text("$it%", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
        }
        if (items.isEmpty()) {
            EmptyNote("챙길 물건이 없어요.")
            TextButton(edit) { Text("준비물 추가") }
        }
        items.forEach { item ->
            Row(Modifier.fillMaxWidth().clickable { model.togglePreparation(item, day) }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(model.preparations.isChecked(item.id, day), { model.togglePreparation(item, day) })
                Text(item.name)
            }
        }
        if (schedule.repeatMask != 0 && items.isNotEmpty()) {
            Text("체크는 이 날짜에만 적용돼요.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
