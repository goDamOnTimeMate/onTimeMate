package com.godam.tm.ui

import android.app.TimePickerDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun ScheduleTimeButton(minute: Int, label: String, enabled: Boolean, select: (Int) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val onSelect by rememberUpdatedState(select)
    OutlinedButton({ choosing = true }, enabled = enabled) { Text(label) }
    if (choosing) {
        DisposableEffect(context, minute) {
            val dialog = TimePickerDialog(context, { _, hour, minutes -> onSelect(hour * 60 + minutes) },
                minute / 60, minute % 60, true)
            dialog.setOnDismissListener { choosing = false }
            dialog.show()
            onDispose {
                dialog.setOnDismissListener(null)
                dialog.dismiss()
            }
        }
    }
}
