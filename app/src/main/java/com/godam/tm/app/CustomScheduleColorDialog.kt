package com.godam.tm.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.ScheduleColor

private val extraColors = listOf(
    "빨강" to 0xD54848, "주황" to 0xD97124, "라임" to 0x76A429,
    "민트" to 0x20A493, "하늘" to 0x3493CE, "남색" to 0x4753A7,
    "자주" to 0xA84691, "갈색" to 0x90654B, "회색" to 0x687580,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomScheduleColorDialog(
    initial: ScheduleColor.Custom?,
    dismiss: () -> Unit,
    save: (ScheduleColor.Custom) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    val selected = ScheduleColor.custom(input)
    val invalid = input.isNotBlank() && selected == null
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("색상 추가") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("팔레트에서 고르거나 색상 코드를 입력하세요.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    extraColors.forEach { (name, rgb) ->
                        val option = ScheduleColor.Custom(rgb)
                        FilterChip(selected == option, { input = option.name }, label = { Text(name) },
                            leadingIcon = { ColorSwatch(option) })
                    }
                }
                OutlinedTextField(
                    input, { if (it.length <= 7) input = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("색상 코드") },
                    placeholder = { Text("#20A493") },
                    leadingIcon = selected?.let { option -> { ColorSwatch(option) } },
                    supportingText = if (invalid) ({ Text("6자리 색상 코드를 입력해 주세요.") }) else null,
                    isError = invalid,
                    singleLine = true,
                )
            }
        },
        confirmButton = { TextButton({ selected?.let(save) }, enabled = selected != null) { Text("적용") } },
        dismissButton = { TextButton(dismiss) { Text("취소") } },
    )
}

@Composable
private fun ColorSwatch(color: ScheduleColor.Custom) {
    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(14.dp).background(color.accent(lightInk = false, automatic = Color.Transparent), CircleShape))
    }
}
