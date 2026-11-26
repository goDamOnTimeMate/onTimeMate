package com.godam.tm

import androidx.compose.material3.*
import androidx.compose.runtime.*

@Composable
internal fun SettingsPane(model: SkeletonModel, permission: () -> Unit, notification: (String) -> Unit, draft: () -> Unit) {
    val state by model.app.alerts.state.collectAsState()
    Text("마이·설정", style = MaterialTheme.typography.titleLarge)
    Text(if (state.access.allowed) "모의 알림 허용" else "모의 알림 거절")
    state.error?.let { Text(it) }
    TextButton(permission) { Text("권한 설정") }
    TextButton({ model.simulatePreparationFailure(!model.preparationError) }) {
        Text(if (model.preparationError) "준비물 조회 복구" else "준비물 조회 실패 재현")
    }
    state.entries.filter { it.phase == com.godam.tm.domain.AlarmPhase.WAITING && state.access.allowed }.forEach { alarm ->
        OutlinedButton({ notification(alarm.scheduleId) }) { Text("모의 알림 열기 · ${alarm.day}") }
    }
    TextButton(draft) { Text("건의 임시저장") }
}

