package com.godam.tm.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalendarMonthPicker(initial: YearMonth, dismiss: () -> Unit, guide: Boolean = false, select: (YearMonth) -> Unit) {
    var yearText by rememberSaveable { mutableStateOf(initial.year.toString()) }
    var month by rememberSaveable { mutableIntStateOf(initial.monthValue) }
    val year = yearText.toIntOrNull()?.takeIf { it in 1900..2100 }

    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("연도·월 선택") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (guide) Text("연도를 입력하고 아래에서 월을 선택해 보세요. 변경하지 않으려면 취소해도 돼요.")
                OutlinedTextField(
                    yearText, { yearText = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(),
                    label = { Text("연도") }, singleLine = true, isError = year == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = if (year == null) ({ Text("1900년부터 2100년까지 선택할 수 있어요.") }) else null,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (number in 1..12) {
                        FilterChip(selected = month == number, onClick = { month = number }, label = { Text("${number}월") })
                    }
                }
            }
        },
        confirmButton = {
            TextButton({ year?.let { select(YearMonth.of(it, month)) } }, enabled = year != null) { Text("적용") }
        },
        dismissButton = { TextButton(dismiss) { Text("취소") } },
    )
}
