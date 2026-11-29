package com.godam.tm

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.AlarmPhase
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.departureAt
import com.godam.tm.domain.timeLabel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun SettingsPane(model: SkeletonModel, permission: () -> Unit, notification: (String, LocalDate) -> Unit, draft: () -> Unit) {
    val state by model.app.alerts.state.collectAsState()
    Text("마이·설정", style = MaterialTheme.typography.titleLarge)
    Text("알림 권한", style = MaterialTheme.typography.titleMedium)
    Text(if (state.access.allowed) "모의 알림 허용" else "모의 알림 거절")
    RealAlarmTestButton()
    state.error?.let { Text(it); TextButton(model::restoreAlerts) { Text("알림 다시 확인") } }
    OutlinedButton(permission) { Text("권한 설정") }
    TextButton({ model.simulatePreparationFailure(!model.preparationError) }) {
        Text(if (model.preparationError) "준비물 조회 복구" else "준비물 조회 실패 재현")
    }
    val waiting = state.entries.filter { it.phase == AlarmPhase.WAITING && state.access.allowed }
    if (waiting.isEmpty()) Text("예약된 모의 알림이 없습니다.")
    waiting.forEach { alarm ->
        OutlinedButton({ notification(alarm.scheduleId, alarm.day) }) { Text("모의 알림 열기 · ${alarm.day}") }
    }
    TextButton(draft) { Text("건의 임시저장") }
}

@Composable
internal fun DepartureConfirmationPane(
    model: SkeletonModel, row: Schedule, date: LocalDate, interrupted: Boolean,
    back: () -> Unit, edit: () -> Unit, calculate: () -> Unit, delete: () -> Unit,
) {
    val state by model.app.alerts.state.collectAsState()
    val entry = state.entries.find { it.scheduleId == row.id && it.day == date }
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        TextButton(back) { Text("←") }
        Text("출발 확인", style = MaterialTheme.typography.titleLarge)
    }
    Text(row.title, style = MaterialTheme.typography.headlineSmall)
    if (row.location.isNotBlank()) Text(row.location, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("${date} · ${timeLabel(row.startMinute)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    row.departure?.let { plan ->
        val departure = departureAt(date, row.startMinute, model.app.clock.zone, plan)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("권장 출발 시각", style = MaterialTheme.typography.labelLarge)
                Text(DateTimeFormatter.ofPattern("HH:mm").withZone(model.app.clock.zone).format(departure),
                    style = MaterialTheme.typography.headlineLarge)
                Text("예상 이동 ${(plan.estimate.seconds + 59) / 60}분 · 준비 ${plan.preparationMinutes}분")
            }
        }
    }
    Text("준비물 체크리스트", style = MaterialTheme.typography.titleMedium)
    ChecklistPane(model, row, date)
    val status = when {
        entry?.phase == AlarmPhase.DEPARTED -> "이 회차 출발 완료"
        !state.access.allowed -> "모의 알림 권한이 꺼져 있습니다."
        row.departure == null -> "출발 계획이 없습니다."
        entry == null -> "이 회차에 예약된 알림이 없습니다."
        entry.snoozed -> "재알림 예약 · " + DateTimeFormatter.ofPattern("HH:mm")
            .withZone(model.app.clock.zone).format(entry.trigger)
        else -> "출발 알림 · ${entry.day}"
    }
    Text(status, color = MaterialTheme.colorScheme.primary)
    if (entry != null && entry.phase != AlarmPhase.DEPARTED) {
        Button({ model.complete(row.id, date) }, modifier = Modifier.fillMaxWidth()) { Text("지금 출발할게요") }
        OutlinedButton({ model.snooze(row.id, date) }, enabled = state.access.allowed,
            modifier = Modifier.fillMaxWidth()) { Text("5분 재알림") }
    }
    if (!interrupted) {
        TextButton(edit) { Text("일정 수정") }
        TextButton(calculate) { Text("출발 시각 계산") }
        TextButton(delete) { Text("일정 삭제") }
    }
}

