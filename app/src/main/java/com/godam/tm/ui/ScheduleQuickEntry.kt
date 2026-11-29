package com.godam.tm.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.ScheduleDraft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleQuickEntry(
    draft: ScheduleDraft,
    edit: (ScheduleDraft) -> Unit,
    expand: () -> Unit,
    close: () -> Unit,
) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val hasInput by rememberUpdatedState(draft.title.isNotEmpty())
    fun requestClose() {
        if (hasInput) confirmDiscard = true else close()
    }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { target ->
        if (target == SheetValue.Hidden && hasInput) {
            confirmDiscard = true
            false
        } else true
    })
    ModalBottomSheet(onDismissRequest = ::requestClose, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("선택한 날짜에 일정 등록 · ${draft.date}", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(draft.title, { edit(draft.copy(title = it)) }, Modifier.fillMaxWidth(),
                label = { Text("일정 이름") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(expand) { Text("전체 편집") }
                TextButton(::requestClose) { Text("취소") }
            }
        }
    }
    if (confirmDiscard) {
        AlertDialog(onDismissRequest = { confirmDiscard = false }, title = { Text("변경 내용을 버릴까요?") },
            confirmButton = { TextButton(close) { Text("버리기") } },
            dismissButton = { TextButton({ confirmDiscard = false }) { Text("계속 작성") } })
    }
}
