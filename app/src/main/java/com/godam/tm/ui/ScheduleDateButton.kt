package com.godam.tm.ui

import android.app.DatePickerDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun ScheduleDateButton(date: LocalDate, label: String, enabled: Boolean = true,
                                buttonModifier: @Composable (() -> Unit) -> Modifier = { Modifier },
                                select: (LocalDate) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val onSelect by rememberUpdatedState(select)
    val open = { choosing = true }
    OutlinedButton(open, modifier = buttonModifier(open), enabled = enabled) { Text(label) }
    if (choosing) {
        DisposableEffect(context, date) {
            val dialog = DatePickerDialog(context, { _, year, month, day ->
                onSelect(LocalDate.of(year, month + 1, day))
            }, date.year, date.monthValue - 1, date.dayOfMonth)
            val zone = ZoneId.systemDefault()
            dialog.datePicker.minDate = LocalDate.of(1900, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
            dialog.datePicker.maxDate = LocalDate.of(2100, 12, 31).atStartOfDay(zone).toInstant().toEpochMilli()
            dialog.setOnDismissListener { choosing = false }
            dialog.show()
            onDispose {
                dialog.setOnDismissListener(null)
                dialog.dismiss()
            }
        }
    }
}
