package com.godam.tm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.ScheduleDraft
import com.godam.tm.domain.DepartureFavorite
import com.godam.tm.domain.Schedule
import java.time.LocalDate

@Composable
internal fun LocalScheduleScreen(model: LocalScheduleModel, loadPresets: suspend () -> List<DepartureFavorite>) {
    val workspace = rememberSaveableStateHolder()
    val linkedId = model.linkedId
    if (linkedId == null && !model.atHome) {
        workspace.SaveableStateProvider("calendar") { ScheduleWorkspace(model, loadPresets) }
        return
    }
    BackHandler(enabled = linkedId != null, onBack = model::closeNotification)
    Scaffold { inset ->
        Column(Modifier.padding(inset).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (linkedId == null) {
                Text("홈", style = MaterialTheme.typography.headlineSmall)
                Button(model::openCalendarFromHome) { Text("캘린더 열기") }
            } else {
                TextButton(model::closeNotification) { Text(if (model.atHome) "홈으로" else "이전 화면으로") }
                if (model.loaded) {
                    val rows by model.rows.collectAsState()
                    LocalOccurrenceDetail(model, rows.find { it.id == linkedId }, model.linkedDay)
                } else {
                    if (model.busy) CircularProgressIndicator() else Button(model::load) { Text("다시 불러오기") }
                    model.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun LocalOccurrenceDetail(model: LocalScheduleModel, row: Schedule?, day: LocalDate, actions: @Composable () -> Unit = {}) {
    ScheduleDetail(row, day) { schedule, occurrence ->
        schedule.departure?.let { DepartureSummary(it, occurrence, schedule.timeOn(occurrence).startMinute) }
        val alerts by model.alerts.collectAsState()
        alerts.error?.let { Text(it) }
        if (schedule.departure != null && !alerts.access.allowed) Text("기기 알림을 사용할 수 없습니다.")
        actions()
    }
}

@Composable
private fun ScheduleWorkspace(model: LocalScheduleModel, loadPresets: suspend () -> List<DepartureFavorite>) {
    val editor = model.editor
    val draft = editor.draft
    val rows by model.rows.collectAsState()
    val row = rows.find { it.id == model.selected }
    val day = model.day
    val calendarScroll = rememberScrollState()
    var quick by rememberSaveable { mutableStateOf(false) }
    var confirmation by rememberSaveable { mutableStateOf("") }
    var editingOccurrenceTime by rememberSaveable(model.selected, day.toEpochDay()) { mutableStateOf(false) }
    fun back() {
        if (model.busy) return
        if (draft == null) model.open(null)
        else if (editor.preset == null && draft == (row?.let(ScheduleDraft::from) ?: ScheduleDraft(date = model.day))) editor.close()
        else confirmation = "discard"
    }
    BackHandler(model.busy || draft != null || model.selected != null) { back() }
    val fullEditor = draft != null && !quick
    Scaffold(bottomBar = {
        if (model.loaded && draft == null && model.selected == null) {
            BottomAppBar { Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Button({ model.beginEdit(); quick = true }, enabled = !model.busy) {
                    Text("＋"); Spacer(Modifier.width(4.dp)); Text("일정 등록")
                }
            } }
        }
    }) { inset ->
        key(fullEditor, model.selected) {
            val scroll = if (!fullEditor && model.selected == null) calendarScroll else rememberScrollState()
            Column(Modifier.padding(inset).fillMaxSize().imePadding().verticalScroll(scroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!model.loaded) {
                    if (model.busy) CircularProgressIndicator() else Button(model::load) { Text("다시 불러오기") }
                } else if (draft != null && fullEditor) {
                    Text(if (model.selected == null) "일정 등록" else "일정 수정", style = MaterialTheme.typography.headlineSmall)
                    if (row != null && row.repeatMask != 0) Text("반복 일정의 기본 시간과 공통 정보를 수정합니다.")
                    ScheduleEditor(draft, model.busy, editor::update, model::save) {
                        SchedulePresetAction(!model.busy, loadPresets, editor::applyPreset)
                        ScheduleDepartureAction(draft, !model.busy, editor.preset) { plan ->
                            editor.update(draft.copy(departure = plan))
                        }
                    }
                    TextButton(::back, enabled = !model.busy) { Text("취소") }
                } else if (model.selected != null) {
                    TextButton(::back, enabled = !model.busy) { Text("캘린더로") }
                    LocalOccurrenceDetail(model, row, model.day) {
                        Button(model::beginEdit, enabled = !model.busy) { Text("일정 수정") }
                        if (row != null && row.repeatMask != 0) {
                            OutlinedButton({ editingOccurrenceTime = true }, enabled = !model.busy) {
                                Text("이 회차 시간만 수정")
                            }
                        }
                        TextButton({ confirmation = "delete" }, enabled = !model.busy) {
                            Text("일정 삭제", color = MaterialTheme.colorScheme.error)
                        }
                    }
                } else {
                    Text("캘린더", style = MaterialTheme.typography.headlineSmall)
                    ScheduleCalendar(rows, model.day, model::selectDay, { model.open(it) })
                }
                model.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (quick && draft != null) {
        ScheduleQuickEntry(draft, editor::update, expand = { quick = false }, close = {
            quick = false
            editor.close()
        })
    } else if (editingOccurrenceTime && row != null && row.repeatMask != 0 && row.occursOn(day)) {
        OccurrenceTimeDialog(day, row.timeOn(day), model.busy, dismiss = { editingOccurrenceTime = false }) { time, onResult ->
            model.saveOccurrenceTime(row.id, day, time, onResult)
        }
    } else if (confirmation.isNotEmpty()) {
        val delete = confirmation == "delete"
        AlertDialog(onDismissRequest = { confirmation = "" },
            title = { Text(if (!delete) "변경 내용을 버릴까요?" else if (row?.repeatMask != 0) "반복 일정 전체를 삭제할까요?" else "일정을 삭제할까요?") },
            confirmButton = { TextButton({ confirmation = ""; if (delete) model.delete() else editor.close() }) { Text(if (delete) "삭제" else "버리기") } },
            dismissButton = { TextButton({ confirmation = "" }) { Text("취소") } })
    }
}
