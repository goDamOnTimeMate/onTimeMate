package com.godam.tm.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.*
import com.godam.tm.ui.OccurrenceTimeDialog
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
    val recurring = schedule != null && schedule.repeatMask != 0
    var choosingEditScope by rememberSaveable { mutableStateOf(false) }
    var editingOccurrenceTime by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var choosingColor by rememberSaveable { mutableStateOf(false) }
    var addingColor by rememberSaveable { mutableStateOf(false) }
    fun editSchedule() = nav.open(Page.Edit(id, day))
    fun edit() {
        if (recurring) choosingEditScope = true else editSchedule()
    }

    Column(Modifier.fillMaxSize()) {
        PageBar(if (page.fromNotification) "출발 확인" else "일정 상세", nav.back) {
            if (schedule != null) {
                IconButton(::edit) { Icon(Icons.Filled.Edit, contentDescription = "수정") }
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
        val occurrence = Occurrence(schedule, day)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OfflineNotice("저장된 일정 표시 중")
            Column {
                Text(schedule.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("${fullDayLabel(day)} · ${timeLabel(occurrence.time.startMinute)}까지 도착", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(repeatLabel(schedule.repeatMask), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (recurring) Text(
                    "${schedule.firstEligibleDay} ~ ${schedule.repeatEnd?.toString() ?: "종료일 없음"}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (schedule.location.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Filled.Place, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(schedule.location)
                    }
                }
            }
            val colors = MaterialTheme.colorScheme
            OutlinedButton({ choosingColor = true }, Modifier.fillMaxWidth(), enabled = !model.busy) {
                Box(Modifier.size(12.dp).background(
                    schedule.color.accent(colors.surface.luminance() < .3f, colors.primary), CircleShape))
                Spacer(Modifier.width(8.dp))
                Text("일정 색상 · ${schedule.color.label}")
            }
            DepartureTimeline(occurrence, model.clock.zone, ::editSchedule)
            AlarmStatus(model, schedule, day, nav)
            Checklist(model, schedule, day, ::editSchedule)
            OutlinedButton(::edit, Modifier.fillMaxWidth()) { Text("제목·이동 수단·시간 수정") }
        }
    }

    if (choosingEditScope && recurring) {
        AlertDialog(
            onDismissRequest = { choosingEditScope = false },
            title = { Text("수정할 범위를 선택하세요") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({
                        choosingEditScope = false
                        editingOccurrenceTime = true
                    }, Modifier.fillMaxWidth()) { Text("이 회차 시간만 수정") }
                    OutlinedButton({
                        choosingEditScope = false
                        editSchedule()
                    }, Modifier.fillMaxWidth()) { Text("반복 일정 전체 수정") }
                }
            },
            confirmButton = { TextButton({ choosingEditScope = false }) { Text("취소") } },
        )
    }

    if (editingOccurrenceTime && schedule != null && recurring) {
        OccurrenceTimeDialog(day, schedule.timeOn(day), model.busy, dismiss = { editingOccurrenceTime = false }) { time, onResult ->
            model.saveOccurrenceTime(id, day, time, onResult)
        }
    }

    if (choosingColor && !addingColor && schedule != null) {
        val colors = MaterialTheme.colorScheme
        val customColors = rows.mapNotNull { it.color as? ScheduleColor.Custom }.distinct()
        AlertDialog(
            onDismissRequest = { choosingColor = false },
            title = { Text("일정 색상") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    if (schedule.repeatMask != 0) Text("이 반복 일정의 모든 날짜에 적용돼요.")
                    (ScheduleColor.entries + customColors).forEach { option ->
                        val selected = option == schedule.color
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected, role = Role.RadioButton) {
                                choosingColor = false
                                if (!selected) model.setScheduleColor(id, option)
                            }.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(16.dp).background(
                                option.accent(colors.surfaceContainerHigh.luminance() < .3f, colors.primary), CircleShape))
                            Text(option.label, Modifier.weight(1f).padding(start = 12.dp))
                            RadioButton(selected, onClick = null)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton({ addingColor = true }) {
                    Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                    Text("색상 추가")
                }
            },
            dismissButton = { TextButton({ choosingColor = false }) { Text("닫기") } },
        )
    }
    if (choosingColor && addingColor && schedule != null) {
        CustomScheduleColorDialog(schedule.color as? ScheduleColor.Custom, dismiss = { addingColor = false }) { color ->
            addingColor = false
            choosingColor = false
            if (color != schedule.color) model.setScheduleColor(id, color)
        }
    }

    if (confirmDelete && schedule != null) {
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
        entry?.phase == AlarmPhase.DELIVERED -> "지금 준비 알림이 와 있어요." to MaterialTheme.colorScheme.primary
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
    Panel {
        SectionHeader("준비물") {
            if (!model.preparationError) summary.percent?.let { Text("$it%", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
        }
        if (model.preparationError) {
            Text("준비물 상태 확인 필요")
            TextButton(model::retryPreparations) { Text("준비물 다시 읽기") }
            return@Panel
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
