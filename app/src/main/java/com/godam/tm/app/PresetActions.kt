package com.godam.tm.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.DepartureFavorite
import com.godam.tm.domain.repeatLabel
import com.godam.tm.domain.timeLabel

/** 자주 쓰는 경로·일정을 입력 칸에 채우거나, 지금 입력한 값을 저장한다. 일정은 등록·저장 버튼을 눌러야 바뀐다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PresetActions(form: ScheduleForm, model: AppModel, enabled: Boolean, edit: (ScheduleForm) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    var saving by rememberSaveable { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ choosing = true }, enabled = enabled) { Text("자주 쓰는 항목") }
        TextButton({ model.clearPresetError(); saving = true }, enabled = enabled) { Text("현재 입력 저장") }
    }
    if (choosing) ChoosePreset(model, dismiss = { choosing = false }) {
        choosing = false
        edit(form.applying(it))
    }
    if (saving) SavePreset(form, model) { saving = false }
}

@Composable
private fun ChoosePreset(model: AppModel, dismiss: () -> Unit, apply: (DepartureFavorite) -> Unit) {
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { model.loadPresets() }
    val presets = model.presets
    val deleting = presets?.find { it.id == deletingId }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(if (deleting != null) "자주 쓰는 항목을 삭제할까요?" else "저장한 항목 선택") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (deleting != null) {
                    Text(deleting.name)
                    Text("등록된 일정은 그대로 남아요.", style = MaterialTheme.typography.bodySmall)
                } else {
                    model.presetError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    when {
                        presets == null && model.presetError != null ->
                            TextButton(model::loadPresets) { Text("다시 불러오기") }
                        presets == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        presets.isEmpty() -> EmptyNote("저장된 항목이 없어요. 도착 장소를 입력하고 '현재 입력 저장'을 눌러 보세요.")
                        else -> {
                            Text("적용한 뒤 이동 시간을 다시 입력하거나 조회해 주세요.", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            presets.forEach { preset ->
                                PresetRow(preset, !model.presetBusy, { apply(preset) }, { deletingId = preset.id })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (deleting == null) TextButton(dismiss) { Text("닫기") }
            else TextButton({ model.deletePreset(deleting.id); deletingId = null }, enabled = !model.presetBusy) {
                Text("삭제", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { if (deleting != null) TextButton({ deletingId = null }) { Text("취소") } },
    )
}

@Composable
private fun PresetRow(preset: DepartureFavorite, enabled: Boolean, apply: () -> Unit, delete: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable(enabled = enabled, role = Role.Button, onClick = apply)
            .heightIn(min = 48.dp).padding(vertical = 8.dp)) {
            Text(preset.name, fontWeight = FontWeight.Medium)
            Text(preset.summary(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(delete, enabled = enabled) { Icon(Icons.Filled.Delete, contentDescription = "${preset.name} 삭제") }
    }
}

@Composable
private fun SavePreset(form: ScheduleForm, model: AppModel, dismiss: () -> Unit) {
    var withSchedule by rememberSaveable { mutableStateOf(false) }
    val preset = form.toFavorite(withSchedule)
    AlertDialog(
        onDismissRequest = { if (!model.presetBusy) dismiss() },
        title = { Text("자주 쓰는 항목으로 저장") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (preset == null) {
                    Text(if (form.place.text.isBlank()) "도착 장소를 먼저 입력해 주세요." else form.error().orEmpty())
                } else {
                    Column(Modifier.selectableGroup()) {
                        listOf(false to "경로만", true to "이름·시간·반복까지").forEach { (value, label) ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(withSchedule == value,
                                enabled = !model.presetBusy, role = Role.RadioButton) {
                                withSchedule = value
                                model.clearPresetError()
                            }, verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(withSchedule == value, onClick = null)
                                Text(label, Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                    Text(preset.name, fontWeight = FontWeight.Medium)
                    Text(preset.summary(), style = MaterialTheme.typography.bodySmall)
                    Text("이동 시간과 준비물은 저장하지 않아요.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    model.presetError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton({ preset?.let { model.savePreset(it, dismiss) } }, enabled = preset != null && !model.presetBusy) {
                Text("항목 저장")
            }
        },
        dismissButton = { TextButton(dismiss, enabled = !model.presetBusy) { Text("취소") } },
    )
}

private fun DepartureFavorite.summary(): String = buildString {
    schedule?.let { append("${timeLabel(it.startMinute)} 도착 · ${repeatLabel(it.repeatMask)}\n") }
    append("${route.origin.text.ifBlank { ScheduleForm.CURRENT_LOCATION }} → ${route.destination.text}\n")
    append("${route.mode.label} · 준비 ${preparationMinutes}분")
}
