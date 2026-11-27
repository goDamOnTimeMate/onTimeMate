package com.godam.tm.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.DepartureFavorite
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SchedulePresetAction(enabled: Boolean, load: suspend () -> List<DepartureFavorite>, apply: (DepartureFavorite) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton({ open = true }, enabled = enabled) { Text("자주 쓰는 항목") }
    if (!open) return
    var choices by remember { mutableStateOf<List<DepartureFavorite>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var candidate by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try { choices = load() }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { failed = true }
    }
    val selected = choices?.firstOrNull { it.id == candidate }
    ModalBottomSheet(onDismissRequest = { open = false }) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("자주 쓰는 항목", style = MaterialTheme.typography.titleMedium)
            when {
                failed -> Text("항목을 불러오지 못했습니다. 닫은 후 다시 시도하세요.")
                choices == null -> CircularProgressIndicator()
                choices.isNullOrEmpty() -> Text("저장된 항목이 없습니다.")
                else -> LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(choices.orEmpty(), key = { it.id }) { preset ->
                        FilterChip(selected = selected?.id == preset.id, onClick = { candidate = preset.id },
                            label = { Text(preset.name) })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ selected?.let(apply); open = false }, enabled = selected != null) { Text("확인") }
                TextButton({ open = false }) { Text("닫기") }
            }
        }
    }
}
