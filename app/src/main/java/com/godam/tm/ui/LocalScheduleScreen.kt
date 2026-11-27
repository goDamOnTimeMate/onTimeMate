package com.godam.tm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.ScheduleDraft

@Composable
internal fun LocalScheduleScreen(model: LocalScheduleModel) {
    val draft = model.draft
    val row = model.row
    var confirmation by rememberSaveable { mutableStateOf("") }
    fun back() {
        if (model.busy) return
        if (draft == null) model.open(null)
        else if (draft == (row?.let(ScheduleDraft::from) ?: ScheduleDraft(date = model.day))) model.edit(null)
        else confirmation = "discard"
    }
    BackHandler(model.busy || draft != null || model.selected != null) { back() }
    Scaffold { inset ->
        key(draft != null, model.selected) {
            Column(Modifier.padding(inset).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!model.loaded) {
                    if (model.busy) CircularProgressIndicator() else Button(model::load) { Text("다시 불러오기") }
                } else if (draft != null) {
                    Text(if (model.selected == null) "일정 등록" else "일정 수정", style = MaterialTheme.typography.headlineSmall)
                    if (row != null && row.repeatMask != 0) Text("변경 사항은 반복 일정 전체에 적용됩니다.")
                    ScheduleFields(draft, !model.busy, model::edit)
                    Button(model::save, enabled = !model.busy && draft.error() == null) { Text(if (model.busy) "저장 중" else "일정 저장") }
                    TextButton(::back, enabled = !model.busy) { Text("취소") }
                } else if (model.selected != null) {
                    TextButton(::back, enabled = !model.busy) { Text("캘린더로") }
                    if (row == null || !row.occursOn(model.day)) Text("해당 일정이 없습니다.")
                    else {
                        ScheduleFacts(row, model.day)
                        val alerts by model.alerts.collectAsState()
                        alerts.error?.let { Text(it) }
                        if (row.departure != null && !alerts.access.allowed) Text("기기 알림을 사용할 수 없습니다.")
                        Button(model::beginEdit, enabled = !model.busy) { Text("일정 수정") }
                        TextButton({ confirmation = "delete" }, enabled = !model.busy) {
                            Text("일정 삭제", color = MaterialTheme.colorScheme.error)
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("캘린더", style = MaterialTheme.typography.headlineSmall)
                        Button(model::beginEdit) { Text("일정 등록") }
                    }
                    ScheduleCalendar(model.rows, model.day, model::selectDay, { model.open(it) })
                }
                model.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (model.linkedId != null && model.loaded) {
        val linked = model.rows.find { it.id == model.linkedId && it.occursOn(model.linkedDay) }
        AlertDialog(onDismissRequest = { model.showLinkedOccurrence(null) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (linked != null) ScheduleFacts(linked, model.linkedDay) else Text("해당 일정이 없습니다.")
            }
        }, confirmButton = { TextButton({ model.showLinkedOccurrence(null) }) { Text("닫기") } })
    } else if (confirmation.isNotEmpty()) {
        val delete = confirmation == "delete"
        AlertDialog(onDismissRequest = { confirmation = "" },
            title = { Text(if (!delete) "변경 내용을 버릴까요?" else if (row?.repeatMask != 0) "반복 일정 전체를 삭제할까요?" else "일정을 삭제할까요?") },
            confirmButton = { TextButton({ confirmation = ""; if (delete) model.delete() else model.edit(null) }) { Text(if (delete) "삭제" else "버리기") } },
            dismissButton = { TextButton({ confirmation = "" }) { Text("취소") } })
    }
}
