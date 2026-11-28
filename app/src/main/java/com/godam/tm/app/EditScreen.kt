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
import java.time.LocalDate

/** 등록된 일정의 제목, 이동 수단, 도착 시간, 준비 시간 등을 고친다. */
@Composable
internal fun EditScreen(model: AppModel, nav: Navigator, id: String, day: LocalDate) {
    val rows by model.rows.collectAsState()
    val prefs by model.prefs.collectAsState()
    val schedule = rows.find { it.id == id }
    if (schedule == null) {
        Column { PageBar("일정 수정", nav.back); EmptyNote("  삭제된 일정이에요.") }
        return
    }
    val initial = remember(schedule) {
        ScheduleForm.from(schedule, model.preparations.forSchedule(id).map { it.name }, prefs)
    }
    var form by remember(initial) { mutableStateOf(initial) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val changed = form != initial
    fun leave() { if (changed) confirmLeave = true else nav.back() }
    BackHandler(onBack = ::leave)

    Column(Modifier.fillMaxSize().imePadding()) {
        PageBar("일정 수정", ::leave)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (schedule.repeatMask != 0) {
                Text("매주 반복되는 일정이라 모든 날짜에 함께 적용돼요.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ScheduleFormFields(form, model.places, enabled = !model.busy, edit = { form = it }, showItems = true)
            Spacer(Modifier.height(8.dp))
        }
        Button({
            model.saveSchedule(form.toSchedule(), isNew = false, items = form.items) { saved ->
                nav.back()
                // 날짜나 반복 요일이 바뀌어 원래 날짜에 없으면 상세도 닫는다.
                if (!saved.occursOn(day)) nav.back()
            }
        }, Modifier.fillMaxWidth().padding(20.dp).height(52.dp), enabled = changed && !model.busy && form.error() == null) {
            Text(if (model.busy) "저장하는 중…" else "저장")
        }
    }
    if (confirmLeave) {
        AlertDialog(onDismissRequest = { confirmLeave = false }, title = { Text("수정한 내용을 버릴까요?") },
            confirmButton = { TextButton({ confirmLeave = false; nav.back() }) { Text("버리기") } },
            dismissButton = { TextButton({ confirmLeave = false }) { Text("계속 수정") } })
    }
}
