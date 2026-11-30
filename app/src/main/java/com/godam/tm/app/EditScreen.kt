package com.godam.tm.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.Schedule

/** 등록된 일정의 제목, 이동 수단, 도착 시간, 준비 시간 등을 고친다. */
@Composable
internal fun EditScreen(model: AppModel, id: String, onDirty: (Boolean) -> Unit, close: () -> Unit, saved: (Schedule) -> Unit) {
    val rows by model.rows.collectAsState()
    val prefs by model.prefs.collectAsState()
    val schedule = rows.find { it.id == id }
    if (!model.loaded || schedule == null) {
        Column {
            PageBar("일정 수정", close)
            when {
                model.loaded -> EmptyNote("삭제된 일정이에요.")
                model.busy -> EmptyNote("일정을 불러오는 중이에요…")
                else -> TextButton({ model.load() }) { Text("다시 불러오기") }
            }
        }
        return
    }
    var initialized by rememberSaveable(id) { mutableStateOf(false) }
    if (!initialized && model.preparationError) {
        Column {
            PageBar("일정 수정", close)
            InlineProblem("준비물을 불러와야 수정할 수 있어요.", "준비물 다시 읽기", model::retryPreparations)
        }
        return
    }
    SideEffect { initialized = true }
    val initial = remember(id) {
        ScheduleForm.from(schedule, model.preparations.forSchedule(id).map { it.name }, prefs)
    }
    var form by rememberSaveable(id, stateSaver = scheduleFormSaver(schedule)) { mutableStateOf(initial) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val changed = form != initial
    SideEffect { onDirty(changed) }
    val saveError = model.scheduleSaveError(id)
    fun discard() { model.clearScheduleSaveError(id); close() }
    fun leave() {
        if (model.busy) return
        if (changed) confirmLeave = true else discard()
    }
    BackHandler(onBack = ::leave)

    Column(Modifier.fillMaxSize().imePadding()) {
        PageBar("일정 수정", ::leave)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (schedule.repeatMask != 0) {
                Text("매주 반복되는 일정이라 모든 날짜에 함께 적용돼요.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            saveError?.let {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer) {
                    Text(it, Modifier.fillMaxWidth().padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            ScheduleFormFields(form, model.places, model, enabled = !model.busy, edit = {
                form = it
                model.clearScheduleSaveError(id)
            }, showItems = true)
            Spacer(Modifier.height(8.dp))
        }
        Button({
            model.saveSchedule(form.toSchedule(), isNew = false, items = form.items, done = saved)
        }, Modifier.fillMaxWidth().padding(20.dp).height(52.dp), enabled = changed && !model.busy && form.error() == null) {
            Text(if (model.busy) "저장하는 중…" else if (saveError != null) "다시 저장" else "저장")
        }
    }
    if (confirmLeave) {
        AlertDialog(onDismissRequest = { confirmLeave = false }, title = { Text("수정한 내용을 버릴까요?") },
            confirmButton = { TextButton({ confirmLeave = false; discard() }) { Text("버리기") } },
            dismissButton = { TextButton({ confirmLeave = false }) { Text("계속 수정") } })
    }
}
