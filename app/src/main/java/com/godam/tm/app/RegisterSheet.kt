package com.godam.tm.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.util.UUID

/** + 버튼이나 캘린더의 "추가"로 여는 등록 시트. 캘린더를 보면서 바로 등록한다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RegisterSheet(model: AppModel, day: LocalDate, weekly: Boolean, onDirty: (Boolean) -> Unit, close: () -> Unit) {
    val prefs by model.prefs.collectAsState()
    val initial = remember(day, weekly) {
        ScheduleForm.blank(day, prefs).let {
            if (weekly) it.copy(weekly = true, days = 1 shl (day.dayOfWeek.value - 1)) else it
        }
    }
    val id = rememberSaveable(day, weekly) { UUID.randomUUID().toString() }
    var form by rememberSaveable(day, weekly, stateSaver = scheduleFormSaver()) { mutableStateOf(initial) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val dirty by rememberUpdatedState(form != initial)
    SideEffect { onDirty(dirty) }
    val saveError = model.scheduleSaveError(id)
    fun discard() { model.clearScheduleSaveError(id); close() }
    // 처음에는 절반만 올려서 뒤의 캘린더가 보이게 하고, 끌어올리면 전체 입력 칸이 나온다.
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = LocalDensity.current.fontScale >= 1.5f, confirmValueChange = { target ->
        if (target != SheetValue.Hidden) true
        else if (model.busy) false
        else if (dirty) { confirmDiscard = true; false }
        else true
    })

    val scroll = rememberScrollState()
    LaunchedEffect(saveError) {
        if (saveError != null) {
            sheet.expand()
            scroll.scrollTo(0)
        }
    }
    ModalBottomSheet(onDismissRequest = {
        if (!model.busy) {
            if (dirty) confirmDiscard = true else discard()
        }
    }, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(scroll).imePadding().navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ if (dirty) confirmDiscard = true else discard() }, enabled = !model.busy) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "일정 등록 닫기")
                }
                Text(if (weekly) "반복 일정 등록" else "일정 등록",
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
            Button({ model.saveSchedule(form.toSchedule(id), isNew = true, items = form.items) { close() } },
                Modifier.fillMaxWidth().height(52.dp), enabled = !model.busy && form.error() == null) {
                Text(if (model.busy) "저장하는 중…" else if (saveError != null) "다시 저장" else "등록하기")
            }
        }
    }
    if (confirmDiscard) {
        AlertDialog(onDismissRequest = { confirmDiscard = false }, title = { Text("작성 중인 일정을 버릴까요?") },
            confirmButton = { TextButton({ confirmDiscard = false; discard() }) { Text("버리기") } },
            dismissButton = { TextButton({ confirmDiscard = false }) { Text("계속 쓰기") } })
    }
}
