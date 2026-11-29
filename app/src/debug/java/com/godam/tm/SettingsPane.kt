package com.godam.tm

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.godam.tm.domain.AlarmPhase
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.TravelMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun SettingsPane(model: SkeletonModel, permission: () -> Unit, notification: (String, LocalDate) -> Unit, draft: () -> Unit) {
    val state by model.app.alerts.state.collectAsState()
    Text("마이·설정", style = MaterialTheme.typography.titleLarge)
    val defaults = model.preferences.departure
    var minutes by rememberSaveable(defaults.preparationMinutes) { mutableStateOf(defaults.preparationMinutes.toString()) }
    var mode by rememberSaveable(defaults.mode) { mutableStateOf(defaults.mode) }
    val validMinutes = minutes.toIntOrNull()?.takeIf { it in 0..1_440 }
    OutlinedTextField(minutes, { minutes = it }, label = { Text("기본 준비시간 (분)") },
        singleLine = true, enabled = !model.updating, isError = validMinutes == null,
        supportingText = { if (validMinutes == null) Text("0~1440분을 입력해 주세요.") })
    Text("기본 이동수단")
    TravelMode.entries.forEach { choice ->
        FilterChip(mode == choice, { mode = choice }, { Text(choice.label) }, enabled = !model.updating)
    }
    Button({ validMinutes?.let { model.saveDepartureDefaults(it, mode) } },
        enabled = !model.updating && validMinutes != null &&
            (validMinutes != defaults.preparationMinutes || mode != defaults.mode)) { Text("기본 출발 설정 저장") }
    Text(if (state.access.allowed) "모의 알림 허용" else "모의 알림 거절")
    state.error?.let { Text(it); TextButton(model::restoreAlerts) { Text("알림 다시 확인") } }
    TextButton(permission) { Text("권한 설정") }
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
internal fun OccurrenceAlerts(model: SkeletonModel, row: Schedule, date: LocalDate) {
    val state by model.app.alerts.state.collectAsState()
    val entry = state.entries.find { it.scheduleId == row.id && it.day == date }
    val status = when {
        entry?.phase == AlarmPhase.DEPARTED -> "이 회차 출발 완료"
        !state.access.allowed -> "모의 알림 권한이 꺼져 있습니다."
        row.departure == null -> "출발 계획이 없습니다."
        entry == null -> "이 회차에 예약된 알림이 없습니다."
        entry.snoozed -> "재알림 예약 · " + DateTimeFormatter.ofPattern("HH:mm")
            .withZone(model.app.clock.zone).format(entry.trigger)
        else -> "출발 알림 · ${entry.day}"
    }
    Text(status)
    if (entry != null && entry.phase != AlarmPhase.DEPARTED) {
        Button({ model.complete(row.id, date) }) { Text("출발 완료") }
        OutlinedButton({ model.snooze(row.id, date) }, enabled = state.access.allowed) { Text("5분 재알림") }
    }
}

