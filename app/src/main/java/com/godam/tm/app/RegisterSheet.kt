package com.godam.tm.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** + 버튼이나 캘린더의 "추가"로 여는 등록 시트. 캘린더를 보면서 바로 등록한다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RegisterSheet(model: AppModel, day: LocalDate, close: () -> Unit) {
    val prefs by model.prefs.collectAsState()
    var form by remember(day) { mutableStateOf(ScheduleForm.blank(day, prefs)) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val dirty by rememberUpdatedState(form.title.isNotBlank() || form.place.text.isNotBlank())
    // 처음에는 절반만 올려서 뒤의 캘린더가 보이게 하고, 끌어올리면 전체 입력 칸이 나온다.
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = false, confirmValueChange = { target ->
        if (target == SheetValue.Hidden && dirty) { confirmDiscard = true; false } else true
    })

    ModalBottomSheet(onDismissRequest = { if (dirty) confirmDiscard = true else close() }, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("일정 등록", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            ScheduleFormFields(form, model.places, enabled = !model.busy, edit = { form = it }, showItems = true)
            Button({ model.saveSchedule(form.toSchedule(), isNew = true, items = form.items) { close() } },
                Modifier.fillMaxWidth().height(52.dp), enabled = !model.busy && form.error() == null) {
                Text(if (model.busy) "저장하는 중…" else "등록하기")
            }
        }
    }
    if (confirmDiscard) {
        AlertDialog(onDismissRequest = { confirmDiscard = false }, title = { Text("작성 중인 일정을 버릴까요?") },
            confirmButton = { TextButton({ confirmDiscard = false; close() }) { Text("버리기") } },
            dismissButton = { TextButton({ confirmDiscard = false }) { Text("계속 쓰기") } })
    }
}
